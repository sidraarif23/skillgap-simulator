package com.skillgap.model;

import com.skillgap.model.enums.RecommendationPriority;
import jakarta.persistence.*;

/**
 * Targeted practice recommendation generated from a student's skill gaps.
 */
@Entity
@Table(name = "attempt_recommendations")
public class AttemptRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private AssessmentAttempt attempt;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "recommended_question_id")
    private Question recommendedQuestion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecommendationPriority priority = RecommendationPriority.MEDIUM;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "is_completed", nullable = false)
    private boolean completed = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public AssessmentAttempt getAttempt() { return attempt; }
    public void setAttempt(AssessmentAttempt attempt) { this.attempt = attempt; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public Question getRecommendedQuestion() { return recommendedQuestion; }
    public void setRecommendedQuestion(Question recommendedQuestion) { this.recommendedQuestion = recommendedQuestion; }

    public RecommendationPriority getPriority() { return priority; }
    public void setPriority(RecommendationPriority priority) { this.priority = priority; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
}
