package com.sanrats.tabepm.sdk.model;

import lombok.*;

import java.util.Map;

/**
 * Response from customization services.
 * 
 * <p>This is the standard contract that all customization services must return.</p>
 * 
 * <h2>Example Response:</h2>
 * <pre>{@code
 * {
 *   "success": true,
 *   "result": { "firstName": "John", "lastName": "Doe", "validated": true },
 *   "metadata": {
 *     "processingTimeMs": 45,
 *     "customizationVersion": "1.0.0"
 *   }
 * }
 * }</pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomizationResponse {
    
    /**
     * Whether the customization completed successfully.
     */
    private boolean success;
    
    /**
     * The processed/modified data.
     * 
     * <p>For BEFORE: Modified input to be passed to original method</p>
     * <p>For AFTER: Modified output to be returned to caller</p>
     * <p>For REPLACE: Complete result to be returned to caller</p>
     */
    private Object result;
    
    /**
     * Error message if success=false.
     */
    private String error;
    
    /**
     * Error code if success=false.
     */
    private String errorCode;
    
    /**
     * Optional metadata about the processing.
     */
    private Map<String, Object> metadata;
    
    /**
     * Create a successful response.
     */
    public static CustomizationResponse success(Object result) {
        return CustomizationResponse.builder()
                .success(true)
                .result(result)
                .build();
    }
    
    /**
     * Create a successful response with metadata.
     */
    public static CustomizationResponse success(Object result, Map<String, Object> metadata) {
        return CustomizationResponse.builder()
                .success(true)
                .result(result)
                .metadata(metadata)
                .build();
    }
    
    /**
     * Create an error response.
     */
    public static CustomizationResponse error(String error) {
        return CustomizationResponse.builder()
                .success(false)
                .error(error)
                .build();
    }
    
    /**
     * Create an error response with code.
     */
    public static CustomizationResponse error(String error, String errorCode) {
        return CustomizationResponse.builder()
                .success(false)
                .error(error)
                .errorCode(errorCode)
                .build();
    }
}
