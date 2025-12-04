package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.SyncDTO;
import com.sanrats.tabepm.entity.ExtensionBinding;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

/**
 * Service for synchronizing binding changes with the middleware.
 * When bindings are created, updated, or deleted, this service
 * notifies the middleware to refresh its cache.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SyncService {

    private final WebClient.Builder webClientBuilder;
    private final CacheManager cacheManager;

    @Value("${middleware.url:http://localhost:8080}")
    private String middlewareUrl;

    @Value("${middleware.sync-endpoint:/api/cache/refresh}")
    private String syncEndpoint;

    @Value("${middleware.timeout-ms:5000}")
    private int timeoutMs;

    /**
     * Notify middleware that a binding was created.
     */
    @Async
    public void notifyBindingCreated(ExtensionBinding binding) {
        SyncDTO syncDTO = SyncDTO.forCreate(
                binding.getTenantId(),
                binding.getExtensionPointKey(),
                binding.getCustomization().getCustomizationId(),
                binding.getCustomization().getServiceEndpoint(),
                binding.getEffectiveTimeoutMs(),
                binding.getFallbackPolicy()
        );

        sendSyncNotification(syncDTO);
        invalidateLocalCache(binding.getTenantId(), binding.getExtensionPointKey());
    }

    /**
     * Notify middleware that a binding was updated.
     */
    @Async
    public void notifyBindingUpdated(ExtensionBinding binding) {
        SyncDTO syncDTO = SyncDTO.forUpdate(
                binding.getTenantId(),
                binding.getExtensionPointKey(),
                binding.getCustomization().getCustomizationId(),
                binding.getCustomization().getServiceEndpoint(),
                binding.getEffectiveTimeoutMs(),
                binding.getFallbackPolicy(),
                binding.getIsActive()
        );

        sendSyncNotification(syncDTO);
        invalidateLocalCache(binding.getTenantId(), binding.getExtensionPointKey());
    }

    /**
     * Notify middleware that a binding was deleted.
     */
    @Async
    public void notifyBindingDeleted(String tenantId, String extensionPointKey) {
        SyncDTO syncDTO = SyncDTO.forDelete(tenantId, extensionPointKey);

        sendSyncNotification(syncDTO);
        invalidateLocalCache(tenantId, extensionPointKey);
    }

    /**
     * Send sync notification to middleware.
     */
    @CircuitBreaker(name = "middleware-sync", fallbackMethod = "syncFallback")
    private void sendSyncNotification(SyncDTO syncDTO) {
        String url = middlewareUrl + syncEndpoint;

        try {
            log.debug("Sending sync notification to middleware: {} - action={}, tenant={}, ep={}",
                    url, syncDTO.getAction(), syncDTO.getTenantId(), syncDTO.getExtensionPointKey());

            WebClient webClient = webClientBuilder.build();

            webClient.post()
                    .uri(url)
                    .bodyValue(syncDTO)
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block(Duration.ofMillis(timeoutMs));

            log.info("Sync notification sent successfully: action={}, tenant={}, ep={}",
                    syncDTO.getAction(), syncDTO.getTenantId(), syncDTO.getExtensionPointKey());

        } catch (Exception e) {
            log.error("Failed to send sync notification to middleware: {}", e.getMessage());
            throw e; // Re-throw to trigger circuit breaker
        }
    }

    /**
     * Fallback when middleware sync fails.
     */
    @SuppressWarnings("unused")
    private void syncFallback(SyncDTO syncDTO, Throwable t) {
        log.warn("Middleware sync failed (circuit breaker open): action={}, tenant={}, ep={}, error={}",
                syncDTO.getAction(), syncDTO.getTenantId(), syncDTO.getExtensionPointKey(), 
                t.getMessage());

        // The middleware will eventually sync via periodic full refresh
        // or next startup. Log this for monitoring.
    }

    /**
     * Invalidate local resolution cache.
     */
    private void invalidateLocalCache(String tenantId, String extensionPointKey) {
        try {
            var cache = cacheManager.getCache("resolutions");
            if (cache != null) {
                String cacheKey = tenantId + ":" + extensionPointKey;
                cache.evict(cacheKey);
                log.debug("Evicted local cache for key: {}", cacheKey);
            }
        } catch (Exception e) {
            log.warn("Failed to evict local cache: {}", e.getMessage());
        }
    }

    /**
     * Force full sync of all bindings (for recovery scenarios).
     */
    @Async
    public void forceFullSync() {
        log.info("Forcing full sync with middleware");
        
        // Clear all local cache
        try {
            var cache = cacheManager.getCache("resolutions");
            if (cache != null) {
                cache.clear();
                log.info("Cleared all resolution cache");
            }
        } catch (Exception e) {
            log.warn("Failed to clear cache: {}", e.getMessage());
        }

        // Middleware will fetch all bindings on next resolution request
        // or via its periodic sync mechanism
    }
}
