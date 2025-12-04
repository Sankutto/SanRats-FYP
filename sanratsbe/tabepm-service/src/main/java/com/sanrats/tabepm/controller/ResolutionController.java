package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.ResolutionDTO;
import com.sanrats.tabepm.service.ResolutionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for extension point resolution.
 * This is the critical endpoint called by the middleware to determine
 * which customization (if any) should be invoked for a tenant/extension point.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/resolve")
@RequiredArgsConstructor
@Tag(name = "Resolution", description = "Extension point resolution APIs for middleware")
public class ResolutionController {

    private final ResolutionService resolutionService;

    /**
     * Resolve an extension point for a tenant.
     * 
     * This is the main endpoint called by the middleware at runtime.
     * Returns either:
     * - CUSTOM with customization details (endpoint, timeout, fallback policy)
     * - DEFAULT indicating to use default logic
     * 
     * Example: GET /api/v1/resolve?tenantId=tenant_001&extensionPointKey=employee.validation.rules
     */
    @GetMapping
    @Operation(
        summary = "Resolve extension point", 
        description = "Resolves an extension point for a tenant. Returns CUSTOM with customization details or DEFAULT."
    )
    public ResponseEntity<ResolutionDTO> resolve(
            @RequestParam @Parameter(description = "Tenant ID") String tenantId,
            @RequestParam @Parameter(description = "Extension point key") String extensionPointKey) {
        
        log.debug("Resolving: tenant={}, key={}", tenantId, extensionPointKey);
        
        ResolutionDTO resolution = resolutionService.resolve(tenantId, extensionPointKey);
        
        log.debug("Resolution result: type={}, customization={}", 
                resolution.getType(), resolution.getCustomizationId());
        
        return ResponseEntity.ok(resolution);
    }

    /**
     * Resolve without health check (faster, for non-critical paths).
     */
    @GetMapping("/fast")
    @Operation(
        summary = "Fast resolve (no health check)", 
        description = "Resolves without checking customization health - faster but less safe"
    )
    public ResponseEntity<ResolutionDTO> resolveFast(
            @RequestParam String tenantId,
            @RequestParam String extensionPointKey) {
        
        ResolutionDTO resolution = resolutionService.resolveWithoutHealthCheck(tenantId, extensionPointKey);
        return ResponseEntity.ok(resolution);
    }

    /**
     * Check if a binding exists for tenant/extension point.
     */
    @GetMapping("/exists")
    @Operation(
        summary = "Check binding exists", 
        description = "Checks if a binding exists for a tenant and extension point"
    )
    public ResponseEntity<ApiResponse<Boolean>> hasBinding(
            @RequestParam String tenantId,
            @RequestParam String extensionPointKey) {
        
        boolean exists = resolutionService.hasBinding(tenantId, extensionPointKey);
        return ResponseEntity.ok(ApiResponse.success(exists));
    }
}
