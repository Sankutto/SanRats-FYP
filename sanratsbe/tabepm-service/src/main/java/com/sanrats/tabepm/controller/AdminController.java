package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.service.CacheService;
import com.sanrats.tabepm.service.SyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for administrative operations.
 * Cache management, sync operations, and system health.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Administrative operations")
public class AdminController {

    private final CacheService cacheService;
    private final SyncService syncService;

    /**
     * Clear all caches.
     */
    @PostMapping("/cache/clear")
    @Operation(summary = "Clear all caches", description = "Clears all application caches")
    public ResponseEntity<ApiResponse<String>> clearAllCaches(
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Clearing all caches by {}", performedBy);
        cacheService.clearAllCaches();
        
        return ResponseEntity.ok(ApiResponse.success("All caches cleared successfully", null));
    }

    /**
     * Clear resolution cache.
     */
    @PostMapping("/cache/resolutions/clear")
    @Operation(summary = "Clear resolution cache", description = "Clears the resolution cache")
    public ResponseEntity<ApiResponse<String>> clearResolutionCache(
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Clearing resolution cache by {}", performedBy);
        // Clear by clearing all resolutions for a null tenant - this is a workaround
        // In a real implementation, we'd clear the entire cache
        cacheService.clearAllCaches();
        
        return ResponseEntity.ok(ApiResponse.success("Resolution cache cleared", null));
    }

    /**
     * Invalidate cache for specific tenant/extension point.
     */
    @PostMapping("/cache/invalidate")
    @Operation(summary = "Invalidate specific cache entry", 
               description = "Invalidates cache for a specific tenant and extension point")
    public ResponseEntity<ApiResponse<String>> invalidateCache(
            @RequestParam String tenantId,
            @RequestParam String extensionPointKey,
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Invalidating cache for tenant={}, ep={} by {}", 
                tenantId, extensionPointKey, performedBy);
        
        cacheService.invalidateResolution(tenantId, extensionPointKey);
        cacheService.invalidateTenantConfig(tenantId);
        
        return ResponseEntity.ok(ApiResponse.success("Cache invalidated", null));
    }

    /**
     * Force full sync with middleware.
     */
    @PostMapping("/sync/force")
    @Operation(summary = "Force full sync", description = "Forces a full cache sync with middleware")
    public ResponseEntity<ApiResponse<String>> forceSync(
            @RequestHeader(value = "X-Performed-By", defaultValue = "system") String performedBy) {
        
        log.info("Forcing full sync by {}", performedBy);
        syncService.forceFullSync();
        
        return ResponseEntity.ok(ApiResponse.success("Full sync initiated", null));
    }

    /**
     * Get cache statistics.
     */
    @GetMapping("/cache/stats")
    @Operation(summary = "Get cache statistics", description = "Returns cache statistics")
    public ResponseEntity<ApiResponse<String>> getCacheStats() {
        String stats = cacheService.getCacheStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    /**
     * Get system info.
     */
    @GetMapping("/info")
    @Operation(summary = "Get system info", description = "Returns system information")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSystemInfo() {
        Map<String, Object> info = Map.of(
                "service", "tabepm-service",
                "version", "1.0.0",
                "javaVersion", System.getProperty("java.version"),
                "availableProcessors", Runtime.getRuntime().availableProcessors(),
                "maxMemory", Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB",
                "freeMemory", Runtime.getRuntime().freeMemory() / (1024 * 1024) + " MB"
        );
        
        return ResponseEntity.ok(ApiResponse.success(info));
    }
}
