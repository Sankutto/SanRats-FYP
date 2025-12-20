package com.sanrats.tabepm.sdk.model;

import lombok.*;

import java.util.Map;

/**
 * Represents a single binding configuration fetched from TABEPM.
 * 
 * <p>Contains all information needed to call a customization service
 * for a specific extension point.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BindingInfo {
    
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
     * Priority for ordering (future use).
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
    
    /**
     * Check if this binding is usable (active and healthy).
     */
    public boolean isUsable() {
        return healthy != null && healthy;
    }
}
