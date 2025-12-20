package com.sanrats.tabepm.controller.config;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.config.*;
import com.sanrats.tabepm.service.config.ConfigurationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for tenant configuration management.
 * Provides APIs for managing system defaults and tenant-specific overrides.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/config")
@RequiredArgsConstructor
@Tag(name = "Configuration", description = "Tenant configuration management APIs")
public class ConfigurationController {

    private final ConfigurationService configurationService;

    // ========================================================================
    // Default Configuration Endpoints
    // ========================================================================

    @GetMapping("/defaults")
    @Operation(summary = "Get all default configurations", description = "Returns all system-wide default configuration values")
    public ResponseEntity<ApiResponse<List<ConfigurationDefaultDTO>>> getAllDefaults() {
        log.debug("Getting all default configurations");
        List<ConfigurationDefaultDTO> defaults = configurationService.getAllDefaults();
        return ResponseEntity.ok(ApiResponse.success(defaults));
    }

    @GetMapping("/defaults/{key}")
    @Operation(summary = "Get a specific default configuration", description = "Returns a specific default configuration by key")
    public ResponseEntity<ApiResponse<ConfigurationDefaultDTO>> getDefault(
            @Parameter(description = "Configuration key") @PathVariable String key) {
        log.debug("Getting default configuration: {}", key);
        ConfigurationDefaultDTO config = configurationService.getDefault(key);
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    @GetMapping("/categories")
    @Operation(summary = "Get all configuration categories", description = "Returns list of all available configuration categories")
    public ResponseEntity<ApiResponse<List<String>>> getCategories() {
        log.debug("Getting all configuration categories");
        List<String> categories = configurationService.getAllCategories();
        return ResponseEntity.ok(ApiResponse.success(categories));
    }

    @GetMapping("/category/{category}")
    @Operation(summary = "Get configurations by category", description = "Returns all default configurations in a specific category")
    public ResponseEntity<ApiResponse<List<ConfigurationDefaultDTO>>> getByCategory(
            @Parameter(description = "Category name") @PathVariable String category) {
        log.debug("Getting configurations for category: {}", category);
        List<ConfigurationDefaultDTO> configs = configurationService.getDefaultsByCategory(category);
        return ResponseEntity.ok(ApiResponse.success(configs));
    }

    @GetMapping("/editable")
    @Operation(summary = "Get editable configurations", description = "Returns all configurations that tenants can override")
    public ResponseEntity<ApiResponse<List<ConfigurationDefaultDTO>>> getEditableConfigs() {
        log.debug("Getting editable configurations");
        List<ConfigurationDefaultDTO> configs = configurationService.getEditableDefaults();
        return ResponseEntity.ok(ApiResponse.success(configs));
    }

    // ========================================================================
    // Tenant Configuration Endpoints
    // ========================================================================

    @GetMapping("/tenant/{tenantId}")
    @Operation(summary = "Get tenant configuration", description = "Returns merged configuration for a tenant (defaults + overrides)")
    public ResponseEntity<ApiResponse<MergedConfigurationDTO>> getTenantConfiguration(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId) {
        log.debug("Getting merged configuration for tenant: {}", tenantId);
        MergedConfigurationDTO config = configurationService.getMergedConfiguration(tenantId);
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    @GetMapping("/tenant/{tenantId}/simple")
    @Operation(summary = "Get simplified tenant configuration", description = "Returns simple key-value configuration map for SDK use")
    public ResponseEntity<ApiResponse<Map<String, String>>> getSimplifiedConfiguration(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId) {
        log.debug("Getting simplified configuration for tenant: {}", tenantId);
        Map<String, String> config = configurationService.getSimplifiedConfiguration(tenantId);
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    @GetMapping("/tenant/{tenantId}/{key}")
    @Operation(summary = "Get specific tenant configuration", description = "Returns a specific configuration value for a tenant")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTenantConfigValue(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId,
            @Parameter(description = "Configuration key") @PathVariable String key) {
        log.debug("Getting configuration {} for tenant: {}", key, tenantId);
        String value = configurationService.getConfigValue(tenantId, key);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "tenantId", tenantId,
                "configKey", key,
                "configValue", value)));
    }

