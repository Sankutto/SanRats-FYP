package com.sanrats.tabepm.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

/**
 * DTO for tenant configuration API response.
 * This is what the frontend receives to know how to render tenant-specific UI.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantConfigDTO {

    /**
     * Tenant ID.
     */
    private String tenantId;

    /**
     * Tenant display name.
     */
    private String tenantName;

    /**
     * Tenant industry.
     */
    private String industry;

    /**
     * Tenant plan tier.
     */
    private String planTier;

    /**
     * Tenant-specific configuration.
     */
    private Map<String, Object> config;

    /**
     * List of active customization configurations.
     */
    private List<CustomizationConfig> configurations;

    /**
     * Individual customization configuration.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CustomizationConfig {
        /**
         * Extension point key.
         */
        private String extensionPointKey;

        /**
         * Extension point description.
         */
        private String extensionPointDescription;

        /**
         * Execution mode (BEFORE, AFTER, REPLACE).
         */
        private String executionMode;

        /**
         * Customization ID.
         */
        private String customizationId;

        /**
         * Customization name.
         */
        private String customizationName;

        /**
         * Customization description.
         */
        private String customizationDescription;

        /**
         * Whether this customization is active.
         */
        private Boolean isActive;

        /**
         * UI hints for rendering.
         */
        private Map<String, Object> uiHints;

        /**
         * Feature flags.
         */
        private Map<String, Object> features;
    }

    /**
     * Summary response with just key information.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Summary {
        private String tenantId;
        private String tenantName;
        private int activeCustomizations;
        private List<String> activeExtensionPoints;
    }
}
