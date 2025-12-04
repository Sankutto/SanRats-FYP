package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.TenantDTO;
import com.sanrats.tabepm.service.TenantService;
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

/**
 * REST controller for tenant management operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
@Tag(name = "Tenants", description = "Tenant management APIs")
public class TenantController {

    private final TenantService tenantService;

    /**
     * Get all tenants.
     */
    @GetMapping
    @Operation(summary = "Get all tenants", description = "Returns a list of all registered tenants")
    public ResponseEntity<ApiResponse<List<TenantDTO>>> getAllTenants(
            @RequestParam(required = false, defaultValue = "false") boolean activeOnly) {
        
        List<TenantDTO> tenants = activeOnly 
                ? tenantService.getActiveTenants() 
                : tenantService.getAllTenants();
        
        return ResponseEntity.ok(ApiResponse.success(tenants));
    }

    /**
     * Get tenant by ID.
     */
    @GetMapping("/{tenantId}")
    @Operation(summary = "Get tenant by ID", description = "Returns a specific tenant by its ID")
    public ResponseEntity<ApiResponse<TenantDTO>> getTenant(
            @PathVariable @Parameter(description = "Tenant ID") String tenantId) {
        
        TenantDTO tenant = tenantService.getTenant(tenantId);
        return ResponseEntity.ok(ApiResponse.success(tenant));
    }

    /**
     * Create a new tenant.
     */
    @PostMapping
    @Operation(summary = "Create tenant", description = "Registers a new tenant in the system")
    public ResponseEntity<ApiResponse<TenantDTO>> createTenant(
            @Valid @RequestBody TenantDTO.CreateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Creating tenant: {} by {}", request.getTenantId(), performedBy);
        TenantDTO tenant = tenantService.createTenant(request, performedBy);
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tenant created successfully", tenant));
    }

    /**
     * Update an existing tenant.
     */
    @PutMapping("/{tenantId}")
    @Operation(summary = "Update tenant", description = "Updates an existing tenant's configuration")
    public ResponseEntity<ApiResponse<TenantDTO>> updateTenant(
            @PathVariable String tenantId,
            @Valid @RequestBody TenantDTO.UpdateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Updating tenant: {} by {}", tenantId, performedBy);
        TenantDTO tenant = tenantService.updateTenant(tenantId, request, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Tenant updated successfully", tenant));
    }

    /**
     * Delete (deactivate) a tenant.
     */
    @DeleteMapping("/{tenantId}")
    @Operation(summary = "Delete tenant", description = "Deactivates a tenant (soft delete)")
    public ResponseEntity<ApiResponse<Void>> deleteTenant(
            @PathVariable String tenantId,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Deleting tenant: {} by {}", tenantId, performedBy);
        tenantService.deleteTenant(tenantId, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Tenant deactivated successfully", null));
    }

    /**
     * Activate a tenant.
     */
    @PostMapping("/{tenantId}/activate")
    @Operation(summary = "Activate tenant", description = "Activates a previously deactivated tenant")
    public ResponseEntity<ApiResponse<TenantDTO>> activateTenant(
            @PathVariable String tenantId,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Activating tenant: {} by {}", tenantId, performedBy);
        TenantDTO tenant = tenantService.activateTenant(tenantId, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Tenant activated successfully", tenant));
    }

    /**
     * Get tenants by industry.
     */
    @GetMapping("/industry/{industry}")
    @Operation(summary = "Get tenants by industry", description = "Returns all tenants in a specific industry")
    public ResponseEntity<ApiResponse<List<TenantDTO>>> getTenantsByIndustry(
            @PathVariable String industry) {
        
        List<TenantDTO> tenants = tenantService.getTenantsByIndustry(industry);
        return ResponseEntity.ok(ApiResponse.success(tenants));
    }
}
