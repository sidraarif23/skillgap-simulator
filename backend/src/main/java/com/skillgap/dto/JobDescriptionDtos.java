package com.skillgap.dto;

import com.skillgap.model.enums.JdRequirementType;
import com.skillgap.model.enums.SkillMatchStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class JobDescriptionDtos {

    private JobDescriptionDtos() {}

    public record AnalyzeJobDescriptionRequest(
            @NotBlank(message = "Please paste a job description to analyze.")
            @Size(min = 20, max = 20000, message = "Job description must be between 20 and 20,000 characters.")
            String jobDescription,
            Long targetRoleId
    ) {}

    public record SkillComparisonDto(
            Long id,
            String skillName,
            JdRequirementType requirementType,
            Long matchedSkillId,
            String matchedSkillCode,
            String matchedSkillName,
            SkillMatchStatus matchStatus,
            BigDecimal assessmentScorePercent,
            BigDecimal requirementWeight,
            BigDecimal weightedContribution,
            String evidenceNote
    ) {}

    public record JdRecommendationDto(
            String skillName,
            String priority,
            SkillMatchStatus currentStatus,
            String actionTitle,
            String rationale
    ) {}

    public record RoadmapModificationSuggestionDto(
            String actionType,
            String skillName,
            String suggestedPriority,
            String reason
    ) {}

    public record JobAnalysisSummaryDto(
            Long id,
            String jobTitle,
            String companyName,
            String experienceExpectations,
            BigDecimal jobReadinessScore,
            BigDecimal generalReadinessScore,
            BigDecimal requirementCoveragePercent,
            String analysisSource,
            Instant createdAt
    ) {}

    public record JobDescriptionAnalysisResponse(
            Long id,
            Long targetRoleId,
            String targetRoleTitle,
            String jobTitle,
            String companyName,
            String experienceExpectations,
            String originalDescription,
            List<String> requiredSkills,
            List<String> preferredSkills,
            List<String> toolsAndTechnologies,
            List<String> responsibilities,
            BigDecimal jobReadinessScore,
            String jobReadinessLabel,
            BigDecimal generalReadinessScore,
            String generalReadinessLabel,
            String generalReadinessRoleTitle,
            BigDecimal requirementCoveragePercent,
            int totalRequirements,
            int demonstratedCount,
            int needsImprovementCount,
            int untestedCount,
            int notYetEvaluatedCount,
            String calculationFormula,
            String calculationBreakdown,
            List<String> matchingDemonstratedSkills,
            List<String> weakSkills,
            List<String> missingSkills,
            List<SkillComparisonDto> comparisons,
            List<JdRecommendationDto> priorityRecommendations,
            List<RoadmapModificationSuggestionDto> suggestedRoadmapModifications,
            String analysisSource,
            Instant createdAt
    ) {}
}
