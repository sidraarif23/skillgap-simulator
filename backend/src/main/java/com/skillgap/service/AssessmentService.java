package com.skillgap.service;

import com.skillgap.ai.AssessmentGenerationService;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.ReportDtos;
import com.skillgap.evaluation.EvaluationEngine;
import com.skillgap.evaluation.EvaluationResult;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.AttemptStatus;
import com.skillgap.model.enums.ProficiencyStatus;
import com.skillgap.model.enums.RecommendationPriority;
import com.skillgap.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Manages assessment attempt lifecycle: start, answer submission, rule-based evaluation,
 * skill profile aggregation, and gap-based recommendation generation.
 */
@Service
public class AssessmentService {

    private final AssessmentAttemptRepository attemptRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final UserRepository userRepository;
    private final JobRoleRepository jobRoleRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final QuestionRepository questionRepository;
    private final QuestionSubmissionRepository submissionRepository;
    private final SkillResultRepository skillResultRepository;
    private final AttemptRecommendationRepository recommendationRepository;
    private final EvaluationEngine evaluationEngine;
    private final QuestionMapper questionMapper;
    private final ReportAndProgressService reportAndProgressService;
    private final RoleService roleService;
    private final UserRoleGoalRepository userRoleGoalRepository;
    private final AssessmentGenerationService assessmentGenerationService;
    private final AdaptiveLearningService adaptiveLearningService;

    public AssessmentService(AssessmentAttemptRepository attemptRepository,
                             AttemptQuestionRepository attemptQuestionRepository,
                             UserRepository userRepository,
                             JobRoleRepository jobRoleRepository,
                             RoleSkillRepository roleSkillRepository,
                             QuestionRepository questionRepository,
                             QuestionSubmissionRepository submissionRepository,
                             SkillResultRepository skillResultRepository,
                             AttemptRecommendationRepository recommendationRepository,
                             EvaluationEngine evaluationEngine,
                             QuestionMapper questionMapper,
                             ReportAndProgressService reportAndProgressService,
                             RoleService roleService,
                             UserRoleGoalRepository userRoleGoalRepository,
                             AssessmentGenerationService assessmentGenerationService,
                             AdaptiveLearningService adaptiveLearningService) {
        this.attemptRepository = attemptRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.userRepository = userRepository;
        this.jobRoleRepository = jobRoleRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.questionRepository = questionRepository;
        this.submissionRepository = submissionRepository;
        this.skillResultRepository = skillResultRepository;
        this.recommendationRepository = recommendationRepository;
        this.evaluationEngine = evaluationEngine;
        this.questionMapper = questionMapper;
        this.reportAndProgressService = reportAndProgressService;
        this.roleService = roleService;
        this.userRoleGoalRepository = userRoleGoalRepository;
        this.assessmentGenerationService = assessmentGenerationService;
        this.adaptiveLearningService = adaptiveLearningService;
    }

