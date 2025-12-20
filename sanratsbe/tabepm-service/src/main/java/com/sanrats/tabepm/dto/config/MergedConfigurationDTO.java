package com.sanrats.tabepm.dto.config;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO representing a tenant's effective (merged) configuration.
 * Combines system defaults with tenant-specific overrides.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MergedConfigurationDTO {

    private String tenantId;
    private String tenantName;
    private Map<String, ConfigValue> configurations;
    private int totalConfigurations;
    private int overriddenConfigurations;
    private LocalDateTime generatedAt;

    /**
     * Represents a single configuration value with its source.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ConfigValue {
        private String value;
        private String dataType;
        private String category;
        private String description;
        private ConfigSource source;
        private Boolean isEditable;
        private String defaultValue; // Original default if overridden

        public enum ConfigSource {
            SYSTEM_DEFAULT,
            TENANT_OVERRIDE
        }

        /**
         * Create a config value from system default.
         */
        public static ConfigValue fromDefault(String value, String dataType, String category,
                String description, Boolean isEditable) {
            return ConfigValue.builder()
                    .value(value)
                    .dataType(dataType)
                    .category(category)
                    .description(description)
                    .source(ConfigSource.SYSTEM_DEFAULT)
                    .isEditable(isEditable)
                    .defaultValue(value)
                    .build();
        }

        /**
         * Create a config value from tenant override.
         */
        public static ConfigValue fromOverride(String value, String defaultValue, String dataType,
                String category, String description, Boolean isEditable) {
            return ConfigValue.builder()
                    .value(value)
                    .dataType(dataType)
                    .category(category)
                    .description(description)
                    .source(ConfigSource.TENANT_OVERRIDE)
                    .isEditable(isEditable)
                    .defaultValue(defaultValue)
                    .build();
        }
    }

    /**
     * Simplified configuration map for session response.
     * Only contains key-value pairs without metadata.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SimplifiedConfigs {
        private String tenantId;
        private Map<String, String> configurations;

        public static SimplifiedConfigs from(MergedConfigurationDTO merged) {
            Map<String, String> simpleMap = new java.util.HashMap<>();
            merged.getConfigurations().forEach((key, cv) -> simpleMap.put(key, cv.getValue()));
            return SimplifiedConfigs.builder()
                    .tenantId(merged.getTenantId())
                    .configurations(simpleMap)
                    .build();
        }
    }

    /**
     * Configuration grouped by category.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class GroupedByCategory {
        private String tenantId;
        private Map<String, List<ConfigEntry>> categories;

        @Data
        @NoArgsConstructor
        @AllArgsConstructor
        @Builder
        public static class ConfigEntry {
            private String key;
            private String value;
            private String dataType;
            private String description;
            private Boolean isEditable;
            private ConfigValue.ConfigSource source;
        }
    }

    /**
     * Category summary.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CategorySummary {
        private String category;
        private int totalConfigurations;
        private int overriddenConfigurations;
        private List<String> configKeys;
    }
}