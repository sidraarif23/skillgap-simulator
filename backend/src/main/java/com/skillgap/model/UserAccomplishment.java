package com.skillgap.model;

import com.skillgap.model.enums.AccomplishmentCategory;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Stores user-added verified accomplishments displayed on the Profile timeline.
 */
@Entity
@Table(name = "user_accomplishments")
public class UserAccomplishment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 180)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AccomplishmentCategory category;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "accomplishment_date", nullable = false)
    private LocalDate accomplishmentDate;

    @Column(name = "tags_json", nullable = false, columnDefinition = "TEXT")
    private String tagsJson = "[]";

    @Column(length = 120)
    private String result;

    @Column(name = "external_url", length = 500)
    private String externalUrl;

    @Column(name = "certificate_url", columnDefinition = "TEXT")
    private String certificateUrl;

    @Column(name = "is_highlighted", nullable = false)
    private boolean highlighted = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public AccomplishmentCategory getCategory() { return category; }
    public void setCategory(AccomplishmentCategory category) { this.category = category; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDate getAccomplishmentDate() { return accomplishmentDate; }
    public void setAccomplishmentDate(LocalDate accomplishmentDate) { this.accomplishmentDate = accomplishmentDate; }

    public String getTagsJson() { return tagsJson; }
    public void setTagsJson(String tagsJson) { this.tagsJson = tagsJson; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public String getExternalUrl() { return externalUrl; }
    public void setExternalUrl(String externalUrl) { this.externalUrl = externalUrl; }

    public String getCertificateUrl() { return certificateUrl; }
    public void setCertificateUrl(String certificateUrl) { this.certificateUrl = certificateUrl; }

    public boolean isHighlighted() { return highlighted; }
    public void setHighlighted(boolean highlighted) { this.highlighted = highlighted; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
