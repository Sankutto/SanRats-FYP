package com.sanrats.tabepm.sdk.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as an extension point that can be customized per tenant.
 * 
 * Usage:
 * 
 * <pre>
 * {@code
 * @ExtensionPoint(key = "employee.validation.rules", mode = ExecutionMode.BEFORE, fallbackPolicy = FallbackPolicy.USE_DEFAULT)
 * public ValidationResult validateEmployee(CreateEmployeeRequest request) {
 *     // Default validation logic
 * }
 * }
 * </pre>
 * 
 * The SDK aspect will:
 * 1. Check if tenant has a customization bound to this extension point
 * 2. If yes, invoke the customization based on execution mode
 * 3. If no, execute the default method
 * 4. Handle failures according to fallback policy
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExtensionPoint {

    /**
     * Unique key identifying this extension point.
     * Must match a key registered in TABEPM database.
     * Format: service.domain.action (e.g., "employee.validation.rules")
     */
    String key();

    /**
     * Execution mode relative to default logic.
     * Default: BEFORE
     */
    ExecutionMode mode() default ExecutionMode.BEFORE;

    /**
     * What to do when customization fails.
     * Default: USE_DEFAULT
     */
    FallbackPolicy fallbackPolicy() default FallbackPolicy.USE_DEFAULT;

    /**
     * Timeout in milliseconds for customization call.
     * 0 means use SDK default timeout.
     * Default: 0 (use SDK default)
     */
    int timeoutMs() default 0;

    /**
     * Description of this extension point for documentation.
     */
    String description() default "";
}