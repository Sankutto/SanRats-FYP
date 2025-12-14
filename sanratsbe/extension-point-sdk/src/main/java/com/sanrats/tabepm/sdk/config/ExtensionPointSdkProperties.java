package com.sanrats.tabepm.sdk.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the TABEPM Extension Point SDK.
 * 
 * <h2>Example Configuration:</h2>
 * <pre>{@code
 * tabepm:
 *   sdk:
 *     service-url: http://localhost:8085
 *     timeout-ms: 5000
 *     enabled: true
 *     cache:
 *       enabled: true
 *       ttl-minutes: 30
 *       max-size: 100
 *     fallback:
 *       default-policy: USE_DEFAULT
 *     circuit-breaker:
 *       enabled: true
 *       failure-threshold: 5
 *       wait-duration-ms: 30000
 * }</pre>
 */
@Data
@ConfigurationProperties(prefix = "tabepm.sdk")
public class ExtensionPointSdkProperties {
    
    /**
     * Whether the SDK is enabled.
     * If disabled, extension points will execute the original method directly.
     */
    private boolean enabled = true;
    
    /**
     * URL of the TABEPM service.
     */
    private String serviceUrl = "http://localhost:8085";
    
    /**
     * Default timeout for customization calls (milliseconds).
     */
    private int timeoutMs = 5000;
    
    /**
     * Default number of retries for failed customization calls.
     */
    private int retryCount = 1;
    
    /**
     * Cache configuration.
     */
    private CacheConfig cache = new CacheConfig();
    
    /**
     * Fallback configuration.
     */
    private FallbackConfig fallback = new FallbackConfig();
    
    /**
     * Circuit breaker configuration.
     */
    private CircuitBreakerConfig circuitBreaker = new CircuitBreakerConfig();
    
    /**
     * Logging configuration.
     */
    private LoggingConfig logging = new LoggingConfig();
    
    /**
     * Cache configuration for session customizations.
     */
    @Data
    public static class CacheConfig {
        /**
         * Whether caching is enabled.
         */
        private boolean enabled = true;
        
        /**
         * Time-to-live for cached bindings (minutes).
         */
        private int ttlMinutes = 30;
        
        /**
         * Maximum number of customization keys to cache.
         */
        private int maxSize = 100;
    }
    
    /**
     * Fallback configuration.
     */
    @Data
    public static class FallbackConfig {
        /**
         * Default fallback policy when not specified in annotation.
         */
        private String defaultPolicy = "USE_DEFAULT";
    }
    
    /**
     * Circuit breaker configuration.
     */
    @Data
    public static class CircuitBreakerConfig {
        /**
         * Whether circuit breaker is enabled.
         */
        private boolean enabled = true;
        
        /**
         * Number of failures before circuit opens.
         */
        private int failureThreshold = 5;
        
        /**
         * Time to wait before trying again (milliseconds).
         */
        private int waitDurationMs = 30000;
        
        /**
         * Failure rate threshold (percentage).
         */
        private int failureRateThreshold = 50;
        
        /**
         * Minimum number of calls before calculating failure rate.
         */
        private int minimumNumberOfCalls = 10;
        
        /**
         * Number of permitted calls in half-open state.
         */
        private int permittedNumberOfCallsInHalfOpenState = 3;
    }
    
    /**
     * Logging configuration.
     */
    @Data
    public static class LoggingConfig {
        /**
         * Whether to log extension point invocations.
         */
        private boolean logInvocations = true;
        
        /**
         * Whether to log customization call details.
         */
        private boolean logCustomizationCalls = true;
        
        /**
         * Whether to log fallback usage.
         */
        private boolean logFallbacks = true;
    }
}
