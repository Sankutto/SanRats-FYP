package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.TenantConfigDTO;
import com.sanrats.tabepm.service.TenantConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * REST controller for tenant configuration API.
 * This is the endpoint used by the frontend to get tenant-specific
 * configuration including UI hints for rendering.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
@Tag(name = "Tenant Configuration", description = "APIs for frontend to get tenant-specific configurations")
public class TenantConfigController {

    private final TenantConfigService tenantConfigService;

    /**
     * Get full configuration for a tenant.
     * 
     * This is the main endpoint for the frontend to get all active
     * customizations with their UI hints for rendering.
     * 
     * Example: GET /api/v1/tenants/tenant_001/configurations
     * 
     * Response includes:
     * - Tenant metadata (name, industry, config)
     * - List of active customizations with:
     *   - Extension point key and description
     *   - Customization name and description
     *   - UI hints for rendering
     *   - Feature flags
     */
    @GetMapping("/{tenantId}/configurations")
    @Operation(
        summary = "Get tenant configurations",
        description = "Returns all active customizations with UI hints for a tenant"
    )
    public ResponseEntity<ApiResponse<TenantConfigDTO>> getTenantConfiguration(
            @PathVariable @Parameter(description = "Tenant ID") String tenantId) {
        
        log.debug("Getting configuration for tenant: {}", tenantId);
        
        TenantConfigDTO config = tenantConfigService.getTenantConfiguration(tenantId);
        
        log.debug("Found {} configurations for tenant: {}", 
                config.getConfigurations().size(), tenantId);
        
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    /**
     * Get configuration summary for a tenant.
     */
    @GetMapping("/{tenantId}/configurations/summary")
    @Operation(
        summary = "Get tenant configuration summary",
        description = "Returns a summary of active customizations for a tenant"
    )
    public ResponseEntity<ApiResponse<TenantConfigDTO.Summary>> getTenantConfigurationSummary(
            @PathVariable String tenantId) {
        
        TenantConfigDTO.Summary summary = tenantConfigService.getTenantConfigurationSummary(tenantId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    /**
     * Get configuration for a specific extension point.
     */
    @GetMapping("/{tenantId}/configurations/{extensionPointKey}")
    @Operation(
        summary = "Get specific extension point configuration",
        description = "Returns configuration for a specific extension point for a tenant"
    )
    public ResponseEntity<ApiResponse<TenantConfigDTO.CustomizationConfig>> getExtensionPointConfiguration(
            @PathVariable String tenantId,
            @PathVariable String extensionPointKey) {
        
        Optional<TenantConfigDTO.CustomizationConfig> config = 
                tenantConfigService.getExtensionPointConfiguration(tenantId, extensionPointKey);
        
        if (config.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success(
                    "No customization configured for this extension point", null));
        }
        
        return ResponseEntity.ok(ApiResponse.success(config.get()));
    }
}
