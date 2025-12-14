package com.sanrats.tabepm.sdk.exception;

/**
 * Exception thrown when a customization service fails.
 */
public class CustomizationException extends ExtensionPointException {
    
    private final String customizationId;
    private final String customizationEndpoint;
    private final int httpStatus;
    
    public CustomizationException(String message, String extensionPointKey, 
                                   String customizationId, String customizationEndpoint) {
        super(message, extensionPointKey, "CUSTOMIZATION_ERROR");
        this.customizationId = customizationId;
        this.customizationEndpoint = customizationEndpoint;
        this.httpStatus = 0;
    }
    
    public CustomizationException(String message, String extensionPointKey, 
                                   String customizationId, String customizationEndpoint,
                                   int httpStatus) {
        super(message, extensionPointKey, "CUSTOMIZATION_ERROR");
        this.customizationId = customizationId;
        this.customizationEndpoint = customizationEndpoint;
        this.httpStatus = httpStatus;
    }
    
    public CustomizationException(String message, String extensionPointKey,
                                   String customizationId, String customizationEndpoint,
                                   Throwable cause) {
        super(message, extensionPointKey, cause);
        this.customizationId = customizationId;
        this.customizationEndpoint = customizationEndpoint;
        this.httpStatus = 0;
    }
    
    public String getCustomizationId() {
        return customizationId;
    }
    
    public String getCustomizationEndpoint() {
        return customizationEndpoint;
    }
    
    public int getHttpStatus() {
        return httpStatus;
    }
}
