package com.skillgap.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.ai.AssessmentGenerationService;
import com.skillgap.ai.RoadmapGenerationValidator;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.RoadmapDtos;
import com.skillgap.evaluation.EvaluationEngine;
import com.skillgap.evaluation.EvaluationResult;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.*;
import com.skillgap.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Generates, validates, and manages personalized, dependency-aware learning roadmaps
 * based on role requirements, assessment performance, skipped tasks, and multi-attempt history.
 */
@Service
public class LearningRoadmapService {

    private static final Logger log = LoggerFactory.getLogger(LearningRoadmapService.class);

    private final LearningRoadmapRepository roadmapRepository;
    private final RoadmapModuleRepository moduleRepository;
    private final LearningResourceRepository resourceRepository;
    private final ModuleProgressRepository progressRepository;
    private final ModuleExerciseRepository exerciseRepository;
    private final ModuleExerciseSubmissionRepository exerciseSubmissionRepository;
    private final ModuleMiniProjectRepository miniProjectRepository;
    private final MiniProjectSubmissionRepository miniProjectSubmissionRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final SkillResultRepository skillResultRepository;
    private final QuestionSubmissionRepository submissionRepository;
    private final QuestionRepository questionRepository;
    private final AssessmentGenerationService assessmentGenerationService;
    private final TrustedLearningContentCatalog contentCatalog;
    private final EvaluationEngine evaluationEngine;
    private final QuestionMapper questionMapper;
    private final AiRoleAnalysisClient aiClient;
    private final RoadmapGenerationValidator validator;
    private final ObjectMapper objectMapper;
    private final int maxRetries;

