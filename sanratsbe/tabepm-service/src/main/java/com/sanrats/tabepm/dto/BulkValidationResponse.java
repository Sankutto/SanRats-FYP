package com.sanrats.tabepm.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Response DTO for bulk customization access validation.
 * Returns whether a tenant has access to requested customizations.
 * 
 * This is part of the middleware integration support (Phase 10).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BulkValidationResponse {

    /**
     * Whether the tenant has access to ALL requested customizations.
     */
    private boolean authorized;

    /**
     * The tenant ID that was validated.
     */
    private String tenantId;

    /**
     * Details of customizations the tenant HAS access to.
     */
    private List<CustomizationAccess> bindings;

    /**
     * List of customization IDs the tenant does NOT have access to.
     * Only populated if authorized=false.
     */
    private List<String> missingAccess;

    /**
     * Total number of requested customizations.
     */
    private int requestedCount;

    /**
     * Number of customizations the tenant has access to.
     */
    private int authorizedCount;

    /**
     * Individual customization access details.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CustomizationAccess {
        
        /**
         * The customization ID.
         */
        private String customizationId;

        /**
         * Name of the customization.
         */
        private String customizationName;

        /**
         * Whether this specific customization binding is active.
         */
        private boolean isActive;

        /**
         * The extension point this customization is bound to.
         */
        private String extensionPointKey;

        /**
         * Service endpoint for the customization.
         */
        private String serviceEndpoint;

        /**
         * Execution mode (BEFORE, AFTER, REPLACE).
         */
        private String executionMode;

        /**
         * Timeout in milliseconds.
         */
        private Integer timeoutMs;

        /**
         * Fallback policy.
         */
        private String fallbackPolicy;
    }

    /**
     * Create an authorized response.
     */
    public static BulkValidationResponse authorized(String tenantId, List<CustomizationAccess> bindings) {
        return BulkValidationResponse.builder()
                .authorized(true)
                .tenantId(tenantId)
                .bindings(bindings)
                .requestedCount(bindings.size())
                .authorizedCount(bindings.size())
                .build();
    }

    /**
     * Create an unauthorized response with missing access details.
     */
    public static BulkValidationResponse unauthorized(String tenantId, 
                                                       List<CustomizationAccess> bindings,
                                                       List<String> missingAccess,
                                                       int requestedCount) {
        return BulkValidationResponse.builder()
                .authorized(false)
                .tenantId(tenantId)
                .bindings(bindings)
                .missingAccess(missingAccess)
                .requestedCount(requestedCount)
                .authorizedCount(bindings.size())
                .build();
    }
}
