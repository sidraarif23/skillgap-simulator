package com.skillgap.service;

import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.ReportDtos;
import com.skillgap.evaluation.EvaluationEngine;
import com.skillgap.evaluation.EvaluationResult;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.AttemptStatus;
import com.skillgap.model.enums.ProficiencyStatus;
import com.skillgap.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Generates evidence-based skill reports, targeted practice workflows, and multi-attempt progress comparisons.
 */
@Service
public class ReportAndProgressService {

    private final AssessmentAttemptRepository attemptRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final QuestionRepository questionRepository;
    private final QuestionSubmissionRepository submissionRepository;
    private final SkillResultRepository skillResultRepository;
    private final AttemptRecommendationRepository recommendationRepository;
    private final QuestionMapper questionMapper;
    private final EvaluationEngine evaluationEngine;

    public ReportAndProgressService(AssessmentAttemptRepository attemptRepository,
                                    AttemptQuestionRepository attemptQuestionRepository,
                                    RoleSkillRepository roleSkillRepository,
                                    QuestionRepository questionRepository,
                                    QuestionSubmissionRepository submissionRepository,
                                    SkillResultRepository skillResultRepository,
                                    AttemptRecommendationRepository recommendationRepository,
                                    QuestionMapper questionMapper,
                                    EvaluationEngine evaluationEngine) {
        this.attemptRepository = attemptRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.questionRepository = questionRepository;
        this.submissionRepository = submissionRepository;
        this.skillResultRepository = skillResultRepository;
        this.recommendationRepository = recommendationRepository;
        this.questionMapper = questionMapper;
        this.evaluationEngine = evaluationEngine;
    }

    @Transactional(readOnly = true)
    public ReportDtos.AttemptReportResponse getAttemptReport(Long userId, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment attempt not found."));

        if (attempt.getStatus() != AttemptStatus.COMPLETED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Complete the assessment before viewing the report.");
        }

        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(attempt.getRole().getId());
        Map<Long, BigDecimal> thresholdBySkill = new HashMap<>();
        List<Long> skillIds = new ArrayList<>();
        for (RoleSkill rs : roleSkills) {
            thresholdBySkill.put(rs.getSkill().getId(), rs.getDemonstratedThreshold());
            skillIds.add(rs.getSkill().getId());
        }

        List<SkillResult> skillResults = skillResultRepository.findByAttemptIdOrderByIdAsc(attemptId);
        List<ReportDtos.SkillEvidenceDto> skillProfile = skillResults.stream()
                .map(sr -> new ReportDtos.SkillEvidenceDto(
                        sr.getSkill().getId(),
                        sr.getSkill().getCode(),
                        sr.getSkill().getName(),
                        sr.getQuestionsAttempted(),
                        sr.getQuestionsTotal(),
                        sr.getEarnedScore(),
                        sr.getMaxScore(),
                        sr.getPercentage(),
                        thresholdBySkill.getOrDefault(sr.getSkill().getId(), BigDecimal.valueOf(75)),
                        sr.getProficiencyStatus()
                ))
                .toList();

        List<AttemptQuestion> snapshots = attemptQuestionRepository.findByAttemptIdOrderByDisplayOrderAsc(attemptId);
        List<Question> roleQuestions = !snapshots.isEmpty()
                ? snapshots.stream().map(AttemptQuestion::getQuestion).toList()
                : questionRepository.findBySkillIdInAndPracticeOnlyFalseOrderByIdAsc(skillIds);
        Map<Long, QuestionSubmission> subByQuestionId = new HashMap<>();
        for (QuestionSubmission sub : submissionRepository.findByAttemptIdOrderByIdAsc(attemptId)) {
            subByQuestionId.put(sub.getQuestion().getId(), sub);
        }

        List<ReportDtos.QuestionEvidenceDto> questionEvidence = roleQuestions.stream().map(q -> {
            QuestionSubmission sub = subByQuestionId.get(q.getId());
            if (sub == null) {
                return new ReportDtos.QuestionEvidenceDto(
                        q.getId(), q.getSkill().getName(), q.getTitle(), q.getQuestionType(),
                        false, false, BigDecimal.ZERO, q.getMaxScore(),
                        null, "Not attempted — contributed to skill gap / untested status."
                );
            }
            return new ReportDtos.QuestionEvidenceDto(
                    q.getId(), q.getSkill().getName(), q.getTitle(), q.getQuestionType(),
                    true, sub.isCorrect(), sub.getEarnedScore(), sub.getMaxScore(),
                    sub.getSubmittedAnswer(), sub.getEvaluationFeedback()
            );
        }).toList();

        List<ReportDtos.RecommendationDto> recommendations = recommendationRepository
                .findByAttemptIdOrderByIdAsc(attemptId).stream()
                .map(rec -> new ReportDtos.RecommendationDto(
                        rec.getId(),
                        rec.getSkill().getId(),
                        rec.getSkill().getName(),
                        rec.getPriority(),
                        rec.getReason(),
                        rec.isCompleted(),
                        rec.getRecommendedQuestion() != null ? questionMapper.toView(rec.getRecommendedQuestion()) : null
                ))
                .toList();

        return new ReportDtos.AttemptReportResponse(
                attempt.getId(),
                attempt.getRole().getId(),
                attempt.getRole().getTitle(),
                attempt.getAttemptNumber(),
                attempt.getOverallScore(),
                attempt.getReadinessLabel(),
                attempt.getStartedAt(),
                attempt.getCompletedAt(),
                skillProfile,
                questionEvidence,
                recommendations
        );
    }

