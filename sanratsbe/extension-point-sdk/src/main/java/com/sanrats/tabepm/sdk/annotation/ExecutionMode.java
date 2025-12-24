package com.sanrats.tabepm.sdk.annotation;

/**
 * Defines when a customization executes relative to the default logic.
 */
public enum ExecutionMode {
    /**
     * Customization runs BEFORE default logic.
     * Can modify input or short-circuit execution.
     * Default logic runs after unless customization returns a result.
     */
    BEFORE,

    /**
     * Customization runs AFTER default logic.
     * Can modify or enhance the result from default logic.
     * Receives default result in ExtensionContext.previousResults.
     */
    AFTER,

    /**
     * Customization REPLACES default logic entirely.
     * Default logic does NOT run.
     * Customization is fully responsible for the result.
     */
    REPLACE
}