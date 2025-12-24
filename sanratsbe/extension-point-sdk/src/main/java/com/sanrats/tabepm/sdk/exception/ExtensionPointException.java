package com.sanrats.tabepm.sdk.exception;

/**
 * Exception thrown when an extension point operation fails.
 */
public class ExtensionPointException extends RuntimeException {

    private final String extensionPointKey;
    private final String tenantId;

    public ExtensionPointException(String message) {
        super(message);
        this.extensionPointKey = null;
        this.tenantId = null;
    }

    public ExtensionPointException(String extensionPointKey, String message) {
        super(message);
        this.extensionPointKey = extensionPointKey;
        this.tenantId = null;
    }

    public ExtensionPointException(String extensionPointKey, String tenantId, String message) {
        super(message);
        this.extensionPointKey = extensionPointKey;
        this.tenantId = tenantId;
    }

    public ExtensionPointException(String extensionPointKey, String tenantId, String message, Throwable cause) {
        super(message, cause);
        this.extensionPointKey = extensionPointKey;
        this.tenantId = tenantId;
    }

    public String getExtensionPointKey() {
        return extensionPointKey;
    }

    public String getTenantId() {
        return tenantId;
    }
}