    @Transactional(readOnly = true)
    public List<AssessmentDtos.QuestionView> getPracticeTasksForSkill(Long skillId) {
        return questionRepository.findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(skillId)
                .stream()
                .map(questionMapper::toView)
                .toList();
    }

    @Transactional
    public ReportDtos.PracticeSubmitResponse submitPracticeRecommendation(
            Long userId,
            Long recommendationId,
            ReportDtos.PracticeSubmitRequest request) {

        AttemptRecommendation rec = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recommendation not found."));

        if (!rec.getAttempt().getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot access this recommendation.");
        }
        if (rec.getRecommendedQuestion() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No practice question attached to this recommendation.");
        }

        Question practiceQuestion = rec.getRecommendedQuestion();
        EvaluationResult result = evaluationEngine.evaluate(practiceQuestion, request.submittedAnswer());

        if (result.correct()) {
            rec.setCompleted(true);
            recommendationRepository.save(rec);
        }

        return new ReportDtos.PracticeSubmitResponse(
                rec.getId(),
                result.correct(),
                result.earnedScore(),
                practiceQuestion.getMaxScore(),
                result.feedback(),
                rec.isCompleted()
        );
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.AttemptHistoryItem> getProgressHistory(Long userId, Long roleId) {
        List<AssessmentAttempt> completed = (roleId != null)
                ? attemptRepository.findByUserIdAndRoleIdAndStatusOrderByAttemptNumberAsc(userId, roleId, AttemptStatus.COMPLETED)
                : attemptRepository.findByUserIdAndStatusOrderByAttemptNumberAsc(userId, AttemptStatus.COMPLETED);

        if (roleId == null && completed.size() > 1) {
            completed = completed.stream()
                    .sorted(Comparator.comparing(AssessmentAttempt::getCompletedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
        }

        List<ReportDtos.AttemptHistoryItem> history = new ArrayList<>();
        Map<Long, AssessmentAttempt> previousAttemptByRole = new HashMap<>();
        Map<Long, Map<Long, SkillResult>> previousSkillsByRole = new HashMap<>();

        for (AssessmentAttempt current : completed) {
            Long currentRoleId = current.getRole().getId();
            AssessmentAttempt previousAttempt = previousAttemptByRole.get(currentRoleId);
            Map<Long, SkillResult> prevMapSnapshot = previousSkillsByRole.getOrDefault(currentRoleId, Map.of());

            List<SkillResult> currentSkills = skillResultRepository.findByAttemptIdOrderByIdAsc(current.getId());
            BigDecimal scoreDelta = (previousAttempt != null)
                    ? current.getOverallScore().subtract(previousAttempt.getOverallScore())
                    : BigDecimal.ZERO;

            List<ReportDtos.SkillDeltaDto> skillDeltas = currentSkills.stream().map(sr -> {
                SkillResult prevSr = prevMapSnapshot.get(sr.getSkill().getId());
                BigDecimal pctDelta = (prevSr != null)
                        ? sr.getPercentage().subtract(prevSr.getPercentage())
                        : BigDecimal.ZERO;
                ProficiencyStatus prevStatus = (prevSr != null) ? prevSr.getProficiencyStatus() : null;
                return new ReportDtos.SkillDeltaDto(
                        sr.getSkill().getId(),
                        sr.getSkill().getName(),
                        sr.getPercentage(),
                        pctDelta,
                        sr.getProficiencyStatus(),
                        prevStatus
                );
            }).toList();

            history.add(new ReportDtos.AttemptHistoryItem(
                    current.getId(),
                    current.getAttemptNumber(),
                    current.getRole().getTitle(),
                    current.getOverallScore(),
                    scoreDelta,
                    current.getReadinessLabel(),
                    current.getCompletedAt(),
                    skillDeltas
            ));

            previousAttemptByRole.put(currentRoleId, current);
            Map<Long, SkillResult> nextPrevMap = new HashMap<>();
            for (SkillResult sr : currentSkills) {
                nextPrevMap.put(sr.getSkill().getId(), sr);
            }
            previousSkillsByRole.put(currentRoleId, nextPrevMap);
        }

        return history;
    }
}
