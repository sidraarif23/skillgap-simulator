package com.skillgap.model;

import com.skillgap.model.enums.SkillImportance;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Maps a JobRole to its required Skills along with weight, importance, rationale, and Demonstrated threshold.
 */
@Entity
@Table(name = "role_skills")
public class RoleSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private JobRole role;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "weight_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightPercent = BigDecimal.valueOf(25.00);

    @Column(name = "demonstrated_threshold", nullable = false, precision = 5, scale = 2)
    private BigDecimal demonstratedThreshold = BigDecimal.valueOf(75.00);

    @Column(name = "min_questions", nullable = false)
    private int minQuestions = 2;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SkillImportance importance = SkillImportance.HIGH;

    @Column(columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "priority_order", nullable = false)
    private int priorityOrder = 1;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public JobRole getRole() { return role; }
    public void setRole(JobRole role) { this.role = role; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public BigDecimal getWeightPercent() { return weightPercent; }
    public void setWeightPercent(BigDecimal weightPercent) { this.weightPercent = weightPercent; }

    public BigDecimal getDemonstratedThreshold() { return demonstratedThreshold; }
    public void setDemonstratedThreshold(BigDecimal demonstratedThreshold) { this.demonstratedThreshold = demonstratedThreshold; }

    public int getMinQuestions() { return minQuestions; }
    public void setMinQuestions(int minQuestions) { this.minQuestions = minQuestions; }

    public SkillImportance getImportance() { return importance; }
    public void setImportance(SkillImportance importance) { this.importance = importance; }

    public String getRationale() { return rationale; }
    public void setRationale(String rationale) { this.rationale = rationale; }

    public int getPriorityOrder() { return priorityOrder; }
    public void setPriorityOrder(int priorityOrder) { this.priorityOrder = priorityOrder; }
}
