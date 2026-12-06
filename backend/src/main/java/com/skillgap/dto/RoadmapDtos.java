package com.skillgap.dto;

import com.skillgap.model.enums.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class RoadmapDtos {

    private RoadmapDtos() {}

    public record GenerateRoadmapRequest(
            Long roleId,
            Long attemptId
    ) {}

    public record UpdateModuleChecklistRequest(
            List<String> completedCriteriaKeys,
            @Size(max = 2000)
            String assignmentNotes
    ) {}

    public record CompleteModuleRequest(
            @Size(max = 2000)
            String assignmentNotes
    ) {}

    public record MarkResourceStudiedRequest(
            boolean studied,
            @Min(0) @Max(3600)
            Integer timeSpentSeconds
    ) {}

    public record SubmitExerciseRequest(
            @NotBlank(message = "Answer cannot be empty.")
            String submittedAnswer,
            @Min(0) @Max(3600)
            Integer timeSpentSeconds
    ) {}

    public record SubmitMiniProjectRequest(
            @NotBlank(message = "Project submission cannot be empty.")
            @Size(max = 8000)
            String submissionText,
            @Size(max = 500)
            String artifactUrl,
            @Min(0) @Max(3600)
            Integer timeSpentSeconds
    ) {}

    public record TrackTimeRequest(
            @Min(1) @Max(1800)
            int deltaSeconds
    ) {}

    public record LearningResourceDto(
            Long id,
            String title,
            ResourceType resourceType,
            String provider,
            String url,
            boolean urlVerified,
            String description,
            String contentBody,
            int estimatedMinutes,
            boolean studied
    ) {}

    public record InteractiveExerciseDto(
            Long id,
            int exerciseOrder,
            String title,
            String prompt,
            String instructions,
            String hints,
            QuestionType questionType,
            Difficulty difficulty,
            String difficultyLabel,
            String starterCode,
            BigDecimal maxScore,
            List<AssessmentDtos.OptionItem> options,
            boolean attempted,
            boolean passed,
            BigDecimal earnedScore,
            String submittedAnswer,
            String evaluationFeedback,
            int attemptCount,
            int timeSpentSeconds,
            Instant submittedAt
    ) {}

    public record MiniProjectDto(
            Long id,
            String title,
            String problemStatement,
            List<String> requirements,
            List<String> expectedDeliverables,
            List<String> evaluationCriteriaLabels,
            String hints,
            BigDecimal maxScore,
            MiniProjectStatus status,
            String submissionText,
            String artifactUrl,
            BigDecimal earnedScore,
            boolean passed,
            String evaluationFeedback,
            int timeSpentSeconds,
            Instant submittedAt
    ) {}

    public record PracticeExerciseItem(
            Long questionId,
            String title,
            String description,
            String taskType
    ) {}

    public record CompletionCriterionDto(
            String key,
            String label,
            String type,
            boolean satisfied
    ) {}

    public record RoadmapModuleDto(
            Long id,
            Long skillId,
            String skillCode,
            String skillName,
            int moduleOrder,
            String title,
            ModulePriority priority,
            ProficiencyStatus proficiencyStatus,
            BigDecimal skillScorePercent,
            int attemptedTasksCount,
            int skippedTasksCount,
            Difficulty difficulty,
            String difficultyLabel,
            int estimatedMinutes,
            List<String> prerequisiteSkillCodes,
            List<String> prerequisiteSkillNames,
            boolean prerequisitesSatisfied,
            String prerequisitesSummary,
            List<String> learningObjectives,
            List<String> learningTopics,
            List<LearningResourceDto> resources,
            List<InteractiveExerciseDto> interactiveExercises,
            MiniProjectDto miniProject,
            List<PracticeExerciseItem> practiceExercises,
            String practicalAssignment,
            List<CompletionCriterionDto> completionCriteria,
            ModuleStatus status,
            Instant startedAt,
            int timeSpentSeconds,
            int completedExercisesCount,
            int totalExercisesCount,
            BigDecimal averageExerciseScorePercent,
            List<String> completedCriteriaKeys,
            String assignmentNotes,
            boolean canMarkCompleted,
            Instant completedAt,
            BigDecimal previousScorePercent,
            ProficiencyStatus previousProficiencyStatus,
            String adaptationAction,
            String adaptationReason
    ) {}

    public record SkillRoadmapProgressDto(
            Long skillId,
            String skillCode,
            String skillName,
            ProficiencyStatus proficiencyStatus,
            ModulePriority priority,
            BigDecimal scorePercent,
            BigDecimal thresholdPercent,
            BigDecimal weightPercent,
            SkillImportance importance,
            int attemptedTasks,
            int totalTasks,
            int skippedTasks,
            String trendNote,
            int completedModules,
            int totalModules,
            int progressPercent,
            int estimatedMinutes
    ) {}

    public record RoadmapHistorySummaryDto(
            Long id,
            Long roleId,
            String roleTitle,
            Long attemptId,
            int attemptNumber,
            int versionNumber,
            String title,
            boolean current,
            int totalModules,
            int completedModules,
            int progressPercent,
            int totalEstimatedMinutes,
            String generationSource,
            Instant createdAt
    ) {}

    public record LearningRoadmapResponse(
            Long id,
            Long roleId,
            String roleCode,
            String roleTitle,
            Long attemptId,
            int attemptNumber,
            BigDecimal attemptOverallScore,
            int versionNumber,
            String title,
            String summary,
            String generationSource,
            String aiProvider,
            String aiModel,
            boolean current,
            int totalModules,
            int startedModules,
            int completedModules,
            int inProgressModules,
            int overallProgressPercent,
            int completedExercisesCount,
            int totalExercisesCount,
            int submittedProjectsCount,
            int totalProjectsCount,
            BigDecimal averagePracticeScorePercent,
            int totalTimeSpentSeconds,
            int totalEstimatedMinutes,
            int remainingEstimatedMinutes,
            int highPriorityCount,
            int mediumPriorityCount,
            int lowPriorityCount,
            Instant createdAt,
            List<SkillRoadmapProgressDto> skillProgress,
            List<RoadmapModuleDto> modules,
            List<RoadmapHistorySummaryDto> history,
            List<String> adaptationChanges
    ) {}
}
