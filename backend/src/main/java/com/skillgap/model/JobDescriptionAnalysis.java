package com.skillgap.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Stores a pasted job description, structured extracted requirements, and evidence-based comparison summary.
 */
@Entity
@Table(name = "job_description_analyses")
public class JobDescriptionAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_role_id")
    private JobRole targetRole;

    @Column(name = "job_title", nullable = false, length = 180)
    private String jobTitle;

    @Column(name = "company_name", length = 140)
    private String companyName;

    @Column(name = "experience_expectations", length = 160)
    private String experienceExpectations;

    @Column(name = "original_description", nullable = false, columnDefinition = "TEXT")
    private String originalDescription;

    @Column(name = "extracted_requirements_json", nullable = false, columnDefinition = "TEXT")
    private String extractedRequirementsJson = "{}";

    @Column(name = "comparison_results_json", nullable = false, columnDefinition = "TEXT")
    private String comparisonResultsJson = "{}";

    @Column(name = "job_readiness_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal jobReadinessScore = BigDecimal.ZERO;

    @Column(name = "general_readiness_score", precision = 5, scale = 2)
    private BigDecimal generalReadinessScore;

    @Column(name = "requirement_coverage_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal requirementCoveragePercent = BigDecimal.ZERO;

    @Column(name = "analysis_source", nullable = false, length = 30)
    private String analysisSource = "DETERMINISTIC";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public JobRole getTargetRole() { return targetRole; }
    public void setTargetRole(JobRole targetRole) { this.targetRole = targetRole; }

    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String jobTitle) { this.jobTitle = jobTitle; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getExperienceExpectations() { return experienceExpectations; }
    public void setExperienceExpectations(String experienceExpectations) { this.experienceExpectations = experienceExpectations; }

    public String getOriginalDescription() { return originalDescription; }
    public void setOriginalDescription(String originalDescription) { this.originalDescription = originalDescription; }

    public String getExtractedRequirementsJson() { return extractedRequirementsJson; }
    public void setExtractedRequirementsJson(String extractedRequirementsJson) { this.extractedRequirementsJson = extractedRequirementsJson; }

    public String getComparisonResultsJson() { return comparisonResultsJson; }
    public void setComparisonResultsJson(String comparisonResultsJson) { this.comparisonResultsJson = comparisonResultsJson; }

    public BigDecimal getJobReadinessScore() { return jobReadinessScore; }
    public void setJobReadinessScore(BigDecimal jobReadinessScore) { this.jobReadinessScore = jobReadinessScore; }

    public BigDecimal getGeneralReadinessScore() { return generalReadinessScore; }
    public void setGeneralReadinessScore(BigDecimal generalReadinessScore) { this.generalReadinessScore = generalReadinessScore; }

    public BigDecimal getRequirementCoveragePercent() { return requirementCoveragePercent; }
    public void setRequirementCoveragePercent(BigDecimal requirementCoveragePercent) { this.requirementCoveragePercent = requirementCoveragePercent; }

    public String getAnalysisSource() { return analysisSource; }
    public void setAnalysisSource(String analysisSource) { this.analysisSource = analysisSource; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
