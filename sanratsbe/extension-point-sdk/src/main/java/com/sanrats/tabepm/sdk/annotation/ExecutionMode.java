package com.sanrats.tabepm.sdk.annotation;

/**
 * Defines when the customization logic executes relative to the original method.
 */
public enum ExecutionMode {
    
    /**
     * BEFORE mode: Customization runs BEFORE the original method.
     * 
     * Flow:
     * 1. Customization receives original method arguments
     * 2. Customization returns modified arguments (or same)
     * 3. Original method executes with (possibly modified) arguments
     * 4. Original method's result is returned
     * 
     * Use cases: Validation, data enrichment, pre-processing
     */
    BEFORE,
    
    /**
     * AFTER mode: Customization runs AFTER the original method.
     * 
     * Flow:
     * 1. Original method executes first
     * 2. Customization receives original method's result
     * 3. Customization returns modified result (or same)
     * 4. Modified result is returned to caller
     * 
     * Use cases: Post-processing, notifications, audit logging, enrichment
     */
    AFTER,
    
    /**
     * REPLACE mode: Customization REPLACES the original method entirely.
     * 
     * Flow:
     * 1. Customization receives original method arguments
     * 2. Customization handles all logic
     * 3. Customization result is returned to caller
     * 4. Original method is NEVER executed
     * 
     * Use cases: Complete business logic override, tenant-specific implementations
     * 
     * Fallback behavior:
     * - If customization fails and fallbackPolicy=USE_DEFAULT, original method executes
     * - If customization fails and fallbackPolicy=FAIL, exception is thrown
     */
    REPLACE
}
