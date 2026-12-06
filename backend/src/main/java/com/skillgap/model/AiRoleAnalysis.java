package com.skillgap.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Caches validated AI role-analysis payloads in PostgreSQL to avoid redundant LLM calls.
 */
@Entity
@Table(name = "ai_role_analyses")
public class AiRoleAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cache_key", nullable = false, unique = true, length = 64)
    private String cacheKey;

    @Column(name = "normalized_role_name", nullable = false, length = 120)
    private String normalizedRoleName;

    @Column(name = "provider_name", nullable = false, length = 40)
    private String providerName;

    @Column(name = "model_name", nullable = false, length = 80)
    private String modelName;

    @Column(name = "validated_payload_json", nullable = false, columnDefinition = "TEXT")
    private String validatedPayloadJson;

    @Column(nullable = false, length = 20)
    private String status = "SUCCESS";

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdByUser;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCacheKey() { return cacheKey; }
    public void setCacheKey(String cacheKey) { this.cacheKey = cacheKey; }

    public String getNormalizedRoleName() { return normalizedRoleName; }
    public void setNormalizedRoleName(String normalizedRoleName) { this.normalizedRoleName = normalizedRoleName; }

    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public String getValidatedPayloadJson() { return validatedPayloadJson; }
    public void setValidatedPayloadJson(String validatedPayloadJson) { this.validatedPayloadJson = validatedPayloadJson; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }

    public User getCreatedByUser() { return createdByUser; }
    public void setCreatedByUser(User createdByUser) { this.createdByUser = createdByUser; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
