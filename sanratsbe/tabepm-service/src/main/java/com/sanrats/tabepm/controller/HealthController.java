package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.repository.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * REST controller for health check and system information.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Health", description = "Health check and system information APIs")
public class HealthController {

    private final TenantRepository tenantRepository;
    private final ExtensionPointRepository extensionPointRepository;
    private final CustomizationRepository customizationRepository;
    private final ExtensionBindingRepository bindingRepository;
    private final UserRepository userRepository;

    /**
     * Basic health check endpoint.
     */
    @GetMapping("/health")
    @Operation(summary = "Health check", description = "Returns basic health status")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "tabepm-service");
        health.put("timestamp", LocalDateTime.now());
        
        return ResponseEntity.ok(health);
    }

    /**
     * Detailed system information with database statistics.
     */
    @GetMapping("/info")
    @Operation(summary = "System info", description = "Returns detailed system information with database statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> info() {
        Map<String, Object> info = new HashMap<>();
        
        // Service info
        info.put("service", "tabepm-service");
        info.put("version", "1.0.0");
        info.put("timestamp", LocalDateTime.now());
        
        // Database statistics
        Map<String, Object> stats = new HashMap<>();
        stats.put("tenantCount", tenantRepository.count());
        stats.put("activeExtensionPoints", extensionPointRepository.countActive());
        stats.put("activeCustomizations", customizationRepository.countByStatus("ACTIVE"));
        stats.put("activeBindings", bindingRepository.countActive());
        stats.put("activeUsers", userRepository.countActive());
        info.put("statistics", stats);
        
        return ResponseEntity.ok(ApiResponse.success(info));
    }

    /**
     * Get tenants summary.
     */
    @GetMapping("/tenants/summary")
    @Operation(summary = "Tenants summary", description = "Returns a summary of all tenants")
    public ResponseEntity<ApiResponse<Object>> tenantsSummary() {
        var tenants = tenantRepository.findAll().stream()
                .map(t -> Map.of(
                        "tenantId", t.getTenantId(),
                        "tenantName", t.getTenantName(),
                        "industry", t.getIndustry() != null ? t.getIndustry() : "",
                        "status", t.getStatus()
                ))
                .toList();
        
        return ResponseEntity.ok(ApiResponse.success(tenants));
    }

    /**
     * Get extension points summary.
     */
    @GetMapping("/extension-points/summary")
    @Operation(summary = "Extension points summary", description = "Returns a summary of all extension points")
    public ResponseEntity<ApiResponse<Object>> extensionPointsSummary() {
        var extensionPoints = extensionPointRepository.findAll().stream()
                .map(ep -> Map.of(
                        "extensionPointKey", ep.getExtensionPointKey(),
                        "serviceName", ep.getServiceName(),
                        "executionMode", ep.getExecutionMode(),
                        "isActive", ep.getIsActive()
                ))
                .toList();
        
        return ResponseEntity.ok(ApiResponse.success(extensionPoints));
    }

    /**
     * Get bindings summary.
     */
    @GetMapping("/bindings/summary")
    @Operation(summary = "Bindings summary", description = "Returns a summary of all active bindings")
    public ResponseEntity<ApiResponse<Object>> bindingsSummary() {
        var bindings = bindingRepository.findAllActiveBindings().stream()
                .map(b -> Map.of(
                        "tenantId", b.getTenantId(),
                        "extensionPointKey", b.getExtensionPointKey(),
                        "customizationName", b.getCustomization().getName(),
                        "serviceEndpoint", b.getCustomization().getServiceEndpoint(),
                        "isActive", b.getIsActive(),
                        "fallbackPolicy", b.getFallbackPolicy()
                ))
                .toList();
        
        return ResponseEntity.ok(ApiResponse.success(bindings));
    }
}
