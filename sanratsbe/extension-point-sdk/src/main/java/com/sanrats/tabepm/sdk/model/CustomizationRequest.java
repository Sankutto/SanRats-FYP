package com.sanrats.tabepm.sdk.model;

import com.sanrats.tabepm.sdk.context.ExtensionContext;
import lombok.*;

import java.util.Map;

/**
 * Request sent to customization services.
 * 
 * <p>This is the standard contract that all customization services must accept.</p>
 * 
 * <h2>Example Request:</h2>
 * <pre>{@code
 * POST /api/v1/customize
 * Content-Type: application/json
 * 
 * {
 *   "context": {
 *     "tenantId": "tenant_001",
 *     "customizationKey": "techcorp-v2",
 *     "userId": "user_123",
 *     "requestId": "req_abc",
 *     "extensionPointKey": "employee.validation.rules",
 *     "executionMode": "BEFORE"
 *   },
 *   "payload": { "firstName": "John", "lastName": "Doe" },
 *   "previousResults": {}
 * }
 * }</pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomizationRequest {
    
    /**
     * Context containing tenant, user, and request information.
     */
    private ExtensionContext context;
    
    /**
     * The data to process.
     * 
     * <p>For BEFORE/REPLACE: Method arguments</p>
     * <p>For AFTER: Method result</p>
     */
    private Object payload;
    
    /**
     * Results from previous extension points in the chain.
     */
    private Map<String, Object> previousResults;
    
    /**
     * Create a request from context.
     */
    public static CustomizationRequest fromContext(ExtensionContext context) {
        return CustomizationRequest.builder()
                .context(context)
                .payload(context.getPayload())
                .previousResults(context.getPreviousResults())
                .build();
    }
}
