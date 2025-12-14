package com.sanrats.tabepm.sdk.annotation;

/**
 * Defines what happens when a customization call fails or is unavailable.
 */
public enum FallbackPolicy {
    
    /**
     * USE_DEFAULT: If customization fails, execute the original method.
     * 
     * This is the safest option and recommended for most use cases.
     * Ensures the system continues to function even if customization services are down.
     */
    USE_DEFAULT,
    
    /**
     * FAIL: If customization fails, throw an exception.
     * 
     * Use this when the customization is critical and the operation
     * should not proceed without it. The exception will propagate to the caller.
     */
    FAIL,
    
    /**
     * SKIP: Skip the customization silently and execute the original method.
     * 
     * Similar to USE_DEFAULT but does not log warnings.
     * Use for optional customizations that are "nice to have" but not critical.
     */
    SKIP
}
