package com.skillgap.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Structured hands-on mini-project attached to an important RoadmapModule.
 */
@Entity
@Table(name = "module_mini_projects")
public class ModuleMiniProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false, unique = true)
    private RoadmapModule module;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "problem_statement", nullable = false, columnDefinition = "TEXT")
    private String problemStatement;

    @Column(name = "requirements_json", nullable = false, columnDefinition = "TEXT")
    private String requirementsJson = "[]";

    @Column(name = "expected_deliverables_json", nullable = false, columnDefinition = "TEXT")
    private String expectedDeliverablesJson = "[]";

    @Column(name = "evaluation_criteria_json", nullable = false, columnDefinition = "TEXT")
    private String evaluationCriteriaJson = "[]";

    @Column(columnDefinition = "TEXT")
    private String hints;

    @Column(name = "max_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxScore = BigDecimal.valueOf(20.00);

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public RoadmapModule getModule() { return module; }
    public void setModule(RoadmapModule module) { this.module = module; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getProblemStatement() { return problemStatement; }
    public void setProblemStatement(String problemStatement) { this.problemStatement = problemStatement; }

    public String getRequirementsJson() { return requirementsJson; }
    public void setRequirementsJson(String requirementsJson) { this.requirementsJson = requirementsJson; }

    public String getExpectedDeliverablesJson() { return expectedDeliverablesJson; }
    public void setExpectedDeliverablesJson(String expectedDeliverablesJson) { this.expectedDeliverablesJson = expectedDeliverablesJson; }

    public String getEvaluationCriteriaJson() { return evaluationCriteriaJson; }
    public void setEvaluationCriteriaJson(String evaluationCriteriaJson) { this.evaluationCriteriaJson = evaluationCriteriaJson; }

    public String getHints() { return hints; }
    public void setHints(String hints) { this.hints = hints; }

    public BigDecimal getMaxScore() { return maxScore; }
    public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }
}
