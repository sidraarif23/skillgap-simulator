package com.skillgap.service;

import com.skillgap.dto.AdaptiveDtos;
import com.skillgap.dto.RoadmapDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.*;
import com.skillgap.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Deterministic adaptive learning engine that recalculates skill evidence from assessments
 * and learning activities, explains priority/curriculum shifts, avoids unnecessary regeneration,
 * and preserves completed learning history across versioned roadmaps.
 */
@Service
public class AdaptiveLearningService {

    private static final Logger log = LoggerFactory.getLogger(AdaptiveLearningService.class);

    private final LearningRoadmapService roadmapService;
    private final AssessmentAttemptRepository attemptRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final SkillResultRepository skillResultRepository;
    private final LearningRoadmapRepository roadmapRepository;
    private final RoadmapModuleRepository moduleRepository;
    private final ModuleProgressRepository progressRepository;
    private final ModuleExerciseRepository exerciseRepository;
    private final ModuleExerciseSubmissionRepository exerciseSubmissionRepository;
    private final ModuleMiniProjectRepository miniProjectRepository;
    private final MiniProjectSubmissionRepository miniProjectSubmissionRepository;

    public AdaptiveLearningService(
            LearningRoadmapService roadmapService,
            AssessmentAttemptRepository attemptRepository,
            RoleSkillRepository roleSkillRepository,
            SkillResultRepository skillResultRepository,
            LearningRoadmapRepository roadmapRepository,
            RoadmapModuleRepository moduleRepository,
            ModuleProgressRepository progressRepository,
            ModuleExerciseRepository exerciseRepository,
            ModuleExerciseSubmissionRepository exerciseSubmissionRepository,
            ModuleMiniProjectRepository miniProjectRepository,
            MiniProjectSubmissionRepository miniProjectSubmissionRepository) {
        this.roadmapService = roadmapService;
        this.attemptRepository = attemptRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.skillResultRepository = skillResultRepository;
        this.roadmapRepository = roadmapRepository;
        this.moduleRepository = moduleRepository;
        this.progressRepository = progressRepository;
        this.exerciseRepository = exerciseRepository;
        this.exerciseSubmissionRepository = exerciseSubmissionRepository;
        this.miniProjectRepository = miniProjectRepository;
        this.miniProjectSubmissionRepository = miniProjectSubmissionRepository;
    }

