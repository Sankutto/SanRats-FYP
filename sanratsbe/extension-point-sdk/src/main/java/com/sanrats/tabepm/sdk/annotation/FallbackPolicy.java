package com.sanrats.tabepm.sdk.annotation;

/**
 * Defines what to do when a customization fails or is unavailable.
 */
public enum FallbackPolicy {
    /**
     * Use the default logic when customization fails.
     * This is the safest option and recommended for most cases.
     */
    USE_DEFAULT,

    /**
     * Propagate the failure - throw an exception.
     * Use when customization is critical and cannot be skipped.
     */
    FAIL,

    /**
     * Retry the customization before falling back.
     * Number of retries configured in SDK properties.
     */
    RETRY,

    /**
     * Skip the extension point entirely on failure.
     * For BEFORE: proceeds without customization
     * For AFTER: returns default result without post-processing
     * For REPLACE: runs default logic
     */
    SKIP
}