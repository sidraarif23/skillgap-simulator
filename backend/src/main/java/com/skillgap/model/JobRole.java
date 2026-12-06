package com.skillgap.model;

import com.skillgap.model.enums.RoleSourceType;
import com.skillgap.model.enums.RoleVisibility;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Target career role (either seeded predefined or user-created custom role).
 */
@Entity
@Table(name = "job_roles")
public class JobRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String code;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(name = "normalized_title", nullable = false, length = 120)
    private String normalizedTitle;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 60)
    private String category = "Software Engineering";

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private RoleSourceType sourceType = RoleSourceType.PREDEFINED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoleVisibility visibility = RoleVisibility.PUBLIC;

    @Column(name = "is_popular", nullable = false)
    private boolean popular = false;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdByUser;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getNormalizedTitle() { return normalizedTitle; }
    public void setNormalizedTitle(String normalizedTitle) { this.normalizedTitle = normalizedTitle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public RoleSourceType getSourceType() { return sourceType; }
    public void setSourceType(RoleSourceType sourceType) { this.sourceType = sourceType; }

    public RoleVisibility getVisibility() { return visibility; }
    public void setVisibility(RoleVisibility visibility) { this.visibility = visibility; }

    public boolean isPopular() { return popular; }
    public void setPopular(boolean popular) { this.popular = popular; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public User getCreatedByUser() { return createdByUser; }
    public void setCreatedByUser(User createdByUser) { this.createdByUser = createdByUser; }

    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
