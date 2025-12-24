package com.sanrats.tabepm.sdk.cache;

import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Local cache for session customizations.
 * Caches binding information by customization key.
 */
@Component
public class BindingCache {

    private static final Logger log = LoggerFactory.getLogger(BindingCache.class);

    private final ExtensionPointSdkProperties properties;

    // Cache: customizationKey -> CacheEntry
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public BindingCache(ExtensionPointSdkProperties properties) {
        this.properties = properties;
    }

    /**
     * Get cached customizations for a key.
     * Returns null if not cached or expired.
     */
    public SessionCustomizations get(String customizationKey) {
        if (customizationKey == null) {
            return null;
        }

        CacheEntry entry = cache.get(customizationKey);
        if (entry == null) {
            log.debug("Cache miss for key: {}", customizationKey);
            return null;
        }

        if (entry.isExpired()) {
            log.debug("Cache entry expired for key: {}", customizationKey);
            cache.remove(customizationKey);
            return null;
        }

        log.debug("Cache hit for key: {}", customizationKey);
        return entry.getValue();
    }

    /**
     * Put customizations in cache.
     */
    public void put(String customizationKey, SessionCustomizations customizations) {
        if (customizationKey == null || customizations == null) {
            return;
        }

        // Check cache size limit
        if (cache.size() >= properties.getCache().getMaxSize()) {
            evictOldest();
        }

        long ttlMs = properties.getCache().getTtlMinutes() * 60 * 1000L;
        cache.put(customizationKey, new CacheEntry(customizations, ttlMs));
        log.debug("Cached customizations for key: {}", customizationKey);
    }

    /**
     * Remove from cache.
     */
    public void remove(String customizationKey) {
        cache.remove(customizationKey);
        log.debug("Removed from cache: {}", customizationKey);
    }

    /**
     * Clear entire cache.
     */
    public void clear() {
        cache.clear();
        log.info("Cache cleared");
    }

    /**
     * Get cache size.
     */
    public int size() {
        return cache.size();
    }

    private void evictOldest() {
        // Simple eviction: remove first expired, or first entry
        String keyToRemove = null;
        long oldestTime = Long.MAX_VALUE;

        for (Map.Entry<String, CacheEntry> entry : cache.entrySet()) {
            if (entry.getValue().isExpired()) {
                keyToRemove = entry.getKey();
                break;
            }
            if (entry.getValue().getCreatedAt() < oldestTime) {
                oldestTime = entry.getValue().getCreatedAt();
                keyToRemove = entry.getKey();
            }
        }

        if (keyToRemove != null) {
            cache.remove(keyToRemove);
            log.debug("Evicted cache entry: {}", keyToRemove);
        }
    }

    /**
     * Cache entry with TTL.
     */
    private static class CacheEntry {
        private final SessionCustomizations value;
        private final long createdAt;
        private final long expiresAt;

        CacheEntry(SessionCustomizations value, long ttlMs) {
            this.value = value;
            this.createdAt = System.currentTimeMillis();
            this.expiresAt = createdAt + ttlMs;
        }

        SessionCustomizations getValue() {
            return value;
        }

        long getCreatedAt() {
            return createdAt;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}