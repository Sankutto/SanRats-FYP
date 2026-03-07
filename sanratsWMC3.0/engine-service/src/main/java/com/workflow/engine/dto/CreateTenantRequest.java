package com.workflow.engine.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CreateTenantRequest {
    @NotBlank
    @Pattern(regexp = "^[a-z0-9-]+$", message = "Tenant ID must be lowercase alphanumeric with hyphens")
    private String tenantId;
    
    @NotBlank
    private String name;
    
    private String description;
    
    @NotBlank
    private String adminUsername;
    
    @NotBlank
    private String adminPassword;
}
