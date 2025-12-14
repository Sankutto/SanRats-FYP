package com.sanrats.tabepm.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO for session-based customization data.
 * Returned when SDK requests all customizations for a session.
 * This data is cached locally by the SDK for the session duration.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionCustomizationDTO {

    /**
     * Tenant ID this session belongs to.
     */
    private String tenantId;

    /**
     * Tenant name for display purposes.
     */
    private String tenantName;

    /**
     * The customization key used to identify this customization set.
     */
    private String customizationKey;

    /**
     * All active bindings for this tenant.
     * SDK uses this to check if an extension point has a customization.
     */
    private List<BindingInfo> bindings;

    /**
     * When this data was cached by TABEPM.
     */
    private LocalDateTime cachedAt;

    /**
     * When this cache expires (suggested TTL for SDK).
     */
    private LocalDateTime expiresAt;

    /**
     * Total number of active bindings.
     */
    private int bindingCount;

    /**
     * Tenant configurations (merged defaults + overrides).
     * Key-value pairs for SDK to use in business logic.
     */
    private Map<String, String> configurations;

    /**
     * Number of configurations included.
     */
    private int configurationCount;

    /**
     * Binding information for SDK.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BindingInfo {
        /**
         * Extension point key (e.g., "employee.validation.rules").
         */
        private String extensionPointKey;

        /**
         * Execution mode: BEFORE, AFTER, REPLACE.
         */
        private String executionMode;

        /**
         * Customization service identifier.
         */
        private String customizationId;

        /**
         * Customization service name for logging.
         */
        private String customizationName;

        /**
         * Endpoint URL to call for this customization.
         */
        private String customizationEndpoint;

        /**
         * Timeout for this customization call (milliseconds).
         * Uses binding's override or customization's default.
         */
        private Integer timeoutMs;

        /**
         * Number of retry attempts if call fails.
         */
        private Integer retryCount;

        /**
         * Fallback policy: USE_DEFAULT, FAIL, SKIP.
         */
        private String fallbackPolicy;

        /**
         * Priority for ordering when multiple bindings exist (future use).
         */
        private Integer priority;

        /**
         * Whether the customization is currently healthy.
         */
        private Boolean healthy;

        /**
         * Context template defining required fields.
         */
        private Map<String, Object> contextTemplate;
    }

    /**
     * Response for getting customization key only (used during login).
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CustomizationKeyResponse {
        private String tenantId;
        private String tenantName;
        private String customizationKey;
    }
}