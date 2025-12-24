package com.sanrats.tabepm.sdk.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Response from customization services.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomizationResponse {

    /**
     * Whether customization executed successfully.
     */
    private boolean success;

    /**
     * The result data from customization.
     */
    private Object result;

    /**
     * Error message if failed.
     */
    private String errorMessage;

    /**
     * Error code if failed.
     */
    private String errorCode;

    /**
     * Whether to skip default logic (for BEFORE mode).
     */
    private boolean skipDefault;

    /**
     * Additional metadata from customization.
     */
    private Map<String, Object> metadata;

    /**
     * Create a success response.
     */
    public static CustomizationResponse success(Object result) {
        return CustomizationResponse.builder()
                .success(true)
                .result(result)
                .build();
    }

    /**
     * Create a failure response.
     */
    public static CustomizationResponse failure(String errorMessage) {
        return CustomizationResponse.builder()
                .success(false)
                .errorMessage(errorMessage)
                .build();
    }
}