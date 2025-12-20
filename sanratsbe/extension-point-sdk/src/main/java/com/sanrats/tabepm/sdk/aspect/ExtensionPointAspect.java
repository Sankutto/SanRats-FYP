package com.sanrats.tabepm.sdk.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.sdk.annotation.ExecutionMode;
import com.sanrats.tabepm.sdk.annotation.ExtensionPoint;
import com.sanrats.tabepm.sdk.annotation.FallbackPolicy;
import com.sanrats.tabepm.sdk.cache.BindingCache;
import com.sanrats.tabepm.sdk.client.TabepmClient;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.context.ExtensionContext;
import com.sanrats.tabepm.sdk.context.RequestContextHolder;
import com.sanrats.tabepm.sdk.exception.CustomizationException;
import com.sanrats.tabepm.sdk.exception.ExtensionPointException;
import com.sanrats.tabepm.sdk.invoker.CustomizationInvoker;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.CustomizationResponse;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Spring AOP Aspect that intercepts methods annotated with @ExtensionPoint.
 * 
 * <p>This is the core component of the SDK that:</p>
 * <ul>
 *   <li>Intercepts annotated methods</li>
 *   <li>Looks up bindings from cache or TABEPM service</li>
 *   <li>Invokes customization services based on execution mode</li>
 *   <li>Handles fallback policies</li>
 *   <li>Manages the previousResults chain</li>
 * </ul>
 * 
 * <h2>Execution Modes:</h2>
 * <ul>
 *   <li><b>BEFORE</b>: Customization runs before method, can modify input</li>
 *   <li><b>AFTER</b>: Method runs first, customization can modify output</li>
 *   <li><b>REPLACE</b>: Customization replaces method entirely</li>
 * </ul>
 */
@Aspect
@Component
@Order(1)
@Slf4j
@RequiredArgsConstructor
public class ExtensionPointAspect {
    
    private final ExtensionPointSdkProperties properties;
    private final RequestContextHolder requestContextHolder;
    private final BindingCache bindingCache;
    private final TabepmClient tabepmClient;
    private final CustomizationInvoker customizationInvoker;
    private final ObjectMapper objectMapper;
    
    /**
     * ThreadLocal to store previousResults for chained extension points.
     * Stores results from extension points that have already executed in this request.
     */
    private static final ThreadLocal<Map<String, Object>> previousResultsHolder = 
            ThreadLocal.withInitial(HashMap::new);
    
    /**
     * Around advice for methods annotated with @ExtensionPoint.
     */
    @Around("@annotation(extensionPoint)")
    public Object handleExtensionPoint(ProceedingJoinPoint joinPoint, 
                                        ExtensionPoint extensionPoint) throws Throwable {
        
        // Check if SDK is enabled
        if (!properties.isEnabled()) {
            log.trace("SDK disabled, executing original method for: {}", extensionPoint.key());
            return joinPoint.proceed();
        }
        
        String extensionPointKey = extensionPoint.key();
        ExecutionMode mode = extensionPoint.mode();
        FallbackPolicy fallbackPolicy = extensionPoint.fallbackPolicy();
        
        log.debug("Extension point triggered: key={}, mode={}", extensionPointKey, mode);
        
        // Get customization key from request headers
        Optional<String> customizationKeyOpt = requestContextHolder.getCustomizationKey();
        
        if (customizationKeyOpt.isEmpty()) {
            log.debug("No customization key in request, executing default for: {}", extensionPointKey);
            return joinPoint.proceed();
        }
        
        String customizationKey = customizationKeyOpt.get();
        
        // Get binding for this extension point
        Optional<BindingInfo> bindingOpt = getBinding(customizationKey, extensionPointKey);
        
        if (bindingOpt.isEmpty()) {
            log.debug("No binding found for {}/{}, executing default", 
                    customizationKey, extensionPointKey);
            return joinPoint.proceed();
        }
        
        BindingInfo binding = bindingOpt.get();
        
        // Check if binding is healthy
        if (!binding.isUsable()) {
            log.warn("Binding for {} is not healthy, executing default", extensionPointKey);
            return joinPoint.proceed();
        }
        
        // Build extension context
        ExtensionContext context = buildContext(customizationKey, extensionPointKey, mode, joinPoint);
        
        // Execute based on mode
        try {
            Object result = switch (mode) {
                case BEFORE -> executeBeforeMode(joinPoint, binding, context, extensionPointKey);
                case AFTER -> executeAfterMode(joinPoint, binding, context, extensionPointKey);
                case REPLACE -> executeReplaceMode(joinPoint, binding, context, extensionPointKey, 
                        fallbackPolicy);
            };
            
            // Store result in previousResults for chained extension points
            storePreviousResult(extensionPointKey, result);
            
            return result;
            
        } catch (CustomizationException e) {
            return handleCustomizationFailure(e, joinPoint, extensionPointKey, fallbackPolicy);
        } catch (ExtensionPointException e) {
            return handleCustomizationFailure(e, joinPoint, extensionPointKey, fallbackPolicy);
        }
    }
    
