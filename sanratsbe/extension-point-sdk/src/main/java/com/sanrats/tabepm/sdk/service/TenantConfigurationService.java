package com.sanrats.tabepm.sdk.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.common.multitenancy.TenantContext;
import com.sanrats.tabepm.sdk.client.TabepmClient;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for fetching tenant-specific configurations from TABEPM service.
 * 
 * This service uses TenantContext from the common module to get current tenant.
 * 
 * Usage:
 * 
 * <pre>
 * {@code
 * @Autowired
 * private TenantConfigurationService configService;
 * 
 * // Get string config
 * String prefix = configService.getConfig("employee.id_prefix", "EMP");
 * 
 * // Get integer config
 * int maxDays = configService.getIntConfig("leave.max_annual_days", 20);
 * 
 * // Get boolean config
 * boolean carryover = configService.getBoolConfig("leave.carryover_enabled", false);
 * }
 * </pre>
 */
@Service
public class TenantConfigurationService {

    private static final Logger log = LoggerFactory.getLogger(TenantConfigurationService.class);

    private final TabepmClient tabepmClient;
    private final ObjectMapper objectMapper;
    private final ExtensionPointSdkProperties properties;

    // Cache: tenantId -> (configKey -> CacheEntry)
    private final Map<String, Map<String, ConfigCacheEntry>> configCache = new ConcurrentHashMap<>();

    public TenantConfigurationService(TabepmClient tabepmClient,
            ObjectMapper objectMapper,
            ExtensionPointSdkProperties properties) {
        this.tabepmClient = tabepmClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    // ==================== Public API ====================

    /**
     * Get a string configuration value for the current tenant.
     */
    public String getConfig(String key, String defaultValue) {
        try {
            String tenantId = TenantContext.getTenantId();
            if (tenantId == null) {
                log.debug("No tenant context, returning default for key: {}", key);
                return defaultValue;
            }

            String value = getConfigValue(tenantId, key);
            return value != null ? value : defaultValue;
        } catch (Exception e) {
            log.warn("Error fetching config '{}', returning default: {}", key, e.getMessage());
            return defaultValue;
        }
    }

    /**
     * Get an integer configuration value for the current tenant.
     */
    public int getIntConfig(String key, int defaultValue) {
        String value = getConfig(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            log.warn("Config '{}' value '{}' is not a valid integer", key, value);
            return defaultValue;
        }
    }

    /**
     * Get a long configuration value for the current tenant.
     */
    public long getLongConfig(String key, long defaultValue) {
        String value = getConfig(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            log.warn("Config '{}' value '{}' is not a valid long", key, value);
            return defaultValue;
        }
    }

    /**
     * Get a double configuration value for the current tenant.
     */
    public double getDoubleConfig(String key, double defaultValue) {
        String value = getConfig(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            log.warn("Config '{}' value '{}' is not a valid double", key, value);
            return defaultValue;
        }
    }

    /**
     * Get a boolean configuration value for the current tenant.
     */
    public boolean getBoolConfig(String key, boolean defaultValue) {
        String value = getConfig(key, null);
        if (value == null) {
            return defaultValue;
        }
        return "true".equalsIgnoreCase(value.trim()) || "1".equals(value.trim());
    }

    /**
     * Get a JSON configuration value as a Map.
     */
    public Map<String, Object> getJsonConfig(String key) {
        String value = getConfig(key, null);
        if (value == null) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(value, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            log.warn("Config '{}' is not valid JSON: {}", key, e.getMessage());
            return Map.of();
        }
    }

    /**
     * Get the current tenant ID from context.
     */
    public String getCurrentTenantId() {
        return TenantContext.getTenantId();
    }

    /**
     * Get the current customization key from context.
     */
    public String getCurrentCustomizationKey() {
        return TenantContext.getCustomizationKey();
    }

    /**
     * Clear the configuration cache for the current tenant.
     */
    public void clearCache() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            configCache.remove(tenantId);
            log.debug("Cleared config cache for tenant: {}", tenantId);
        }
    }

    /**
     * Clear the entire configuration cache.
     */
    public void clearAllCache() {
        configCache.clear();
        log.debug("Cleared all config cache");
    }

    // ==================== Internal Methods ====================

    private String getConfigValue(String tenantId, String key) {
        // Check cache first
        Map<String, ConfigCacheEntry> tenantCache = configCache.get(tenantId);
        if (tenantCache != null) {
            ConfigCacheEntry entry = tenantCache.get(key);
            if (entry != null && !entry.isExpired()) {
                log.trace("Config cache hit: tenant={} key={}", tenantId, key);
                return entry.getValue();
            }
        }

        // Fetch from TABEPM service
        String value = tabepmClient.fetchConfiguration(tenantId, key);

        // Cache the result
        cacheConfig(tenantId, key, value);

        return value;
    }

    private void cacheConfig(String tenantId, String key, String value) {
        int ttlSeconds = properties.getCache().getConfigTtlSeconds();
        configCache.computeIfAbsent(tenantId, k -> new ConcurrentHashMap<>())
                .put(key, new ConfigCacheEntry(value, ttlSeconds));
    }

    // ==================== Inner Class ====================

    private static class ConfigCacheEntry {
        private final String value;
        private final long expiresAt;

        ConfigCacheEntry(String value, int ttlSeconds) {
            this.value = value;
            this.expiresAt = System.currentTimeMillis() + (ttlSeconds * 1000L);
        }

        String getValue() {
            return value;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}