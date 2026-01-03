package com.sanrats.tabepm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for bulk customization access validation.
 * Used by Go middleware to validate if a tenant has access to specific customizations.
 * 
 * This is part of the middleware integration support (Phase 10).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkValidationRequest {

    /**
     * The tenant ID to validate access for.
     */
    @NotBlank(message = "Tenant ID is required")
    private String tenantId;

    /**
     * List of customization IDs to validate access for.
     * The middleware sends the customization IDs that the route requires.
     */
    @NotEmpty(message = "At least one customization ID is required")
    private List<String> customizationIds;
}
