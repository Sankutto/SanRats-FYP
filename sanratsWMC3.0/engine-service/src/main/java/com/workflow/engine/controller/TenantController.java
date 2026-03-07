package com.workflow.engine.controller;

import com.workflow.engine.dto.CreateTenantRequest;
import com.workflow.engine.dto.TenantResponse;
import com.workflow.engine.entity.Tenant;
import com.workflow.engine.entity.User;
import com.workflow.engine.entity.UserRole;
import com.workflow.engine.repository.TenantRepository;
import com.workflow.engine.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Tenant management endpoints.
 * 
 * Only SUPER_ADMIN can create/manage tenants.
 */
@Slf4j
@RestController
@RequestMapping("/tenants")
@RequiredArgsConstructor
public class TenantController {
    
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    
    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<TenantResponse> createTenant(@Valid @RequestBody CreateTenantRequest request) {
        if (tenantRepository.existsByTenantId(request.getTenantId())) {
            throw new RuntimeException("Tenant ID already exists");
        }
        
        if (userRepository.existsByUsername(request.getAdminUsername())) {
            throw new RuntimeException("Username already exists");
        }
        
        // Create tenant
        Tenant tenant = Tenant.builder()
                .tenantId(request.getTenantId())
                .name(request.getName())
                .description(request.getDescription())
                .active(true)
                .build();
        
        tenant = tenantRepository.save(tenant);
        log.info("Created tenant: {}", tenant.getTenantId());
        
        // Create tenant admin user
        User adminUser = User.builder()
                .username(request.getAdminUsername())
                .password(passwordEncoder.encode(request.getAdminPassword()))
                .email(request.getAdminUsername() + "@" + request.getTenantId())
                .tenantId(tenant.getTenantId())
                .role(UserRole.TENANT_ADMIN)
                .active(true)
                .build();
        
        userRepository.save(adminUser);
        log.info("Created admin user '{}' for tenant: {}", adminUser.getUsername(), tenant.getTenantId());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(tenant));
    }
    
    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<TenantResponse>> listTenants() {
        List<TenantResponse> tenants = tenantRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(tenants);
    }
    
    @GetMapping("/{tenantId}")
    public ResponseEntity<TenantResponse> getTenant(@PathVariable String tenantId) {
        Tenant tenant = tenantRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new RuntimeException("Tenant not found"));
        
        return ResponseEntity.ok(toResponse(tenant));
    }
    
    private TenantResponse toResponse(Tenant tenant) {
        return TenantResponse.builder()
                .id(tenant.getId())
                .tenantId(tenant.getTenantId())
                .name(tenant.getName())
                .description(tenant.getDescription())
                .active(tenant.getActive())
                .createdAt(tenant.getCreatedAt())
                .build();
    }
}
