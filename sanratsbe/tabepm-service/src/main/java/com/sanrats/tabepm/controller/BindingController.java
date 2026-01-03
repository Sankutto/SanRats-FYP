package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.BindingDTO;
import com.sanrats.tabepm.dto.BulkValidationRequest;
import com.sanrats.tabepm.dto.BulkValidationResponse;
import com.sanrats.tabepm.service.BindingService;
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
 * REST controller for extension binding management operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/bindings")
@RequiredArgsConstructor
@Tag(name = "Bindings", description = "Extension binding management APIs")
public class BindingController {

    private final BindingService bindingService;

    /**
     * Get all bindings.
     */
    @GetMapping
    @Operation(summary = "Get all bindings", description = "Returns a list of all extension bindings")
    public ResponseEntity<ApiResponse<List<BindingDTO>>> getAllBindings() {
        List<BindingDTO> bindings = bindingService.getAllBindings();
        return ResponseEntity.ok(ApiResponse.success(bindings));
    }

    /**
     * Get all active bindings (for cache sync).
     */
    @GetMapping("/all")
    @Operation(summary = "Get all active bindings", description = "Returns all active bindings for cache synchronization")
    public ResponseEntity<ApiResponse<List<BindingDTO>>> getAllActiveBindings() {
        List<BindingDTO> bindings = bindingService.getAllActiveBindings();
        return ResponseEntity.ok(ApiResponse.success(bindings));
    }

    /**
     * Validate bulk customization access for a tenant.
     * Used by Go middleware to check if a tenant has access to specific
     * customizations.
     * 
     * This endpoint is designed for middleware integration and returns detailed
     * information about which customizations the tenant has access to.
     */
    @PostMapping("/validate-access")
    @Operation(summary = "Validate bulk customization access", description = "Validates if a tenant has access to a list of customizations. "
            +
            "Used by middleware for route-level access control.")
    public ResponseEntity<ApiResponse<BulkValidationResponse>> validateAccess(
            @Valid @RequestBody BulkValidationRequest request,
            @RequestParam(required = false, defaultValue = "true") @Parameter(description = "Only check active bindings") boolean activeOnly) {

        log.info("Bulk validation request: tenant={}, customizations={}, activeOnly={}",
                request.getTenantId(), request.getCustomizationIds(), activeOnly);

        BulkValidationResponse response = bindingService.validateBulkAccess(
                request.getTenantId(),
                request.getCustomizationIds(),
                activeOnly);

        if (response.isAuthorized()) {
            return ResponseEntity.ok(ApiResponse.success("Access validated", response));
        } else {
            // Return 200 with authorized=false rather than 403
            // This allows middleware to handle the authorization logic
            return ResponseEntity.ok(ApiResponse.success("Access validation completed", response));
        }
    }

    /**
     * Get binding by ID.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get binding by ID", description = "Returns a specific binding by its ID")
    public ResponseEntity<ApiResponse<BindingDTO>> getBinding(
            @PathVariable @Parameter(description = "Binding ID") Integer id) {

        BindingDTO binding = bindingService.getBinding(id);
        return ResponseEntity.ok(ApiResponse.success(binding));
    }

    /**
     * Get bindings for a tenant.
     */
    @GetMapping("/tenant/{tenantId}")
    @Operation(summary = "Get bindings by tenant", description = "Returns all bindings for a specific tenant")
    public ResponseEntity<ApiResponse<List<BindingDTO>>> getBindingsByTenant(
            @PathVariable String tenantId,
            @RequestParam(required = false, defaultValue = "false") boolean activeOnly) {

        List<BindingDTO> bindings = activeOnly
                ? bindingService.getActiveBindingsByTenant(tenantId)
                : bindingService.getBindingsByTenant(tenantId);

        return ResponseEntity.ok(ApiResponse.success(bindings));
    }

    /**
     * Get bindings for an extension point.
     */
    @GetMapping("/extension-point/{extensionPointKey}")
    @Operation(summary = "Get bindings by extension point", description = "Returns all bindings for a specific extension point")
    public ResponseEntity<ApiResponse<List<BindingDTO>>> getBindingsByExtensionPoint(
            @PathVariable String extensionPointKey) {

        List<BindingDTO> bindings = bindingService.getBindingsByExtensionPoint(extensionPointKey);
        return ResponseEntity.ok(ApiResponse.success(bindings));
    }

    /**
     * Create a new binding.
     */
    @PostMapping
    @Operation(summary = "Create binding", description = "Creates a new binding between a tenant, extension point, and customization")
    public ResponseEntity<ApiResponse<BindingDTO>> createBinding(
            @Valid @RequestBody BindingDTO.CreateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {

        log.info("Creating binding: tenant={}, ep={}, customization={} by {}",
                request.getTenantId(), request.getExtensionPointKey(),
                request.getCustomizationId(), performedBy);

        BindingDTO binding = bindingService.createBinding(request, performedBy);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Binding created successfully", binding));
    }

    /**
     * Update an existing binding.
     */
    @PutMapping("/{id}")
    @Operation(summary = "Update binding", description = "Updates an existing binding's configuration")
    public ResponseEntity<ApiResponse<BindingDTO>> updateBinding(
            @PathVariable Integer id,
            @Valid @RequestBody BindingDTO.UpdateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {

        log.info("Updating binding: {} by {}", id, performedBy);
        BindingDTO binding = bindingService.updateBinding(id, request, performedBy);

        return ResponseEntity.ok(ApiResponse.success("Binding updated successfully", binding));
    }

    /**
     * Delete a binding.
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete binding", description = "Removes a binding")
    public ResponseEntity<ApiResponse<Void>> deleteBinding(
            @PathVariable Integer id,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {

        log.info("Deleting binding: {} by {}", id, performedBy);
        bindingService.deleteBinding(id, performedBy);

        return ResponseEntity.ok(ApiResponse.success("Binding deleted successfully", null));
    }

    /**
     * Activate a binding.
     */
    @PostMapping("/{id}/activate")
    @Operation(summary = "Activate binding", description = "Activates a previously deactivated binding")
    public ResponseEntity<ApiResponse<BindingDTO>> activateBinding(
            @PathVariable Integer id,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {

        log.info("Activating binding: {} by {}", id, performedBy);
        BindingDTO binding = bindingService.activateBinding(id, performedBy);

        return ResponseEntity.ok(ApiResponse.success("Binding activated successfully", binding));
    }

    /**
     * Deactivate a binding.
     */
    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate binding", description = "Deactivates a binding")
    public ResponseEntity<ApiResponse<BindingDTO>> deactivateBinding(
            @PathVariable Integer id,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {

        log.info("Deactivating binding: {} by {}", id, performedBy);
        BindingDTO binding = bindingService.deactivateBinding(id, performedBy);

        return ResponseEntity.ok(ApiResponse.success("Binding deactivated successfully", binding));
    }
}