package com.sanrats.tabepm.entity;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Tenant entity representing a registered tenant in the system.
 * Each tenant has their own data schema and configuration.
 */
@Entity
@Table(name = "tenants", schema = "tabepm")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tenant {

    @Id
    @Column(name = "tenant_id", length = 50)
    private String tenantId;

    @Column(name = "tenant_name", nullable = false)
    private String tenantName;

    @Column(name = "industry", length = 100)
    private String industry;

    @Column(name = "schema_name", nullable = false, unique = true, length = 100)
    private String schemaName;

    @Column(name = "status", length = 20, nullable = false)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "plan_tier", length = 50)
    @Builder.Default
    private String planTier = "STANDARD";

    /**
     * Unique key identifying the tenant's customization set.
     * Used for session-based caching. Can be versioned (e.g., techcorp-v1,
     * techcorp-v2).
     */
    @Column(name = "customization_key", unique = true, nullable = false, length = 100)
    private String customizationKey;

    @Type(JsonType.class)
    @Column(name = "config", columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> config = new HashMap<>();

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Check if tenant is active.
     */
    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    /**
     * Valid status values.
     */
    public enum Status {
        ACTIVE, INACTIVE, SUSPENDED, PENDING
    }

    /**
     * Valid plan tier values.
     */
    public enum PlanTier {
        BASIC, STANDARD, ENTERPRISE
    }
}