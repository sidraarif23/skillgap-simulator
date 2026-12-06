package com.skillgap.dto;

import com.skillgap.model.enums.GoalStatus;
import com.skillgap.model.enums.RoleSourceType;
import com.skillgap.model.enums.RoleVisibility;
import com.skillgap.model.enums.SkillCategory;
import com.skillgap.model.enums.SkillImportance;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class RoleDtos {

    private RoleDtos() {}

    public record JobRoleDto(
            Long id,
            String code,
            String title,
            String normalizedTitle,
            String description,
            String category,
            RoleSourceType sourceType,
            RoleVisibility visibility,
            boolean popular,
            boolean active,
            boolean ownedByCurrentUser,
            String metadataJson
    ) {}

    public record SkillCatalogDto(
            Long id,
            String code,
            String name,
            String description,
            SkillCategory category
    ) {}

    public record RoleSkillDto(
            Long skillId,
            String skillCode,
            String skillName,
            String skillDescription,
            SkillCategory category,
            BigDecimal weightPercent,
            BigDecimal demonstratedThreshold,
            int minQuestions,
            SkillImportance importance,
            String rationale,
            int priorityOrder,
            int assessmentQuestionCount,
            int practiceQuestionCount
    ) {}

    public record RoleSkillMapDto(
            JobRoleDto role,
            List<RoleSkillDto> skills,
            int totalAssessmentQuestions
    ) {}

    public record AnalyzedSkillItem(
            @NotBlank(message = "Skill name is required.")
            @Size(min = 2, max = 120)
            String name,
            @NotNull(message = "Skill category is required.")
            SkillCategory category,
            @NotBlank(message = "Skill description is required.")
            @Size(max = 600)
            String description,
            @NotNull(message = "Skill weight is required.")
            @DecimalMin(value = "0.01", message = "Skill weight must be positive.")
            BigDecimal weight,
            @NotNull(message = "Skill importance is required.")
            SkillImportance importance,
            @Size(max = 600)
            String whyItMatters
    ) {}

    public record AnalyzeRoleRequest(
            @NotBlank(message = "Role name is required.")
            @Size(min = 2, max = 120, message = "Role name must be between 2 and 120 characters.")
            String roleName,
            @Size(max = 60)
            String targetLevel,
            @Size(max = 1000)
            String additionalContext,
            Boolean forceRefresh
    ) {}

    public record RoleAnalysisResponse(
            String roleName,
            String normalizedRoleName,
            String description,
            String category,
            String targetLevel,
            String analysisSource,
            boolean fromCache,
            boolean alreadyPersisted,
            Long existingRoleId,
            String notice,
            List<AnalyzedSkillItem> skills
    ) {}

    public record CreateCustomRoleRequest(
            @NotBlank(message = "Role name is required.")
            @Size(min = 2, max = 120, message = "Role name must be between 2 and 120 characters.")
            String title,
            @Size(max = 1000, message = "Description cannot exceed 1000 characters.")
            String description,
            @Size(max = 60, message = "Category cannot exceed 60 characters.")
            String category,
            @Size(max = 60, message = "Target level cannot exceed 60 characters.")
            String targetLevel,
            List<Long> skillIds,
            @Valid
            List<AnalyzedSkillItem> analyzedSkills,
            String analysisSource,
            Boolean selectAsGoal
    ) {
        public CreateCustomRoleRequest(
                String title,
                String description,
                String category,
                String targetLevel,
                List<Long> skillIds,
                Boolean selectAsGoal) {
            this(title, description, category, targetLevel, skillIds, null, null, selectAsGoal);
        }
    }

    public record SelectGoalRequest(
            @NotNull(message = "roleId is required.")
            Long roleId,
            Boolean setAsPrimary,
            @Size(max = 500)
            String notes
    ) {}

    public record UserRoleGoalDto(
            Long goalId,
            Long roleId,
            String roleCode,
            String roleTitle,
            String roleDescription,
            String category,
            RoleSourceType sourceType,
            RoleVisibility visibility,
            GoalStatus status,
            boolean primary,
            String notes,
            Instant selectedAt,
            Instant lastAssessedAt,
            int attemptCount,
            BigDecimal latestOverallScore,
            String latestReadinessLabel,
            int availableAssessmentQuestions
    ) {}
}
