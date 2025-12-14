package com.sanrats.tabepm.sdk.exception;

/**
 * Base exception for extension point errors.
 */
public class ExtensionPointException extends RuntimeException {
    
    private final String extensionPointKey;
    private final String errorCode;
    
    public ExtensionPointException(String message) {
        super(message);
        this.extensionPointKey = null;
        this.errorCode = "EP_ERROR";
    }
    
    public ExtensionPointException(String message, String extensionPointKey) {
        super(message);
        this.extensionPointKey = extensionPointKey;
        this.errorCode = "EP_ERROR";
    }
    
    public ExtensionPointException(String message, String extensionPointKey, String errorCode) {
        super(message);
        this.extensionPointKey = extensionPointKey;
        this.errorCode = errorCode;
    }
    
    public ExtensionPointException(String message, Throwable cause) {
        super(message, cause);
        this.extensionPointKey = null;
        this.errorCode = "EP_ERROR";
    }
    
    public ExtensionPointException(String message, String extensionPointKey, Throwable cause) {
        super(message, cause);
        this.extensionPointKey = extensionPointKey;
        this.errorCode = "EP_ERROR";
    }
    
    public String getExtensionPointKey() {
        return extensionPointKey;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
}
