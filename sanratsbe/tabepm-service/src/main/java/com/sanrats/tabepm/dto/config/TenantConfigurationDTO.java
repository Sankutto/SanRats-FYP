package com.sanrats.tabepm.dto.config;

import com.sanrats.tabepm.entity.config.TenantConfiguration;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO for tenant-specific configuration overrides.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantConfigurationDTO {

    private UUID id;
    private String tenantId;
    private String configKey;
    private String configValue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String updatedBy;

    /**
     * Convert entity to DTO.
     */
    public static TenantConfigurationDTO fromEntity(TenantConfiguration entity) {
        return TenantConfigurationDTO.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .configKey(entity.getConfigKey())
                .configValue(entity.getConfigValue())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .updatedBy(entity.getUpdatedBy())
                .build();
    }

    /**
     * DTO for creating/updating a tenant configuration.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateRequest {
        private String configKey;
        private String value;
    }

    /**
     * DTO for updating a tenant configuration.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateRequest {
        private String value;
    }

    /**
     * DTO for the response after setting a configuration.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateResponse {
        private String tenantId;
        private String configKey;
        private String configValue;
        private String previousValue;
        private String source; // TENANT_OVERRIDE
        private LocalDateTime updatedAt;
    }
}