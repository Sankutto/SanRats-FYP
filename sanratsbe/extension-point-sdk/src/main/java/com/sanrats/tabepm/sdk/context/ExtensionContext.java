package com.sanrats.tabepm.sdk.context;

import com.sanrats.tabepm.sdk.annotation.ExecutionMode;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Context object passed to customization services.
 * 
 * <p>Contains all information needed by the customization to process the request:</p>
 * <ul>
 *   <li>Tenant and user information</li>
 *   <li>Request metadata</li>
 *   <li>Extension point details</li>
 *   <li>The payload (method arguments or result)</li>
 *   <li>Results from previous extension points in the chain</li>
 * </ul>
 * 
 * <h2>JSON Structure sent to Customization:</h2>
 * <pre>{@code
 * {
 *   "context": {
 *     "tenantId": "tenant_001",
 *     "customizationKey": "techcorp-v2",
 *     "userId": "user_123",
 *     "userRole": "ADMIN",
 *     "requestId": "req_abc123",
 *     "correlationId": "corr_xyz789",
 *     "timestamp": "2024-12-09T10:30:00",
 *     "extensionPointKey": "employee.validation.rules",
 *     "executionMode": "BEFORE"
 *   },
 *   "payload": { ... },
 *   "previousResults": { ... }
 * }
 * }</pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtensionContext {
    
    // ==================== Tenant Information ====================
    
    /**
     * Tenant identifier (e.g., "tenant_001").
     */
    private String tenantId;
    
    /**
     * Customization key for this tenant's configuration set (e.g., "techcorp-v2").
     */
    private String customizationKey;
    
    // ==================== User Information ====================
    
    /**
     * User identifier making the request.
     */
    private String userId;
    
    /**
     * User's role (e.g., "ADMIN", "USER", "MANAGER").
     */
    private String userRole;
    
    // ==================== Request Information ====================
    
    /**
     * Unique identifier for this request.
     */
    @Builder.Default
    private String requestId = UUID.randomUUID().toString();
    
    /**
     * Correlation ID for distributed tracing.
     */
    private String correlationId;
    
    /**
     * Timestamp when the extension point was triggered.
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
    
    /**
     * Additional headers from the original request (optional).
     */
    @Builder.Default
    private Map<String, String> headers = new HashMap<>();
    
    // ==================== Extension Point Information ====================
    
    /**
     * The extension point key being invoked (e.g., "employee.validation.rules").
     */
    private String extensionPointKey;
    
    /**
     * Execution mode: BEFORE, AFTER, or REPLACE.
     */
    private String executionMode;
    
    // ==================== Payload ====================
    
    /**
     * The data being processed.
     * 
     * <p>For BEFORE/REPLACE mode: Method arguments</p>
     * <p>For AFTER mode: Method result</p>
     */
    private Object payload;
    
    // ==================== Chain Information ====================
    
    /**
     * Results from previous extension points in the same request chain.
     * 
     * <p>Key: extension point key (e.g., "employee.validation.rules")</p>
     * <p>Value: result from that extension point</p>
     * 
     * <p>Allows customizations to see what happened in earlier extension points.</p>
     */
    @Builder.Default
    private Map<String, Object> previousResults = new HashMap<>();
    
    // ==================== Helper Methods ====================
    
    /**
     * Create a context for BEFORE mode.
     */
    public static ExtensionContext forBefore(String tenantId, String customizationKey,
                                              String extensionPointKey, Object methodArgs) {
        return ExtensionContext.builder()
                .tenantId(tenantId)
                .customizationKey(customizationKey)
                .extensionPointKey(extensionPointKey)
                .executionMode(ExecutionMode.BEFORE.name())
                .payload(methodArgs)
                .build();
    }
    
    /**
     * Create a context for AFTER mode.
     */
    public static ExtensionContext forAfter(String tenantId, String customizationKey,
                                             String extensionPointKey, Object methodResult) {
        return ExtensionContext.builder()
                .tenantId(tenantId)
                .customizationKey(customizationKey)
                .extensionPointKey(extensionPointKey)
                .executionMode(ExecutionMode.AFTER.name())
                .payload(methodResult)
                .build();
    }
    
    /**
     * Create a context for REPLACE mode.
     */
    public static ExtensionContext forReplace(String tenantId, String customizationKey,
                                               String extensionPointKey, Object methodArgs) {
        return ExtensionContext.builder()
                .tenantId(tenantId)
                .customizationKey(customizationKey)
                .extensionPointKey(extensionPointKey)
                .executionMode(ExecutionMode.REPLACE.name())
                .payload(methodArgs)
                .build();
    }
    
    /**
     * Add a result from a previous extension point.
     */
    public void addPreviousResult(String extensionPointKey, Object result) {
        if (previousResults == null) {
            previousResults = new HashMap<>();
        }
        previousResults.put(extensionPointKey, result);
    }
    
    /**
     * Get result from a specific previous extension point.
     */
    @SuppressWarnings("unchecked")
    public <T> T getPreviousResult(String extensionPointKey, Class<T> type) {
        if (previousResults == null) {
            return null;
        }
        Object result = previousResults.get(extensionPointKey);
        if (result == null) {
            return null;
        }
        return (T) result;
    }
}