    /**
     * BEFORE mode: Call customization, use result as input, execute original method.
     */
    private Object executeBeforeMode(ProceedingJoinPoint joinPoint, BindingInfo binding,
                                      ExtensionContext context, String extensionPointKey) 
            throws Throwable {
        
        log.debug("Executing BEFORE mode for: {}", extensionPointKey);
        
        // Call customization with original args
        CustomizationResponse response = customizationInvoker.invoke(binding, context);
        
        if (!response.isSuccess()) {
            throw new CustomizationException(
                    "Customization returned error: " + response.getError(),
                    extensionPointKey,
                    binding.getCustomizationId(),
                    binding.getCustomizationEndpoint());
        }
        
        // Convert customization result to method arguments
        Object[] modifiedArgs = convertResultToArgs(response.getResult(), joinPoint);
        
        // Execute original method with modified arguments
        return joinPoint.proceed(modifiedArgs);
    }
    
    /**
     * AFTER mode: Execute original method, call customization with result, return customization result.
     */
    private Object executeAfterMode(ProceedingJoinPoint joinPoint, BindingInfo binding,
                                     ExtensionContext context, String extensionPointKey) 
            throws Throwable {
        
        log.debug("Executing AFTER mode for: {}", extensionPointKey);
        
        // Execute original method first
        Object originalResult = joinPoint.proceed();
        
        // Update context with original result
        context.setPayload(originalResult);
        context.setExecutionMode(ExecutionMode.AFTER.name());
        
        // Call customization with original result
        CustomizationResponse response = customizationInvoker.invoke(binding, context);
        
        if (!response.isSuccess()) {
            throw new CustomizationException(
                    "Customization returned error: " + response.getError(),
                    extensionPointKey,
                    binding.getCustomizationId(),
                    binding.getCustomizationEndpoint());
        }
        
        // Return customization's result
        return convertResultToReturnType(response.getResult(), joinPoint);
    }
    
    /**
     * REPLACE mode: Call customization, return its result, skip original method.
     */
    private Object executeReplaceMode(ProceedingJoinPoint joinPoint, BindingInfo binding,
                                       ExtensionContext context, String extensionPointKey,
                                       FallbackPolicy fallbackPolicy) throws Throwable {
        
        log.debug("Executing REPLACE mode for: {}", extensionPointKey);
        
        try {
            // Call customization
            CustomizationResponse response = customizationInvoker.invoke(binding, context);
            
            if (!response.isSuccess()) {
                throw new CustomizationException(
                        "Customization returned error: " + response.getError(),
                        extensionPointKey,
                        binding.getCustomizationId(),
                        binding.getCustomizationEndpoint());
            }
            
            // Return customization's result (original method is NOT executed)
            return convertResultToReturnType(response.getResult(), joinPoint);
            
        } catch (Exception e) {
            // For REPLACE mode with USE_DEFAULT fallback, execute original method
            if (fallbackPolicy == FallbackPolicy.USE_DEFAULT) {
                log.warn("REPLACE mode customization failed, falling back to default for: {}", 
                        extensionPointKey);
                return joinPoint.proceed();
            }
            throw e;
        }
    }
    
