package com.sanrats.tabepm.entity;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Customization entity representing a customization service
 * that can be bound to extension points for specific tenants.
 */
@Entity
@Table(name = "customizations", schema = "tabepm")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customization {

    @Id
    @Column(name = "customization_id", length = 100)
    private String customizationId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "service_endpoint", nullable = false, length = 500)
    private String serviceEndpoint;

    @Column(name = "health_check_endpoint", length = 500)
    private String healthCheckEndpoint;

    @Type(JsonType.class)
    @Column(name = "supported_extension_points", columnDefinition = "text[]")
    private List<String> supportedExtensionPoints;

    @Column(name = "version", length = 20)
    @Builder.Default
    private String version = "1.0.0";

    @Column(name = "status", length = 20)
    @Builder.Default
    private String status = "ACTIVE";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_tenant_id", referencedColumnName = "tenant_id")
    private Tenant ownerTenant;

    @Column(name = "owner_tenant_id", insertable = false, updatable = false)
    private String ownerTenantId;

    @Column(name = "timeout_ms")
    @Builder.Default
    private Integer timeoutMs = 5000;

    @Column(name = "retry_count")
    @Builder.Default
    private Integer retryCount = 1;

    @Type(JsonType.class)
    @Column(name = "config", columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> config = new HashMap<>();

    @Type(JsonType.class)
    @Column(name = "ui_hints", columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> uiHints = new HashMap<>();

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
     * Check if customization is active.
     */
    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    /**
     * Check if customization supports the given extension point.
     */
    public boolean supportsExtensionPoint(String extensionPointKey) {
        return supportedExtensionPoints != null && 
               supportedExtensionPoints.contains(extensionPointKey);
    }

    /**
     * Valid status values.
     */
    public enum Status {
        PENDING, ACTIVE, DEPRECATED, DISABLED
    }
}
