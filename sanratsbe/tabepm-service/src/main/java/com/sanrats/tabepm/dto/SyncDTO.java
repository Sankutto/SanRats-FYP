package com.sanrats.tabepm.dto;

import lombok.*;

/**
 * DTO for cache sync notifications to middleware.
 * When bindings change, TABEPM notifies the middleware to refresh its cache.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncDTO {

    /**
     * Action that triggered the sync.
     */
    private String action;

    /**
     * Tenant ID affected.
     */
    private String tenantId;

    /**
     * Extension point key affected.
     */
    private String extensionPointKey;

    /**
     * Binding details (if applicable).
     */
    private BindingInfo binding;

    /**
     * Binding info for sync payload.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BindingInfo {
        private String customizationId;
        private String customizationEndpoint;
        private Integer timeoutMs;
        private String fallbackPolicy;
        private Boolean isActive;
    }

    /**
     * Sync action types.
     */
    public enum Action {
        CREATE,     // New binding created
        UPDATE,     // Binding updated
        DELETE,     // Binding deleted
        ACTIVATE,   // Binding activated
        DEACTIVATE  // Binding deactivated
    }

    /**
     * Create a sync DTO for binding creation.
     */
    public static SyncDTO forCreate(String tenantId, String extensionPointKey, 
                                     String customizationId, String endpoint, 
                                     Integer timeoutMs, String fallbackPolicy) {
        return SyncDTO.builder()
                .action(Action.CREATE.name())
                .tenantId(tenantId)
                .extensionPointKey(extensionPointKey)
                .binding(BindingInfo.builder()
                        .customizationId(customizationId)
                        .customizationEndpoint(endpoint)
                        .timeoutMs(timeoutMs)
                        .fallbackPolicy(fallbackPolicy)
                        .isActive(true)
                        .build())
                .build();
    }

    /**
     * Create a sync DTO for binding update.
     */
    public static SyncDTO forUpdate(String tenantId, String extensionPointKey,
                                     String customizationId, String endpoint,
                                     Integer timeoutMs, String fallbackPolicy, 
                                     Boolean isActive) {
        return SyncDTO.builder()
                .action(Action.UPDATE.name())
                .tenantId(tenantId)
                .extensionPointKey(extensionPointKey)
                .binding(BindingInfo.builder()
                        .customizationId(customizationId)
                        .customizationEndpoint(endpoint)
                        .timeoutMs(timeoutMs)
                        .fallbackPolicy(fallbackPolicy)
                        .isActive(isActive)
                        .build())
                .build();
    }

    /**
     * Create a sync DTO for binding deletion.
     */
    public static SyncDTO forDelete(String tenantId, String extensionPointKey) {
        return SyncDTO.builder()
                .action(Action.DELETE.name())
                .tenantId(tenantId)
                .extensionPointKey(extensionPointKey)
                .build();
    }
}