    /**
     * Get binding from cache or fetch from TABEPM.
     */
    private Optional<BindingInfo> getBinding(String customizationKey, String extensionPointKey) {
        // Check cache first
        Optional<BindingInfo> cachedBinding = bindingCache.getBinding(customizationKey, extensionPointKey);
        if (cachedBinding.isPresent()) {
            return cachedBinding;
        }
        
        // Check if we have any cached data for this key
        if (!bindingCache.contains(customizationKey)) {
            // Fetch from TABEPM and cache
            try {
                SessionCustomizations session = tabepmClient.getSessionCustomizations(customizationKey);
                bindingCache.put(customizationKey, session);
                return session.getBinding(extensionPointKey);
            } catch (Exception e) {
                log.error("Failed to fetch bindings from TABEPM: {}", e.getMessage());
                return Optional.empty();
            }
        }
        
        // We have cached data but no binding for this extension point
        return Optional.empty();
    }
    
    /**
     * Build ExtensionContext from current request.
     */
    private ExtensionContext buildContext(String customizationKey, String extensionPointKey,
                                           ExecutionMode mode, ProceedingJoinPoint joinPoint) {
        return ExtensionContext.builder()
                .tenantId(requestContextHolder.getTenantId().orElse(null))
                .customizationKey(customizationKey)
                .userId(requestContextHolder.getUserId().orElse(null))
                .userRole(requestContextHolder.getUserRole().orElse(null))
                .correlationId(requestContextHolder.getCorrelationId().orElse(null))
                .extensionPointKey(extensionPointKey)
                .executionMode(mode.name())
                .payload(getPayload(joinPoint, mode))
                .previousResults(new HashMap<>(previousResultsHolder.get()))
                .build();
    }
    
    /**
     * Get payload based on execution mode.
     */
    private Object getPayload(ProceedingJoinPoint joinPoint, ExecutionMode mode) {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            return null;
        }
        // For simplicity, if single arg return it directly, otherwise return array
        return args.length == 1 ? args[0] : args;
    }
    
    /**
     * Convert customization result to method arguments.
     */
    private Object[] convertResultToArgs(Object result, ProceedingJoinPoint joinPoint) {
        Object[] originalArgs = joinPoint.getArgs();
        
        if (result == null) {
            return originalArgs;
        }
        
        // If result is already an array with same length, use it directly
        if (result instanceof Object[] arr && arr.length == originalArgs.length) {
            return arr;
        }
        
        // If single argument, wrap result in array
        if (originalArgs.length == 1) {
            // Convert result to the expected type
            Class<?> expectedType = originalArgs[0].getClass();
            Object converted = objectMapper.convertValue(result, expectedType);
            return new Object[] { converted };
        }
        
        // Default: return original args
        return originalArgs;
    }
    
    /**
     * Convert customization result to method return type.
     */
    private Object convertResultToReturnType(Object result, ProceedingJoinPoint joinPoint) {
        if (result == null) {
            return null;
        }
        
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        Class<?> returnType = method.getReturnType();
        
        if (returnType == void.class || returnType == Void.class) {
            return null;
        }
        
        // Convert result to expected return type
        return objectMapper.convertValue(result, returnType);
    }
    
    /**
     * Handle customization failure based on fallback policy.
     */
    private Object handleCustomizationFailure(Exception e, ProceedingJoinPoint joinPoint,
                                               String extensionPointKey, 
                                               FallbackPolicy fallbackPolicy) throws Throwable {
        
        switch (fallbackPolicy) {
            case USE_DEFAULT:
                if (properties.getLogging().isLogFallbacks()) {
                    log.warn("Customization failed for {}, falling back to default: {}", 
                            extensionPointKey, e.getMessage());
                }
                return joinPoint.proceed();
                
            case SKIP:
                log.debug("Customization failed for {}, skipping: {}", 
                        extensionPointKey, e.getMessage());
                return joinPoint.proceed();
                
            case FAIL:
            default:
                log.error("Customization failed for {}, propagating error: {}", 
                        extensionPointKey, e.getMessage());
                throw e;
        }
    }
    
    /**
     * Store result in previousResults for chained extension points.
     */
    private void storePreviousResult(String extensionPointKey, Object result) {
        previousResultsHolder.get().put(extensionPointKey, result);
    }
    
    /**
     * Clear previousResults (call at end of request).
     */
    public static void clearPreviousResults() {
        previousResultsHolder.remove();
    }
}
