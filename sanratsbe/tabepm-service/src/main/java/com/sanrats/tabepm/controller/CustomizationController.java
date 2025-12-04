package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.CustomizationDTO;
import com.sanrats.tabepm.service.CustomizationService;
import com.sanrats.tabepm.service.HealthCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for customization management operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/customizations")
@RequiredArgsConstructor
@Tag(name = "Customizations", description = "Customization management APIs")
public class CustomizationController {

    private final CustomizationService customizationService;
    private final HealthCheckService healthCheckService;

    /**
     * Get all customizations.
     */
    @GetMapping
    @Operation(summary = "Get all customizations", description = "Returns a list of all registered customizations")
    public ResponseEntity<ApiResponse<List<CustomizationDTO>>> getAllCustomizations(
            @RequestParam(required = false, defaultValue = "false") boolean activeOnly) {
        
        List<CustomizationDTO> customizations = activeOnly 
                ? customizationService.getActiveCustomizations() 
                : customizationService.getAllCustomizations();
        
        return ResponseEntity.ok(ApiResponse.success(customizations));
    }

    /**
     * Get customization by ID.
     */
    @GetMapping("/{customizationId}")
    @Operation(summary = "Get customization by ID", description = "Returns a specific customization by its ID")
    public ResponseEntity<ApiResponse<CustomizationDTO>> getCustomization(
            @PathVariable @Parameter(description = "Customization ID") String customizationId) {
        
        CustomizationDTO customization = customizationService.getCustomization(customizationId);
        return ResponseEntity.ok(ApiResponse.success(customization));
    }

    /**
     * Get customizations for an extension point.
     */
    @GetMapping("/extension-point/{extensionPointKey}")
    @Operation(summary = "Get customizations by extension point", 
               description = "Returns all customizations that support a specific extension point")
    public ResponseEntity<ApiResponse<List<CustomizationDTO>>> getCustomizationsForExtensionPoint(
            @PathVariable String extensionPointKey) {
        
        List<CustomizationDTO> customizations = customizationService.getCustomizationsForExtensionPoint(extensionPointKey);
        return ResponseEntity.ok(ApiResponse.success(customizations));
    }

    /**
     * Get customizations owned by a tenant.
     */
    @GetMapping("/owner/{tenantId}")
    @Operation(summary = "Get customizations by owner", 
               description = "Returns all customizations owned by a specific tenant")
    public ResponseEntity<ApiResponse<List<CustomizationDTO>>> getCustomizationsByOwner(
            @PathVariable String tenantId) {
        
        List<CustomizationDTO> customizations = customizationService.getCustomizationsByOwner(tenantId);
        return ResponseEntity.ok(ApiResponse.success(customizations));
    }

    /**
     * Create a new customization.
     */
    @PostMapping
    @Operation(summary = "Create customization", description = "Registers a new customization service")
    public ResponseEntity<ApiResponse<CustomizationDTO>> createCustomization(
            @Valid @RequestBody CustomizationDTO.CreateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Creating customization: {} by {}", request.getCustomizationId(), performedBy);
        CustomizationDTO customization = customizationService.createCustomization(request, performedBy);
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Customization created successfully", customization));
    }

    /**
     * Update an existing customization.
     */
    @PutMapping("/{customizationId}")
    @Operation(summary = "Update customization", description = "Updates an existing customization's configuration")
    public ResponseEntity<ApiResponse<CustomizationDTO>> updateCustomization(
            @PathVariable String customizationId,
            @Valid @RequestBody CustomizationDTO.UpdateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Updating customization: {} by {}", customizationId, performedBy);
        CustomizationDTO customization = customizationService.updateCustomization(customizationId, request, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Customization updated successfully", customization));
    }

    /**
     * Delete (deactivate) a customization.
     */
    @DeleteMapping("/{customizationId}")
    @Operation(summary = "Delete customization", description = "Deactivates a customization (soft delete)")
    public ResponseEntity<ApiResponse<Void>> deleteCustomization(
            @PathVariable String customizationId,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Deleting customization: {} by {}", customizationId, performedBy);
        customizationService.deactivateCustomization(customizationId, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Customization deactivated successfully", null));
    }

    /**
     * Activate a customization.
     */
    @PostMapping("/{customizationId}/activate")
    @Operation(summary = "Activate customization", description = "Activates a previously deactivated customization")
    public ResponseEntity<ApiResponse<CustomizationDTO>> activateCustomization(
            @PathVariable String customizationId,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Activating customization: {} by {}", customizationId, performedBy);
        CustomizationDTO customization = customizationService.activateCustomization(customizationId, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Customization activated successfully", customization));
    }

    /**
     * Check health of a specific customization.
     */
    @GetMapping("/{customizationId}/health")
    @Operation(summary = "Check customization health", description = "Checks the health status of a customization service")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkHealth(
            @PathVariable String customizationId) {
        
        boolean healthy = healthCheckService.isHealthy(customizationId);
        
        Map<String, Object> healthStatus = Map.of(
                "customizationId", customizationId,
                "status", healthy ? "UP" : "DOWN",
                "healthy", healthy
        );
        
        return ResponseEntity.ok(ApiResponse.success(healthStatus));
    }

    /**
     * Get health status of all customizations.
     */
    @GetMapping("/health")
    @Operation(summary = "Get all health statuses", description = "Returns health status of all customizations")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> getAllHealthStatus() {
        Map<String, Boolean> healthStatus = healthCheckService.getAllHealthStatus();
        return ResponseEntity.ok(ApiResponse.success(healthStatus));
    }
}
