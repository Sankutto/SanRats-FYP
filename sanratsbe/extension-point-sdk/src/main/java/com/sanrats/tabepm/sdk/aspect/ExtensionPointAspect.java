package com.sanrats.tabepm.sdk.aspect;

import com.sanrats.common.multitenancy.TenantContext;
import com.sanrats.tabepm.sdk.annotation.ExecutionMode;
import com.sanrats.tabepm.sdk.annotation.ExtensionPoint;
import com.sanrats.tabepm.sdk.annotation.FallbackPolicy;
import com.sanrats.tabepm.sdk.cache.BindingCache;
import com.sanrats.tabepm.sdk.client.TabepmClient;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.exception.CustomizationException;
import com.sanrats.tabepm.sdk.exception.ExtensionPointException;
import com.sanrats.tabepm.sdk.invoker.CustomizationInvoker;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.CustomizationResponse;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * AOP Aspect that intercepts methods annotated with @ExtensionPoint.
 * 
 * Flow:
 * 1. Check if SDK is enabled and tenant context exists
 * 2. Fetch session customizations (from cache or TABEPM)
 * 3. Check if binding exists for this extension point
 * 4. If binding exists: invoke customization based on execution mode
 * 5. If no binding: execute default method
 * 6. Handle errors according to fallback policy
 */
@Aspect
@Component
public class ExtensionPointAspect {

    private static final Logger log = LoggerFactory.getLogger(ExtensionPointAspect.class);

    private final ExtensionPointSdkProperties properties;
    private final BindingCache bindingCache;
    private final TabepmClient tabepmClient;
    private final CustomizationInvoker customizationInvoker;

    public ExtensionPointAspect(ExtensionPointSdkProperties properties,
            BindingCache bindingCache,
            TabepmClient tabepmClient,
            CustomizationInvoker customizationInvoker) {
        this.properties = properties;
        this.bindingCache = bindingCache;
        this.tabepmClient = tabepmClient;
        this.customizationInvoker = customizationInvoker;
    }

    @Around("@annotation(extensionPoint)")
    public Object aroundExtensionPoint(ProceedingJoinPoint joinPoint, ExtensionPoint extensionPoint) throws Throwable {
        String key = extensionPoint.key();
        ExecutionMode mode = extensionPoint.mode();
        FallbackPolicy fallbackPolicy = extensionPoint.fallbackPolicy();

        // Check if SDK is enabled
        if (!properties.isEnabled()) {
            log.trace("SDK disabled, executing default for: {}", key);
            return joinPoint.proceed();
        }

        // Check tenant context
        String customizationKey = TenantContext.getCustomizationKey();
        if (customizationKey == null || customizationKey.isEmpty()) {
            log.trace("No customization key in context, executing default for: {}", key);
            return joinPoint.proceed();
        }

        // Get binding
        BindingInfo binding = getBinding(customizationKey, key);
        if (binding == null) {
            log.debug("No binding for extension point: {} (tenant customization key: {})", key, customizationKey);
            return joinPoint.proceed();
        }

        log.debug("Found binding for {}: customization={}, mode={}",
                key, binding.getCustomizationId(), mode);

        // Execute based on mode
        try {
            return switch (mode) {
                case BEFORE -> executeBeforeMode(joinPoint, binding, fallbackPolicy);
                case AFTER -> executeAfterMode(joinPoint, binding, fallbackPolicy);
                case REPLACE -> executeReplaceMode(joinPoint, binding, fallbackPolicy);
            };
        } catch (CustomizationException e) {
            return handleFailure(joinPoint, binding, fallbackPolicy, e);
        }
    }

    private BindingInfo getBinding(String customizationKey, String extensionPointKey) {
        // Check cache
        SessionCustomizations cached = bindingCache.get(customizationKey);
        if (cached != null) {
            return cached.getBinding(extensionPointKey);
        }

        // Fetch from TABEPM
        SessionCustomizations fetched = tabepmClient.fetchSessionCustomizations(customizationKey);
        if (fetched != null) {
            bindingCache.put(customizationKey, fetched);
            return fetched.getBinding(extensionPointKey);
        }

        return null;
    }