    public LearningRoadmapService(
            LearningRoadmapRepository roadmapRepository,
            RoadmapModuleRepository moduleRepository,
            LearningResourceRepository resourceRepository,
            ModuleProgressRepository progressRepository,
            ModuleExerciseRepository exerciseRepository,
            ModuleExerciseSubmissionRepository exerciseSubmissionRepository,
            ModuleMiniProjectRepository miniProjectRepository,
            MiniProjectSubmissionRepository miniProjectSubmissionRepository,
            AssessmentAttemptRepository attemptRepository,
            AttemptQuestionRepository attemptQuestionRepository,
            RoleSkillRepository roleSkillRepository,
            SkillResultRepository skillResultRepository,
            QuestionSubmissionRepository submissionRepository,
            QuestionRepository questionRepository,
            AssessmentGenerationService assessmentGenerationService,
            TrustedLearningContentCatalog contentCatalog,
            EvaluationEngine evaluationEngine,
            QuestionMapper questionMapper,
            AiRoleAnalysisClient aiClient,
            RoadmapGenerationValidator validator,
            ObjectMapper objectMapper,
            @Value("${app.ai.max-retries:2}") int maxRetries) {
        this.roadmapRepository = roadmapRepository;
        this.moduleRepository = moduleRepository;
        this.resourceRepository = resourceRepository;
        this.progressRepository = progressRepository;
        this.exerciseRepository = exerciseRepository;
        this.exerciseSubmissionRepository = exerciseSubmissionRepository;
        this.miniProjectRepository = miniProjectRepository;
        this.miniProjectSubmissionRepository = miniProjectSubmissionRepository;
        this.attemptRepository = attemptRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.skillResultRepository = skillResultRepository;
        this.submissionRepository = submissionRepository;
        this.questionRepository = questionRepository;
        this.assessmentGenerationService = assessmentGenerationService;
        this.contentCatalog = contentCatalog;
        this.evaluationEngine = evaluationEngine;
        this.questionMapper = questionMapper;
        this.aiClient = aiClient;
        this.validator = validator;
        this.objectMapper = objectMapper;
        this.maxRetries = maxRetries;
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse generateRoadmap(Long userId, RoadmapDtos.GenerateRoadmapRequest request) {
        AssessmentAttempt attempt = resolveTargetAttempt(userId, request);
        return createAndPersistRoadmap(userId, attempt, false, Map.of(), List.of());
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse generateAdaptedRoadmap(
            Long userId,
            AssessmentAttempt attempt,
            boolean preferFastDeterministic,
            Map<String, AdaptiveSkillDirective> directives,
            List<String> adaptationChanges) {
        return createAndPersistRoadmap(userId, attempt, preferFastDeterministic, directives, adaptationChanges);
    }

    /**
     * Ensures a roadmap exists for a freshly completed attempt (invoked at end of completeAttempt).
     * Uses deterministic personalization when AI is disabled/unconfigured and never fails attempt completion.
     */
    @Transactional
    public void ensureRoadmapForCompletedAttempt(Long userId, Long attemptId) {
        Optional<LearningRoadmap> existing = roadmapRepository.findByAttemptIdAndUserId(attemptId, userId);
        if (existing.isPresent()) {
            return;
        }
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId).orElse(null);
        if (attempt == null || attempt.getStatus() != AttemptStatus.COMPLETED) {
            return;
        }
        try {
            createAndPersistRoadmap(userId, attempt, true, Map.of(), List.of());
        } catch (Exception ex) {
            log.warn("Auto roadmap generation skipped for attempt {}: {}", attemptId, ex.getMessage());
        }
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse getCurrentRoadmap(Long userId, Long roleId) {
        Optional<LearningRoadmap> roadmapOpt = roleId != null
                ? roadmapRepository.findTopByUserIdAndRoleIdAndCurrentTrueOrderByVersionNumberDesc(userId, roleId)
                : roadmapRepository.findTopByUserIdAndCurrentTrueOrderByCreatedAtDescIdDesc(userId);

        if (roadmapOpt.isPresent()) {
            return buildResponse(roadmapOpt.get(), userId);
        }

        Optional<AssessmentAttempt> attemptOpt = roleId != null
                ? attemptRepository.findTopByUserIdAndRoleIdAndStatusOrderByAttemptNumberDesc(userId, roleId, AttemptStatus.COMPLETED)
                : findMostRecentCompletedAttempt(userId);

        if (attemptOpt.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND,
                    "Complete an assessment first to unlock your personalized learning roadmap.");
        }

        return createAndPersistRoadmap(userId, attemptOpt.get(), false, Map.of(), List.of());
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse getRoadmapForAttempt(Long userId, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment attempt not found."));
        if (attempt.getStatus() != AttemptStatus.COMPLETED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Complete the assessment before generating its roadmap.");
        }
        return roadmapRepository.findByAttemptIdAndUserId(attemptId, userId)
                .map(r -> buildResponse(r, userId))
                .orElseGet(() -> createAndPersistRoadmap(userId, attempt, false, Map.of(), List.of()));
    }

    @Transactional(readOnly = true)
    public RoadmapDtos.LearningRoadmapResponse getRoadmapById(Long userId, Long roadmapId) {
        LearningRoadmap roadmap = roadmapRepository.findByIdAndUserId(roadmapId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Learning roadmap not found."));
        return buildResponse(roadmap, userId);
    }

    @Transactional(readOnly = true)
    public List<RoadmapDtos.RoadmapHistorySummaryDto> listRoadmapHistory(Long userId, Long roleId) {
        List<LearningRoadmap> roadmaps = roleId != null
                ? roadmapRepository.findByUserIdAndRoleIdOrderByVersionNumberDesc(userId, roleId)
                : roadmapRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId);
        return roadmaps.stream().map(r -> toHistorySummary(r, userId)).toList();
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse updateModuleChecklist(
            Long userId,
            Long moduleId,
            RoadmapDtos.UpdateModuleChecklistRequest request) {
        RoadmapModule module = moduleRepository.findByIdAndRoadmapUserId(moduleId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Roadmap module not found."));

        List<CompletionCriterionSpec> criteriaSpecs = parseCriteria(module.getCompletionCriteriaJson());
        Set<String> validKeys = new LinkedHashSet<>();
        for (CompletionCriterionSpec spec : criteriaSpecs) {
            validKeys.add(spec.key());
        }

        List<String> sanitizedChecked = new ArrayList<>();
        if (request != null && request.completedCriteriaKeys() != null) {
            for (String key : request.completedCriteriaKeys()) {
                if (key != null && validKeys.contains(key) && !sanitizedChecked.contains(key)) {
                    sanitizedChecked.add(key);
                }
            }
        }

        ModuleProgress progress = progressRepository.findByModuleIdAndUserId(moduleId, userId)
                .orElseGet(() -> createEmptyProgress(module, module.getRoadmap().getUser()));

        String notes = request != null && request.assignmentNotes() != null
                ? request.assignmentNotes().trim()
                : progress.getAssignmentNotes();

        progress.setCompletedCriteriaJson(toJson(sanitizedChecked));
        progress.setAssignmentNotes(notes);
        progress.setUpdatedAt(Instant.now());

        // Never grant COMPLETED arbitrarily from checklist patch; preserve COMPLETED only if still fully satisfied
        boolean allCriteriaChecked = sanitizedChecked.size() == validKeys.size() && !validKeys.isEmpty();
        boolean hasAssignmentNotes = notes != null && notes.trim().length() >= 10;
        if (progress.getStatus() == ModuleStatus.COMPLETED && !(allCriteriaChecked && hasAssignmentNotes)) {
            progress.setStatus(ModuleStatus.IN_PROGRESS);
            progress.setCompletedAt(null);
        } else if (progress.getStatus() != ModuleStatus.COMPLETED) {
            progress.setStatus((!sanitizedChecked.isEmpty() || (notes != null && !notes.isEmpty()))
                    ? ModuleStatus.IN_PROGRESS
                    : ModuleStatus.NOT_STARTED);
        }
        if (progress.getStatus() == ModuleStatus.IN_PROGRESS && progress.getStartedAt() == null) {
            progress.setStartedAt(Instant.now());
        }

        progressRepository.save(progress);
        return buildResponse(module.getRoadmap(), userId);
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse startModule(Long userId, Long moduleId) {
        RoadmapModule module = moduleRepository.findByIdAndRoadmapUserId(moduleId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Roadmap module not found."));
        ModuleProgress progress = progressRepository.findByModuleIdAndUserId(moduleId, userId)
                .orElseGet(() -> createEmptyProgress(module, module.getRoadmap().getUser()));

        // Opening/starting a module records startedAt and moves to IN_PROGRESS, NEVER COMPLETED.
        if (progress.getStartedAt() == null) {
            progress.setStartedAt(Instant.now());
        }
        if (progress.getStatus() == ModuleStatus.NOT_STARTED) {
            progress.setStatus(ModuleStatus.IN_PROGRESS);
        }
        progress.setUpdatedAt(Instant.now());
        progressRepository.save(progress);
        return buildResponse(module.getRoadmap(), userId);
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse trackModuleTime(Long userId, Long moduleId, int deltaSeconds) {
        RoadmapModule module = moduleRepository.findByIdAndRoadmapUserId(moduleId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Roadmap module not found."));
        ModuleProgress progress = getOrStartProgress(module, userId, deltaSeconds);
        progressRepository.save(progress);
        return buildResponse(module.getRoadmap(), userId);
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse markResourceStudied(
            Long userId,
            Long moduleId,
            Long resourceId,
            RoadmapDtos.MarkResourceStudiedRequest request) {
        RoadmapModule module = moduleRepository.findByIdAndRoadmapUserId(moduleId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Roadmap module not found."));
        List<LearningResource> resources = resourceRepository.findByModuleIdOrderByIdAsc(moduleId);
        boolean belongs = resources.stream().anyMatch(r -> r.getId().equals(resourceId));
        if (!belongs) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Learning resource does not belong to this module.");
        }

        int delta = request != null && request.timeSpentSeconds() != null ? request.timeSpentSeconds() : 0;
        ModuleProgress progress = getOrStartProgress(module, userId, delta);

        List<Long> studiedIds = new ArrayList<>(parseLongList(progress.getStudiedResourceIdsJson()));
        if (request == null || request.studied()) {
            if (!studiedIds.contains(resourceId)) {
                studiedIds.add(resourceId);
            }
        } else {
            studiedIds.remove(resourceId);
        }
        progress.setStudiedResourceIdsJson(toJson(studiedIds));

        // Automatically sync the "resources" checklist criterion when all module resources have been studied
        Set<Long> studiedSet = new HashSet<>(studiedIds);
        boolean allResourcesStudied = !resources.isEmpty() && resources.stream().allMatch(r -> studiedSet.contains(r.getId()));
        syncCriterionFlag(progress, "resources", allResourcesStudied);

        progressRepository.save(progress);
        return buildResponse(module.getRoadmap(), userId);
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse submitExercise(
            Long userId,
            Long exerciseId,
            RoadmapDtos.SubmitExerciseRequest request) {
        ModuleExercise exercise = exerciseRepository.findByIdAndModuleRoadmapUserId(exerciseId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Roadmap exercise not found."));
        RoadmapModule module = exercise.getModule();

        Question evalTarget = new Question();
        evalTarget.setQuestionType(exercise.getQuestionType());
        evalTarget.setDifficulty(exercise.getDifficulty());
        evalTarget.setEvaluationConfigJson(exercise.getEvaluationConfigJson());
        evalTarget.setMaxScore(exercise.getMaxScore());
        evalTarget.setExplanation(exercise.getExplanation());

        EvaluationResult eval = evaluationEngine.evaluate(evalTarget, request.submittedAnswer());
        int delta = clampDelta(request.timeSpentSeconds());

        ModuleExerciseSubmission submission = exerciseSubmissionRepository
                .findByExerciseIdAndUserId(exerciseId, userId)
                .orElseGet(() -> {
                    ModuleExerciseSubmission s = new ModuleExerciseSubmission();
                    s.setExercise(exercise);
                    s.setUser(module.getRoadmap().getUser());
                    s.setAttemptCount(0);
                    return s;
                });

        submission.setSubmittedAnswer(request.submittedAnswer());
        submission.setCorrect(eval.correct());
        submission.setEarnedScore(eval.earnedScore());
        submission.setMaxScore(exercise.getMaxScore());
        submission.setEvaluationFeedback(eval.feedback());
        submission.setAttemptCount(submission.getAttemptCount() + 1);
        submission.setTimeSpentSeconds(submission.getTimeSpentSeconds() + delta);
        submission.setSubmittedAt(Instant.now());
        exerciseSubmissionRepository.save(submission);

        ModuleProgress progress = getOrStartProgress(module, userId, delta);
        List<ModuleExercise> allExercises = exerciseRepository.findByModuleIdOrderByExerciseOrderAscIdAsc(module.getId());
        Map<Long, ModuleExerciseSubmission> subMap = loadExerciseSubmissionMap(userId, allExercises);
        boolean allExercisesPassed = !allExercises.isEmpty() && allExercises.stream()
                .allMatch(ex -> isExercisePassed(ex, subMap.get(ex.getId())));
        syncCriterionFlag(progress, "exercises", allExercisesPassed);

        progressRepository.save(progress);
        return buildResponse(module.getRoadmap(), userId);
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse submitMiniProject(
            Long userId,
            Long miniProjectId,
            RoadmapDtos.SubmitMiniProjectRequest request) {
        ModuleMiniProject project = miniProjectRepository.findByIdAndModuleRoadmapUserId(miniProjectId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Mini-project not found."));
        RoadmapModule module = project.getModule();

        ProjectEvalOutcome outcome = evaluateMiniProject(project, request.submissionText());
        int delta = clampDelta(request.timeSpentSeconds());

        MiniProjectSubmission submission = miniProjectSubmissionRepository
                .findByMiniProjectIdAndUserId(miniProjectId, userId)
                .orElseGet(() -> {
                    MiniProjectSubmission s = new MiniProjectSubmission();
                    s.setMiniProject(project);
                    s.setUser(module.getRoadmap().getUser());
                    return s;
                });

        submission.setSubmissionText(request.submissionText().trim());
        submission.setArtifactUrl(request.artifactUrl() != null ? request.artifactUrl().trim() : null);
        submission.setEarnedScore(outcome.score());
        submission.setMaxScore(project.getMaxScore());
        submission.setPassed(outcome.passed());
        submission.setStatus(outcome.passed() ? MiniProjectStatus.COMPLETED : MiniProjectStatus.SUBMITTED);
        submission.setEvaluationFeedback(outcome.feedback());
        submission.setTimeSpentSeconds(submission.getTimeSpentSeconds() + delta);
        submission.setSubmittedAt(Instant.now());
        miniProjectSubmissionRepository.save(submission);

        ModuleProgress progress = getOrStartProgress(module, userId, delta);
        if (outcome.passed()) {
            if (progress.getAssignmentNotes() == null || progress.getAssignmentNotes().trim().length() < 10) {
                progress.setAssignmentNotes(request.submissionText().trim().length() > 500
                        ? request.submissionText().trim().substring(0, 500)
                        : request.submissionText().trim());
            }
            syncCriterionFlag(progress, "assignment", true);
        }
        progressRepository.save(progress);
        return buildResponse(module.getRoadmap(), userId);
    }

    @Transactional
    public RoadmapDtos.LearningRoadmapResponse completeModule(
            Long userId,
            Long moduleId,
            RoadmapDtos.CompleteModuleRequest request) {
        RoadmapModule module = moduleRepository.findByIdAndRoadmapUserId(moduleId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Roadmap module not found."));

        LearningRoadmap roadmap = module.getRoadmap();
        List<RoadmapModule> allModules = moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(roadmap.getId());
        Map<Long, ModuleProgress> progressByModule = loadProgressMap(userId, allModules);

        // 1. Validate unmet prerequisite modules are completed first
        List<String> prereqCodes = parseStringList(module.getPrerequisiteSkillCodesJson());
        if (!prereqCodes.isEmpty()) {
            Map<String, RoadmapModule> moduleBySkillCode = new HashMap<>();
            for (RoadmapModule rm : allModules) {
                moduleBySkillCode.put(rm.getSkill().getCode(), rm);
            }
            for (String pCode : prereqCodes) {
                RoadmapModule prereqMod = moduleBySkillCode.get(pCode);
                if (prereqMod != null && prereqMod.getProficiencyStatus() != ProficiencyStatus.DEMONSTRATED) {
                    ModuleProgress prereqProg = progressByModule.get(prereqMod.getId());
                    if (prereqProg == null || prereqProg.getStatus() != ModuleStatus.COMPLETED) {
                        throw new ApiException(HttpStatus.BAD_REQUEST,
                                "Complete prerequisite module '" + prereqMod.getTitle() + "' ("
                                        + prereqMod.getSkill().getName() + ") before marking this module completed.");
                    }
                }
            }
        }

        ModuleProgress progress = progressByModule.getOrDefault(moduleId, createEmptyProgress(module, roadmap.getUser()));
        if (request != null && request.assignmentNotes() != null && !request.assignmentNotes().isBlank()) {
            progress.setAssignmentNotes(request.assignmentNotes().trim());
        }

        // 2. Validate interactive exercises are attempted & passed
        List<ModuleExercise> exercises = exerciseRepository.findByModuleIdOrderByExerciseOrderAscIdAsc(moduleId);
        if (!exercises.isEmpty()) {
            Map<Long, ModuleExerciseSubmission> subMap = loadExerciseSubmissionMap(userId, exercises);
            List<String> pendingExercises = new ArrayList<>();
            for (ModuleExercise ex : exercises) {
                if (!isExercisePassed(ex, subMap.get(ex.getId()))) {
                    pendingExercises.add(ex.getTitle());
                }
            }
            if (!pendingExercises.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Complete and pass all interactive module exercises (>= 60%) before marking completed. Pending: "
                                + String.join(", ", pendingExercises));
            }
        }

        // 3. Validate mini-project is submitted and passed when present
        Optional<ModuleMiniProject> projectOpt = miniProjectRepository.findByModuleId(moduleId);
        if (projectOpt.isPresent()) {
            MiniProjectSubmission projSub = miniProjectSubmissionRepository
                    .findByMiniProjectIdAndUserId(projectOpt.get().getId(), userId)
                    .orElse(null);
            if (projSub == null || !projSub.isPassed()) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Submit and pass the module mini-project '" + projectOpt.get().getTitle()
                                + "' before marking this module completed.");
            }
        }

        // 4. Validate every completion criterion + practical assignment proof notes
        List<CompletionCriterionSpec> criteriaSpecs = parseCriteria(module.getCompletionCriteriaJson());
        Set<String> checkedKeys = new LinkedHashSet<>(parseStringList(progress.getCompletedCriteriaJson()));

        List<String> missingLabels = new ArrayList<>();
        for (CompletionCriterionSpec spec : criteriaSpecs) {
            if (!checkedKeys.contains(spec.key())) {
                missingLabels.add(spec.label());
            }
        }
        if (!missingLabels.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Satisfy all completion requirements before marking this module complete. Missing: "
                            + String.join("; ", missingLabels));
        }

        String notes = progress.getAssignmentNotes();
        if (notes == null || notes.trim().length() < 10) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Provide brief assignment completion notes (at least 10 characters) verifying your practical deliverable.");
        }

        progress.setStatus(ModuleStatus.COMPLETED);
        if (progress.getStartedAt() == null) {
            progress.setStartedAt(Instant.now());
        }
        progress.setCompletedAt(Instant.now());
        progress.setUpdatedAt(Instant.now());
        progressRepository.save(progress);

        return buildResponse(roadmap, userId);
    }

    private RoadmapDtos.LearningRoadmapResponse createAndPersistRoadmap(
            Long userId,
            AssessmentAttempt attempt,
            boolean preferFastDeterministic,
            Map<String, AdaptiveSkillDirective> directives,
            List<String> adaptationChanges) {
        JobRole role = attempt.getRole();
        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(role.getId());
        if (roleSkills.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Role '" + role.getTitle() + "' has no mapped skills.");
        }

        List<SkillContext> skillContexts = buildSkillContexts(userId, attempt, roleSkills);
        Map<String, Skill> validSkillsByCode = new LinkedHashMap<>();
        for (SkillContext ctx : skillContexts) {
            validSkillsByCode.put(ctx.skill().getCode(), ctx.skill());
        }

        RoadmapGenerationValidator.ValidatedRoadmapSpec aiSpec = (!preferFastDeterministic && aiClient.isConfigured())
                ? tryGenerateViaAi(attempt, skillContexts, validSkillsByCode)
                : null;

        // Mark older roadmaps for this user+role non-current so full version history is preserved
        List<LearningRoadmap> priorRoadmaps = roadmapRepository.findByUserIdAndRoleIdOrderByVersionNumberDesc(userId, role.getId());
        for (LearningRoadmap prev : priorRoadmaps) {
            if (prev.isCurrent()) {
                prev.setCurrent(false);
                roadmapRepository.save(prev);
            }
        }

        int versionNumber = priorRoadmaps.size() + 1;
        Map<String, List<String>> dependencyGraph = buildDependencyGraph(skillContexts, aiSpec);
        List<SkillContext> orderedContexts = orderByDependenciesAndPriority(skillContexts, dependencyGraph);

        LearningRoadmap roadmap = new LearningRoadmap();
        roadmap.setUser(attempt.getUser());
        roadmap.setRole(role);
        roadmap.setAttempt(attempt);
        roadmap.setVersionNumber(versionNumber);
        roadmap.setCurrent(true);
        roadmap.setTitle(aiSpec != null && !aiSpec.title().isBlank()
                ? aiSpec.title()
                : role.getTitle() + " — Personalized Roadmap v" + versionNumber);
        roadmap.setSummary(aiSpec != null && !aiSpec.summary().isBlank()
                ? aiSpec.summary()
                : buildPersonalizedSummary(attempt, skillContexts, adaptationChanges));
        roadmap.setAdaptationSummaryJson(toJson(adaptationChanges != null ? adaptationChanges : List.of()));

        boolean usedAi = aiSpec != null && !aiSpec.modulesBySkillCode().isEmpty();
        boolean allFromAi = usedAi && skillContexts.stream()
                .allMatch(c -> aiSpec.modulesBySkillCode().containsKey(c.skill().getCode()));
        roadmap.setGenerationSource(allFromAi ? "AI" : usedAi ? "HYBRID" : "DETERMINISTIC");
        roadmap.setAiProvider(usedAi ? aiClient.getProviderName() : "rule-engine");
        roadmap.setAiModel(usedAi ? aiClient.getModelName() : "curriculum-planner");

        LearningRoadmap savedRoadmap = roadmapRepository.save(roadmap);

        int totalMinutes = 0;
        int order = 1;
        for (SkillContext ctx : orderedContexts) {
            String skillCode = ctx.skill().getCode();
            RoadmapGenerationValidator.ValidatedModuleSpec aiMod =
                    aiSpec != null ? aiSpec.modulesBySkillCode().get(skillCode) : null;
            List<String> prereqs = dependencyGraph.getOrDefault(skillCode, List.of());
            AdaptiveSkillDirective directive = directives != null ? directives.get(skillCode) : null;

            RoadmapModule module = buildModuleEntity(savedRoadmap, ctx, aiMod, prereqs, order++, validSkillsByCode, directive);
            RoadmapModule savedModule = moduleRepository.save(module);
            totalMinutes += savedModule.getEstimatedMinutes();

            persistModuleResources(savedModule, ctx, aiMod);
            persistModuleExercises(savedModule, ctx);
            persistModuleMiniProjectIfImportant(savedModule, ctx);
        }

        savedRoadmap.setTotalEstimatedMinutes(totalMinutes);
        savedRoadmap = roadmapRepository.save(savedRoadmap);
        return buildResponse(savedRoadmap, userId);
    }

    private List<SkillContext> buildSkillContexts(Long userId, AssessmentAttempt attempt, List<RoleSkill> roleSkills) {
        Map<Long, SkillResult> resultBySkillId = new HashMap<>();
        for (SkillResult sr : skillResultRepository.findByAttemptIdOrderByIdAsc(attempt.getId())) {
            resultBySkillId.put(sr.getSkill().getId(), sr);
        }

        List<AttemptQuestion> snapshots = attemptQuestionRepository.findByAttemptIdOrderByDisplayOrderAsc(attempt.getId());
        List<Question> attemptQuestions = !snapshots.isEmpty()
                ? snapshots.stream().map(AttemptQuestion::getQuestion).toList()
                : assessmentGenerationService.resolveAssessmentQuestions(attempt.getRole().getId());

        Map<Long, QuestionSubmission> submissionByQuestion = new HashMap<>();
        for (QuestionSubmission sub : submissionRepository.findByAttemptIdOrderByIdAsc(attempt.getId())) {
            submissionByQuestion.put(sub.getQuestion().getId(), sub);
        }

        // Load previous completed attempts for historical trend comparisons
        List<AssessmentAttempt> history = attemptRepository
                .findByUserIdAndRoleIdAndStatusOrderByAttemptNumberAsc(userId, attempt.getRole().getId(), AttemptStatus.COMPLETED);
        Map<Long, BigDecimal> previousSkillPercent = new HashMap<>();
        Integer previousAttemptNumber = null;
        for (int i = history.size() - 1; i >= 0; i--) {
            AssessmentAttempt h = history.get(i);
            if (!h.getId().equals(attempt.getId()) && h.getAttemptNumber() < attempt.getAttemptNumber()) {
                previousAttemptNumber = h.getAttemptNumber();
                for (SkillResult sr : skillResultRepository.findByAttemptIdOrderByIdAsc(h.getId())) {
                    previousSkillPercent.put(sr.getSkill().getId(), sr.getPercentage());
                }
                break;
            }
        }

        List<SkillContext> contexts = new ArrayList<>();
        for (RoleSkill rs : roleSkills) {
            Skill skill = rs.getSkill();
            SkillResult sr = resultBySkillId.get(skill.getId());

            ProficiencyStatus status = sr != null ? sr.getProficiencyStatus() : ProficiencyStatus.UNTESTED;
            BigDecimal scorePct = sr != null ? sr.getPercentage() : BigDecimal.ZERO;
            int attempted = sr != null ? sr.getQuestionsAttempted() : 0;
            int total = sr != null ? sr.getQuestionsTotal() : 0;

            List<String> missedTitles = new ArrayList<>();
            List<String> skippedTitles = new ArrayList<>();
            int matchedQuestions = 0;

            for (Question q : attemptQuestions) {
                if (!q.getSkill().getId().equals(skill.getId())) continue;
                matchedQuestions++;
                QuestionSubmission sub = submissionByQuestion.get(q.getId());
                if (sub == null) {
                    skippedTitles.add(q.getTitle());
                } else if (!sub.isCorrect()) {
                    missedTitles.add(q.getTitle());
                }
            }
            if (total == 0 && matchedQuestions > 0) {
                total = matchedQuestions;
            }
            int skipped = Math.max(0, total - attempted);

            // Priority classification strictly follows:
            // NEEDS_IMPROVEMENT -> HIGH, UNTESTED (important for role) -> MEDIUM, DEMONSTRATED -> LOW
            ModulePriority priority = switch (status) {
                case NEEDS_IMPROVEMENT -> ModulePriority.HIGH;
                case UNTESTED -> ModulePriority.MEDIUM;
                case DEMONSTRATED -> ModulePriority.LOW;
            };

            String trendNote = buildTrendNote(status, scorePct, previousSkillPercent.get(skill.getId()), previousAttemptNumber);

            contexts.add(new SkillContext(
                    attempt.getRole(),
                    rs,
                    skill,
                    status,
                    priority,
                    scorePct,
                    attempted,
                    total,
                    skipped,
                    missedTitles,
                    skippedTitles,
                    trendNote
            ));
        }
        return contexts;
    }

    private String buildTrendNote(ProficiencyStatus status,
                                  BigDecimal currentPct,
                                  BigDecimal prevPct,
                                  Integer prevAttemptNum) {
        if (prevPct != null && prevAttemptNum != null) {
            double delta = currentPct.subtract(prevPct).doubleValue();
            if (delta > 0.5) {
                return String.format("Improved +%.0f%% since Attempt #%d (%.0f%% -> %.0f%%)",
                        delta, prevAttemptNum, prevPct.doubleValue(), currentPct.doubleValue());
            } else if (delta < -0.5) {
                return String.format("Changed %.0f%% since Attempt #%d (%.0f%% -> %.0f%%) — focus review recommended",
                        delta, prevAttemptNum, prevPct.doubleValue(), currentPct.doubleValue());
            }
            return String.format("Steady at %.0f%% since Attempt #%d", currentPct.doubleValue(), prevAttemptNum);
        }
        return switch (status) {
            case NEEDS_IMPROVEMENT -> String.format("Baseline %.0f%% — targeted remediation priority", currentPct.doubleValue());
            case UNTESTED -> "Not yet assessed (treated as unverified baseline, not a failure)";
            case DEMONSTRATED -> String.format("Demonstrated at %.0f%% — ready for advanced practice", currentPct.doubleValue());
        };
    }

    private Map<String, List<String>> buildDependencyGraph(
            List<SkillContext> contexts,
            RoadmapGenerationValidator.ValidatedRoadmapSpec aiSpec) {
        Map<String, SkillContext> byCode = new LinkedHashMap<>();
        for (SkillContext c : contexts) {
            byCode.put(c.skill().getCode(), c);
        }

        Map<String, List<String>> graph = new LinkedHashMap<>();
        for (SkillContext target : contexts) {
            List<String> prereqs = new ArrayList<>();

            // 1. Domain dependency rules based on canonical skills & categories
            for (SkillContext candidate : contexts) {
                if (candidate.skill().getCode().equals(target.skill().getCode())) continue;
                if (isPrerequisiteSkill(candidate.skill(), target.skill())) {
                    prereqs.add(candidate.skill().getCode());
                }
            }

            // 2. Merge validated AI-supplied prerequisites while preventing cycles
            if (aiSpec != null && aiSpec.modulesBySkillCode().containsKey(target.skill().getCode())) {
                for (String aiPrereq : aiSpec.modulesBySkillCode().get(target.skill().getCode()).prerequisiteSkillCodes()) {
                    if (byCode.containsKey(aiPrereq)
                            && !aiPrereq.equals(target.skill().getCode())
                            && !prereqs.contains(aiPrereq)) {
                        prereqs.add(aiPrereq);
                    }
                }
            }

            graph.put(target.skill().getCode(), prereqs);
        }

        // Break any inadvertent cycle gracefully keeping deterministic edges
        sanitizeCycles(graph);
        return graph;
    }

    private boolean isPrerequisiteSkill(Skill candidatePrereq, Skill target) {
        String p = (candidatePrereq.getCode() + " " + candidatePrereq.getName()).toLowerCase(Locale.ROOT);
        String t = (target.getCode() + " " + target.getName()).toLowerCase(Locale.ROOT);

        // Programming & CS foundations before specialized/advanced skills
        if (containsAny(p, "python_fundamentals", "python programming", "python") && !containsAny(p, "ml", "machine", "data")
                && containsAny(t, "machine learning", "deep learning", "data preprocessing", "model evaluation", "scikit", "pytorch", "tensorflow", "fastapi", "django")) {
            return true;
        }
        if (containsAny(p, "statistics", "probability", "math")
                && containsAny(t, "machine learning", "deep learning", "model evaluation", "a/b testing", "data analysis")) {
            return true;
        }
        if (containsAny(p, "java_fundamentals", "java fundamentals", "core java")
                && containsAny(t, "oop", "object-oriented", "data_structures", "data structures", "spring", "apis_rest", "concurrency", "microservices")) {
            return true;
        }
        if (containsAny(p, "oop", "object-oriented")
                && containsAny(t, "spring", "design patterns", "microservices", "system design")) {
            return true;
        }
        if (containsAny(p, "sql", "relational database")
                && containsAny(t, "data warehousing", "data engineering", "etl", "backend")) {
            return true;
        }
        if (containsAny(p, "linux", "networking", "tcp", "shell")
                && containsAny(t, "docker", "kubernetes", "cloud", "aws", "azure", "terraform", "security", "iam", "incident")) {
            return true;
        }
        if (containsAny(p, "docker", "container")
                && containsAny(t, "kubernetes", "ci/cd", "orchestration", "helm")) {
            return true;
        }
        if (containsAny(p, "javascript", "typescript", "html", "css") && !containsAny(p, "react", "angular", "next")
                && containsAny(t, "react", "next", "angular", "vue", "frontend architecture")) {
            return true;
        }
        return false;
    }

    /**
     * Orders modules respecting BOTH priority (HIGH -> MEDIUM -> LOW) and active prerequisites:
     * any prerequisite that is NOT yet DEMONSTRATED must be ordered before its dependent skill.
     */
    private List<SkillContext> orderByDependenciesAndPriority(
            List<SkillContext> contexts,
            Map<String, List<String>> dependencyGraph) {
        Map<String, SkillContext> byCode = new LinkedHashMap<>();
        for (SkillContext c : contexts) {
            byCode.put(c.skill().getCode(), c);
        }

        // Only enforce blocking edges for prerequisites that are not yet DEMONSTRATED
        Map<String, Integer> inDegree = new HashMap<>();
        Map<String, List<String>> dependents = new HashMap<>();
        for (SkillContext c : contexts) {
            inDegree.put(c.skill().getCode(), 0);
            dependents.put(c.skill().getCode(), new ArrayList<>());
        }

        for (SkillContext target : contexts) {
            String targetCode = target.skill().getCode();
            for (String prereqCode : dependencyGraph.getOrDefault(targetCode, List.of())) {
                SkillContext prereqCtx = byCode.get(prereqCode);
                if (prereqCtx != null && prereqCtx.status() != ProficiencyStatus.DEMONSTRATED) {
                    dependents.get(prereqCode).add(targetCode);
                    inDegree.put(targetCode, inDegree.get(targetCode) + 1);
                }
            }
        }

        Comparator<SkillContext> comparator = Comparator
                .comparingInt((SkillContext c) -> priorityRank(c.priority()))
                .thenComparing(c -> c.roleSkill().getWeightPercent(), Comparator.reverseOrder())
                .thenComparing(SkillContext::scorePercent)
                .thenComparingInt(c -> c.roleSkill().getPriorityOrder());

        PriorityQueue<SkillContext> ready = new PriorityQueue<>(comparator);
        for (SkillContext c : contexts) {
            if (inDegree.get(c.skill().getCode()) == 0) {
                ready.add(c);
            }
        }

        List<SkillContext> ordered = new ArrayList<>();
        Set<String> placed = new HashSet<>();

        while (!ready.isEmpty()) {
            SkillContext current = ready.poll();
            String code = current.skill().getCode();
            if (!placed.add(code)) continue;
            ordered.add(current);

            for (String depCode : dependents.getOrDefault(code, List.of())) {
                int remaining = inDegree.get(depCode) - 1;
                inDegree.put(depCode, remaining);
                if (remaining == 0) {
                    ready.add(byCode.get(depCode));
                }
            }
        }

        // Safety net if any nodes remained unplaced
        if (ordered.size() < contexts.size()) {
            contexts.stream()
                    .filter(c -> !placed.contains(c.skill().getCode()))
                    .sorted(comparator)
                    .forEach(ordered::add);
        }
        return ordered;
    }

    private void sanitizeCycles(Map<String, List<String>> graph) {
        Map<String, Integer> state = new HashMap<>();
        for (String node : graph.keySet()) {
            removeCycleEdges(node, graph, state);
        }
    }

    private void removeCycleEdges(String node, Map<String, List<String>> graph, Map<String, Integer> state) {
        state.put(node, 1);
        List<String> deps = graph.getOrDefault(node, List.of());
        Iterator<String> it = deps.iterator();
        while (it.hasNext()) {
            String dep = it.next();
            int st = state.getOrDefault(dep, 0);
            if (st == 1) {
                it.remove();
            } else if (st == 0) {
                removeCycleEdges(dep, graph, state);
            }
        }
        state.put(node, 2);
    }

    private RoadmapModule buildModuleEntity(
            LearningRoadmap roadmap,
            SkillContext ctx,
            RoadmapGenerationValidator.ValidatedModuleSpec aiMod,
            List<String> prereqCodes,
            int moduleOrder,
            Map<String, Skill> validSkillsByCode,
            AdaptiveSkillDirective directive) {
        Skill skill = ctx.skill();
        Difficulty difficulty = directive != null && directive.targetDifficulty() != null
                ? directive.targetDifficulty()
                : (aiMod != null ? aiMod.difficulty() : computeTailoredDifficulty(ctx));
        int estimatedMins = aiMod != null ? aiMod.estimatedMinutes() : computeEstimatedMinutes(ctx, difficulty);

        String title = aiMod != null
                ? aiMod.title()
                : buildDefaultModuleTitle(ctx, difficulty);

        List<String> objectives = aiMod != null ? aiMod.learningObjectives() : buildDefaultObjectives(ctx, difficulty);
        List<String> topics = aiMod != null ? aiMod.learningTopics() : buildDefaultTopics(ctx, difficulty, directive);

        List<RoadmapDtos.PracticeExerciseItem> exercises = buildPracticeExercises(
                skill, aiMod != null ? aiMod.practiceExercisePrompts() : List.of(), ctx);

        String assignment = aiMod != null ? aiMod.practicalAssignment() : buildDefaultAssignment(ctx, difficulty);

        String prereqSummary = (aiMod != null && !aiMod.prerequisitesSummary().isBlank())
                ? aiMod.prerequisitesSummary()
                : buildPrerequisiteSummary(prereqCodes, validSkillsByCode);

        List<CompletionCriterionSpec> criteria = List.of(
                new CompletionCriterionSpec("topics", "Review all learning topics and gap concepts for " + skill.getName(), "TOPICS_REVIEWED"),
                new CompletionCriterionSpec("resources", "Complete the curated study resources in this module", "RESOURCES_STUDIED"),
                new CompletionCriterionSpec("exercises", "Practice the targeted skill exercises / sandbox drills", "EXERCISES_COMPLETED"),
                new CompletionCriterionSpec("assignment", "Finish the practical assignment and enter verification notes", "ASSIGNMENT_SUBMITTED")
        );

        RoadmapModule module = new RoadmapModule();
        module.setRoadmap(roadmap);
        module.setSkill(skill);
        module.setModuleOrder(moduleOrder);
        module.setTitle(title.length() > 200 ? title.substring(0, 200) : title);
        module.setPriority(ctx.priority());
        module.setProficiencyStatus(ctx.status());
        module.setSkillScorePercent(ctx.scorePercent());
        module.setAttemptedTasksCount(ctx.attemptedTasks());
        module.setSkippedTasksCount(ctx.skippedTasks());
        module.setDifficulty(difficulty);
        module.setEstimatedMinutes(estimatedMins);
        module.setPrerequisiteSkillCodesJson(toJson(prereqCodes));
        module.setPrerequisitesSummary(prereqSummary);
        module.setLearningObjectivesJson(toJson(objectives));
        module.setLearningTopicsJson(toJson(topics));
        module.setPracticeExercisesJson(toJson(exercises));
        module.setPracticalAssignment(assignment);
        module.setCompletionCriteriaJson(toJson(criteria));
        if (directive != null) {
            module.setPreviousScorePercent(directive.previousScorePercent());
            module.setPreviousProficiencyStatus(directive.previousStatus());
            module.setAdaptationAction(directive.adaptationAction());
            module.setAdaptationReason(directive.changeReason());
        } else {
            module.setAdaptationAction("BASELINE");
            module.setAdaptationReason(ctx.trendNote());
        }
        return module;
    }

    private List<RoadmapDtos.PracticeExerciseItem> buildPracticeExercises(
            Skill skill,
            List<String> aiPrompts,
            SkillContext ctx) {
        List<RoadmapDtos.PracticeExerciseItem> items = new ArrayList<>();
        List<Question> practiceBank = questionRepository.findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(skill.getId());
        for (Question q : practiceBank) {
            items.add(new RoadmapDtos.PracticeExerciseItem(
                    q.getId(),
                    q.getTitle(),
                    q.getPrompt(),
                    q.getQuestionType().name()
            ));
        }
        for (int i = 0; i < aiPrompts.size() && items.size() < 4; i++) {
            items.add(new RoadmapDtos.PracticeExerciseItem(
                    null,
                    skill.getName() + " Applied Drill #" + (i + 1),
                    aiPrompts.get(i),
                    "GUIDED_DRILL"
            ));
        }
        if (items.isEmpty()) {
            items.add(new RoadmapDtos.PracticeExerciseItem(
                    null,
                    skill.getName() + " Edge-Case Walkthrough",
                    "Write and verify 3 concrete test cases covering edge cases in " + skill.getName()
                            + (ctx.missedTitles().isEmpty() ? "." : " (focusing on: " + ctx.missedTitles().get(0) + ")."),
                    "GUIDED_DRILL"
            ));
        }
        return items;
    }

    private Difficulty computeTailoredDifficulty(SkillContext ctx) {
        return switch (ctx.status()) {
            case NEEDS_IMPROVEMENT -> ctx.scorePercent().doubleValue() < 50.0 ? Difficulty.BEGINNER : Difficulty.INTERMEDIATE;
            case UNTESTED -> Difficulty.INTERMEDIATE;
            case DEMONSTRATED -> Difficulty.ADVANCED;
        };
    }

    private int computeEstimatedMinutes(SkillContext ctx, Difficulty difficulty) {
        int base = switch (ctx.status()) {
            case NEEDS_IMPROVEMENT -> difficulty == Difficulty.BEGINNER ? 95 : 75;
            case UNTESTED -> 70;
            case DEMONSTRATED -> 40;
        };
        int skipExtra = Math.min(30, ctx.skippedTasks() * 10);
        int importanceExtra = ctx.roleSkill().getImportance() == SkillImportance.HIGH ? 15 : 0;
        return base + skipExtra + importanceExtra;
    }

    private String buildDefaultModuleTitle(SkillContext ctx, Difficulty diff) {
        String name = ctx.skill().getName();
        return switch (ctx.status()) {
            case NEEDS_IMPROVEMENT -> diff == Difficulty.INTERMEDIATE
                    ? "Targeted Intermediate Practice: " + name
                    : "Core Gap Remediation: " + name + " (" + diff.getDisplayLabel() + ")";
            case UNTESTED -> "Baseline Skill Builder: " + name + " (" + diff.getDisplayLabel() + ")";
            case DEMONSTRATED -> "Advanced Stretch & Optimization: " + name;
        };
    }

    private List<String> buildDefaultObjectives(SkillContext ctx, Difficulty difficulty) {
        String skill = ctx.skill().getName();
        BigDecimal threshold = ctx.roleSkill().getDemonstratedThreshold();
        return switch (ctx.status()) {
            case NEEDS_IMPROVEMENT -> difficulty == Difficulty.INTERMEDIATE
                    ? List.of(
                    String.format("Bridge remaining gap in %s from %.0f%% to %.0f%%+ using intermediate problem drills (beginner basics reduced).",
                            skill, ctx.scorePercent().doubleValue(), threshold.doubleValue()),
                    "Eliminate remaining edge-case errors through realistic role exercises."
            )
                    : List.of(
                    String.format("Raise %s readiness from %.0f%% to at least %.0f%% for %s.",
                            skill, ctx.scorePercent().doubleValue(), threshold.doubleValue(), ctx.role().getTitle()),
                    "Diagnose and eliminate recurring foundational mistakes in practical problem solving.",
                    "Complete hands-on verification exercises matching role expectations."
            );
            case UNTESTED -> List.of(
                    "Build verified practical competence in " + skill + " (not yet tested in your assessment).",
                    "Understand how " + skill + " impacts daily engineering decisions for a " + ctx.role().getTitle() + ".",
                    "Prepare to score at or above " + threshold.intValue() + "% on your next assessment retake."
            );
            case DEMONSTRATED -> List.of(
                    "Advance beyond demonstrated " + skill + " baseline (" + ctx.scorePercent().intValue() + "%) into production scaling & edge cases.",
                    "Evaluate latency, concurrency, security, and maintainability trade-offs."
            );
        };
    }

    private List<String> buildDefaultTopics(SkillContext ctx, Difficulty difficulty, AdaptiveSkillDirective directive) {
        List<String> topics = new ArrayList<>();
        if (directive != null && directive.changeReason() != null && !directive.changeReason().isBlank()) {
            topics.add("Adaptive Focus: " + directive.changeReason());
        }
        if (!ctx.missedTitles().isEmpty()) {
            topics.add("Review incorrect/partial concepts from: " + String.join(", ", ctx.missedTitles()));
        }
        if (!ctx.skippedTitles().isEmpty()) {
            topics.add("Cover skipped assessment areas: " + String.join(", ", ctx.skippedTitles()));
        }
        if (ctx.status() == ProficiencyStatus.DEMONSTRATED || difficulty == Difficulty.ADVANCED) {
            topics.add("Advanced performance optimization, concurrency/architecture patterns in " + ctx.skill().getName());
            topics.add("Hardened edge cases & production fault resilience for " + ctx.role().getTitle());
        } else if (difficulty == Difficulty.INTERMEDIATE) {
            topics.add("Intermediate applied workflows in " + ctx.skill().getName() + " (skipping repetitive beginner syntax)");
            topics.add("Boundary validation, debugging, and integration checks in " + ctx.role().getTitle());
        } else {
            topics.add(ctx.skill().getName() + " core mental models and foundational mechanics");
            topics.add("Step-by-step defensive validation and debugging drills in " + ctx.skill().getName());
        }
        return topics;
    }

    private String buildDefaultAssignment(SkillContext ctx, Difficulty diff) {
        String skill = ctx.skill().getName();
        String roleTitle = ctx.role().getTitle();
        return switch (ctx.status()) {
            case NEEDS_IMPROVEMENT -> String.format(
                    "Build a small, self-contained %s artifact demonstrating clean input validation, error handling, and 3 verified test cases focused on %s pitfalls (%s level).",
                    skill, roleTitle, diff.getDisplayLabel());
            case UNTESTED -> String.format(
                    "Design and implement a starter %s solution aligned with %s workflows, documenting assumptions and verifying behavior on realistic inputs.",
                    skill, roleTitle);
            case DEMONSTRATED -> String.format(
                    "Refactor or benchmark a %s component under realistic scale/concurrency/security constraints relevant to a %s.",
                    skill, roleTitle);
        };
    }

    private String buildPrerequisiteSummary(List<String> prereqCodes, Map<String, Skill> skillsByCode) {
        if (prereqCodes.isEmpty()) {
            return "No prerequisite skills required; ready to start immediately.";
        }
        List<String> names = prereqCodes.stream()
                .map(c -> skillsByCode.containsKey(c) ? skillsByCode.get(c).getName() : c)
                .toList();
        return "Recommended foundation: " + String.join(", ", names);
    }

    private String buildPersonalizedSummary(
            AssessmentAttempt attempt,
            List<SkillContext> contexts,
            List<String> adaptationChanges) {
        long weakCount = contexts.stream().filter(c -> c.status() == ProficiencyStatus.NEEDS_IMPROVEMENT).count();
        long untestedCount = contexts.stream().filter(c -> c.status() == ProficiencyStatus.UNTESTED).count();
        long demoCount = contexts.stream().filter(c -> c.status() == ProficiencyStatus.DEMONSTRATED).count();

        String base = String.format(
                "Generated from Attempt #%d for %s (Score: %.1f%%). Focus plan prioritizes %d High-priority gap skill(s), %d Medium-priority untested baseline skill(s), and %d Low-priority stretch skill(s).",
                attempt.getAttemptNumber(),
                attempt.getRole().getTitle(),
                attempt.getOverallScore().doubleValue(),
                weakCount, untestedCount, demoCount
        );
        if (adaptationChanges != null && !adaptationChanges.isEmpty()) {
            return base + " Adaptive updates: " + String.join(" ", adaptationChanges);
        }
        return base;
    }

    private RoadmapGenerationValidator.ValidatedRoadmapSpec tryGenerateViaAi(
            AssessmentAttempt attempt,
            List<SkillContext> contexts,
            Map<String, Skill> validSkillsByCode) {
        String systemPrompt = """
                You are an expert technical career mentor. Return ONLY strictly valid JSON (no markdown commentary) with:
                {
                  "title": "concise personalized roadmap title",
                  "summary": "2-3 sentence summary reflecting weak, untested, and strong skills",
                  "modules": [
                    {
                      "skillCode": "EXACT_CODE_FROM_INPUT",
                      "title": "personalized module title",
                      "difficulty": "BEGINNER|INTERMEDIATE|ADVANCED",
                      "estimatedMinutes": 60,
                      "prerequisiteSkillCodes": ["OPTIONAL_PREREQ_CODE_FROM_ROLE"],
                      "prerequisitesSummary": "short prerequisite note",
                      "learningObjectives": ["2-3 specific objectives"],
                      "learningTopics": ["3-4 specific topics targeting missed/untested areas"],
                      "practiceExercises": ["1-2 concrete hands-on drills"],
                      "practicalAssignment": "concrete mini-project deliverable",
                      "resources": [
                        {
                          "title": "resource title",
                          "resourceType": "DOCUMENTATION|ARTICLE|VIDEO|INTERACTIVE_LAB|CHEATSHEET",
                          "provider": "provider name",
                          "url": "https://...",
                          "description": "1-sentence description",
                          "estimatedMinutes": 25
                        }
                      ]
                    }
                  ]
                }
                Do NOT invent skillCodes outside the provided list. Do NOT include any completed/status field. Do NOT treat UNTESTED skills as failed.
                """;

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Role: ").append(attempt.getRole().getTitle())
                .append(" (").append(attempt.getRole().getDescription()).append(")\n");
        userPrompt.append("Attempt #").append(attempt.getAttemptNumber())
                .append(", Overall Score: ").append(attempt.getOverallScore()).append("%\nSkills Performance:\n");
        for (SkillContext c : contexts) {
            userPrompt.append("- skillCode=").append(c.skill().getCode())
                    .append(", skillName=").append(c.skill().getName())
                    .append(", proficiency=").append(c.status())
                    .append(", recommendedPriority=").append(c.priority())
                    .append(", score=").append(c.scorePercent()).append("% (threshold ")
                    .append(c.roleSkill().getDemonstratedThreshold()).append("%)")
                    .append(", attempted=").append(c.attemptedTasks()).append("/").append(c.totalTasks())
                    .append(", skipped=").append(c.skippedTasks())
                    .append(", weight=").append(c.roleSkill().getWeightPercent()).append("%")
                    .append(", trend=\"").append(c.trendNote()).append("\"");
            if (!c.missedTitles().isEmpty()) {
                userPrompt.append(", missedTasks=").append(c.missedTitles());
            }
            if (!c.skippedTitles().isEmpty()) {
                userPrompt.append(", skippedTasks=").append(c.skippedTitles());
            }
            userPrompt.append("\n");
        }

        int attempts = Math.max(1, maxRetries + 1);
        for (int i = 1; i <= attempts; i++) {
            try {
                String rawJson = aiClient.requestStructuredJson(systemPrompt, userPrompt.toString());
                return validator.parseAndValidate(rawJson, validSkillsByCode);
            } catch (Exception ex) {
                log.warn("AI roadmap generation attempt {}/{} failed for role='{}': {}",
                        i, attempts, attempt.getRole().getTitle(), ex.getMessage());
            }
        }
        return null;
    }

    private RoadmapDtos.LearningRoadmapResponse buildResponse(LearningRoadmap roadmap, Long userId) {
        List<RoadmapModule> modules = moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(roadmap.getId());
        List<Long> moduleIds = modules.stream().map(RoadmapModule::getId).toList();

        Map<Long, List<LearningResource>> resourcesByModule = new HashMap<>();
        Map<Long, List<ModuleExercise>> exercisesByModule = new HashMap<>();
        Map<Long, ModuleMiniProject> projectsByModule = new HashMap<>();

        List<Long> allExerciseIds = new ArrayList<>();
        List<Long> allProjectIds = new ArrayList<>();

        if (!moduleIds.isEmpty()) {
            for (LearningResource res : resourceRepository.findByModuleIdInOrderByIdAsc(moduleIds)) {
                resourcesByModule.computeIfAbsent(res.getModule().getId(), k -> new ArrayList<>()).add(res);
            }
            for (ModuleExercise ex : exerciseRepository.findByModuleIdInOrderByExerciseOrderAscIdAsc(moduleIds)) {
                exercisesByModule.computeIfAbsent(ex.getModule().getId(), k -> new ArrayList<>()).add(ex);
                allExerciseIds.add(ex.getId());
            }
            for (ModuleMiniProject proj : miniProjectRepository.findByModuleIdIn(moduleIds)) {
                projectsByModule.put(proj.getModule().getId(), proj);
                allProjectIds.add(proj.getId());
            }
        }

        Map<Long, ModuleExerciseSubmission> exerciseSubByExerciseId = new HashMap<>();
        if (!allExerciseIds.isEmpty()) {
            for (ModuleExerciseSubmission sub : exerciseSubmissionRepository.findByUserIdAndExerciseIdIn(userId, allExerciseIds)) {
                exerciseSubByExerciseId.put(sub.getExercise().getId(), sub);
            }
        }

        Map<Long, MiniProjectSubmission> projectSubByProjectId = new HashMap<>();
        if (!allProjectIds.isEmpty()) {
            for (MiniProjectSubmission sub : miniProjectSubmissionRepository.findByUserIdAndMiniProjectIdIn(userId, allProjectIds)) {
                projectSubByProjectId.put(sub.getMiniProject().getId(), sub);
            }
        }

        Map<Long, ModuleProgress> progressByModule = loadProgressMap(userId, modules);
        Map<Long, RoleSkill> roleSkillBySkillId = new HashMap<>();
        for (RoleSkill rs : roleSkillRepository.findByRoleIdOrderByIdAsc(roadmap.getRole().getId())) {
            roleSkillBySkillId.put(rs.getSkill().getId(), rs);
        }

        Map<String, RoadmapModule> moduleBySkillCode = new HashMap<>();
        for (RoadmapModule rm : modules) {
            moduleBySkillCode.put(rm.getSkill().getCode(), rm);
        }

        Map<Long, SkillResult> skillResultBySkillId = new HashMap<>();
        for (SkillResult sr : skillResultRepository.findByAttemptIdOrderByIdAsc(roadmap.getAttempt().getId())) {
            skillResultBySkillId.put(sr.getSkill().getId(), sr);
        }

        PreviousAttemptSnapshot prevSnapshot = loadPreviousAttemptSnapshot(userId, roadmap.getAttempt());

        int startedCount = 0;
        int completedCount = 0;
        int inProgressCount = 0;
        int remainingMinutes = 0;
        int highCount = 0;
        int medCount = 0;
        int lowCount = 0;
        int totalExercises = 0;
        int completedExercises = 0;
        int totalProjects = 0;
        int submittedProjects = 0;
        int totalTimeSpentSeconds = 0;
        BigDecimal totalPracticeEarned = BigDecimal.ZERO;
        BigDecimal totalPracticeAttemptedMax = BigDecimal.ZERO;

        List<RoadmapDtos.RoadmapModuleDto> moduleDtos = new ArrayList<>();
        List<RoadmapDtos.SkillRoadmapProgressDto> skillProgressDtos = new ArrayList<>();

        for (RoadmapModule rm : modules) {
            ModuleProgress prog = progressByModule.get(rm.getId());
            ModuleStatus status = prog != null ? prog.getStatus() : ModuleStatus.NOT_STARTED;
            List<String> checkedKeys = prog != null ? parseStringList(prog.getCompletedCriteriaJson()) : List.of();
            Set<Long> studiedResourceSet = new HashSet<>(prog != null ? parseLongList(prog.getStudiedResourceIdsJson()) : List.of());
            String assignmentNotes = prog != null ? prog.getAssignmentNotes() : "";
            int modTimeSpent = prog != null ? prog.getTimeSpentSeconds() : 0;
            totalTimeSpentSeconds += modTimeSpent;

            if (status != ModuleStatus.NOT_STARTED || (prog != null && prog.getStartedAt() != null)) {
                startedCount++;
            }
            if (status == ModuleStatus.COMPLETED) {
                completedCount++;
            } else {
                remainingMinutes += rm.getEstimatedMinutes();
                if (status == ModuleStatus.IN_PROGRESS) {
                    inProgressCount++;
                }
            }

            if (rm.getPriority() == ModulePriority.HIGH) highCount++;
            else if (rm.getPriority() == ModulePriority.MEDIUM) medCount++;
            else lowCount++;

            List<String> prereqCodes = parseStringList(rm.getPrerequisiteSkillCodesJson());
            List<String> prereqNames = new ArrayList<>();
            boolean prereqsSatisfied = true;
            for (String pCode : prereqCodes) {
                RoadmapModule pMod = moduleBySkillCode.get(pCode);
                if (pMod != null) {
                    prereqNames.add(pMod.getSkill().getName());
                    if (pMod.getProficiencyStatus() != ProficiencyStatus.DEMONSTRATED) {
                        ModuleProgress pProg = progressByModule.get(pMod.getId());
                        if (pProg == null || pProg.getStatus() != ModuleStatus.COMPLETED) {
                            prereqsSatisfied = false;
                        }
                    }
                } else {
                    prereqNames.add(pCode);
                }
            }

            List<RoadmapDtos.LearningResourceDto> resourceDtos = resourcesByModule
                    .getOrDefault(rm.getId(), List.of()).stream()
                    .map(r -> new RoadmapDtos.LearningResourceDto(
                            r.getId(), r.getTitle(), r.getResourceType(), r.getProvider(),
                            r.getUrl(), r.isUrlVerified(), r.getDescription(), r.getContentBody(),
                            r.getEstimatedMinutes(), studiedResourceSet.contains(r.getId())))
                    .toList();

            List<ModuleExercise> modExercises = exercisesByModule.getOrDefault(rm.getId(), List.of());
            List<RoadmapDtos.InteractiveExerciseDto> exerciseDtos = new ArrayList<>();
            int modCompletedEx = 0;
            BigDecimal modEarnedEx = BigDecimal.ZERO;
            BigDecimal modAttemptedMaxEx = BigDecimal.ZERO;

            for (ModuleExercise ex : modExercises) {
                totalExercises++;
                ModuleExerciseSubmission sub = exerciseSubByExerciseId.get(ex.getId());
                boolean attempted = sub != null;
                boolean passed = isExercisePassed(ex, sub);
                if (passed) {
                    modCompletedEx++;
                    completedExercises++;
                }
                if (attempted) {
                    modEarnedEx = modEarnedEx.add(sub.getEarnedScore());
                    modAttemptedMaxEx = modAttemptedMaxEx.add(ex.getMaxScore());
                    totalPracticeEarned = totalPracticeEarned.add(sub.getEarnedScore());
                    totalPracticeAttemptedMax = totalPracticeAttemptedMax.add(ex.getMaxScore());
                }
                exerciseDtos.add(new RoadmapDtos.InteractiveExerciseDto(
                        ex.getId(),
                        ex.getExerciseOrder(),
                        ex.getTitle(),
                        ex.getPrompt(),
                        ex.getInstructions(),
                        ex.getHints(),
                        ex.getQuestionType(),
                        ex.getDifficulty(),
                        ex.getDifficulty().getDisplayLabel(),
                        ex.getStarterCode(),
                        ex.getMaxScore(),
                        extractOptions(ex),
                        attempted,
                        passed,
                        sub != null ? sub.getEarnedScore() : BigDecimal.ZERO,
                        sub != null ? sub.getSubmittedAnswer() : ex.getStarterCode(),
                        sub != null ? sub.getEvaluationFeedback() : null,
                        sub != null ? sub.getAttemptCount() : 0,
                        sub != null ? sub.getTimeSpentSeconds() : 0,
                        sub != null ? sub.getSubmittedAt() : null
                ));
            }
            BigDecimal modAvgExPct = modAttemptedMaxEx.compareTo(BigDecimal.ZERO) > 0
                    ? modEarnedEx.multiply(BigDecimal.valueOf(100)).divide(modAttemptedMaxEx, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            ModuleMiniProject proj = projectsByModule.get(rm.getId());
            RoadmapDtos.MiniProjectDto miniProjectDto = null;
            boolean projectPassed = true;
            if (proj != null) {
                totalProjects++;
                MiniProjectSubmission pSub = projectSubByProjectId.get(proj.getId());
                if (pSub != null) {
                    submittedProjects++;
                }
                projectPassed = pSub != null && pSub.isPassed();
                List<String> criteriaLabels = parseProjectCriteria(proj.getEvaluationCriteriaJson()).stream()
                        .map(TrustedLearningContentCatalog.ProjectCriterionSpec::description)
                        .toList();
                miniProjectDto = new RoadmapDtos.MiniProjectDto(
                        proj.getId(),
                        proj.getTitle(),
                        proj.getProblemStatement(),
                        parseStringList(proj.getRequirementsJson()),
                        parseStringList(proj.getExpectedDeliverablesJson()),
                        criteriaLabels,
                        proj.getHints(),
                        proj.getMaxScore(),
                        pSub != null ? pSub.getStatus() : MiniProjectStatus.NOT_STARTED,
                        pSub != null ? pSub.getSubmissionText() : "",
                        pSub != null ? pSub.getArtifactUrl() : "",
                        pSub != null ? pSub.getEarnedScore() : BigDecimal.ZERO,
                        projectPassed,
                        pSub != null ? pSub.getEvaluationFeedback() : null,
                        pSub != null ? pSub.getTimeSpentSeconds() : 0,
                        pSub != null ? pSub.getSubmittedAt() : null
                );
            }

            List<CompletionCriterionSpec> rawCriteria = parseCriteria(rm.getCompletionCriteriaJson());
            Set<String> checkedSet = new HashSet<>(checkedKeys);
            List<RoadmapDtos.CompletionCriterionDto> criterionDtos = rawCriteria.stream()
                    .map(c -> new RoadmapDtos.CompletionCriterionDto(c.key(), c.label(), c.type(), checkedSet.contains(c.key())))
                    .toList();

            boolean allCriteriaSatisfied = !criterionDtos.isEmpty()
                    && criterionDtos.stream().allMatch(RoadmapDtos.CompletionCriterionDto::satisfied);
            boolean notesValid = assignmentNotes != null && assignmentNotes.trim().length() >= 10;
            boolean exercisesSatisfied = modExercises.isEmpty() || modCompletedEx == modExercises.size();
            boolean canMarkCompleted = prereqsSatisfied && exercisesSatisfied && projectPassed && allCriteriaSatisfied && notesValid;

            moduleDtos.add(new RoadmapDtos.RoadmapModuleDto(
                    rm.getId(),
                    rm.getSkill().getId(),
                    rm.getSkill().getCode(),
                    rm.getSkill().getName(),
                    rm.getModuleOrder(),
                    rm.getTitle(),
                    rm.getPriority(),
                    rm.getProficiencyStatus(),
                    rm.getSkillScorePercent(),
                    rm.getAttemptedTasksCount(),
                    rm.getSkippedTasksCount(),
                    rm.getDifficulty(),
                    rm.getDifficulty().getDisplayLabel(),
                    rm.getEstimatedMinutes(),
                    prereqCodes,
                    prereqNames,
                    prereqsSatisfied,
                    rm.getPrerequisitesSummary(),
                    parseStringList(rm.getLearningObjectivesJson()),
                    parseStringList(rm.getLearningTopicsJson()),
                    resourceDtos,
                    exerciseDtos,
                    miniProjectDto,
                    parseExercises(rm.getPracticeExercisesJson()),
                    rm.getPracticalAssignment(),
                    criterionDtos,
                    status,
                    prog != null ? prog.getStartedAt() : null,
                    modTimeSpent,
                    modCompletedEx,
                    modExercises.size(),
                    modAvgExPct,
                    checkedKeys,
                    assignmentNotes != null ? assignmentNotes : "",
                    canMarkCompleted,
                    prog != null ? prog.getCompletedAt() : null,
                    rm.getPreviousScorePercent(),
                    rm.getPreviousProficiencyStatus(),
                    rm.getAdaptationAction(),
                    rm.getAdaptationReason()
            ));

            RoleSkill rs = roleSkillBySkillId.get(rm.getSkill().getId());
            SkillResult sr = skillResultBySkillId.get(rm.getSkill().getId());
            int totalTasks = sr != null ? sr.getQuestionsTotal() : (rm.getAttemptedTasksCount() + rm.getSkippedTasksCount());
            int modPct = status == ModuleStatus.COMPLETED ? 100
                    : (!criterionDtos.isEmpty() ? (int) Math.round((checkedSet.size() * 80.0) / criterionDtos.size()) : 0);

            skillProgressDtos.add(new RoadmapDtos.SkillRoadmapProgressDto(
                    rm.getSkill().getId(),
                    rm.getSkill().getCode(),
                    rm.getSkill().getName(),
                    rm.getProficiencyStatus(),
                    rm.getPriority(),
                    rm.getSkillScorePercent(),
                    rs != null ? rs.getDemonstratedThreshold() : BigDecimal.valueOf(75),
                    rs != null ? rs.getWeightPercent() : BigDecimal.ZERO,
                    rs != null ? rs.getImportance() : SkillImportance.MEDIUM,
                    rm.getAttemptedTasksCount(),
                    totalTasks,
                    rm.getSkippedTasksCount(),
                    buildTrendNote(
                            rm.getProficiencyStatus(),
                            rm.getSkillScorePercent(),
                            prevSnapshot.skillPercentages().get(rm.getSkill().getId()),
                            prevSnapshot.attemptNumber()
                    ),
                    status == ModuleStatus.COMPLETED ? 1 : 0,
                    1,
                    modPct,
                    rm.getEstimatedMinutes()
            ));
        }

        int overallPercent = modules.isEmpty() ? 0 : (int) Math.round((completedCount * 100.0) / modules.size());
        BigDecimal avgPracticeScorePct = totalPracticeAttemptedMax.compareTo(BigDecimal.ZERO) > 0
                ? totalPracticeEarned.multiply(BigDecimal.valueOf(100)).divide(totalPracticeAttemptedMax, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        List<RoadmapDtos.RoadmapHistorySummaryDto> history = listRoadmapHistory(userId, roadmap.getRole().getId());
        List<String> adaptationChanges = parseStringList(roadmap.getAdaptationSummaryJson());

        return new RoadmapDtos.LearningRoadmapResponse(
                roadmap.getId(),
                roadmap.getRole().getId(),
                roadmap.getRole().getCode(),
                roadmap.getRole().getTitle(),
                roadmap.getAttempt().getId(),
                roadmap.getAttempt().getAttemptNumber(),
                roadmap.getAttempt().getOverallScore(),
                roadmap.getVersionNumber(),
                roadmap.getTitle(),
                roadmap.getSummary(),
                roadmap.getGenerationSource(),
                roadmap.getAiProvider(),
                roadmap.getAiModel(),
                roadmap.isCurrent(),
                modules.size(),
                startedCount,
                completedCount,
                inProgressCount,
                overallPercent,
                completedExercises,
                totalExercises,
                submittedProjects,
                totalProjects,
                avgPracticeScorePct,
                totalTimeSpentSeconds,
                roadmap.getTotalEstimatedMinutes(),
                remainingMinutes,
                highCount,
                medCount,
                lowCount,
                roadmap.getCreatedAt(),
                skillProgressDtos,
                moduleDtos,
                history,
                adaptationChanges
        );
    }

    private RoadmapDtos.RoadmapHistorySummaryDto toHistorySummary(LearningRoadmap roadmap, Long userId) {
        List<RoadmapModule> modules = moduleRepository.findByRoadmapIdOrderByModuleOrderAscIdAsc(roadmap.getId());
        Map<Long, ModuleProgress> progressMap = loadProgressMap(userId, modules);
        int completed = 0;
        for (RoadmapModule rm : modules) {
            ModuleProgress prog = progressMap.get(rm.getId());
            if (prog != null && prog.getStatus() == ModuleStatus.COMPLETED) {
                completed++;
            }
        }
        int pct = modules.isEmpty() ? 0 : (int) Math.round((completed * 100.0) / modules.size());
        return new RoadmapDtos.RoadmapHistorySummaryDto(
                roadmap.getId(),
                roadmap.getRole().getId(),
                roadmap.getRole().getTitle(),
                roadmap.getAttempt().getId(),
                roadmap.getAttempt().getAttemptNumber(),
                roadmap.getVersionNumber(),
                roadmap.getTitle(),
                roadmap.isCurrent(),
                modules.size(),
                completed,
                pct,
                roadmap.getTotalEstimatedMinutes(),
                roadmap.getGenerationSource(),
                roadmap.getCreatedAt()
        );
    }

    private AssessmentAttempt resolveTargetAttempt(Long userId, RoadmapDtos.GenerateRoadmapRequest request) {
        if (request != null && request.attemptId() != null) {
            AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(request.attemptId(), userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment attempt not found."));
            if (attempt.getStatus() != AttemptStatus.COMPLETED) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Complete the assessment attempt before generating a roadmap.");
            }
            return attempt;
        }
        if (request != null && request.roleId() != null) {
            return attemptRepository
                    .findTopByUserIdAndRoleIdAndStatusOrderByAttemptNumberDesc(userId, request.roleId(), AttemptStatus.COMPLETED)
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                            "Complete an assessment for this role before generating a roadmap."));
        }
        return findMostRecentCompletedAttempt(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Complete an assessment first to generate your personalized roadmap."));
    }

    private Optional<AssessmentAttempt> findMostRecentCompletedAttempt(Long userId) {
        List<AssessmentAttempt> completed = attemptRepository
                .findByUserIdAndStatusOrderByAttemptNumberAsc(userId, AttemptStatus.COMPLETED);
        if (completed.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(completed.stream()
                .max(Comparator.comparing(AssessmentAttempt::getCompletedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(AssessmentAttempt::getId))
                .orElse(completed.get(completed.size() - 1)));
    }

    private Map<Long, ModuleProgress> loadProgressMap(Long userId, List<RoadmapModule> modules) {
        Map<Long, ModuleProgress> map = new HashMap<>();
        List<Long> ids = modules.stream().map(RoadmapModule::getId).toList();
        if (!ids.isEmpty()) {
            for (ModuleProgress p : progressRepository.findByUserIdAndModuleIdIn(userId, ids)) {
                map.put(p.getModule().getId(), p);
            }
        }
        return map;
    }

    private ModuleProgress createEmptyProgress(RoadmapModule module, User user) {
        ModuleProgress mp = new ModuleProgress();
        mp.setModule(module);
        mp.setUser(user);
        mp.setStatus(ModuleStatus.NOT_STARTED);
        mp.setCompletedCriteriaJson("[]");
        mp.setUpdatedAt(Instant.now());
        return mp;
    }

    private int priorityRank(ModulePriority p) {
        return switch (p) {
            case HIGH -> 0;
            case MEDIUM -> 1;
            case LOW -> 2;
        };
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to serialize roadmap JSON field.", ex);
        }
    }

    private List<String> parseStringList(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<CompletionCriterionSpec> parseCriteria(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<RoadmapDtos.PracticeExerciseItem> parseExercises(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void persistModuleResources(
            RoadmapModule module,
            SkillContext ctx,
            RoadmapGenerationValidator.ValidatedModuleSpec aiMod) {
        List<TrustedLearningContentCatalog.ResourceBlueprint> trusted =
                contentCatalog.buildResourcesForSkill(ctx.role(), ctx.skill(), ctx.status());
        Set<String> seenUrls = new HashSet<>();
        Set<String> seenTitles = new HashSet<>();

        for (TrustedLearningContentCatalog.ResourceBlueprint bp : trusted) {
            LearningResource res = new LearningResource();
            res.setModule(module);
            res.setTitle(bp.title());
            res.setResourceType(bp.resourceType());
            res.setProvider(bp.provider());
            res.setUrl(bp.url());
            res.setUrlVerified(bp.urlVerified());
            res.setDescription(bp.description());
            res.setContentBody(bp.contentBody());
            res.setEstimatedMinutes(bp.estimatedMinutes());
            resourceRepository.save(res);
            if (bp.url() != null && !bp.url().isBlank()) seenUrls.add(bp.url());
            seenTitles.add(bp.title().toLowerCase(Locale.ROOT));
        }

        if (aiMod != null) {
            for (RoadmapGenerationValidator.ValidatedResourceSpec rSpec : aiMod.resources()) {
                boolean hasValidExternal = rSpec.urlVerified() && !rSpec.url().isBlank();
                boolean hasBody = rSpec.contentBody() != null && !rSpec.contentBody().isBlank();
                if (!hasValidExternal && !hasBody) {
                    continue; // Do not persist unverified/fabricated URLs with no study content
                }
                if (!rSpec.url().isBlank() && !seenUrls.add(rSpec.url())) continue;
                if (!seenTitles.add(rSpec.title().toLowerCase(Locale.ROOT))) continue;

                LearningResource res = new LearningResource();
                res.setModule(module);
                res.setTitle(rSpec.title());
                res.setResourceType(rSpec.resourceType());
                res.setProvider(rSpec.provider());
                res.setUrl(rSpec.url());
                res.setUrlVerified(rSpec.urlVerified());
                res.setDescription(rSpec.description());
                res.setContentBody(rSpec.contentBody());
                res.setEstimatedMinutes(rSpec.estimatedMinutes());
                resourceRepository.save(res);
            }
        }
    }

    private void persistModuleExercises(RoadmapModule module, SkillContext ctx) {
        List<TrustedLearningContentCatalog.ExerciseBlueprint> blueprints =
                contentCatalog.buildInteractiveExercises(ctx.role(), ctx.skill(), module.getDifficulty());
        Set<String> seenTitles = new HashSet<>();
        int order = 1;

        for (TrustedLearningContentCatalog.ExerciseBlueprint bp : blueprints) {
            evaluationEngine.validateQuestionConfig(bp.questionType(), bp.evaluationConfigJson());
            ModuleExercise ex = new ModuleExercise();
            ex.setModule(module);
            ex.setExerciseOrder(order++);
            ex.setTitle(bp.title());
            ex.setPrompt(bp.prompt());
            ex.setInstructions(bp.instructions());
            ex.setHints(bp.hints());
            ex.setQuestionType(bp.questionType());
            ex.setDifficulty(bp.difficulty());
            ex.setStarterCode(bp.starterCode());
            ex.setEvaluationConfigJson(bp.evaluationConfigJson());
            ex.setMaxScore(bp.maxScore());
            ex.setExplanation(bp.explanation());
            exerciseRepository.save(ex);
            seenTitles.add(bp.title().toLowerCase(Locale.ROOT));
        }

        // Also attach up to 1 practice drill from the reviewed question bank when available
        List<Question> practiceBank = questionRepository
                .findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(ctx.skill().getId());
        for (Question pq : practiceBank) {
            if (seenTitles.contains(pq.getTitle().toLowerCase(Locale.ROOT))) continue;
            ModuleExercise linked = new ModuleExercise();
            linked.setModule(module);
            linked.setExerciseOrder(order++);
            linked.setTitle(pq.getTitle());
            linked.setPrompt(pq.getPrompt());
            linked.setInstructions(pq.getInstructions());
            linked.setHints(pq.getHints());
            linked.setQuestionType(pq.getQuestionType());
            linked.setDifficulty(pq.getDifficulty());
            linked.setStarterCode(pq.getStarterCode());
            linked.setEvaluationConfigJson(pq.getEvaluationConfigJson());
            linked.setMaxScore(pq.getMaxScore());
            linked.setExplanation(pq.getExplanation());
            linked.setLinkedQuestion(pq);
            exerciseRepository.save(linked);
            break;
        }
    }

    private void persistModuleMiniProjectIfImportant(RoadmapModule module, SkillContext ctx) {
        boolean isImportant = ctx.priority() == ModulePriority.HIGH
                || ctx.priority() == ModulePriority.MEDIUM
                || ctx.roleSkill().getImportance() == SkillImportance.HIGH
                || ctx.roleSkill().getImportance() == SkillImportance.MEDIUM;
        if (!isImportant) {
            return;
        }
        TrustedLearningContentCatalog.MiniProjectBlueprint bp =
                contentCatalog.buildMiniProject(ctx.role(), ctx.skill(), module.getDifficulty());
        ModuleMiniProject project = new ModuleMiniProject();
        project.setModule(module);
        project.setTitle(bp.title());
        project.setProblemStatement(bp.problemStatement());
        project.setRequirementsJson(toJson(bp.requirements()));
        project.setExpectedDeliverablesJson(toJson(bp.expectedDeliverables()));
        project.setEvaluationCriteriaJson(toJson(bp.evaluationCriteria()));
        project.setHints(bp.hints());
        project.setMaxScore(bp.maxScore());
        miniProjectRepository.save(project);
    }

    private ProjectEvalOutcome evaluateMiniProject(ModuleMiniProject project, String submissionText) {
        String trimmed = submissionText == null ? "" : submissionText.trim();
        if (trimmed.length() < 60 || trimmed.split("\\s+").length < 15) {
            return new ProjectEvalOutcome(
                    false,
                    BigDecimal.ZERO,
                    "Mini-project submission is too brief. Provide implementation details covering all listed requirements (at least 15 words)."
            );
        }

        List<TrustedLearningContentCatalog.ProjectCriterionSpec> criteria =
                parseProjectCriteria(project.getEvaluationCriteriaJson());
        double earned = 0.0;
        double total = 0.0;
        List<String> notes = new ArrayList<>();

        for (TrustedLearningContentCatalog.ProjectCriterionSpec spec : criteria) {
            total += spec.points();
            boolean matched = true;
            for (String regex : spec.requiredPatterns()) {
                if (!regex.isEmpty() && !Pattern.compile(regex, Pattern.DOTALL).matcher(trimmed).find()) {
                    matched = false;
                    break;
                }
            }
            if (matched) {
                earned += spec.points();
                notes.add("[PASS] " + spec.description());
            } else {
                notes.add("[MISS] " + spec.description());
            }
        }

        BigDecimal scaled = total > 0
                ? project.getMaxScore().multiply(BigDecimal.valueOf(earned / total)).setScale(2, RoundingMode.HALF_UP)
                : project.getMaxScore();
        boolean passed = total == 0 || (earned / total) >= 0.60;
        String feedback = (passed ? "Mini-project passed! " : "Mini-project needs stronger requirement coverage (>= 60% required). ")
                + String.join(" | ", notes);
        return new ProjectEvalOutcome(passed, scaled, feedback);
    }

    private boolean isExercisePassed(ModuleExercise ex, ModuleExerciseSubmission sub) {
        if (sub == null) {
            return false;
        }
        if (sub.isCorrect()) {
            return true;
        }
        BigDecimal threshold = ex.getMaxScore().multiply(BigDecimal.valueOf(0.60));
        return sub.getEarnedScore().compareTo(threshold) >= 0;
    }

    private List<AssessmentDtos.OptionItem> extractOptions(ModuleExercise ex) {
        if (ex.getQuestionType() != QuestionType.CONCEPT_CHECK) {
            return List.of();
        }
        Question temp = new Question();
        Skill dummySkill = new Skill();
        dummySkill.setId(0L);
        dummySkill.setName("");
        temp.setSkill(dummySkill);
        temp.setQuestionType(ex.getQuestionType());
        temp.setEvaluationConfigJson(ex.getEvaluationConfigJson());
        return questionMapper.toView(temp).options();
    }

    private ModuleProgress getOrStartProgress(RoadmapModule module, Long userId, int deltaSeconds) {
        ModuleProgress progress = progressRepository.findByModuleIdAndUserId(module.getId(), userId)
                .orElseGet(() -> createEmptyProgress(module, module.getRoadmap().getUser()));
        if (progress.getStartedAt() == null) {
            progress.setStartedAt(Instant.now());
        }
        if (progress.getStatus() == ModuleStatus.NOT_STARTED) {
            progress.setStatus(ModuleStatus.IN_PROGRESS);
        }
        if (deltaSeconds > 0) {
            progress.setTimeSpentSeconds(progress.getTimeSpentSeconds() + clampDelta(deltaSeconds));
        }
        progress.setUpdatedAt(Instant.now());
        return progress;
    }

    private void syncCriterionFlag(ModuleProgress progress, String key, boolean satisfied) {
        List<String> keys = new ArrayList<>(parseStringList(progress.getCompletedCriteriaJson()));
        if (satisfied && !keys.contains(key)) {
            keys.add(key);
        } else if (!satisfied) {
            keys.remove(key);
        }
        progress.setCompletedCriteriaJson(toJson(keys));
    }

    private Map<Long, ModuleExerciseSubmission> loadExerciseSubmissionMap(Long userId, List<ModuleExercise> exercises) {
        Map<Long, ModuleExerciseSubmission> map = new HashMap<>();
        List<Long> ids = exercises.stream().map(ModuleExercise::getId).toList();
        if (!ids.isEmpty()) {
            for (ModuleExerciseSubmission sub : exerciseSubmissionRepository.findByUserIdAndExerciseIdIn(userId, ids)) {
                map.put(sub.getExercise().getId(), sub);
            }
        }
        return map;
    }

    private int clampDelta(Integer raw) {
        if (raw == null || raw <= 0) {
            return 0;
        }
        return Math.min(1800, raw);
    }

    private List<Long> parseLongList(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<TrustedLearningContentCatalog.ProjectCriterionSpec> parseProjectCriteria(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    public record AdaptiveSkillDirective(
            String skillCode,
            BigDecimal previousScorePercent,
            ProficiencyStatus previousStatus,
            Difficulty targetDifficulty,
            String adaptationAction,
            String changeReason
    ) {}

    private record ProjectEvalOutcome(boolean passed, BigDecimal score, String feedback) {}

    private PreviousAttemptSnapshot loadPreviousAttemptSnapshot(Long userId, AssessmentAttempt current) {
        List<AssessmentAttempt> history = attemptRepository
                .findByUserIdAndRoleIdAndStatusOrderByAttemptNumberAsc(userId, current.getRole().getId(), AttemptStatus.COMPLETED);
        for (int i = history.size() - 1; i >= 0; i--) {
            AssessmentAttempt h = history.get(i);
            if (!h.getId().equals(current.getId()) && h.getAttemptNumber() < current.getAttemptNumber()) {
                Map<Long, BigDecimal> prevPct = new HashMap<>();
                for (SkillResult sr : skillResultRepository.findByAttemptIdOrderByIdAsc(h.getId())) {
                    prevPct.put(sr.getSkill().getId(), sr.getPercentage());
                }
                return new PreviousAttemptSnapshot(h.getAttemptNumber(), prevPct);
            }
        }
        return new PreviousAttemptSnapshot(null, Map.of());
    }

    private record PreviousAttemptSnapshot(Integer attemptNumber, Map<Long, BigDecimal> skillPercentages) {}

    private record CompletionCriterionSpec(String key, String label, String type) {}

    private record SkillContext(
            JobRole role,
            RoleSkill roleSkill,
            Skill skill,
            ProficiencyStatus status,
            ModulePriority priority,
            BigDecimal scorePercent,
            int attemptedTasks,
            int totalTasks,
            int skippedTasks,
            List<String> missedTitles,
            List<String> skippedTitles,
            String trendNote
    ) {}
}
