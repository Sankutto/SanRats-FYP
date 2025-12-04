package com.sanrats.tabepm.entity;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * ExtensionBinding entity representing the mapping between
 * a tenant, an extension point, and a customization.
 * 
 * This is the core table that determines which customization
 * runs for which tenant at which extension point.
 */
@Entity
@Table(name = "extension_bindings", schema = "tabepm",
       uniqueConstraints = @UniqueConstraint(
           name = "uq_tenant_extension_point",
           columnNames = {"tenant_id", "extension_point_key"}
       ))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExtensionBinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "tenant_id", insertable = false, updatable = false)
    private String tenantId;

    @Column(name = "extension_point_key", nullable = false, length = 100)
    private String extensionPointKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customization_id", nullable = false)
    private Customization customization;

    @Column(name = "customization_id", insertable = false, updatable = false)
    private String customizationId;

    @Column(name = "priority")
    @Builder.Default
    private Integer priority = 0;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "fallback_policy", length = 50)
    @Builder.Default
    private String fallbackPolicy = "USE_DEFAULT";

    @Column(name = "timeout_override_ms")
    private Integer timeoutOverrideMs;

    @Type(JsonType.class)
    @Column(name = "conditions", columnDefinition = "jsonb")
    private Map<String, Object> conditions;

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
     * Get effective timeout (override or customization default).
     */
    public int getEffectiveTimeoutMs() {
        if (timeoutOverrideMs != null) {
            return timeoutOverrideMs;
        }
        return customization != null ? customization.getTimeoutMs() : 5000;
    }

    /**
     * Fallback policy determines what happens when customization fails.
     */
    public enum FallbackPolicy {
        USE_DEFAULT,  // Continue with default logic
        FAIL,         // Return error to client
        RETRY,        // Retry the customization
        SKIP          // Skip the extension point entirely
    }
}
