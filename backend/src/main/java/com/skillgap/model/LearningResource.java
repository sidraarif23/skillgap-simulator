package com.skillgap.model;

import com.skillgap.model.enums.ResourceType;
import jakarta.persistence.*;

/**
 * Curated study resource associated with a specific RoadmapModule.
 */
@Entity
@Table(name = "learning_resources")
public class LearningResource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private RoadmapModule module;

    @Column(nullable = false, length = 180)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 30)
    private ResourceType resourceType = ResourceType.DOCUMENTATION;

    @Column(length = 80)
    private String provider;

    @Column(length = 500)
    private String url;

    @Column(name = "url_verified", nullable = false)
    private boolean urlVerified = false;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "content_body", columnDefinition = "TEXT")
    private String contentBody;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes = 20;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public RoadmapModule getModule() { return module; }
    public void setModule(RoadmapModule module) { this.module = module; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public ResourceType getResourceType() { return resourceType; }
    public void setResourceType(ResourceType resourceType) { this.resourceType = resourceType; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public boolean isUrlVerified() { return urlVerified; }
    public void setUrlVerified(boolean urlVerified) { this.urlVerified = urlVerified; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getContentBody() { return contentBody; }
    public void setContentBody(String contentBody) { this.contentBody = contentBody; }

    public int getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(int estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }
}
