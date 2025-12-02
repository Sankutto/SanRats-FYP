package com.sanrats.tabepm.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Health check and service information endpoints.
 * Used to verify the service is running and database is connected.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    /**
     * Basic health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "tabepm-service");
        response.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(response);
    }

    /**
     * Detailed info endpoint showing database statistics.
     */
    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> info() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "tabepm-service");
        response.put("version", "1.0.0");
        response.put("timestamp", LocalDateTime.now());

        try {
            // Get counts from database
            Map<String, Object> stats = new HashMap<>();

            Integer tenantCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tabepm.tenants", Integer.class);
            stats.put("tenants", tenantCount);

            Integer extensionPointCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tabepm.extension_points WHERE is_active = true", Integer.class);
            stats.put("activeExtensionPoints", extensionPointCount);

            Integer customizationCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tabepm.customizations WHERE status = 'ACTIVE'", Integer.class);
            stats.put("activeCustomizations", customizationCount);

            Integer bindingCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tabepm.extension_bindings WHERE is_active = true", Integer.class);
            stats.put("activeBindings", bindingCount);

            Integer userCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tabepm.users WHERE is_active = true", Integer.class);
            stats.put("activeUsers", userCount);

            response.put("database", "connected");
            response.put("statistics", stats);

        } catch (Exception e) {
            log.error("Error fetching database stats", e);
            response.put("database", "error");
            response.put("error", e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    /**
     * List all registered tenants (basic info only).
     */
    @GetMapping("/tenants/summary")
    public ResponseEntity<Map<String, Object>> tenantsSummary() {
        Map<String, Object> response = new HashMap<>();

        try {
            var tenants = jdbcTemplate.queryForList(
                    "SELECT tenant_id, tenant_name, industry, status FROM tabepm.tenants ORDER BY tenant_id");
            response.put("tenants", tenants);
            response.put("count", tenants.size());
        } catch (Exception e) {
            log.error("Error fetching tenants", e);
            response.put("error", e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    /**
     * List all extension points (basic info only).
     */
    @GetMapping("/extension-points/summary")
    public ResponseEntity<Map<String, Object>> extensionPointsSummary() {
        Map<String, Object> response = new HashMap<>();

        try {
            var extensionPoints = jdbcTemplate.queryForList(
                    "SELECT extension_point_key, service_name, execution_mode, is_active " +
                            "FROM tabepm.extension_points ORDER BY service_name, extension_point_key");
            response.put("extensionPoints", extensionPoints);
            response.put("count", extensionPoints.size());
        } catch (Exception e) {
            log.error("Error fetching extension points", e);
            response.put("error", e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    /**
     * List all bindings with customization details.
     */
    @GetMapping("/bindings/summary")
    public ResponseEntity<Map<String, Object>> bindingsSummary() {
        Map<String, Object> response = new HashMap<>();

        try {
            var bindings = jdbcTemplate.queryForList(
                    "SELECT b.tenant_id, b.extension_point_key, c.name as customization_name, " +
                            "c.service_endpoint, b.is_active, b.fallback_policy " +
                            "FROM tabepm.extension_bindings b " +
                            "JOIN tabepm.customizations c ON b.customization_id = c.customization_id " +
                            "ORDER BY b.tenant_id, b.extension_point_key");
            response.put("bindings", bindings);
            response.put("count", bindings.size());
        } catch (Exception e) {
            log.error("Error fetching bindings", e);
            response.put("error", e.getMessage());
        }

        return ResponseEntity.ok(response);
    }
}