    /**
     * Hook invoked when a student completes an assessment attempt.
     * Automatically builds or adapts the personalized roadmap when assessment evidence changed.
     */
    @Transactional
    public void onAssessmentCompleted(Long userId, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId).orElse(null);
        if (attempt == null || attempt.getStatus() != AttemptStatus.COMPLETED) {
            return;
        }
        try {
            evaluateAndAdaptRoadmap(userId, attempt.getRole().getId(), false, true);
        } catch (Exception ex) {
            log.warn("Adaptive roadmap update skipped for attempt {}: {}", attemptId, ex.getMessage());
        }
    }

    @Transactional
    public AdaptiveDtos.AdaptiveRoadmapResultDto adaptRoadmap(
            Long userId,
            AdaptiveDtos.AdaptRoadmapRequest request) {
        Long roleId = request != null ? request.roleId() : null;
        boolean force = request != null && Boolean.TRUE.equals(request.force());
        AssessmentAttempt latest = resolveLatestCompletedAttempt(userId, roleId);
        return evaluateAndAdaptRoadmap(userId, latest.getRole().getId(), force, false);
    }

    @Transactional(readOnly = true)
    public AdaptiveDtos.AdaptiveProgressDashboardDto getProgressDashboard(Long userId, Long roleId) {
        AssessmentAttempt latest = resolveLatestCompletedAttempt(userId, roleId);
        Long targetRoleId = latest.getRole().getId();

        EvaluationSnapshot snapshot = evaluateRoleState(userId, latest);
        AdaptationCheck check = computeAdaptationCheck(snapshot);

        int completedModules = 0;
        int totalModules = 0;
        int remainingModules = 0;
        int remainingExercises = 0;
        int remainingProjects = 0;
        int remainingMinutes = 0;
        Long currentRoadmapId = null;
        int currentRoadmapVersion = 0;

        if (snapshot.currentRoadmap() != null) {
            LearningRoadmap rm = snapshot.currentRoadmap();
            currentRoadmapId = rm.getId();
            currentRoadmapVersion = rm.getVersionNumber();

            List<RoadmapModule> mods = moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(rm.getId());
            totalModules = mods.size();
            for (RoadmapModule mod : mods) {
                SkillEvidenceState state = snapshot.stateBySkillId().get(mod.getSkill().getId());
                boolean done = state != null && state.moduleCompleted();
                if (done) {
                    completedModules++;
                } else {
                    remainingModules++;
                    remainingMinutes += mod.getEstimatedMinutes();
                    if (state != null) {
                        remainingExercises += Math.max(0, state.practiceTotalCount() - state.practicePassedCount());
                        if (state.hasMiniProject() && !state.miniProjectPassed()) {
                            remainingProjects++;
                        }
                    }
                }
            }
        }

        int totalCompletedAcrossHistory = countCompletedModulesAcrossHistory(userId, targetRoleId);
        List<AdaptiveDtos.SkillAdaptationStatusDto> skillDtos = snapshot.evaluations();

        List<String> newlyDemonstrated = skillDtos.stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::newlyDemonstrated)
                .map(AdaptiveDtos.SkillAdaptationStatusDto::skillName).toList();
        List<String> improved = skillDtos.stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::improved)
                .map(AdaptiveDtos.SkillAdaptationStatusDto::skillName).toList();
        List<String> persistentWeak = skillDtos.stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::persistentWeakness)
                .map(AdaptiveDtos.SkillAdaptationStatusDto::skillName).toList();
        List<String> newlyAssessed = skillDtos.stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::newlyAssessed)
                .map(AdaptiveDtos.SkillAdaptationStatusDto::skillName).toList();
        List<String> regressed = skillDtos.stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::regressed)
                .map(AdaptiveDtos.SkillAdaptationStatusDto::skillName).toList();
        List<String> readyReassess = skillDtos.stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::practiceReadyForReassessment)
                .map(AdaptiveDtos.SkillAdaptationStatusDto::skillName).toList();

        BigDecimal prevOverall = snapshot.previousAttempt() != null ? snapshot.previousAttempt().getOverallScore() : null;
        BigDecimal overallDelta = prevOverall != null
                ? latest.getOverallScore().subtract(prevOverall)
                : BigDecimal.ZERO;

        return new AdaptiveDtos.AdaptiveProgressDashboardDto(
                latest.getRole().getId(),
                latest.getRole().getTitle(),
                latest.getId(),
                latest.getAttemptNumber(),
                latest.getOverallScore(),
                prevOverall,
                overallDelta,
                latest.getReadinessLabel(),
                snapshot.previousAttempt() != null ? snapshot.previousAttempt().getReadinessLabel() : null,
                currentRoadmapId,
                currentRoadmapVersion,
                check.needed(),
                check.summary(),
                completedModules,
                totalModules,
                remainingModules,
                remainingExercises,
                remainingProjects,
                remainingMinutes,
                totalCompletedAcrossHistory,
                newlyDemonstrated,
                improved,
                persistentWeak,
                newlyAssessed,
                regressed,
                readyReassess,
                skillDtos
        );
    }

    private AdaptiveDtos.AdaptiveRoadmapResultDto evaluateAndAdaptRoadmap(
            Long userId,
            Long roleId,
            boolean force,
            boolean preferFastDeterministic) {
        AssessmentAttempt latest = resolveLatestCompletedAttempt(userId, roleId);
        EvaluationSnapshot snapshot = evaluateRoleState(userId, latest);
        AdaptationCheck check = computeAdaptationCheck(snapshot);

        if (!check.needed() && !force && snapshot.currentRoadmap() != null) {
            RoadmapDtos.LearningRoadmapResponse existing =
                    roadmapService.getRoadmapById(userId, snapshot.currentRoadmap().getId());
            return new AdaptiveDtos.AdaptiveRoadmapResultDto(
                    false,
                    false,
                    check.summary(),
                    existing,
                    snapshot.evaluations()
            );
        }

        Map<String, LearningRoadmapService.AdaptiveSkillDirective> directives = new LinkedHashMap<>();
        List<String> changes = new ArrayList<>();
        for (AdaptiveDtos.SkillAdaptationStatusDto dto : snapshot.evaluations()) {
            directives.put(dto.skillCode(), new LearningRoadmapService.AdaptiveSkillDirective(
                    dto.skillCode(),
                    dto.previousScorePercent(),
                    dto.previousStatus(),
                    dto.targetDifficulty(),
                    dto.adaptationAction(),
                    dto.changeReason()
            ));
            if (!"BASELINE".equals(dto.adaptationAction()) && !"KEEP_ADVANCED".equals(dto.adaptationAction())) {
                changes.add(dto.skillName() + ": " + dto.changeReason());
            }
        }
        if (changes.isEmpty()) {
            changes.add(check.summary());
        }

        RoadmapDtos.LearningRoadmapResponse adapted = roadmapService.generateAdaptedRoadmap(
                userId,
                latest,
                preferFastDeterministic,
                directives,
                changes
        );

        return new AdaptiveDtos.AdaptiveRoadmapResultDto(
                true,
                check.needed(),
                check.summary(),
                adapted,
                snapshot.evaluations()
        );
    }

    private EvaluationSnapshot evaluateRoleState(Long userId, AssessmentAttempt latestAttempt) {
        Long roleId = latestAttempt.getRole().getId();
        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(roleId);

        List<AssessmentAttempt> completedHistory = attemptRepository
                .findByUserIdAndRoleIdAndStatusOrderByAttemptNumberAsc(userId, roleId, AttemptStatus.COMPLETED);
        AssessmentAttempt previousAttempt = null;
        for (int i = completedHistory.size() - 1; i >= 0; i--) {
            AssessmentAttempt candidate = completedHistory.get(i);
            if (!candidate.getId().equals(latestAttempt.getId())
                    && candidate.getAttemptNumber() < latestAttempt.getAttemptNumber()) {
                previousAttempt = candidate;
                break;
            }
        }

        Map<Long, SkillResult> latestResultsBySkill = mapResultsBySkill(latestAttempt.getId());
        Map<Long, SkillResult> prevResultsBySkill = previousAttempt != null
                ? mapResultsBySkill(previousAttempt.getId())
                : Map.of();

        Optional<LearningRoadmap> currentRoadmapOpt = roadmapRepository
                .findTopByUserIdAndRoleIdAndCurrentTrueOrderByVersionNumberDesc(userId, roleId);
        LearningRoadmap currentRoadmap = currentRoadmapOpt.orElse(null);

        Map<Long, SkillEvidenceState> practiceStateBySkill = loadCurrentRoadmapSkillPractice(userId, currentRoadmap);
        List<AdaptiveDtos.SkillAdaptationStatusDto> evaluations = new ArrayList<>();

        for (RoleSkill rs : roleSkills) {
            Skill skill = rs.getSkill();
            SkillResult curr = latestResultsBySkill.get(skill.getId());
            SkillResult prev = prevResultsBySkill.get(skill.getId());

            BigDecimal currScore = curr != null ? curr.getPercentage() : BigDecimal.ZERO;
            ProficiencyStatus currStatus = curr != null ? curr.getProficiencyStatus() : ProficiencyStatus.UNTESTED;
            BigDecimal prevScore = prev != null ? prev.getPercentage() : null;
            ProficiencyStatus prevStatus = prev != null ? prev.getProficiencyStatus() : null;
            BigDecimal delta = prevScore != null ? currScore.subtract(prevScore) : BigDecimal.ZERO;

            SkillEvidenceState practice = practiceStateBySkill.getOrDefault(skill.getId(), SkillEvidenceState.empty());

            boolean newlyDemonstrated = prevStatus != null
                    && prevStatus != ProficiencyStatus.DEMONSTRATED
                    && currStatus == ProficiencyStatus.DEMONSTRATED;
            boolean newlyAssessed = prevStatus == ProficiencyStatus.UNTESTED
                    && currStatus != ProficiencyStatus.UNTESTED;
            boolean improved = prevStatus != null && currStatus != ProficiencyStatus.UNTESTED
                    && (prevStatus == ProficiencyStatus.UNTESTED
                    || delta.compareTo(BigDecimal.ZERO) > 0
                    || newlyDemonstrated);
            boolean regressed = prevStatus != null && (delta.compareTo(BigDecimal.ZERO) < 0
                    || (prevStatus == ProficiencyStatus.DEMONSTRATED && currStatus != ProficiencyStatus.DEMONSTRATED));
            boolean persistentWeakness = currStatus == ProficiencyStatus.NEEDS_IMPROVEMENT
                    && prevStatus == ProficiencyStatus.NEEDS_IMPROVEMENT
                    && delta.compareTo(BigDecimal.valueOf(5)) <= 0;

            // Practice alone never marks official assessment status DEMONSTRATED; instead signals reassessment readiness
            boolean practiceReadyForReassessment = currStatus != ProficiencyStatus.DEMONSTRATED
                    && practice.practiceTotalCount() > 0
                    && practice.practicePassedCount() == practice.practiceTotalCount()
                    && practice.practiceScorePercent().compareTo(BigDecimal.valueOf(75)) >= 0
                    && (practice.moduleCompleted() || practice.miniProjectPassed());

            ModulePriority targetPriority = switch (currStatus) {
                case NEEDS_IMPROVEMENT -> ModulePriority.HIGH;
                case UNTESTED -> ModulePriority.MEDIUM;
                case DEMONSTRATED -> ModulePriority.LOW;
            };

            Difficulty targetDifficulty = switch (currStatus) {
                case DEMONSTRATED -> Difficulty.ADVANCED;
                case UNTESTED -> Difficulty.INTERMEDIATE;
                case NEEDS_IMPROVEMENT -> currScore.doubleValue() < 50.0 ? Difficulty.BEGINNER : Difficulty.INTERMEDIATE;
            };

            ActionReason actionReason = determineActionAndReason(
                    skill.getName(),
                    rs.getDemonstratedThreshold(),
                    prevScore,
                    currScore,
                    delta,
                    prevStatus,
                    currStatus,
                    targetPriority,
                    targetDifficulty,
                    newlyDemonstrated,
                    newlyAssessed,
                    regressed,
                    persistentWeakness,
                    practiceReadyForReassessment,
                    practice
            );

            evaluations.add(new AdaptiveDtos.SkillAdaptationStatusDto(
                    skill.getId(),
                    skill.getCode(),
                    skill.getName(),
                    prevScore,
                    currScore,
                    delta,
                    rs.getDemonstratedThreshold(),
                    prevStatus,
                    currStatus,
                    targetPriority,
                    targetDifficulty,
                    targetDifficulty.getDisplayLabel(),
                    newlyDemonstrated,
                    newlyAssessed,
                    improved,
                    persistentWeakness,
                    regressed,
                    practiceReadyForReassessment,
                    practice.practicePassedCount(),
                    practice.practiceTotalCount(),
                    practice.practiceScorePercent(),
                    practice.miniProjectPassed(),
                    practice.moduleCompleted(),
                    actionReason.action(),
                    actionReason.reason()
            ));
        }

        return new EvaluationSnapshot(latestAttempt, previousAttempt, currentRoadmap, evaluations, practiceStateBySkill);
    }

    private AdaptationCheck computeAdaptationCheck(EvaluationSnapshot snapshot) {
        LearningRoadmap current = snapshot.currentRoadmap();
        if (current == null) {
            return new AdaptationCheck(true, "No roadmap generated yet for this role. Generating initial personalized roadmap.");
        }

        boolean newAttemptCompleted = !current.getAttempt().getId().equals(snapshot.latestAttempt().getId());
        List<RoadmapModule> currentModules = moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(current.getId());
        Map<Long, RoadmapModule> modBySkillId = new HashMap<>();
        for (RoadmapModule rm : currentModules) {
            modBySkillId.put(rm.getSkill().getId(), rm);
        }

        List<String> triggerReasons = new ArrayList<>();
        for (AdaptiveDtos.SkillAdaptationStatusDto eval : snapshot.evaluations()) {
            RoadmapModule existingMod = modBySkillId.get(eval.skillId());
            if (existingMod == null) {
                triggerReasons.add("New skill mapped: " + eval.skillName());
                continue;
            }

            boolean statusChanged = existingMod.getProficiencyStatus() != eval.currentStatus();
            boolean priorityChanged = existingMod.getPriority() != eval.targetPriority();
            boolean difficultyChanged = existingMod.getDifficulty() != eval.targetDifficulty();
            boolean scoreDeltaMaterial = existingMod.getSkillScorePercent() != null
                    && eval.currentScorePercent().subtract(existingMod.getSkillScorePercent()).abs()
                            .compareTo(BigDecimal.valueOf(10)) >= 0;

            if (statusChanged || priorityChanged || difficultyChanged || scoreDeltaMaterial) {
                triggerReasons.add(eval.skillName() + " (" + eval.changeReason() + ")");
            }
        }

        if (!triggerReasons.isEmpty() || newAttemptCompleted) {
            String summary = !triggerReasons.isEmpty()
                    ? "Roadmap adaptation triggered by updated skill evidence: " + String.join(" | ", triggerReasons)
                    : "New assessment Attempt #" + snapshot.latestAttempt().getAttemptNumber() + " completed — updating roadmap evidence.";
            return new AdaptationCheck(true, summary);
        }

        long reassessReadyCount = snapshot.evaluations().stream()
                .filter(AdaptiveDtos.SkillAdaptationStatusDto::practiceReadyForReassessment).count();
        if (reassessReadyCount > 0) {
            return new AdaptationCheck(false,
                    "Completed practice activities in " + reassessReadyCount
                            + " skill(s). Current roadmap remains aligned; retake the assessment to officially promote skills to Demonstrated.");
        }

        return new AdaptationCheck(false,
                "Current roadmap v" + current.getVersionNumber()
                        + " already reflects your latest assessment evidence; no unnecessary regeneration required.");
    }

    private ActionReason determineActionAndReason(
            String skillName,
            BigDecimal threshold,
            BigDecimal prevScore,
            BigDecimal currScore,
            BigDecimal delta,
            ProficiencyStatus prevStatus,
            ProficiencyStatus currStatus,
            ModulePriority targetPriority,
            Difficulty targetDifficulty,
            boolean newlyDemonstrated,
            boolean newlyAssessed,
            boolean regressed,
            boolean persistentWeakness,
            boolean practiceReadyForReassessment,
            SkillEvidenceState practice) {
        if (prevStatus == null) {
            if (practiceReadyForReassessment) {
                return new ActionReason("READY_FOR_REASSESSMENT", String.format(
                        "Completed practice modules & scored %.0f%% in %s exercises; official status remains %s until verified by reassessment.",
                        practice.practiceScorePercent().doubleValue(), skillName, currStatus));
            }
            return new ActionReason("BASELINE", switch (currStatus) {
                case DEMONSTRATED -> String.format("Baseline Demonstrated (%.0f%% >= %.0f%% target) — Low priority advanced stretch.",
                        currScore.doubleValue(), threshold.doubleValue());
                case NEEDS_IMPROVEMENT -> String.format("Baseline weakness (%.0f%% < %.0f%% target) — High priority %s remediation.",
                        currScore.doubleValue(), threshold.doubleValue(), targetDifficulty.getDisplayLabel());
                case UNTESTED -> "Untested baseline — Medium priority foundation module (not treated as failed).";
            });
        }

        if (newlyDemonstrated) {
            return new ActionReason("PROMOTE_TO_ADVANCED", String.format(
                    "%s improved from %.0f%% (%s) to %.0f%% and met the %.0f%% Demonstrated threshold. Lowered priority to Low, removed beginner remediation, and added Advanced practice.",
                    skillName, prevScore.doubleValue(), prevStatus, currScore.doubleValue(), threshold.doubleValue()));
        }

        if (newlyAssessed) {
            return new ActionReason("RECALIBRATE_NEWLY_ASSESSED", String.format(
                    "%s was assessed for the first time at %.0f%% (%s). Shifted priority from Untested (Medium) to %s (%s).",
                    skillName, currScore.doubleValue(), currStatus, targetPriority, targetDifficulty.getDisplayLabel()));
        }

        if (regressed) {
            return new ActionReason("RECOVER_REGRESSION", String.format(
                    "%s dropped %.0f%% (%.0f%% -> %.0f%%). Re-prioritized as %s (%s) to recover lost proficiency.",
                    skillName, delta.doubleValue(), prevScore.doubleValue(), currScore.doubleValue(),
                    targetPriority, targetDifficulty.getDisplayLabel()));
        }

        if (currStatus == ProficiencyStatus.NEEDS_IMPROVEMENT
                && delta.compareTo(BigDecimal.valueOf(15)) >= 0
                && targetDifficulty == Difficulty.INTERMEDIATE) {
            return new ActionReason("REDUCE_BEGINNER_INTENSIFY_INTERMEDIATE", String.format(
                    "%s improved +%.0f%% (%.0f%% -> %.0f%%). Removed unnecessary beginner drills and stepped up to Intermediate practice until reaching %.0f%%.",
                    skillName, delta.doubleValue(), prevScore.doubleValue(), currScore.doubleValue(), threshold.doubleValue()));
        }

        if (persistentWeakness) {
            if (practiceReadyForReassessment) {
                return new ActionReason("READY_FOR_REASSESSMENT", String.format(
                        "Practice exercises passed (%.0f%%) while latest assessment remains %.0f%%. Keep High priority and retake assessment to verify %s mastery.",
                        practice.practiceScorePercent().doubleValue(), currScore.doubleValue(), skillName));
            }
            return new ActionReason("REINFORCE_PERSISTENT_WEAKNESS", String.format(
                    "Persistent weakness in %s (%.0f%% -> %.0f%% vs %.0f%% target). Kept High priority with targeted exercises.",
                    skillName, prevScore.doubleValue(), currScore.doubleValue(), threshold.doubleValue()));
        }

        if (currStatus == ProficiencyStatus.DEMONSTRATED) {
            return new ActionReason("KEEP_ADVANCED", String.format(
                    "Maintained Demonstrated proficiency in %s (%.0f%%). Preserved Low-priority advanced stretch module.",
                    skillName, currScore.doubleValue()));
        }

        return new ActionReason("MAINTAIN_BASELINE", String.format(
                "%s remains %s (%.0f%%) at %s priority.",
                skillName, currStatus, currScore.doubleValue(), targetPriority));
    }

    private Map<Long, SkillEvidenceState> loadCurrentRoadmapSkillPractice(Long userId, LearningRoadmap currentRoadmap) {
        if (currentRoadmap == null) {
            return Map.of();
        }
        List<RoadmapModule> mods = moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(currentRoadmap.getId());
        if (mods.isEmpty()) {
            return Map.of();
        }
        List<Long> modIds = mods.stream().map(RoadmapModule::getId).toList();

        Map<Long, ModuleProgress> progressByMod = new HashMap<>();
        for (ModuleProgress mp : progressRepository.findByUserIdAndModuleIdIn(userId, modIds)) {
            progressByMod.put(mp.getModule().getId(), mp);
        }

        Map<Long, List<ModuleExercise>> exercisesByMod = new HashMap<>();
        List<Long> exIds = new ArrayList<>();
        for (ModuleExercise ex : exerciseRepository.findByModuleIdInOrderByExerciseOrderAscIdAsc(modIds)) {
            exercisesByMod.computeIfAbsent(ex.getModule().getId(), k -> new ArrayList<>()).add(ex);
            exIds.add(ex.getId());
        }

        Map<Long, ModuleExerciseSubmission> subByEx = new HashMap<>();
        if (!exIds.isEmpty()) {
            for (ModuleExerciseSubmission sub : exerciseSubmissionRepository.findByUserIdAndExerciseIdIn(userId, exIds)) {
                subByEx.put(sub.getExercise().getId(), sub);
            }
        }

        Map<Long, ModuleMiniProject> projByMod = new HashMap<>();
        List<Long> projIds = new ArrayList<>();
        for (ModuleMiniProject proj : miniProjectRepository.findByModuleIdIn(modIds)) {
            projByMod.put(proj.getModule().getId(), proj);
            projIds.add(proj.getId());
        }

        Map<Long, MiniProjectSubmission> subByProj = new HashMap<>();
        if (!projIds.isEmpty()) {
            for (MiniProjectSubmission sub : miniProjectSubmissionRepository.findByUserIdAndMiniProjectIdIn(userId, projIds)) {
                subByProj.put(sub.getMiniProject().getId(), sub);
            }
        }

        Map<Long, SkillEvidenceState> bySkill = new HashMap<>();
        for (RoadmapModule mod : mods) {
            ModuleProgress mp = progressByMod.get(mod.getId());
            boolean modDone = mp != null && mp.getStatus() == ModuleStatus.COMPLETED;

            List<ModuleExercise> exs = exercisesByMod.getOrDefault(mod.getId(), List.of());
            int passed = 0;
            BigDecimal earned = BigDecimal.ZERO;
            BigDecimal maxSum = BigDecimal.ZERO;
            for (ModuleExercise ex : exs) {
                ModuleExerciseSubmission s = subByEx.get(ex.getId());
                if (s != null) {
                    earned = earned.add(s.getEarnedScore());
                    maxSum = maxSum.add(ex.getMaxScore());
                    if (s.isCorrect() || s.getEarnedScore().compareTo(ex.getMaxScore().multiply(BigDecimal.valueOf(0.60))) >= 0) {
                        passed++;
                    }
                }
            }
            BigDecimal exPct = maxSum.compareTo(BigDecimal.ZERO) > 0
                    ? earned.multiply(BigDecimal.valueOf(100)).divide(maxSum, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            ModuleMiniProject proj = projByMod.get(mod.getId());
            boolean hasProj = proj != null;
            boolean projPassed = hasProj && subByProj.get(proj.getId()) != null && subByProj.get(proj.getId()).isPassed();

            bySkill.put(mod.getSkill().getId(), new SkillEvidenceState(
                    modDone, passed, exs.size(), exPct, hasProj, projPassed
            ));
        }
        return bySkill;
    }

    private int countCompletedModulesAcrossHistory(Long userId, Long roleId) {
        List<LearningRoadmap> all = roadmapRepository.findByUserIdAndRoleIdOrderByVersionNumberDesc(userId, roleId);
        if (all.isEmpty()) {
            return 0;
        }
        List<Long> allModIds = new ArrayList<>();
        for (LearningRoadmap r : all) {
            for (RoadmapModule rm : moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(r.getId())) {
                allModIds.add(rm.getId());
            }
        }
        if (allModIds.isEmpty()) {
            return 0;
        }
        int completed = 0;
        for (ModuleProgress mp : progressRepository.findByUserIdAndModuleIdIn(userId, allModIds)) {
            if (mp.getStatus() == ModuleStatus.COMPLETED) {
                completed++;
            }
        }
        return completed;
    }

    private Map<Long, SkillResult> mapResultsBySkill(Long attemptId) {
        Map<Long, SkillResult> map = new HashMap<>();
        for (SkillResult sr : skillResultRepository.findByAttemptIdOrderByIdAsc(attemptId)) {
            map.put(sr.getSkill().getId(), sr);
        }
        return map;
    }

    private AssessmentAttempt resolveLatestCompletedAttempt(Long userId, Long roleId) {
        if (roleId != null) {
            return attemptRepository
                    .findTopByUserIdAndRoleIdAndStatusOrderByAttemptNumberDesc(userId, roleId, AttemptStatus.COMPLETED)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                            "Complete an assessment for this role to view adaptive progress."));
        }
        return attemptRepository.findByUserIdAndStatusOrderByAttemptNumberAsc(userId, AttemptStatus.COMPLETED)
                .stream()
                .max(Comparator.comparing(AssessmentAttempt::getCompletedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(AssessmentAttempt::getId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Complete an assessment first to unlock your adaptive learning dashboard."));
    }

    private record SkillEvidenceState(
            boolean moduleCompleted,
            int practicePassedCount,
            int practiceTotalCount,
            BigDecimal practiceScorePercent,
            boolean hasMiniProject,
            boolean miniProjectPassed
    ) {
        static SkillEvidenceState empty() {
            return new SkillEvidenceState(false, 0, 0, BigDecimal.ZERO, false, false);
        }
    }

    private record ActionReason(String action, String reason) {}

    private record AdaptationCheck(boolean needed, String summary) {}

    private record EvaluationSnapshot(
            AssessmentAttempt latestAttempt,
            AssessmentAttempt previousAttempt,
            LearningRoadmap currentRoadmap,
            List<AdaptiveDtos.SkillAdaptationStatusDto> evaluations,
            Map<Long, SkillEvidenceState> stateBySkillId
    ) {}
}
