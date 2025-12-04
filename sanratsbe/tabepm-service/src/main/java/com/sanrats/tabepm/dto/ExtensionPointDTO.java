package com.sanrats.tabepm.dto;

import com.sanrats.tabepm.entity.ExtensionPoint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO for ExtensionPoint responses.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExtensionPointDTO {
    private Integer id;
    private String extensionPointKey;
    private String serviceName;
    private String methodName;
    private String layer;
    private String executionMode;
    private String description;
    private Map<String, Object> inputSchema;
    private Map<String, Object> outputSchema;
    private Integer defaultTimeoutMs;
    private Boolean isActive;
    private LocalDateTime createdAt;

    /**
     * Convert entity to DTO.
     */
    public static ExtensionPointDTO fromEntity(ExtensionPoint ep) {
        return ExtensionPointDTO.builder()
                .id(ep.getId())
                .extensionPointKey(ep.getExtensionPointKey())
                .serviceName(ep.getServiceName())
                .methodName(ep.getMethodName())
                .layer(ep.getLayer())
                .executionMode(ep.getExecutionMode())
                .description(ep.getDescription())
                .inputSchema(ep.getInputSchema())
                .outputSchema(ep.getOutputSchema())
                .defaultTimeoutMs(ep.getDefaultTimeoutMs())
                .isActive(ep.getIsActive())
                .createdAt(ep.getCreatedAt())
                .build();
    }

    /**
     * Request DTO for creating an extension point.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateRequest {
        @NotBlank(message = "Extension point key is required")
        @Size(max = 100, message = "Key must be at most 100 characters")
        @Pattern(regexp = "^[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*$", 
                 message = "Key must be dot-separated lowercase identifiers (e.g., employee.validation.rules)")
        private String extensionPointKey;

        @NotBlank(message = "Service name is required")
        @Size(max = 100, message = "Service name must be at most 100 characters")
        private String serviceName;

        @Size(max = 100, message = "Method name must be at most 100 characters")
        private String methodName;

        private String layer;

        @NotBlank(message = "Execution mode is required")
        @Pattern(regexp = "^(BEFORE|AFTER|REPLACE)$", message = "Execution mode must be BEFORE, AFTER, or REPLACE")
        private String executionMode;

        private String description;
        private Map<String, Object> inputSchema;
        private Map<String, Object> outputSchema;
        private Integer defaultTimeoutMs;

        /**
         * Convert to entity.
         */
        public ExtensionPoint toEntity() {
            return ExtensionPoint.builder()
                    .extensionPointKey(extensionPointKey)
                    .serviceName(serviceName)
                    .methodName(methodName)
                    .layer(layer != null ? layer : "BUSINESS_LOGIC")
                    .executionMode(executionMode)
                    .description(description)
                    .inputSchema(inputSchema)
                    .outputSchema(outputSchema)
                    .defaultTimeoutMs(defaultTimeoutMs != null ? defaultTimeoutMs : 5000)
                    .isActive(true)
                    .build();
        }
    }

    /**
     * Request DTO for updating an extension point.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateRequest {
        private String methodName;
        private String description;
        private Map<String, Object> inputSchema;
        private Map<String, Object> outputSchema;
        private Integer defaultTimeoutMs;
        private Boolean isActive;
    }
}
