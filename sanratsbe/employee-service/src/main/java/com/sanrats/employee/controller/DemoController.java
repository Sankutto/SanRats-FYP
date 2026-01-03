package com.sanrats.employee.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Demo controller for validation flow testing
 */
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "healthy");
        response.put("service", "employee-service");
        response.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/employees/list")
    public ResponseEntity<Map<String, Object>> listEmployees(
            @RequestHeader(value = "X-Tenant-ID", required = false) String tenantId,
            @RequestHeader(value = "X-Customization-ID", required = false) String customizationId) {
        
        Map<String, Object> response = new HashMap<>();
        response.put("status", "success");
        response.put("message", "Employee list endpoint - validation passed!");
        response.put("tenant_id", tenantId);
        response.put("customization_id", customizationId);
        response.put("timestamp", LocalDateTime.now().toString());
        response.put("data", new Object[0]); // Empty array for demo
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/validation-test")
    public ResponseEntity<Map<String, Object>> validationTest(
            @RequestHeader(value = "X-Tenant-ID", required = false) String tenantId,
            @RequestHeader(value = "X-Customization-ID", required = false) String customizationId) {
        
        Map<String, Object> response = new HashMap<>();
        response.put("status", "success");
        response.put("message", "✅ Validation passed! Request reached backend.");
        response.put("tenant_id", tenantId);
        response.put("customization_id", customizationId);
        response.put("validation_result", "All middleware validation checks passed");
        response.put("timestamp", LocalDateTime.now().toString());
        
        return ResponseEntity.ok(response);
    }
}