    private Object executeBeforeMode(ProceedingJoinPoint joinPoint, BindingInfo binding,
            FallbackPolicy fallbackPolicy) throws Throwable {
        // Call customization first
        CustomizationResponse response = customizationInvoker.invoke(binding, joinPoint.getArgs(), null);

        if (!response.isSuccess()) {
            log.warn("BEFORE customization failed: {}", response.getErrorMessage());
            return handleFailure(joinPoint, binding, fallbackPolicy,
                    new CustomizationException(binding.getCustomizationId(), binding.getServiceEndpoint(),
                            response.getErrorMessage()));
        }

        // If customization says skip default, return its result
        if (response.isSkipDefault()) {
            log.debug("Customization requested skip default, returning customization result");
            return convertResult(response.getResult(), joinPoint);
        }

        // Otherwise, proceed with default
        return joinPoint.proceed();
    }

    private Object executeAfterMode(ProceedingJoinPoint joinPoint, BindingInfo binding,
            FallbackPolicy fallbackPolicy) throws Throwable {
        // Execute default first
        Object defaultResult = joinPoint.proceed();

        // Call customization with default result
        try {
            CustomizationResponse response = customizationInvoker.invoke(binding, joinPoint.getArgs(), defaultResult);

            if (response.isSuccess()) {
                return convertResult(response.getResult(), joinPoint);
            }

            log.warn("AFTER customization failed: {}", response.getErrorMessage());
            // On failure, return default result
            return defaultResult;

        } catch (Exception e) {
            log.warn("AFTER customization threw exception, returning default result", e);
            return defaultResult;
        }
    }

    private Object executeReplaceMode(ProceedingJoinPoint joinPoint, BindingInfo binding,
            FallbackPolicy fallbackPolicy) throws Throwable {
        // Call customization instead of default
        CustomizationResponse response = customizationInvoker.invoke(binding, joinPoint.getArgs(), null);

        if (!response.isSuccess()) {
            log.warn("REPLACE customization failed: {}", response.getErrorMessage());
            return handleFailure(joinPoint, binding, fallbackPolicy,
                    new CustomizationException(binding.getCustomizationId(), binding.getServiceEndpoint(),
                            response.getErrorMessage()));
        }

        return convertResult(response.getResult(), joinPoint);
    }

    private Object handleFailure(ProceedingJoinPoint joinPoint, BindingInfo binding,
            FallbackPolicy fallbackPolicy, Exception exception) throws Throwable {
        return switch (fallbackPolicy) {
            case USE_DEFAULT -> {
                log.info("Falling back to default for {} due to: {}",
                        binding.getExtensionPointKey(), exception.getMessage());
                yield joinPoint.proceed();
            }
            case FAIL -> {
                throw new ExtensionPointException(
                        binding.getExtensionPointKey(),
                        TenantContext.getTenantId(),
                        "Customization failed and fallback policy is FAIL",
                        exception);
            }
            case RETRY -> {
                // Simple retry logic
                log.info("Retrying customization for {}", binding.getExtensionPointKey());
                try {
                    CustomizationResponse retry = customizationInvoker.invoke(binding, joinPoint.getArgs(), null);
                    if (retry.isSuccess()) {
                        yield convertResult(retry.getResult(), joinPoint);
                    }
                } catch (Exception e) {
                    log.warn("Retry also failed", e);
                }
                yield joinPoint.proceed();
            }
            case SKIP -> {
                log.info("Skipping extension point {} due to failure", binding.getExtensionPointKey());
                yield getDefaultReturnValue(joinPoint);
            }
        };
    }

    private Object convertResult(Object result, ProceedingJoinPoint joinPoint) {
        if (result == null) {
            return null;
        }

        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Class<?> returnType = signature.getReturnType();

        if (returnType.isInstance(result)) {
            return result;
        }

        // TODO: Add proper type conversion if needed
        return result;
    }

    private Object getDefaultReturnValue(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Class<?> returnType = signature.getReturnType();

        if (returnType.isPrimitive()) {
            if (returnType == boolean.class)
                return false;
            if (returnType == int.class)
                return 0;
            if (returnType == long.class)
                return 0L;
            if (returnType == double.class)
                return 0.0;
            if (returnType == float.class)
                return 0.0f;
        }

        return null;
    }
}