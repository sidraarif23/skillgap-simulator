package com.skillgap.model;

import com.skillgap.model.enums.ProficiencyStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Aggregated per-skill evidence summary produced when an assessment attempt finishes.
 */
@Entity
@Table(name = "skill_results")
public class SkillResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private AssessmentAttempt attempt;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "questions_attempted", nullable = false)
    private int questionsAttempted = 0;

    @Column(name = "questions_total", nullable = false)
    private int questionsTotal = 0;

    @Column(name = "earned_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal earnedScore = BigDecimal.ZERO;

    @Column(name = "max_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxScore = BigDecimal.ZERO;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percentage = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency_status", nullable = false, length = 30)
    private ProficiencyStatus proficiencyStatus = ProficiencyStatus.UNTESTED;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public AssessmentAttempt getAttempt() { return attempt; }
    public void setAttempt(AssessmentAttempt attempt) { this.attempt = attempt; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public int getQuestionsAttempted() { return questionsAttempted; }
    public void setQuestionsAttempted(int questionsAttempted) { this.questionsAttempted = questionsAttempted; }

    public int getQuestionsTotal() { return questionsTotal; }
    public void setQuestionsTotal(int questionsTotal) { this.questionsTotal = questionsTotal; }

    public BigDecimal getEarnedScore() { return earnedScore; }
    public void setEarnedScore(BigDecimal earnedScore) { this.earnedScore = earnedScore; }

    public BigDecimal getMaxScore() { return maxScore; }
    public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }

    public BigDecimal getPercentage() { return percentage; }
    public void setPercentage(BigDecimal percentage) { this.percentage = percentage; }

    public ProficiencyStatus getProficiencyStatus() { return proficiencyStatus; }
    public void setProficiencyStatus(ProficiencyStatus proficiencyStatus) { this.proficiencyStatus = proficiencyStatus; }
}
