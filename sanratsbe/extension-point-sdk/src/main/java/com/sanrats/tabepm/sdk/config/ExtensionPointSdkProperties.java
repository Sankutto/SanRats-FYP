package com.sanrats.tabepm.sdk.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the Extension Point SDK.
 * 
 * Configure in application.yml:
 * 
 * <pre>
 * tabepm:
 *   sdk:
 *     enabled: true
 *     service-url: http://localhost:8085
 *     timeout-ms: 5000
 *     cache:
 *       ttl-minutes: 30
 *       max-size: 1000
 * </pre>
 */
@Data
@ConfigurationProperties(prefix = "tabepm.sdk")
public class ExtensionPointSdkProperties {

    /**
     * Enable/disable the SDK. Default: true
     */
    private boolean enabled = true;

    /**
     * TABEPM service base URL.
     */
    private String serviceUrl = "http://localhost:8085";

    /**
     * Default timeout for customization calls (milliseconds).
     */
    private int timeoutMs = 5000;

    /**
     * Number of retry attempts for failed customization calls.
     */
    private int retryAttempts = 1;

    /**
     * Cache configuration.
     */
    private CacheConfig cache = new CacheConfig();

    /**
     * Circuit breaker configuration.
     */
    private CircuitBreakerConfig circuitBreaker = new CircuitBreakerConfig();

    /**
     * Logging configuration.
     */
    private LoggingConfig logging = new LoggingConfig();

    @Data
    public static class CacheConfig {
        /**
         * TTL for cached bindings (minutes).
         */
        private int ttlMinutes = 30;

        /**
         * Maximum number of cached entries.
         */
        private int maxSize = 1000;

        /**
         * TTL for tenant configurations (seconds).
         */
        private int configTtlSeconds = 300;
    }

    @Data
    public static class CircuitBreakerConfig {
        /**
         * Enable circuit breaker.
         */
        private boolean enabled = true;

        /**
         * Failure threshold to open circuit.
         */
        private int failureThreshold = 5;

        /**
         * Wait duration before half-open (seconds).
         */
        private int waitDurationSeconds = 30;
    }

    @Data
    public static class LoggingConfig {
        /**
         * Log all extension point invocations.
         */
        private boolean logInvocations = true;

        /**
         * Log customization call details.
         */
        private boolean logCustomizationCalls = true;

        /**
         * Log cache hits/misses.
         */
        private boolean logCacheOperations = false;
    }
}