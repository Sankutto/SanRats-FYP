package com.sanrats.tabepm.dto;

import com.sanrats.tabepm.entity.Tenant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO for Tenant responses.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantDTO {
    private String tenantId;
    private String tenantName;
    private String industry;
    private String schemaName;
    private String status;
    private String planTier;
    private String customizationKey;
    private Map<String, Object> config;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Convert entity to DTO.
     */
    public static TenantDTO fromEntity(Tenant tenant) {
        return TenantDTO.builder()
                .tenantId(tenant.getTenantId())
                .tenantName(tenant.getTenantName())
                .industry(tenant.getIndustry())
                .schemaName(tenant.getSchemaName())
                .status(tenant.getStatus())
                .planTier(tenant.getPlanTier())
                .customizationKey(tenant.getCustomizationKey())
                .config(tenant.getConfig())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .build();
    }

    /**
     * Request DTO for creating a tenant.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateRequest {
        @NotBlank(message = "Tenant ID is required")
        @Size(min = 3, max = 50, message = "Tenant ID must be 3-50 characters")
        @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_]*$", message = "Tenant ID must start with letter and contain only alphanumeric and underscore")
        private String tenantId;

        @NotBlank(message = "Tenant name is required")
        @Size(max = 255, message = "Tenant name must be at most 255 characters")
        private String tenantName;

        private String industry;

        @Size(max = 100, message = "Schema name must be at most 100 characters")
        private String schemaName;

        private String planTier;

        @Size(max = 100, message = "Customization key must be at most 100 characters")
        @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_-]*$", message = "Customization key must start with letter and contain only alphanumeric, underscore and hyphen")
        private String customizationKey;

        private Map<String, Object> config;

        /**
         * Convert to entity.
         */
        public Tenant toEntity() {
            return Tenant.builder()
                    .tenantId(tenantId)
                    .tenantName(tenantName)
                    .industry(industry)
                    .schemaName(schemaName != null ? schemaName : tenantId)
                    .planTier(planTier != null ? planTier : "STANDARD")
                    .customizationKey(customizationKey != null ? customizationKey : tenantId + "-default-v1")
                    .config(config)
                    .status("ACTIVE")
                    .build();
        }
    }

    /**
     * Request DTO for updating a tenant.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateRequest {
        @Size(max = 255, message = "Tenant name must be at most 255 characters")
        private String tenantName;

        private String industry;
        private String status;
        private String planTier;

        @Size(max = 100, message = "Customization key must be at most 100 characters")
        @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_-]*$", message = "Customization key must start with letter and contain only alphanumeric, underscore and hyphen")
        private String customizationKey;

        private Map<String, Object> config;
    }
}