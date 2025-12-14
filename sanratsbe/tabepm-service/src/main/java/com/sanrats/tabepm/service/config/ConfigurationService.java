package com.sanrats.tabepm.service.config;

import com.sanrats.tabepm.dto.config.*;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.entity.config.ConfigurationDefault;
import com.sanrats.tabepm.entity.config.TenantConfiguration;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.TenantRepository;
import com.sanrats.tabepm.repository.config.ConfigurationDefaultRepository;
import com.sanrats.tabepm.repository.config.TenantConfigurationRepository;
import com.sanrats.tabepm.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for managing tenant configurations.
 * Handles both system defaults and tenant-specific overrides.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigurationService {

    private final ConfigurationDefaultRepository defaultRepository;
    private final TenantConfigurationRepository tenantConfigRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    // ========================================================================
    // Default Configuration Operations
    // ========================================================================

    /**
     * Get all configuration defaults.
     */
    @Transactional(readOnly = true)
    public List<ConfigurationDefaultDTO> getAllDefaults() {
        return defaultRepository.findAllByOrderByCategoryAscConfigKeyAsc()
                .stream()
                .map(ConfigurationDefaultDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get a specific default configuration.
     */
    @Transactional(readOnly = true)
    public ConfigurationDefaultDTO getDefault(String configKey) {
        return defaultRepository.findByConfigKey(configKey)
                .map(ConfigurationDefaultDTO::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configKey));
    }

    /**
     * Get all configurations for a specific category.
     */
    @Transactional(readOnly = true)
    public List<ConfigurationDefaultDTO> getDefaultsByCategory(String category) {
        return defaultRepository.findByCategoryOrderByConfigKey(category)
                .stream()
                .map(ConfigurationDefaultDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get all available categories.
     */
    @Transactional(readOnly = true)
    public List<String> getAllCategories() {
        return defaultRepository.findAllCategories();
    }

    /**
     * Get only editable configurations (that tenants can override).
     */
    @Transactional(readOnly = true)
    public List<ConfigurationDefaultDTO> getEditableDefaults() {
        return defaultRepository.findByIsEditableTrue()
                .stream()
                .map(ConfigurationDefaultDTO::fromEntity)
                .collect(Collectors.toList());
    }

    // ========================================================================
    // Tenant Configuration Operations
    // ========================================================================

    /**
     * Get merged (effective) configuration for a tenant.
     * Combines system defaults with tenant-specific overrides.
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "tenantMergedConfigs", key = "#tenantId", unless = "#result == null")
    public MergedConfigurationDTO getMergedConfiguration(String tenantId) {
        log.debug("Building merged configuration for tenant: {}", tenantId);

        // Validate tenant exists
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        // Get all defaults
        List<ConfigurationDefault> defaults = defaultRepository.findAll();

        // Get tenant overrides
        Map<String, TenantConfiguration> overrides = tenantConfigRepository.findByTenantId(tenantId)
                .stream()
                .collect(Collectors.toMap(TenantConfiguration::getConfigKey, tc -> tc));

        // Build merged configuration
        Map<String, MergedConfigurationDTO.ConfigValue> mergedConfigs = new LinkedHashMap<>();
        int overrideCount = 0;

        for (ConfigurationDefault def : defaults) {
            TenantConfiguration override = overrides.get(def.getConfigKey());

            if (override != null) {
                // Tenant has override
                mergedConfigs.put(def.getConfigKey(), MergedConfigurationDTO.ConfigValue.fromOverride(
                        override.getConfigValue(),
                        def.getConfigValue(),
                        def.getDataType().name(),
                        def.getCategory(),
                        def.getDescription(),
                        def.getIsEditable()));
                overrideCount++;
            } else {
                // Use default
                mergedConfigs.put(def.getConfigKey(), MergedConfigurationDTO.ConfigValue.fromDefault(
                        def.getConfigValue(),
                        def.getDataType().name(),
                        def.getCategory(),
                        def.getDescription(),
                        def.getIsEditable()));
            }
        }

        return MergedConfigurationDTO.builder()
                .tenantId(tenantId)
                .tenantName(tenant.getTenantName())
                .configurations(mergedConfigs)
                .totalConfigurations(defaults.size())
                .overriddenConfigurations(overrideCount)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    /**
     * Get simplified configuration map for SDK/session use.
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "tenantSimpleConfigs", key = "#tenantId", unless = "#result == null")
    public Map<String, String> getSimplifiedConfiguration(String tenantId) {
        MergedConfigurationDTO merged = getMergedConfiguration(tenantId);
        Map<String, String> simple = new HashMap<>();
        merged.getConfigurations().forEach((key, cv) -> simple.put(key, cv.getValue()));
        return simple;
    }

    /**
     * Get a specific configuration value for a tenant.
     */
    @Transactional(readOnly = true)
    public String getConfigValue(String tenantId, String configKey) {
        // Check tenant override first
        Optional<TenantConfiguration> override = tenantConfigRepository
                .findByTenantIdAndConfigKey(tenantId, configKey);

        if (override.isPresent()) {
            return override.get().getConfigValue();
        }

        // Fall back to default
        return defaultRepository.findByConfigKey(configKey)
                .map(ConfigurationDefault::getConfigValue)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configKey));
    }

    /**
     * Get a specific configuration value with fallback.
     */
    @Transactional(readOnly = true)
    public String getConfigValue(String tenantId, String configKey, String fallback) {
        try {
            return getConfigValue(tenantId, configKey);
        } catch (ResourceNotFoundException e) {
            return fallback;
        }
    }

    /**
     * Get integer configuration value.
     */
    @Transactional(readOnly = true)
    public int getIntConfig(String tenantId, String configKey, int fallback) {
        try {
            return Integer.parseInt(getConfigValue(tenantId, configKey));
        } catch (Exception e) {
            return fallback;
        }
    }

    /**
     * Get boolean configuration value.
     */
    @Transactional(readOnly = true)
    public boolean getBoolConfig(String tenantId, String configKey, boolean fallback) {
        try {
            return Boolean.parseBoolean(getConfigValue(tenantId, configKey));
        } catch (Exception e) {
            return fallback;
        }
    }

    /**
     * Get decimal configuration value.
     */
    @Transactional(readOnly = true)
    public double getDecimalConfig(String tenantId, String configKey, double fallback) {
        try {
            return Double.parseDouble(getConfigValue(tenantId, configKey));
        } catch (Exception e) {
            return fallback;
        }
    }

    /**
     * Set a tenant-specific configuration override.
     */
    @Transactional
    @CacheEvict(value = { "tenantMergedConfigs", "tenantSimpleConfigs" }, key = "#tenantId")
    public TenantConfigurationDTO.UpdateResponse setTenantConfig(
            String tenantId, String configKey, String value, String updatedBy) {

        log.info("Setting configuration {} = {} for tenant {} by {}", configKey, value, tenantId, updatedBy);

        // Validate tenant exists
        if (!tenantRepository.existsById(tenantId)) {
            throw new ResourceNotFoundException("Tenant not found: " + tenantId);
        }

        // Validate configuration key exists and is editable
        ConfigurationDefault configDefault = defaultRepository.findByConfigKey(configKey)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configKey));

        if (!configDefault.getIsEditable()) {
            throw new ValidationException("Configuration is not editable: " + configKey);
        }

        // Validate value against data type
        if (!configDefault.isValidValue(value)) {
            throw new ValidationException(String.format(
                    "Invalid value '%s' for configuration '%s' of type %s",
                    value, configKey, configDefault.getDataType()));
        }

        // Get previous value if exists
        String previousValue = tenantConfigRepository.findByTenantIdAndConfigKey(tenantId, configKey)
                .map(TenantConfiguration::getConfigValue)
                .orElse(configDefault.getConfigValue());

        // Create or update tenant configuration
        TenantConfiguration tenantConfig = tenantConfigRepository
                .findByTenantIdAndConfigKey(tenantId, configKey)
                .orElse(TenantConfiguration.builder()
                        .tenantId(tenantId)
                        .configKey(configKey)
                        .build());

        tenantConfig.setConfigValue(value);
        tenantConfig.setUpdatedBy(updatedBy);
        tenantConfigRepository.save(tenantConfig);

        // Audit log
        auditService.logChange(
                "TENANT_CONFIGURATION",
                tenantId + ":" + configKey,
                tenantConfig.getId() == null ? "CREATE" : "UPDATE",
                Map.of("key", configKey, "value", previousValue),
                Map.of("key", configKey, "value", value),
                updatedBy);

        return TenantConfigurationDTO.UpdateResponse.builder()
                .tenantId(tenantId)
                .configKey(configKey)
                .configValue(value)
                .previousValue(previousValue)
                .source("TENANT_OVERRIDE")
                .updatedAt(LocalDateTime.now())
                .build();
    }

    /**
     * Remove a tenant-specific configuration override (revert to default).
     */
    @Transactional
    @CacheEvict(value = { "tenantMergedConfigs", "tenantSimpleConfigs" }, key = "#tenantId")
    public void removeTenantConfig(String tenantId, String configKey, String removedBy) {
        log.info("Removing configuration override {} for tenant {} by {}", configKey, tenantId, removedBy);

        Optional<TenantConfiguration> existing = tenantConfigRepository
                .findByTenantIdAndConfigKey(tenantId, configKey);

        if (existing.isEmpty()) {
            throw new ResourceNotFoundException("No override found for configuration: " + configKey);
        }

        TenantConfiguration config = existing.get();

        // Audit log
        auditService.logChange(
                "TENANT_CONFIGURATION",
                tenantId + ":" + configKey,
                "DELETE",
                Map.of("key", configKey, "value", config.getConfigValue()),
                null,
                removedBy);

        tenantConfigRepository.delete(config);
    }

    /**
     * Get all tenant overrides for a tenant.
     */
    @Transactional(readOnly = true)
    public List<TenantConfigurationDTO> getTenantOverrides(String tenantId) {
        return tenantConfigRepository.findByTenantIdOrderByConfigKey(tenantId)
                .stream()
                .map(TenantConfigurationDTO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Get configurations grouped by category for a tenant.
     */
    @Transactional(readOnly = true)
    public MergedConfigurationDTO.GroupedByCategory getConfigurationsByCategory(String tenantId) {
        MergedConfigurationDTO merged = getMergedConfiguration(tenantId);

        Map<String, List<MergedConfigurationDTO.GroupedByCategory.ConfigEntry>> grouped = merged.getConfigurations()
                .entrySet().stream()
                .map(e -> MergedConfigurationDTO.GroupedByCategory.ConfigEntry.builder()
                        .key(e.getKey())
                        .value(e.getValue().getValue())
                        .dataType(e.getValue().getDataType())
                        .description(e.getValue().getDescription())
                        .isEditable(e.getValue().getIsEditable())
                        .source(e.getValue().getSource())
                        .build())
                .collect(Collectors.groupingBy(
                        entry -> merged.getConfigurations().get(entry.getKey()).getCategory()));

        return MergedConfigurationDTO.GroupedByCategory.builder()
                .tenantId(tenantId)
                .categories(grouped)
                .build();
    }

    /**
     * Bulk set configurations for a tenant.
     */
    @Transactional
    @CacheEvict(value = { "tenantMergedConfigs", "tenantSimpleConfigs" }, key = "#tenantId")
    public List<TenantConfigurationDTO.UpdateResponse> bulkSetConfigurations(
            String tenantId, Map<String, String> configurations, String updatedBy) {

        List<TenantConfigurationDTO.UpdateResponse> results = new ArrayList<>();

        for (Map.Entry<String, String> entry : configurations.entrySet()) {
            try {
                results.add(setTenantConfig(tenantId, entry.getKey(), entry.getValue(), updatedBy));
            } catch (Exception e) {
                log.error("Failed to set configuration {} for tenant {}: {}",
                        entry.getKey(), tenantId, e.getMessage());
            }
        }

        return results;
    }

    /**
     * Reset all tenant configurations to defaults.
     */
    @Transactional
    @CacheEvict(value = { "tenantMergedConfigs", "tenantSimpleConfigs" }, key = "#tenantId")
    public int resetTenantConfigurations(String tenantId, String resetBy) {
        log.info("Resetting all configurations for tenant {} by {}", tenantId, resetBy);

        // Audit log
        auditService.logChange(
                "TENANT_CONFIGURATION",
                tenantId,
                "RESET_ALL",
                Map.of("tenantId", tenantId),
                null,
                resetBy);

        return tenantConfigRepository.deleteAllByTenantId(tenantId);
    }
}