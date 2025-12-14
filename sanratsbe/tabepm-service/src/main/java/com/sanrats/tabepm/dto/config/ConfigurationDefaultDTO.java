package com.sanrats.tabepm.dto.config;

import com.sanrats.tabepm.entity.config.ConfigurationDefault;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO for configuration defaults.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigurationDefaultDTO {

    private UUID id;
    private String configKey;
    private String configValue;
    private String dataType;
    private String category;
    private String description;
    private Boolean isEditable;
    private String validationRule;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Convert entity to DTO.
     */
    public static ConfigurationDefaultDTO fromEntity(ConfigurationDefault entity) {
        return ConfigurationDefaultDTO.builder()
                .id(entity.getId())
                .configKey(entity.getConfigKey())
                .configValue(entity.getConfigValue())
                .dataType(entity.getDataType().name())
                .category(entity.getCategory())
                .description(entity.getDescription())
                .isEditable(entity.getIsEditable())
                .validationRule(entity.getValidationRule())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Summary DTO with essential fields only.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Summary {
        private String configKey;
        private String configValue;
        private String dataType;
        private String category;
        private Boolean isEditable;

        public static Summary fromEntity(ConfigurationDefault entity) {
            return Summary.builder()
                    .configKey(entity.getConfigKey())
                    .configValue(entity.getConfigValue())
                    .dataType(entity.getDataType().name())
                    .category(entity.getCategory())
                    .isEditable(entity.getIsEditable())
                    .build();
        }
    }
}