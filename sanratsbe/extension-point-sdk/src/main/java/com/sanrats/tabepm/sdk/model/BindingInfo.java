package com.sanrats.tabepm.sdk.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Information about a binding between tenant, extension point, and
 * customization.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BindingInfo {

    private String extensionPointKey;
    private String customizationId;
    private String serviceEndpoint;
    private String executionMode;
    private String fallbackPolicy;
    private Integer timeoutMs;
    private Integer priority;
    private boolean active;
}