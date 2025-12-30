package com.sanrats.tabepm.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

/**
 * Service for managing cache invalidation.
 * Provides explicit methods to invalidate specific cache entries
 * when data changes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final CacheManager cacheManager;

    // =====================================================
    // Cache Names (must match CacheConfig)
    // =====================================================

    // Resolution & Runtime
    public static final String RESOLUTIONS_CACHE = "resolutions";

    // Tenant Configuration
    public static final String TENANT_CONFIGS_CACHE = "tenantConfigs";
    public static final String TENANT_MERGED_CONFIGS_CACHE = "tenantMergedConfigs";
    public static final String TENANT_SIMPLE_CONFIGS_CACHE = "tenantSimpleConfigs";

    // Session & Health
    public static final String SESSION_CUSTOMIZATIONS_CACHE = "sessionCustomizations";
    public static final String HEALTH_STATUS_CACHE = "healthStatus";

    /**
     * Invalidate resolution cache for a specific tenant/extension point.
     * Called when a binding is created, updated, or deleted.
     */
    public void invalidateResolution(String tenantId, String extensionPointKey) {
        String cacheKey = tenantId + ":" + extensionPointKey;
        evictFromCache(RESOLUTIONS_CACHE, cacheKey);
        log.debug("Invalidated resolution cache for key: {}", cacheKey);
    }

    /**
     * Invalidate session customizations cache for a specific customization key.
     * Called when a binding is created, updated, or deleted.
     */
    public void invalidateSessionCustomizations(String customizationKey) {
        evictFromCache(SESSION_CUSTOMIZATIONS_CACHE, customizationKey);
        log.debug("Invalidated session customizations cache for key: {}", customizationKey);
    }

    /**
     * Invalidate all resolution caches for a tenant.
     * Called when a tenant is deactivated or deleted.
     */
    public void invalidateAllResolutionsForTenant(String tenantId) {
        // Since we can't easily iterate cache keys, clear the entire cache
        // In production, consider using Redis SCAN for prefix-based deletion
        clearCache(RESOLUTIONS_CACHE);
        log.info("Cleared resolution cache (tenant {} deactivated)", tenantId);
    }

    /**
     * Invalidate tenant configuration cache.
     * Called when bindings for a tenant change.
     */
    public void invalidateTenantConfig(String tenantId) {
        evictFromCache(TENANT_CONFIGS_CACHE, tenantId);
        log.debug("Invalidated tenant config cache for: {}", tenantId);
    }

    /**
     * Invalidate tenant merged configurations cache.
     * Called when tenant configuration overrides change.
     */
    public void invalidateTenantMergedConfig(String tenantId) {
        evictFromCache(TENANT_MERGED_CONFIGS_CACHE, tenantId);
        evictFromCache(TENANT_SIMPLE_CONFIGS_CACHE, tenantId);
        log.debug("Invalidated tenant merged/simple config caches for: {}", tenantId);
    }

    /**
     * Invalidate all configuration-related caches for a tenant.
     * Called when significant tenant configuration changes occur.
     */
    public void invalidateAllTenantCaches(String tenantId) {
        invalidateTenantConfig(tenantId);
        invalidateTenantMergedConfig(tenantId);
        log.debug("Invalidated all tenant caches for: {}", tenantId);
    }

    /**
     * Invalidate health status cache for a customization.
     */
    public void invalidateHealthStatus(String customizationId) {
        evictFromCache(HEALTH_STATUS_CACHE, customizationId);
        log.debug("Invalidated health status cache for: {}", customizationId);
    }

    /**
     * Clear all caches.
     * Used for recovery scenarios or admin operations.
     */
    public void clearAllCaches() {
        clearCache(RESOLUTIONS_CACHE);
        clearCache(TENANT_CONFIGS_CACHE);
        clearCache(TENANT_MERGED_CONFIGS_CACHE);
        clearCache(TENANT_SIMPLE_CONFIGS_CACHE);
        clearCache(HEALTH_STATUS_CACHE);
        clearCache(SESSION_CUSTOMIZATIONS_CACHE);
        log.info("Cleared all caches");
    }

    /**
     * Evict a specific key from a cache.
     */
    private void evictFromCache(String cacheName, Object key) {
        try {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.evict(key);
            }
        } catch (Exception e) {
            log.warn("Failed to evict key {} from cache {}: {}", key, cacheName, e.getMessage());
        }
    }

    /**
     * Clear entire cache.
     */
    private void clearCache(String cacheName) {
        try {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
            }
        } catch (Exception e) {
            log.warn("Failed to clear cache {}: {}", cacheName, e.getMessage());
        }
    }

    /**
     * Get cache statistics (for monitoring).
     */
    public String getCacheStats() {
        StringBuilder stats = new StringBuilder();
        stats.append("Cache Status:\n");

        for (String cacheName : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                stats.append("  - ").append(cacheName).append(": available\n");
            }
        }

        return stats.toString();
    }
}