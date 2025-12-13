package com.sanrats.tabepm.entity;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * ExtensionPoint entity representing a hook in the backend services
 * where tenant-specific customizations can be applied.
 */
@Entity
@Table(name = "extension_points", schema = "tabepm")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExtensionPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "extension_point_key", nullable = false, unique = true, length = 100)
    private String extensionPointKey;

    @Column(name = "service_name", nullable = false, length = 100)
    private String serviceName;

    @Column(name = "method_name", length = 100)
    private String methodName;

    @Column(name = "layer", nullable = false, length = 50)
    @Builder.Default
    private String layer = "BUSINESS_LOGIC";

    @Column(name = "execution_mode", nullable = false, length = 20)
    private String executionMode;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Type(JsonType.class)
    @Column(name = "input_schema", columnDefinition = "jsonb")
    private Map<String, Object> inputSchema;

    @Type(JsonType.class)
    @Column(name = "output_schema", columnDefinition = "jsonb")
    private Map<String, Object> outputSchema;

    /**
     * Context template defining required and optional context fields.
     * Used by SDK to validate context before calling customizations.
     */
    @Type(JsonType.class)
    @Column(name = "context_template", columnDefinition = "jsonb")
    private Map<String, Object> contextTemplate;

    @Column(name = "default_timeout_ms")
    @Builder.Default
    private Integer defaultTimeoutMs = 5000;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    /**
     * Execution mode determines when the customization runs.
     */
    public enum ExecutionMode {
        BEFORE, // Run before default logic
        AFTER, // Run after default logic
        REPLACE // Replace default logic entirely
    }

    /**
     * Layer indicates where the extension point is in the architecture.
     */
    public enum Layer {
        BUSINESS_LOGIC, // Service layer
        DATABASE, // Repository layer
        API // Controller layer
    }
}