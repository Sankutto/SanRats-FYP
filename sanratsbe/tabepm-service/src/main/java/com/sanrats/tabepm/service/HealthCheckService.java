package com.sanrats.tabepm.service;

import com.sanrats.tabepm.entity.Customization;
import com.sanrats.tabepm.repository.CustomizationRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for checking the health of customization services.
 * Uses circuit breaker pattern to prevent cascading failures.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckService {

    private final CustomizationRepository customizationRepository;
    private final WebClient.Builder webClientBuilder;

    @Value("${customization.health-check.timeout-ms:3000}")
    private int healthCheckTimeoutMs;

    @Value("${customization.health-check.enabled:true}")
    private boolean healthCheckEnabled;

    /**
     * Cache of health status for each customization.
     * Key: customizationId, Value: healthy (true/false)
     */
    private final Map<String, Boolean> healthCache = new ConcurrentHashMap<>();

    /**
     * Check if a customization is healthy.
     * Returns cached value if available, or performs live check.
     */
    public boolean isHealthy(Customization customization) {
        if (!healthCheckEnabled) {
            return true; // Assume healthy if health checks are disabled
        }

        // Return cached value if available
        Boolean cached = healthCache.get(customization.getCustomizationId());
        if (cached != null) {
            return cached;
        }

        // Perform live check
        return checkHealth(customization);
    }

    /**
     * Check if a customization is healthy (by ID).
     */
    public boolean isHealthy(String customizationId) {
        Boolean cached = healthCache.get(customizationId);
        if (cached != null) {
            return cached;
        }

        return customizationRepository.findById(customizationId)
                .map(this::checkHealth)
                .orElse(false);
    }

    /**
     * Perform actual health check against customization service.
     */
    @CircuitBreaker(name = "customization-health", fallbackMethod = "healthCheckFallback")
    public boolean checkHealth(Customization customization) {
        String healthEndpoint = customization.getHealthCheckEndpoint();
        
        if (healthEndpoint == null || healthEndpoint.isEmpty()) {
            // No health endpoint configured, assume healthy
            log.debug("No health endpoint for {}, assuming healthy", customization.getCustomizationId());
            return true;
        }

        try {
            WebClient webClient = webClientBuilder.build();
            
            String response = webClient.get()
                    .uri(healthEndpoint)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofMillis(healthCheckTimeoutMs));

            boolean healthy = response != null;
            healthCache.put(customization.getCustomizationId(), healthy);
            
            log.debug("Health check for {}: {}", customization.getCustomizationId(), 
                    healthy ? "UP" : "DOWN");
            
            return healthy;

        } catch (Exception e) {
            log.warn("Health check failed for {}: {}", 
                    customization.getCustomizationId(), e.getMessage());
            healthCache.put(customization.getCustomizationId(), false);
            return false;
        }
    }

    /**
     * Fallback when circuit breaker is open.
     */
    @SuppressWarnings("unused")
    private boolean healthCheckFallback(Customization customization, Throwable t) {
        log.warn("Health check circuit breaker open for {}: {}", 
                customization.getCustomizationId(), t.getMessage());
        
        // Return cached value or assume unhealthy
        Boolean cached = healthCache.get(customization.getCustomizationId());
        return cached != null ? cached : false;
    }

    /**
     * Periodically check health of all active customizations.
     * Runs every minute by default.
     */
    @Scheduled(fixedRateString = "${customization.health-check.interval-ms:60000}")
    public void scheduledHealthCheck() {
        if (!healthCheckEnabled) {
            return;
        }

        log.debug("Running scheduled health check for all customizations");
        
        List<Customization> activeCustomizations = customizationRepository.findAllActive();
        
        for (Customization customization : activeCustomizations) {
            try {
                boolean healthy = checkHealth(customization);
                log.debug("Health check result for {}: {}", 
                        customization.getCustomizationId(), healthy ? "UP" : "DOWN");
            } catch (Exception e) {
                log.warn("Scheduled health check failed for {}: {}", 
                        customization.getCustomizationId(), e.getMessage());
            }
        }
    }

    /**
     * Get cached health status for all customizations.
     */
    public Map<String, Boolean> getAllHealthStatus() {
        return new ConcurrentHashMap<>(healthCache);
    }

    /**
     * Clear health cache (useful for testing).
     */
    public void clearCache() {
        healthCache.clear();
    }

    /**
     * Manually set health status (useful for testing).
     */
    public void setHealthStatus(String customizationId, boolean healthy) {
        healthCache.put(customizationId, healthy);
    }
}
