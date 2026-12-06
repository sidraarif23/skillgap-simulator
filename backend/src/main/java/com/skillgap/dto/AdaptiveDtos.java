package com.skillgap.dto;

import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.ModulePriority;
import com.skillgap.model.enums.ProficiencyStatus;

import java.math.BigDecimal;
import java.util.List;

public final class AdaptiveDtos {

    private AdaptiveDtos() {}

    public record AdaptRoadmapRequest(
            Long roleId,
            Boolean force
    ) {}

    public record SkillAdaptationStatusDto(
            Long skillId,
            String skillCode,
            String skillName,
            BigDecimal previousScorePercent,
            BigDecimal currentScorePercent,
            BigDecimal scoreDelta,
            BigDecimal demonstratedThreshold,
            ProficiencyStatus previousStatus,
            ProficiencyStatus currentStatus,
            ModulePriority targetPriority,
            Difficulty targetDifficulty,
            String targetDifficultyLabel,
            boolean newlyDemonstrated,
            boolean newlyAssessed,
            boolean improved,
            boolean persistentWeakness,
            boolean regressed,
            boolean practiceReadyForReassessment,
            int practicePassedCount,
            int practiceTotalCount,
            BigDecimal practiceScorePercent,
            boolean miniProjectPassed,
            boolean moduleCompleted,
            String adaptationAction,
            String changeReason
    ) {}

    public record AdaptiveRoadmapResultDto(
            boolean adapted,
            boolean adaptationNeeded,
            String reason,
            RoadmapDtos.LearningRoadmapResponse roadmap,
            List<SkillAdaptationStatusDto> skillEvaluations
    ) {}

    public record AdaptiveProgressDashboardDto(
            Long roleId,
            String roleTitle,
            Long currentAttemptId,
            int currentAttemptNumber,
            BigDecimal currentOverallScore,
            BigDecimal previousOverallScore,
            BigDecimal overallScoreDelta,
            String readinessLabel,
            String previousReadinessLabel,
            Long currentRoadmapId,
            int currentRoadmapVersion,
            boolean adaptationNeeded,
            String adaptationSummary,
            int completedRoadmapModules,
            int totalRoadmapModules,
            int remainingRoadmapModules,
            int remainingExercises,
            int remainingMiniProjects,
            int remainingEstimatedMinutes,
            int totalCompletedModulesAcrossHistory,
            List<String> newlyDemonstratedSkills,
            List<String> improvedSkills,
            List<String> persistentWeaknesses,
            List<String> newlyAssessedSkills,
            List<String> regressedSkills,
            List<String> skillsReadyForReassessment,
            List<SkillAdaptationStatusDto> skills
    ) {}
}
