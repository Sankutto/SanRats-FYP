package com.sanrats.tabepm.sdk.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as an extension point where tenant-specific customization can be applied.
 * 
 * <p>When a method annotated with @ExtensionPoint is called, the SDK will:</p>
 * <ol>
 *   <li>Extract the X-Customization-ID header from the current request</li>
 *   <li>Look up bindings for this customization key (cached locally)</li>
 *   <li>If a binding exists for this extension point key, call the customization service</li>
 *   <li>Execute the appropriate logic based on the execution mode (BEFORE/AFTER/REPLACE)</li>
 *   <li>Handle failures according to the fallback policy</li>
 * </ol>
 * 
 * <h2>Example Usage:</h2>
 * <pre>{@code
 * @Service
 * public class EmployeeService {
 *     
 *     @ExtensionPoint(
 *         key = "employee.validation.rules",
 *         mode = ExecutionMode.BEFORE,
 *         fallbackPolicy = FallbackPolicy.USE_DEFAULT
 *     )
 *     public CreateEmployeeRequest validateEmployee(CreateEmployeeRequest request) {
 *         // Default validation logic
 *         if (request.getEmail() == null) {
 *             throw new ValidationException("Email required");
 *         }
 *         return request;
 *     }
 * }
 * }</pre>
 * 
 * <h2>Execution Modes:</h2>
 * <ul>
 *   <li><b>BEFORE</b>: Customization runs before method, can modify input</li>
 *   <li><b>AFTER</b>: Method runs first, customization can modify output</li>
 *   <li><b>REPLACE</b>: Customization replaces method entirely</li>
 * </ul>
 * 
 * @see ExecutionMode
 * @see FallbackPolicy
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExtensionPoint {
    
    /**
     * Unique identifier for this extension point.
     * 
     * <p>Convention: {@code <service>.<feature>.<action>}</p>
     * <p>Examples:</p>
     * <ul>
     *   <li>{@code employee.validation.rules}</li>
     *   <li>{@code employee.onboarding.workflow}</li>
     *   <li>{@code leave.balance.calculation}</li>
     *   <li>{@code leave.approval.workflow}</li>
     * </ul>
     * 
     * @return the extension point key
     */
    String key();
    
    /**
     * When the customization executes relative to the original method.
     * 
     * @return the execution mode (default: BEFORE)
     */
    ExecutionMode mode() default ExecutionMode.BEFORE;
    
    /**
     * What to do when the customization fails or is unavailable.
     * 
     * @return the fallback policy (default: USE_DEFAULT)
     */
    FallbackPolicy fallbackPolicy() default FallbackPolicy.USE_DEFAULT;
    
    /**
     * Timeout for the customization call in milliseconds.
     * 
     * <p>If set to 0, uses the default timeout from configuration.</p>
     * 
     * @return timeout in milliseconds (default: 0 = use config default)
     */
    int timeoutMs() default 0;
    
    /**
     * Description of this extension point for documentation purposes.
     * 
     * @return description of what this extension point does
     */
    String description() default "";
}
