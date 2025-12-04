package com.sanrats.tabepm.entity;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * AuditLog entity for tracking all changes to TABEPM entities.
 * Used for compliance, debugging, and change history.
 */
@Entity
@Table(name = "audit_log", schema = "tabepm")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_type", nullable = false, length = 50)
    private String entityType;

    @Column(name = "entity_id", nullable = false, length = 100)
    private String entityId;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Type(JsonType.class)
    @Column(name = "old_value", columnDefinition = "jsonb")
    private Map<String, Object> oldValue;

    @Type(JsonType.class)
    @Column(name = "new_value", columnDefinition = "jsonb")
    private Map<String, Object> newValue;

    @Column(name = "performed_by", length = 100)
    private String performedBy;

    @Column(name = "performed_at")
    private LocalDateTime performedAt;

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    @PrePersist
    protected void onCreate() {
        performedAt = LocalDateTime.now();
    }

    /**
     * Entity types that can be audited.
     */
    public enum EntityType {
        TENANT, EXTENSION_POINT, CUSTOMIZATION, BINDING, USER
    }

    /**
     * Actions that can be logged.
     */
    public enum Action {
        CREATE, UPDATE, DELETE, BIND, UNBIND, ACTIVATE, DEACTIVATE, LOGIN
    }

    /**
     * Builder helper for creating audit entries.
     */
    public static AuditLog create(EntityType entityType, String entityId, Action action, 
                                   String performedBy) {
        return AuditLog.builder()
                .entityType(entityType.name())
                .entityId(entityId)
                .action(action.name())
                .performedBy(performedBy)
                .performedAt(LocalDateTime.now())
                .build();
    }
}
