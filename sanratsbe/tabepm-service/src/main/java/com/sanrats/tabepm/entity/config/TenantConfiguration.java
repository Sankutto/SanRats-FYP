package com.sanrats.tabepm.entity.config;

import com.sanrats.tabepm.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing a tenant-specific configuration override.
 * Overrides the default configuration for a specific tenant.
 */
@Entity
@Table(name = "tenant_configurations", schema = "tabepm", uniqueConstraints = @UniqueConstraint(columnNames = {
        "tenant_id", "config_key" }))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 50)
    private String tenantId;

    @Column(name = "config_key", nullable = false, length = 100)
    private String configKey;

    @Column(name = "config_value", nullable = false, columnDefinition = "TEXT")
    private String configValue;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    /**
     * Reference to the tenant (optional - for JPA relationships).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
    private Tenant tenant;

    /**
     * Reference to the configuration default (optional - for JPA relationships).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "config_key", referencedColumnName = "config_key", insertable = false, updatable = false)
    private ConfigurationDefault configurationDefault;

    /**
     * Create a tenant configuration override.
     */
    public static TenantConfiguration create(String tenantId, String configKey, String configValue, String updatedBy) {
        return TenantConfiguration.builder()
                .tenantId(tenantId)
                .configKey(configKey)
                .configValue(configValue)
                .updatedBy(updatedBy)
                .build();
    }

    /**
     * Update the configuration value.
     */
    public void updateValue(String newValue, String updatedBy) {
        this.configValue = newValue;
        this.updatedBy = updatedBy;
    }
}