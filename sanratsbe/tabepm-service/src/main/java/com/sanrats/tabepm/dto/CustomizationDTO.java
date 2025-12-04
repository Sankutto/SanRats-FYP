package com.sanrats.tabepm.dto;

import com.sanrats.tabepm.entity.Customization;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.validator.constraints.URL;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO for Customization responses.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomizationDTO {
    private String customizationId;
    private String name;
    private String description;
    private String serviceEndpoint;
    private String healthCheckEndpoint;
    private List<String> supportedExtensionPoints;
    private String version;
    private String status;
    private String ownerTenantId;
    private Integer timeoutMs;
    private Integer retryCount;
    private Map<String, Object> config;
    private Map<String, Object> uiHints;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Convert entity to DTO.
     */
    public static CustomizationDTO fromEntity(Customization c) {
        return CustomizationDTO.builder()
                .customizationId(c.getCustomizationId())
                .name(c.getName())
                .description(c.getDescription())
                .serviceEndpoint(c.getServiceEndpoint())
                .healthCheckEndpoint(c.getHealthCheckEndpoint())
                .supportedExtensionPoints(c.getSupportedExtensionPoints())
                .version(c.getVersion())
                .status(c.getStatus())
                .ownerTenantId(c.getOwnerTenantId())
                .timeoutMs(c.getTimeoutMs())
                .retryCount(c.getRetryCount())
                .config(c.getConfig())
                .uiHints(c.getUiHints())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    /**
     * Request DTO for creating a customization.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateRequest {
        @NotBlank(message = "Customization ID is required")
        @Size(max = 100, message = "ID must be at most 100 characters")
        private String customizationId;

        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        private String name;

        private String description;

        @NotBlank(message = "Service endpoint is required")
        @Size(max = 500, message = "Endpoint must be at most 500 characters")
        private String serviceEndpoint;

        @Size(max = 500, message = "Health check endpoint must be at most 500 characters")
        private String healthCheckEndpoint;

        @NotEmpty(message = "At least one supported extension point is required")
        private List<String> supportedExtensionPoints;

        private String version;
        private String ownerTenantId;
        private Integer timeoutMs;
        private Integer retryCount;
        private Map<String, Object> config;
        private Map<String, Object> uiHints;

        /**
         * Convert to entity.
         */
        public Customization toEntity() {
            return Customization.builder()
                    .customizationId(customizationId)
                    .name(name)
                    .description(description)
                    .serviceEndpoint(serviceEndpoint)
                    .healthCheckEndpoint(healthCheckEndpoint)
                    .supportedExtensionPoints(supportedExtensionPoints)
                    .version(version != null ? version : "1.0.0")
                    .status("ACTIVE")
                    .timeoutMs(timeoutMs != null ? timeoutMs : 5000)
                    .retryCount(retryCount != null ? retryCount : 1)
                    .config(config)
                    .uiHints(uiHints)
                    .build();
        }
    }

    /**
     * Request DTO for updating a customization.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateRequest {
        @Size(max = 255, message = "Name must be at most 255 characters")
        private String name;

        private String description;

        @Size(max = 500, message = "Endpoint must be at most 500 characters")
        private String serviceEndpoint;

        @Size(max = 500, message = "Health check endpoint must be at most 500 characters")
        private String healthCheckEndpoint;

        private List<String> supportedExtensionPoints;
        private String version;
        private String status;
        private Integer timeoutMs;
        private Integer retryCount;
        private Map<String, Object> config;
        private Map<String, Object> uiHints;
    }
}
