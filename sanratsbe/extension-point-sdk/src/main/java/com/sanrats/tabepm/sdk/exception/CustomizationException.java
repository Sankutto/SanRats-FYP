package com.sanrats.tabepm.sdk.exception;

/**
 * Exception thrown when a customization service call fails.
 */
public class CustomizationException extends RuntimeException {

    private final String customizationId;
    private final String serviceEndpoint;

    public CustomizationException(String message) {
        super(message);
        this.customizationId = null;
        this.serviceEndpoint = null;
    }

    public CustomizationException(String customizationId, String serviceEndpoint, String message) {
        super(message);
        this.customizationId = customizationId;
        this.serviceEndpoint = serviceEndpoint;
    }

    public CustomizationException(String customizationId, String serviceEndpoint, String message, Throwable cause) {
        super(message, cause);
        this.customizationId = customizationId;
        this.serviceEndpoint = serviceEndpoint;
    }

    public String getCustomizationId() {
        return customizationId;
    }

    public String getServiceEndpoint() {
        return serviceEndpoint;
    }
}