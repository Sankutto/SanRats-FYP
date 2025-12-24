package com.sanrats.tabepm.sdk.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Request payload sent to customization services.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomizationRequest {

    /**
     * Extension point key being invoked.
     */
    private String extensionPointKey;

    /**
     * Tenant context information.
     */
    private String tenantId;
    private String customizationKey;
    private String userId;
    private String requestId;

    /**
     * The actual payload (method arguments).
     */
    private Object payload;

    /**
     * Results from previous executions (for AFTER mode).
     */
    private Object previousResults;

    /**
     * Additional metadata.
     */
    private Map<String, Object> metadata;
}