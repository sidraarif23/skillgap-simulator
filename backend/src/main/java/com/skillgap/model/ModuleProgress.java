package com.skillgap.model;

import com.skillgap.model.enums.ModuleStatus;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Tracks server-validated user progress and satisfied completion criteria per RoadmapModule.
 */
@Entity
@Table(name = "module_progress",
        uniqueConstraints = @UniqueConstraint(name = "uq_module_user_progress", columnNames = {"module_id", "user_id"}))
public class ModuleProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private RoadmapModule module;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ModuleStatus status = ModuleStatus.NOT_STARTED;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_criteria_json", nullable = false, columnDefinition = "TEXT")
    private String completedCriteriaJson = "[]";

    @Column(name = "studied_resource_ids_json", nullable = false, columnDefinition = "TEXT")
    private String studiedResourceIdsJson = "[]";

    @Column(name = "time_spent_seconds", nullable = false)
    private int timeSpentSeconds = 0;

    @Column(name = "assignment_notes", columnDefinition = "TEXT")
    private String assignmentNotes;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public RoadmapModule getModule() { return module; }
    public void setModule(RoadmapModule module) { this.module = module; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public ModuleStatus getStatus() { return status; }
    public void setStatus(ModuleStatus status) { this.status = status; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public String getCompletedCriteriaJson() { return completedCriteriaJson; }
    public void setCompletedCriteriaJson(String completedCriteriaJson) { this.completedCriteriaJson = completedCriteriaJson; }

    public String getStudiedResourceIdsJson() { return studiedResourceIdsJson; }
    public void setStudiedResourceIdsJson(String studiedResourceIdsJson) { this.studiedResourceIdsJson = studiedResourceIdsJson; }

    public int getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(int timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }

    public String getAssignmentNotes() { return assignmentNotes; }
    public void setAssignmentNotes(String assignmentNotes) { this.assignmentNotes = assignmentNotes; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
