package com.sanrats.tabepm.sdk.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Local in-memory cache for session customizations.
 * 
 * <p>Caches bindings fetched from TABEPM service to avoid repeated HTTP calls.
 * The cache key is the customization key (e.g., "techcorp-v2").</p>
 * 
 * <p>Uses Caffeine cache with configurable TTL and max size.</p>
 */
@Slf4j
@Component
public class BindingCache {
    
    private final Cache<String, SessionCustomizations> cache;
    private final ExtensionPointSdkProperties properties;
    
    public BindingCache(ExtensionPointSdkProperties properties) {
        this.properties = properties;
        
        this.cache = Caffeine.newBuilder()
                .maximumSize(properties.getCache().getMaxSize())
                .expireAfterWrite(properties.getCache().getTtlMinutes(), TimeUnit.MINUTES)
                .recordStats()
                .build();
        
        log.info("BindingCache initialized: maxSize={}, ttl={}min",
                properties.getCache().getMaxSize(),
                properties.getCache().getTtlMinutes());
    }
    
    /**
     * Get cached session customizations for a customization key.
     * 
     * @param customizationKey the customization key
     * @return Optional containing the cached data, or empty if not cached
     */
    public Optional<SessionCustomizations> get(String customizationKey) {
        if (!properties.getCache().isEnabled()) {
            return Optional.empty();
        }
        
        SessionCustomizations cached = cache.getIfPresent(customizationKey);
        if (cached != null) {
            log.debug("Cache HIT for customization key: {}", customizationKey);
            return Optional.of(cached);
        }
        
        log.debug("Cache MISS for customization key: {}", customizationKey);
        return Optional.empty();
    }
    
    /**
     * Cache session customizations.
     * 
     * @param customizationKey the customization key
     * @param customizations the data to cache
     */
    public void put(String customizationKey, SessionCustomizations customizations) {
        if (!properties.getCache().isEnabled()) {
            return;
        }
        
        // Build the binding map for fast lookup
        customizations.buildBindingMap();
        
        cache.put(customizationKey, customizations);
        log.debug("Cached {} bindings for customization key: {}", 
                customizations.getBindingCount(), customizationKey);
    }
    
    /**
     * Get a specific binding from cache.
     * 
     * @param customizationKey the customization key
     * @param extensionPointKey the extension point key
     * @return Optional containing the binding, or empty if not found
     */
    public Optional<BindingInfo> getBinding(String customizationKey, String extensionPointKey) {
        return get(customizationKey)
                .flatMap(session -> session.getBinding(extensionPointKey));
    }
    
    /**
     * Check if a customization key is cached.
     * 
     * @param customizationKey the customization key
     * @return true if cached
     */
    public boolean contains(String customizationKey) {
        return cache.getIfPresent(customizationKey) != null;
    }
    
    /**
     * Invalidate cached data for a customization key.
     * 
     * @param customizationKey the customization key
     */
    public void invalidate(String customizationKey) {
        cache.invalidate(customizationKey);
        log.debug("Invalidated cache for customization key: {}", customizationKey);
    }
    
    /**
     * Clear all cached data.
     */
    public void clear() {
        cache.invalidateAll();
        log.info("Cleared all cached bindings");
    }
    
    /**
     * Get cache statistics.
     * 
     * @return cache stats string
     */
    public String getStats() {
        var stats = cache.stats();
        return String.format(
                "Cache Stats: hitRate=%.2f%%, hits=%d, misses=%d, size=%d",
                stats.hitRate() * 100,
                stats.hitCount(),
                stats.missCount(),
                cache.estimatedSize()
        );
    }
}