    @Transactional
    public AssessmentDtos.AttemptDetailResponse startAttempt(Long userId, Long roleId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        JobRole role = jobRoleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));

        if (!role.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected role is not active yet.");
        }
        roleService.assertRoleAccessible(role, userId);

        AssessmentDtos.AssessmentStatusResponse status = assessmentGenerationService.getAssessmentStatus(roleId, userId);
        if (!status.ready()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, status.statusMessage());
        }

        List<Question> selectedQuestions = assessmentGenerationService.resolveAssessmentQuestions(roleId);
        if (selectedQuestions.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "No assessment tasks are available for '" + role.getTitle() + "' yet."
            );
        }

        int priorAttempts = attemptRepository.countByUserIdAndRoleId(userId, roleId);

        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(user);
        attempt.setRole(role);
        attempt.setAttemptNumber(priorAttempts + 1);
        attempt.setStatus(AttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(Instant.now());

        AssessmentAttempt saved = attemptRepository.save(attempt);

        List<AttemptQuestion> snapshots = new ArrayList<>();
        int order = 1;
        for (Question q : selectedQuestions) {
            AttemptQuestion aq = new AttemptQuestion();
            aq.setAttempt(saved);
            aq.setQuestion(q);
            aq.setDisplayOrder(order++);
            snapshots.add(aq);
        }
        attemptQuestionRepository.saveAll(snapshots);

        userRoleGoalRepository.findByUserIdAndRoleId(userId, roleId).ifPresent(goal -> {
            goal.setLastAssessedAt(Instant.now());
            userRoleGoalRepository.save(goal);
        });

        return buildAttemptDetail(saved);
    }

    @Transactional(readOnly = true)
    public AssessmentDtos.AttemptDetailResponse getAttempt(Long userId, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment attempt not found."));
        return buildAttemptDetail(attempt);
    }

    @Transactional
    public AssessmentDtos.SubmitAnswerResponse submitAnswer(Long userId, Long attemptId, AssessmentDtos.SubmitAnswerRequest request) {
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment attempt not found."));

        if (attempt.getStatus() == AttemptStatus.COMPLETED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This assessment attempt has already been completed.");
        }

        Question question = questionRepository.findById(request.questionId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));

        List<AttemptQuestion> snapshots = attemptQuestionRepository.findByAttemptIdOrderByDisplayOrderAsc(attemptId);
        if (!snapshots.isEmpty() && !attemptQuestionRepository.existsByAttemptIdAndQuestionId(attemptId, question.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Question does not belong to this assessment attempt.");
        }

        EvaluationResult eval = evaluationEngine.evaluate(question, request.submittedAnswer());

        QuestionSubmission submission = submissionRepository
                .findByAttemptIdAndQuestionId(attemptId, question.getId())
                .orElseGet(QuestionSubmission::new);

        submission.setAttempt(attempt);
        submission.setQuestion(question);
        submission.setSubmittedAnswer(request.submittedAnswer());
        submission.setCorrect(eval.correct());
        submission.setEarnedScore(eval.earnedScore());
        submission.setMaxScore(question.getMaxScore());
        submission.setEvaluationFeedback(eval.feedback());
        submission.setSubmittedAt(Instant.now());

        submissionRepository.save(submission);

        return new AssessmentDtos.SubmitAnswerResponse(
                attemptId,
                question.getId(),
                eval.correct(),
                eval.earnedScore(),
                question.getMaxScore(),
                eval.feedback()
        );
    }

    @Transactional
    public ReportDtos.AttemptReportResponse completeAttempt(Long userId, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment attempt not found."));

        if (attempt.getStatus() == AttemptStatus.COMPLETED) {
            return reportAndProgressService.getAttemptReport(userId, attemptId);
        }

        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(attempt.getRole().getId());
        List<Question> roleQuestions = resolveQuestionsForAttempt(attempt);
        List<QuestionSubmission> submissions = submissionRepository.findByAttemptIdOrderByIdAsc(attemptId);

        Map<Long, QuestionSubmission> submissionByQuestionId = new HashMap<>();
        for (QuestionSubmission sub : submissions) {
            submissionByQuestionId.put(sub.getQuestion().getId(), sub);
        }

        BigDecimal weightedTotal = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        int untestedCount = 0;

        for (RoleSkill rs : roleSkills) {
            Skill skill = rs.getSkill();
            List<Question> skillQuestions = roleQuestions.stream()
                    .filter(q -> q.getSkill().getId().equals(skill.getId()))
                    .toList();

            int attempted = 0;
            BigDecimal earnedSum = BigDecimal.ZERO;
            BigDecimal maxSum = BigDecimal.ZERO;

            for (Question q : skillQuestions) {
                maxSum = maxSum.add(q.getMaxScore());
                QuestionSubmission sub = submissionByQuestionId.get(q.getId());
                if (sub != null) {
                    attempted++;
                    earnedSum = earnedSum.add(sub.getEarnedScore());
                }
            }

            BigDecimal percentage = BigDecimal.ZERO;
            if (attempted > 0 && maxSum.compareTo(BigDecimal.ZERO) > 0) {
                percentage = earnedSum
                        .multiply(BigDecimal.valueOf(100))
                        .divide(maxSum, 2, RoundingMode.HALF_UP);
            }

            ProficiencyStatus status;
            if (attempted == 0) {
                status = ProficiencyStatus.UNTESTED;
                untestedCount++;
            } else if (percentage.compareTo(rs.getDemonstratedThreshold()) >= 0
                    && attempted >= Math.min(rs.getMinQuestions(), skillQuestions.size())) {
                status = ProficiencyStatus.DEMONSTRATED;
            } else {
                status = ProficiencyStatus.NEEDS_IMPROVEMENT;
            }

            SkillResult skillResult = new SkillResult();
            skillResult.setAttempt(attempt);
            skillResult.setSkill(skill);
            skillResult.setQuestionsAttempted(attempted);
            skillResult.setQuestionsTotal(skillQuestions.size());
            skillResult.setEarnedScore(earnedSum);
            skillResult.setMaxScore(maxSum);
            skillResult.setPercentage(percentage);
            skillResult.setProficiencyStatus(status);
            skillResultRepository.save(skillResult);

            weightedTotal = weightedTotal.add(percentage.multiply(rs.getWeightPercent()));
            totalWeight = totalWeight.add(rs.getWeightPercent());

            createRecommendationsForSkill(attempt, skill, status, percentage, rs.getDemonstratedThreshold());
        }

        BigDecimal overallScore = BigDecimal.ZERO;
        if (totalWeight.compareTo(BigDecimal.ZERO) > 0) {
            overallScore = weightedTotal.divide(totalWeight, 2, RoundingMode.HALF_UP);
        }

        attempt.setOverallScore(overallScore);
        attempt.setReadinessLabel(determineReadinessLabel(overallScore, untestedCount));
        attempt.setStatus(AttemptStatus.COMPLETED);
        attempt.setCompletedAt(Instant.now());
        attemptRepository.save(attempt);

        adaptiveLearningService.onAssessmentCompleted(userId, attemptId);

        return reportAndProgressService.getAttemptReport(userId, attemptId);
    }

    private void createRecommendationsForSkill(AssessmentAttempt attempt,
                                               Skill skill,
                                               ProficiencyStatus status,
                                               BigDecimal percentage,
                                               BigDecimal threshold) {
        List<Question> practiceTasks = questionRepository
                .findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(skill.getId());

        if (practiceTasks.isEmpty()) {
            return;
        }

        if (status == ProficiencyStatus.NEEDS_IMPROVEMENT) {
            for (Question practice : practiceTasks) {
                AttemptRecommendation rec = new AttemptRecommendation();
                rec.setAttempt(attempt);
                rec.setSkill(skill);
                rec.setRecommendedQuestion(practice);
                rec.setPriority(RecommendationPriority.HIGH);
                rec.setReason(String.format(
                        "Scored %.0f%% in %s (target %.0f%%). Complete this targeted drill to close the gap.",
                        percentage, skill.getName(), threshold));
                recommendationRepository.save(rec);
            }
        } else if (status == ProficiencyStatus.UNTESTED) {
            Question firstPractice = practiceTasks.get(0);
            AttemptRecommendation rec = new AttemptRecommendation();
            rec.setAttempt(attempt);
            rec.setSkill(skill);
            rec.setRecommendedQuestion(firstPractice);
            rec.setPriority(RecommendationPriority.MEDIUM);
            rec.setReason("No assessment questions were answered for " + skill.getName()
                    + ". Try a starter practice task before retaking.");
            recommendationRepository.save(rec);
        } else {
            // Optional low-priority stretch task for Demonstrated skills
            Question stretchTask = practiceTasks.get(practiceTasks.size() - 1);
            AttemptRecommendation rec = new AttemptRecommendation();
            rec.setAttempt(attempt);
            rec.setSkill(skill);
            rec.setRecommendedQuestion(stretchTask);
            rec.setPriority(RecommendationPriority.LOW);
            rec.setReason("Skill demonstrated (" + percentage + "%). Optional practice to stay sharp.");
            recommendationRepository.save(rec);
        }
    }

    private String determineReadinessLabel(BigDecimal overallScore, int untestedCount) {
        if (overallScore.compareTo(BigDecimal.valueOf(80)) >= 0 && untestedCount == 0) {
            return "Internship Ready";
        }
        if (overallScore.compareTo(BigDecimal.valueOf(55)) >= 0) {
            return "Developing — Needs Targeted Practice";
        }
        return "Early Foundation — Practice Required";
    }

    private List<Question> resolveQuestionsForAttempt(AssessmentAttempt attempt) {
        List<AttemptQuestion> snapshots = attemptQuestionRepository.findByAttemptIdOrderByDisplayOrderAsc(attempt.getId());
        if (!snapshots.isEmpty()) {
            return snapshots.stream().map(AttemptQuestion::getQuestion).toList();
        }
        return assessmentGenerationService.resolveAssessmentQuestions(attempt.getRole().getId());
    }

    private AssessmentDtos.AttemptDetailResponse buildAttemptDetail(AssessmentAttempt attempt) {
        List<Question> questions = resolveQuestionsForAttempt(attempt);
        List<QuestionSubmission> submissions = submissionRepository.findByAttemptIdOrderByIdAsc(attempt.getId());

        List<AssessmentDtos.QuestionView> questionViews = questions.stream()
                .map(questionMapper::toView)
                .toList();

        List<AssessmentDtos.SubmissionSummary> submissionSummaries = submissions.stream()
                .map(s -> new AssessmentDtos.SubmissionSummary(
                        s.getQuestion().getId(),
                        s.getSubmittedAnswer(),
                        s.isCorrect(),
                        s.getEarnedScore(),
                        s.getMaxScore(),
                        s.getEvaluationFeedback(),
                        s.getSubmittedAt()
                ))
                .toList();

        return new AssessmentDtos.AttemptDetailResponse(
                attempt.getId(),
                attempt.getRole().getId(),
                attempt.getRole().getTitle(),
                attempt.getAttemptNumber(),
                attempt.getStatus(),
                attempt.getStartedAt(),
                attempt.getCompletedAt(),
                questionViews,
                submissionSummaries
        );
    }
}
