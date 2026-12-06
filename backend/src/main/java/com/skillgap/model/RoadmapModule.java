package com.skillgap.model;

import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.ModulePriority;
import com.skillgap.model.enums.ProficiencyStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Dependency-ordered, skill-linked learning module inside a LearningRoadmap.
 */
@Entity
@Table(name = "roadmap_modules")
public class RoadmapModule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roadmap_id", nullable = false)
    private LearningRoadmap roadmap;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "module_order", nullable = false)
    private int moduleOrder = 1;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModulePriority priority = ModulePriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency_status", nullable = false, length = 30)
    private ProficiencyStatus proficiencyStatus = ProficiencyStatus.UNTESTED;

    @Column(name = "skill_score_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal skillScorePercent = BigDecimal.ZERO;

    @Column(name = "attempted_tasks_count", nullable = false)
    private int attemptedTasksCount = 0;

    @Column(name = "skipped_tasks_count", nullable = false)
    private int skippedTasksCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty = Difficulty.INTERMEDIATE;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes = 60;

    @Column(name = "prerequisite_skill_codes_json", nullable = false, columnDefinition = "TEXT")
    private String prerequisiteSkillCodesJson = "[]";

    @Column(name = "prerequisites_summary", columnDefinition = "TEXT")
    private String prerequisitesSummary;

    @Column(name = "learning_objectives_json", nullable = false, columnDefinition = "TEXT")
    private String learningObjectivesJson = "[]";

    @Column(name = "learning_topics_json", nullable = false, columnDefinition = "TEXT")
    private String learningTopicsJson = "[]";

    @Column(name = "practice_exercises_json", nullable = false, columnDefinition = "TEXT")
    private String practiceExercisesJson = "[]";

    @Column(name = "practical_assignment", nullable = false, columnDefinition = "TEXT")
    private String practicalAssignment;

    @Column(name = "completion_criteria_json", nullable = false, columnDefinition = "TEXT")
    private String completionCriteriaJson = "[]";

    @Column(name = "previous_score_percent", precision = 5, scale = 2)
    private BigDecimal previousScorePercent;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_proficiency_status", length = 30)
    private ProficiencyStatus previousProficiencyStatus;

    @Column(name = "adaptation_action", length = 40)
    private String adaptationAction;

    @Column(name = "adaptation_reason", columnDefinition = "TEXT")
    private String adaptationReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LearningRoadmap getRoadmap() { return roadmap; }
    public void setRoadmap(LearningRoadmap roadmap) { this.roadmap = roadmap; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public int getModuleOrder() { return moduleOrder; }
    public void setModuleOrder(int moduleOrder) { this.moduleOrder = moduleOrder; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public ModulePriority getPriority() { return priority; }
    public void setPriority(ModulePriority priority) { this.priority = priority; }

    public ProficiencyStatus getProficiencyStatus() { return proficiencyStatus; }
    public void setProficiencyStatus(ProficiencyStatus proficiencyStatus) { this.proficiencyStatus = proficiencyStatus; }

    public BigDecimal getSkillScorePercent() { return skillScorePercent; }
    public void setSkillScorePercent(BigDecimal skillScorePercent) { this.skillScorePercent = skillScorePercent; }

    public int getAttemptedTasksCount() { return attemptedTasksCount; }
    public void setAttemptedTasksCount(int attemptedTasksCount) { this.attemptedTasksCount = attemptedTasksCount; }

    public int getSkippedTasksCount() { return skippedTasksCount; }
    public void setSkippedTasksCount(int skippedTasksCount) { this.skippedTasksCount = skippedTasksCount; }

    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; }

    public int getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(int estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }

    public String getPrerequisiteSkillCodesJson() { return prerequisiteSkillCodesJson; }
    public void setPrerequisiteSkillCodesJson(String prerequisiteSkillCodesJson) { this.prerequisiteSkillCodesJson = prerequisiteSkillCodesJson; }

    public String getPrerequisitesSummary() { return prerequisitesSummary; }
    public void setPrerequisitesSummary(String prerequisitesSummary) { this.prerequisitesSummary = prerequisitesSummary; }

    public String getLearningObjectivesJson() { return learningObjectivesJson; }
    public void setLearningObjectivesJson(String learningObjectivesJson) { this.learningObjectivesJson = learningObjectivesJson; }

    public String getLearningTopicsJson() { return learningTopicsJson; }
    public void setLearningTopicsJson(String learningTopicsJson) { this.learningTopicsJson = learningTopicsJson; }

    public String getPracticeExercisesJson() { return practiceExercisesJson; }
    public void setPracticeExercisesJson(String practiceExercisesJson) { this.practiceExercisesJson = practiceExercisesJson; }

    public String getPracticalAssignment() { return practicalAssignment; }
    public void setPracticalAssignment(String practicalAssignment) { this.practicalAssignment = practicalAssignment; }

    public String getCompletionCriteriaJson() { return completionCriteriaJson; }
    public void setCompletionCriteriaJson(String completionCriteriaJson) { this.completionCriteriaJson = completionCriteriaJson; }

    public BigDecimal getPreviousScorePercent() { return previousScorePercent; }
    public void setPreviousScorePercent(BigDecimal previousScorePercent) { this.previousScorePercent = previousScorePercent; }

    public ProficiencyStatus getPreviousProficiencyStatus() { return previousProficiencyStatus; }
    public void setPreviousProficiencyStatus(ProficiencyStatus previousProficiencyStatus) { this.previousProficiencyStatus = previousProficiencyStatus; }

    public String getAdaptationAction() { return adaptationAction; }
    public void setAdaptationAction(String adaptationAction) { this.adaptationAction = adaptationAction; }

    public String getAdaptationReason() { return adaptationReason; }
    public void setAdaptationReason(String adaptationReason) { this.adaptationReason = adaptationReason; }
}
