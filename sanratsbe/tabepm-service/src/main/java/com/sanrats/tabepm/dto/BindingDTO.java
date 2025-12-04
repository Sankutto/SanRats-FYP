package com.sanrats.tabepm.dto;

import com.sanrats.tabepm.entity.ExtensionBinding;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO for ExtensionBinding responses.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BindingDTO {
    private Integer id;
    private String tenantId;
    private String extensionPointKey;
    private String customizationId;
    private String customizationName;
    private String customizationEndpoint;
    private Integer priority;
    private Boolean isActive;
    private String fallbackPolicy;
    private Integer timeoutOverrideMs;
    private Integer effectiveTimeoutMs;
    private Map<String, Object> conditions;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Convert entity to DTO.
     */
    public static BindingDTO fromEntity(ExtensionBinding b) {
        BindingDTOBuilder builder = BindingDTO.builder()
                .id(b.getId())
                .tenantId(b.getTenantId())
                .extensionPointKey(b.getExtensionPointKey())
                .customizationId(b.getCustomizationId())
                .priority(b.getPriority())
                .isActive(b.getIsActive())
                .fallbackPolicy(b.getFallbackPolicy())
                .timeoutOverrideMs(b.getTimeoutOverrideMs())
                .effectiveTimeoutMs(b.getEffectiveTimeoutMs())
                .conditions(b.getConditions())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt());

        // Include customization details if loaded
        if (b.getCustomization() != null) {
            builder.customizationName(b.getCustomization().getName());
            builder.customizationEndpoint(b.getCustomization().getServiceEndpoint());
        }

        return builder.build();
    }

    /**
     * Request DTO for creating a binding.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateRequest {
        @NotBlank(message = "Tenant ID is required")
        private String tenantId;

        @NotBlank(message = "Extension point key is required")
        private String extensionPointKey;

        @NotBlank(message = "Customization ID is required")
        private String customizationId;

        private Integer priority;

        @Pattern(regexp = "^(USE_DEFAULT|FAIL|RETRY|SKIP)$", 
                 message = "Fallback policy must be USE_DEFAULT, FAIL, RETRY, or SKIP")
        private String fallbackPolicy;

        private Integer timeoutOverrideMs;
        private Map<String, Object> conditions;
    }

    /**
     * Request DTO for updating a binding.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateRequest {
        private String customizationId;
        private Integer priority;
        private Boolean isActive;

        @Pattern(regexp = "^(USE_DEFAULT|FAIL|RETRY|SKIP)$", 
                 message = "Fallback policy must be USE_DEFAULT, FAIL, RETRY, or SKIP")
        private String fallbackPolicy;

        private Integer timeoutOverrideMs;
        private Map<String, Object> conditions;
    }
}
