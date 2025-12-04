package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.ExtensionPointDTO;
import com.sanrats.tabepm.service.ExtensionPointService;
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
 * REST controller for extension point management operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/extension-points")
@RequiredArgsConstructor
@Tag(name = "Extension Points", description = "Extension point management APIs")
public class ExtensionPointController {

    private final ExtensionPointService extensionPointService;

    /**
     * Get all extension points.
     */
    @GetMapping
    @Operation(summary = "Get all extension points", description = "Returns a list of all registered extension points")
    public ResponseEntity<ApiResponse<List<ExtensionPointDTO>>> getAllExtensionPoints(
            @RequestParam(required = false, defaultValue = "false") boolean activeOnly) {
        
        List<ExtensionPointDTO> extensionPoints = activeOnly 
                ? extensionPointService.getActiveExtensionPoints() 
                : extensionPointService.getAllExtensionPoints();
        
        return ResponseEntity.ok(ApiResponse.success(extensionPoints));
    }

    /**
     * Get extension point by ID.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get extension point by ID", description = "Returns a specific extension point by its ID")
    public ResponseEntity<ApiResponse<ExtensionPointDTO>> getExtensionPoint(
            @PathVariable @Parameter(description = "Extension point ID") Integer id) {
        
        ExtensionPointDTO extensionPoint = extensionPointService.getExtensionPoint(id);
        return ResponseEntity.ok(ApiResponse.success(extensionPoint));
    }

    /**
     * Get extension point by key.
     */
    @GetMapping("/key/{key}")
    @Operation(summary = "Get extension point by key", description = "Returns a specific extension point by its unique key")
    public ResponseEntity<ApiResponse<ExtensionPointDTO>> getExtensionPointByKey(
            @PathVariable @Parameter(description = "Extension point key") String key) {
        
        ExtensionPointDTO extensionPoint = extensionPointService.getExtensionPointByKey(key);
        return ResponseEntity.ok(ApiResponse.success(extensionPoint));
    }

    /**
     * Get extension points by service name.
     */
    @GetMapping("/service/{serviceName}")
    @Operation(summary = "Get extension points by service", description = "Returns all extension points for a specific service")
    public ResponseEntity<ApiResponse<List<ExtensionPointDTO>>> getExtensionPointsByService(
            @PathVariable String serviceName) {
        
        List<ExtensionPointDTO> extensionPoints = extensionPointService.getExtensionPointsByService(serviceName);
        return ResponseEntity.ok(ApiResponse.success(extensionPoints));
    }

    /**
     * Create a new extension point.
     */
    @PostMapping
    @Operation(summary = "Create extension point", description = "Registers a new extension point in the system")
    public ResponseEntity<ApiResponse<ExtensionPointDTO>> createExtensionPoint(
            @Valid @RequestBody ExtensionPointDTO.CreateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Creating extension point: {} by {}", request.getExtensionPointKey(), performedBy);
        ExtensionPointDTO extensionPoint = extensionPointService.createExtensionPoint(request, performedBy);
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Extension point created successfully", extensionPoint));
    }

    /**
     * Update an existing extension point.
     */
    @PutMapping("/{id}")
    @Operation(summary = "Update extension point", description = "Updates an existing extension point's configuration")
    public ResponseEntity<ApiResponse<ExtensionPointDTO>> updateExtensionPoint(
            @PathVariable Integer id,
            @Valid @RequestBody ExtensionPointDTO.UpdateRequest request,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Updating extension point: {} by {}", id, performedBy);
        ExtensionPointDTO extensionPoint = extensionPointService.updateExtensionPoint(id, request, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Extension point updated successfully", extensionPoint));
    }

    /**
     * Activate an extension point.
     */
    @PostMapping("/{id}/activate")
    @Operation(summary = "Activate extension point", description = "Activates a previously deactivated extension point")
    public ResponseEntity<ApiResponse<ExtensionPointDTO>> activateExtensionPoint(
            @PathVariable Integer id,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Activating extension point: {} by {}", id, performedBy);
        ExtensionPointDTO extensionPoint = extensionPointService.activateExtensionPoint(id, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Extension point activated successfully", extensionPoint));
    }

    /**
     * Deactivate an extension point.
     */
    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate extension point", description = "Deactivates an extension point")
    public ResponseEntity<ApiResponse<ExtensionPointDTO>> deactivateExtensionPoint(
            @PathVariable Integer id,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Deactivating extension point: {} by {}", id, performedBy);
        ExtensionPointDTO extensionPoint = extensionPointService.deactivateExtensionPoint(id, performedBy);
        
        return ResponseEntity.ok(ApiResponse.success("Extension point deactivated successfully", extensionPoint));
    }
}
