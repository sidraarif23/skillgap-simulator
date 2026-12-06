package com.skillgap.dto;

import com.skillgap.model.enums.AttemptStatus;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class AssessmentDtos {

    private AssessmentDtos() {}

    public record StartAttemptRequest(@NotNull Long roleId) {}

    public record OptionItem(String key, String text) {}

    /**
     * Public-safe question representation sent to the UI (excludes answer keys & rubrics).
     */
    public record QuestionView(
            Long id,
            Long skillId,
            String skillName,
            String title,
            String prompt,
            String instructions,
            String hints,
            QuestionType questionType,
            Difficulty difficulty,
            String difficultyLabel,
            String starterCode,
            BigDecimal maxScore,
            List<OptionItem> options,
            boolean practiceOnly
    ) {}

    public record SubmissionSummary(
            Long questionId,
            String submittedAnswer,
            boolean correct,
            BigDecimal earnedScore,
            BigDecimal maxScore,
            String evaluationFeedback,
            Instant submittedAt
    ) {}

    public record AttemptDetailResponse(
            Long attemptId,
            Long roleId,
            String roleTitle,
            int attemptNumber,
            AttemptStatus status,
            Instant startedAt,
            Instant completedAt,
            List<QuestionView> questions,
            List<SubmissionSummary> submissions
    ) {}

    public record SubmitAnswerRequest(
            @NotNull Long questionId,
            @NotBlank String submittedAnswer
    ) {}

    public record SubmitAnswerResponse(
            Long attemptId,
            Long questionId,
            boolean correct,
            BigDecimal earnedScore,
            BigDecimal maxScore,
            String feedback
    ) {}

    public record GenerateAssessmentRequest(
            String difficulty,
            Integer tasksPerSkill,
            Boolean regenerateMissingOnly
    ) {}

    public record SkillQuestionSummary(
            Long skillId,
            String skillCode,
            String skillName,
            String category,
            int existingCount,
            int requiredCount,
            boolean ready,
            List<QuestionType> taskTypes
    ) {}

    public record AssessmentStatusResponse(
            Long roleId,
            String roleCode,
            String roleTitle,
            boolean ready,
            int totalQuestions,
            int requiredQuestions,
            int missingQuestions,
            List<SkillQuestionSummary> skills,
            String statusMessage,
            String generationSource,
            String aiProvider,
            String aiModel
    ) {}
}
