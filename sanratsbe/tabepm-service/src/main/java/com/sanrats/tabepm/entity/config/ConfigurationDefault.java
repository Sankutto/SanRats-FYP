package com.sanrats.tabepm.entity.config;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing a system-wide default configuration.
 * These defaults apply to all tenants unless overridden.
 */
@Entity
@Table(name = "configuration_defaults", schema = "tabepm")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigurationDefault {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "config_key", nullable = false, unique = true, length = 100)
    private String configKey;

    @Column(name = "config_value", nullable = false, columnDefinition = "TEXT")
    private String configValue;

    @Column(name = "data_type", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private DataType dataType;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_editable")
    @Builder.Default
    private Boolean isEditable = true;

    @Column(name = "validation_rule", length = 255)
    private String validationRule;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Supported data types for configurations.
     */
    public enum DataType {
        STRING,
        INTEGER,
        BOOLEAN,
        DECIMAL,
        JSON
    }

    /**
     * Get the typed value based on data type.
     */
    public Object getTypedValue() {
        return switch (dataType) {
            case INTEGER -> Integer.parseInt(configValue);
            case BOOLEAN -> Boolean.parseBoolean(configValue);
            case DECIMAL -> Double.parseDouble(configValue);
            case JSON, STRING -> configValue;
        };
    }

    /**
     * Validate a value against this configuration's rules.
     */
    public boolean isValidValue(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }

        try {
            switch (dataType) {
                case INTEGER -> Integer.parseInt(value);
                case BOOLEAN -> {
                    if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                        return false;
                    }
                }
                case DECIMAL -> Double.parseDouble(value);
                case JSON -> {
                    // Basic JSON validation - should start with { or [
                    String trimmed = value.trim();
                    if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                        return false;
                    }
                }
                case STRING -> {
                    /* Always valid */ }
            }

            // Additional validation rule if present
            if (validationRule != null && !validationRule.isEmpty()) {
                return value.matches(validationRule);
            }

            return true;
        } catch (Exception e) {
            return false;
        }
    }
}