    @PutMapping("/tenant/{tenantId}/{key}")
    @Operation(summary = "Set tenant configuration", description = "Set or update a tenant-specific configuration override")
    public ResponseEntity<ApiResponse<TenantConfigurationDTO.UpdateResponse>> setTenantConfig(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId,
            @Parameter(description = "Configuration key") @PathVariable String key,
            @RequestBody TenantConfigurationDTO.UpdateRequest request,
            @RequestHeader(value = "X-User-ID", defaultValue = "system") String userId) {
        log.info("Setting configuration {} = {} for tenant {} by {}", key, request.getValue(), tenantId, userId);
        TenantConfigurationDTO.UpdateResponse response = configurationService.setTenantConfig(tenantId, key,
                request.getValue(), userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @DeleteMapping("/tenant/{tenantId}/{key}")
    @Operation(summary = "Remove tenant configuration override", description = "Remove a tenant-specific override, reverting to default")
    public ResponseEntity<ApiResponse<Map<String, String>>> removeTenantConfig(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId,
            @Parameter(description = "Configuration key") @PathVariable String key,
            @RequestHeader(value = "X-User-ID", defaultValue = "system") String userId) {
        log.info("Removing configuration override {} for tenant {} by {}", key, tenantId, userId);
        configurationService.removeTenantConfig(tenantId, key, userId);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "tenantId", tenantId,
                "configKey", key,
                "status", "Reverted to default")));
    }

    @GetMapping("/tenant/{tenantId}/overrides")
    @Operation(summary = "Get tenant overrides", description = "Returns only the configurations that the tenant has overridden")
    public ResponseEntity<ApiResponse<List<TenantConfigurationDTO>>> getTenantOverrides(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId) {
        log.debug("Getting overrides for tenant: {}", tenantId);
        List<TenantConfigurationDTO> overrides = configurationService.getTenantOverrides(tenantId);
        return ResponseEntity.ok(ApiResponse.success(overrides));
    }

    @GetMapping("/tenant/{tenantId}/grouped")
    @Operation(summary = "Get tenant configuration grouped by category", description = "Returns tenant configuration grouped by category")
    public ResponseEntity<ApiResponse<MergedConfigurationDTO.GroupedByCategory>> getConfigurationsByCategory(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId) {
        log.debug("Getting grouped configuration for tenant: {}", tenantId);
        MergedConfigurationDTO.GroupedByCategory grouped = configurationService.getConfigurationsByCategory(tenantId);
        return ResponseEntity.ok(ApiResponse.success(grouped));
    }

    @PostMapping("/tenant/{tenantId}/bulk")
    @Operation(summary = "Bulk set tenant configurations", description = "Set multiple tenant configurations at once")
    public ResponseEntity<ApiResponse<List<TenantConfigurationDTO.UpdateResponse>>> bulkSetConfigurations(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId,
            @RequestBody Map<String, String> configurations,
            @RequestHeader(value = "X-User-ID", defaultValue = "system") String userId) {
        log.info("Bulk setting {} configurations for tenant {} by {}",
                configurations.size(), tenantId, userId);
        List<TenantConfigurationDTO.UpdateResponse> responses = configurationService.bulkSetConfigurations(tenantId,
                configurations, userId);
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    @DeleteMapping("/tenant/{tenantId}/reset")
    @Operation(summary = "Reset tenant configurations", description = "Remove all tenant-specific overrides, reverting to defaults")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resetTenantConfigurations(
            @Parameter(description = "Tenant ID") @PathVariable String tenantId,
            @RequestHeader(value = "X-User-ID", defaultValue = "system") String userId) {
        log.info("Resetting all configurations for tenant {} by {}", tenantId, userId);
        int count = configurationService.resetTenantConfigurations(tenantId, userId);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "tenantId", tenantId,
                "removedOverrides", count,
                "status", "All configurations reset to defaults")));
    }

    // ========================================================================
    // Convenience Endpoints for Typed Values
    // ========================================================================

    @GetMapping("/tenant/{tenantId}/{key}/int")
    @Operation(summary = "Get integer configuration", description = "Returns configuration value as integer")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getIntConfig(
            @PathVariable String tenantId,
            @PathVariable String key,
            @RequestParam(defaultValue = "0") int fallback) {
        int value = configurationService.getIntConfig(tenantId, key, fallback);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "tenantId", tenantId,
                "configKey", key,
                "value", value,
                "type", "INTEGER")));
    }

    @GetMapping("/tenant/{tenantId}/{key}/bool")
    @Operation(summary = "Get boolean configuration", description = "Returns configuration value as boolean")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBoolConfig(
            @PathVariable String tenantId,
            @PathVariable String key,
            @RequestParam(defaultValue = "false") boolean fallback) {
        boolean value = configurationService.getBoolConfig(tenantId, key, fallback);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "tenantId", tenantId,
                "configKey", key,
                "value", value,
                "type", "BOOLEAN")));
    }

    @GetMapping("/tenant/{tenantId}/{key}/decimal")
    @Operation(summary = "Get decimal configuration", description = "Returns configuration value as decimal")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDecimalConfig(
            @PathVariable String tenantId,
            @PathVariable String key,
            @RequestParam(defaultValue = "0.0") double fallback) {
        double value = configurationService.getDecimalConfig(tenantId, key, fallback);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "tenantId", tenantId,
                "configKey", key,
                "value", value,
                "type", "DECIMAL")));
    }
}