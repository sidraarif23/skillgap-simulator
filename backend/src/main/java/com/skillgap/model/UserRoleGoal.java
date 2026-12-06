package com.skillgap.model;

import com.skillgap.model.enums.GoalStatus;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Tracks a user's selected or created career goals over time while preserving historical attempts.
 */
@Entity
@Table(name = "user_role_goals",
        uniqueConstraints = @UniqueConstraint(name = "uq_user_role_goal", columnNames = {"user_id", "role_id"}))
public class UserRoleGoal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private JobRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GoalStatus status = GoalStatus.ACTIVE;

    @Column(name = "is_primary", nullable = false)
    private boolean primary = false;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "selected_at", nullable = false, updatable = false)
    private Instant selectedAt = Instant.now();

    @Column(name = "last_assessed_at")
    private Instant lastAssessedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public JobRole getRole() { return role; }
    public void setRole(JobRole role) { this.role = role; }

    public GoalStatus getStatus() { return status; }
    public void setStatus(GoalStatus status) { this.status = status; }

    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Instant getSelectedAt() { return selectedAt; }
    public void setSelectedAt(Instant selectedAt) { this.selectedAt = selectedAt; }

    public Instant getLastAssessedAt() { return lastAssessedAt; }
    public void setLastAssessedAt(Instant lastAssessedAt) { this.lastAssessedAt = lastAssessedAt; }
}
