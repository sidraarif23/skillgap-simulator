package com.skillgap.model;

import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionSourceType;
import com.skillgap.model.enums.QuestionType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Assessment or targeted practice task linked to a specific Skill (and optionally scoped to a JobRole).
 */
@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private JobRole role;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "normalized_title", length = 180)
    private String normalizedTitle;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(columnDefinition = "TEXT")
    private String instructions;

    @Column(columnDefinition = "TEXT")
    private String hints;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 30)
    private QuestionType questionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty = Difficulty.EASY;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private QuestionSourceType sourceType = QuestionSourceType.SEEDED;

    @Column(name = "starter_code", columnDefinition = "TEXT")
    private String starterCode;

    @Column(name = "evaluation_config_json", nullable = false, columnDefinition = "TEXT")
    private String evaluationConfigJson;

    @Column(name = "max_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxScore = BigDecimal.valueOf(10.00);

    @Column(name = "is_practice_only", nullable = false)
    private boolean practiceOnly = false;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public JobRole getRole() { return role; }
    public void setRole(JobRole role) { this.role = role; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getNormalizedTitle() { return normalizedTitle; }
    public void setNormalizedTitle(String normalizedTitle) { this.normalizedTitle = normalizedTitle; }

    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    public String getHints() { return hints; }
    public void setHints(String hints) { this.hints = hints; }

    public QuestionType getQuestionType() { return questionType; }
    public void setQuestionType(QuestionType questionType) { this.questionType = questionType; }

    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; }

    public QuestionSourceType getSourceType() { return sourceType; }
    public void setSourceType(QuestionSourceType sourceType) { this.sourceType = sourceType; }

    public String getStarterCode() { return starterCode; }
    public void setStarterCode(String starterCode) { this.starterCode = starterCode; }

    public String getEvaluationConfigJson() { return evaluationConfigJson; }
    public void setEvaluationConfigJson(String evaluationConfigJson) { this.evaluationConfigJson = evaluationConfigJson; }

    public BigDecimal getMaxScore() { return maxScore; }
    public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }

    public boolean isPracticeOnly() { return practiceOnly; }
    public void setPracticeOnly(boolean practiceOnly) { this.practiceOnly = practiceOnly; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
