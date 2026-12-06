package com.skillgap.model;

import com.skillgap.model.enums.MiniProjectStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Tracks a user's mini-project submission, deterministic rubric score, and completion status.
 */
@Entity
@Table(name = "mini_project_submissions",
        uniqueConstraints = @UniqueConstraint(name = "uq_miniproject_user", columnNames = {"mini_project_id", "user_id"}))
public class MiniProjectSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mini_project_id", nullable = false)
    private ModuleMiniProject miniProject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "submission_text", nullable = false, columnDefinition = "TEXT")
    private String submissionText;

    @Column(name = "artifact_url", length = 500)
    private String artifactUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MiniProjectStatus status = MiniProjectStatus.SUBMITTED;

    @Column(name = "earned_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal earnedScore = BigDecimal.ZERO;

    @Column(name = "max_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxScore = BigDecimal.valueOf(20.00);

    @Column(nullable = false)
    private boolean passed = false;

    @Column(name = "evaluation_feedback", columnDefinition = "TEXT")
    private String evaluationFeedback;

    @Column(name = "time_spent_seconds", nullable = false)
    private int timeSpentSeconds = 0;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ModuleMiniProject getMiniProject() { return miniProject; }
    public void setMiniProject(ModuleMiniProject miniProject) { this.miniProject = miniProject; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getSubmissionText() { return submissionText; }
    public void setSubmissionText(String submissionText) { this.submissionText = submissionText; }

    public String getArtifactUrl() { return artifactUrl; }
    public void setArtifactUrl(String artifactUrl) { this.artifactUrl = artifactUrl; }

    public MiniProjectStatus getStatus() { return status; }
    public void setStatus(MiniProjectStatus status) { this.status = status; }

    public BigDecimal getEarnedScore() { return earnedScore; }
    public void setEarnedScore(BigDecimal earnedScore) { this.earnedScore = earnedScore; }

    public BigDecimal getMaxScore() { return maxScore; }
    public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }

    public boolean isPassed() { return passed; }
    public void setPassed(boolean passed) { this.passed = passed; }

    public String getEvaluationFeedback() { return evaluationFeedback; }
    public void setEvaluationFeedback(String evaluationFeedback) { this.evaluationFeedback = evaluationFeedback; }

    public int getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(int timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }

    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
}
