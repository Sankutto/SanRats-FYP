package com.sanrats.tabepm.dto;

import com.sanrats.tabepm.entity.ExtensionBinding;
import lombok.*;

/**
 * DTO for resolution API responses.
 * This is what the middleware receives when resolving an extension point.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolutionDTO {

    /**
     * Resolution type - either CUSTOM (has customization) or DEFAULT (use default logic).
     */
    private String type;

    /**
     * Customization ID (only if type is CUSTOM).
     */
    private String customizationId;

    /**
     * Customization service endpoint (only if type is CUSTOM).
     */
    private String customizationEndpoint;

    /**
     * Timeout in milliseconds.
     */
    private Integer timeoutMs;

    /**
     * Number of retries if customization fails.
     */
    private Integer retryCount;

    /**
     * What to do if customization fails.
     */
    private String fallbackPolicy;

    /**
     * Whether the customization is currently healthy.
     */
    private Boolean healthy;

    /**
     * Create a DEFAULT resolution (no customization bound).
     */
    public static ResolutionDTO defaultResolution() {
        return ResolutionDTO.builder()
                .type("DEFAULT")
                .build();
    }

    /**
     * Create a CUSTOM resolution from a binding.
     */
    public static ResolutionDTO fromBinding(ExtensionBinding binding, boolean healthy) {
        return ResolutionDTO.builder()
                .type("CUSTOM")
                .customizationId(binding.getCustomization().getCustomizationId())
                .customizationEndpoint(binding.getCustomization().getServiceEndpoint())
                .timeoutMs(binding.getEffectiveTimeoutMs())
                .retryCount(binding.getCustomization().getRetryCount())
                .fallbackPolicy(binding.getFallbackPolicy())
                .healthy(healthy)
                .build();
    }

    /**
     * Resolution type enum.
     */
    public enum Type {
        CUSTOM,  // Customization is bound
        DEFAULT  // Use default logic
    }

    /**
     * Request parameters for resolution.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Request {
        private String tenantId;
        private String extensionPointKey;
    }
}
