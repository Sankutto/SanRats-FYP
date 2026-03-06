package com.workflow.customengine.controller;

import com.workflow.customengine.model.User;
import com.workflow.customengine.repository.UserRepository;
import com.workflow.customengine.service.RatsTenantClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/tenants")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TenantController {
    
    private final RatsTenantClient ratsTenantClient;
    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    
    @PostMapping
    public ResponseEntity<?> createTenant(@RequestBody Map<String, String> request) {
        try {
            String tenantId = request.get("tenantId");
            String name = request.get("name");
            String description = request.get("description");
            String tier = request.getOrDefault("tier", "basic");
            String adminUsername = request.get("adminUsername");
            String adminPassword = request.get("adminPassword");
            
            if (userRepository.existsByUsername(adminUsername)) {
                return ResponseEntity.badRequest().body(Map.of("message", "Username already exists"));
            }

            Map<String, Object> ratsPayload = new HashMap<>();
            ratsPayload.put("tenant_id", tenantId);
            ratsPayload.put("tenant_name", name);
            ratsPayload.put("tier", tier);
            if (description != null) {
                ratsPayload.put("customization_config", "{}");
            }

            Map<String, Object> ratsTenant = ratsTenantClient.createTenant(ratsPayload);
            log.info("✅ Created tenant in RATS: {}", tenantId);

            if (adminUsername != null && adminPassword != null) {
                User adminUser = User.builder()
                        .username(adminUsername)
                        .password(passwordEncoder.encode(adminPassword))
                        .email(adminUsername + "@" + tenantId)
                        .tenantId(tenantId)
                        .role(User.UserRole.TENANT_ADMIN)
                        .active(true)
                        .build();
                userRepository.save(adminUser);
                log.info("✅ Created admin user '{}' for tenant: {}", adminUser.getUsername(), tenantId);
            }

            return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(ratsTenant));
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(Map.of(
                "message", "RATS error: " + e.getResponseBodyAsString()
            ));
        } catch (RestClientException e) {
            log.error("❌ Failed to create tenant", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "Failed to create tenant: " + e.getMessage()));
        }
    }
    
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listTenants() {
        try {
            List<Map<String, Object>> tenants = ratsTenantClient.listTenants().stream()
                    .map(this::toResponse)
                    .toList();
            
            log.info("📋 Fetched {} tenants", tenants.size());
            return ResponseEntity.ok(tenants);
        } catch (Exception e) {
            log.error("❌ Failed to fetch tenants", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(List.of());
        }
    }
    
    @GetMapping("/{tenantId}")
    public ResponseEntity<?> getTenant(@PathVariable String tenantId) {
        try {
            Map<String, Object> tenant = ratsTenantClient.getTenant(tenantId);
            return ResponseEntity.ok(toResponse(tenant));
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (RestClientException e) {
            log.error("❌ Failed to fetch tenant {}", tenantId, e);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("message", "Failed to fetch tenant from RATS"));
        }
    }
    
    private Map<String, Object> toResponse(Map<String, Object> ratsTenant) {
        Map<String, Object> response = new HashMap<>();
        Object status = ratsTenant.get("status");
        response.put("id", ratsTenant.get("id"));
        response.put("tenantId", ratsTenant.get("tenant_id"));
        response.put("name", ratsTenant.get("tenant_name"));
        response.put("tier", ratsTenant.get("tier"));
        response.put("active", status != null && "active".equalsIgnoreCase(status.toString()));
        response.put("createdAt", ratsTenant.get("created_at"));
        response.put("updatedAt", ratsTenant.get("updated_at"));
        return response;
    }
}
