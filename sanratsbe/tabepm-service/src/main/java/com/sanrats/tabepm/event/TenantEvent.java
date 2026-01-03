package com.sanrats.tabepm.event;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Tenant event published to Redis for middleware synchronization.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantEvent {

    @JsonProperty("event_type")
    private EventType eventType;

    @JsonProperty("tenant_id")
    private String tenantId;

    @JsonProperty("tenant_name")
    private String tenantName;

    @JsonProperty("customization_key")
    private String customizationKey;

    @JsonProperty("status")
    private String status;

    @JsonProperty("tier")
    private String tier;

    @JsonProperty("industry")
    private String industry;

    @JsonProperty("config")
    private Map<String, Object> config;

    @JsonProperty("timestamp")
    private LocalDateTime timestamp;

    @JsonProperty("performed_by")
    private String performedBy;

    /**
     * Event types for tenant operations.
     */
    public enum EventType {
        @JsonProperty("tenant.created")
        TENANT_CREATED("tenant.created"),

        @JsonProperty("tenant.updated")
        TENANT_UPDATED("tenant.updated"),

        @JsonProperty("tenant.deleted")
        TENANT_DELETED("tenant.deleted");

        private final String value;

        EventType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }

        @Override
        public String toString() {
            return value;
        }
    }
}
