package com.skillgap.dto;

import com.skillgap.model.enums.ProficiencyStatus;
import com.skillgap.model.enums.QuestionType;
import com.skillgap.model.enums.RecommendationPriority;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {}

    public record SkillEvidenceDto(
            Long skillId,
            String skillCode,
            String skillName,
            int questionsAttempted,
            int questionsTotal,
            BigDecimal earnedScore,
            BigDecimal maxScore,
            BigDecimal percentage,
            BigDecimal demonstratedThreshold,
            ProficiencyStatus proficiencyStatus
    ) {}

    public record QuestionEvidenceDto(
            Long questionId,
            String skillName,
            String title,
            QuestionType questionType,
            boolean attempted,
            boolean correct,
            BigDecimal earnedScore,
            BigDecimal maxScore,
            String submittedAnswer,
            String feedback
    ) {}

    public record RecommendationDto(
            Long id,
            Long skillId,
            String skillName,
            RecommendationPriority priority,
            String reason,
            boolean completed,
            AssessmentDtos.QuestionView practiceQuestion
    ) {}

    public record AttemptReportResponse(
            Long attemptId,
            Long roleId,
            String roleTitle,
            int attemptNumber,
            BigDecimal overallScore,
            String readinessLabel,
            Instant startedAt,
            Instant completedAt,
            List<SkillEvidenceDto> skillProfile,
            List<QuestionEvidenceDto> questionEvidence,
            List<RecommendationDto> recommendations
    ) {}

    public record PracticeSubmitRequest(@NotBlank String submittedAnswer) {}

    public record PracticeSubmitResponse(
            Long recommendationId,
            boolean correct,
            BigDecimal earnedScore,
            BigDecimal maxScore,
            String feedback,
            boolean recommendationCompleted
    ) {}

    public record SkillDeltaDto(
            Long skillId,
            String skillName,
            BigDecimal percentage,
            BigDecimal percentageDelta,
            ProficiencyStatus proficiencyStatus,
            ProficiencyStatus previousStatus
    ) {}

    public record AttemptHistoryItem(
            Long attemptId,
            int attemptNumber,
            String roleTitle,
            BigDecimal overallScore,
            BigDecimal scoreDelta,
            String readinessLabel,
            Instant completedAt,
            List<SkillDeltaDto> skills
    ) {}
}
