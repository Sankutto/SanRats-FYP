package com.workflow.engine.config;

import com.workflow.engine.entity.Tenant;
import com.workflow.engine.entity.User;
import com.workflow.engine.entity.UserRole;
import com.workflow.engine.repository.TenantRepository;
import com.workflow.engine.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Initialize default data for demo purposes.
 * 
 * Creates:
 * - Super admin user (admin/admin123)
 * - Default tenant with admin and user
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Override
    public void run(String... args) {
        // Create system tenant for super admin
        if (!tenantRepository.existsByTenantId("system")) {
            Tenant systemTenant = Tenant.builder()
                    .tenantId("system")
                    .name("System")
                    .description("System tenant for platform administrators")
                    .active(true)
                    .build();
            tenantRepository.save(systemTenant);
            log.info("Created system tenant");
        }
        
        // Create super admin (no tenant)
        if (!userRepository.existsByUsername("admin")) {
            User superAdmin = User.builder()
                    .username("admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@platform.com")
                    .tenantId("system")
                    .role(UserRole.SUPER_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(superAdmin);
            log.info("Created super admin user: admin/admin123");
        }
        
        // Create default tenant
        if (!tenantRepository.existsByTenantId("demo-tenant")) {
            Tenant tenant = Tenant.builder()
                    .tenantId("demo-tenant")
                    .name("Demo Company")
                    .description("Default demo tenant")
                    .active(true)
                    .build();
            tenantRepository.save(tenant);
            log.info("Created demo tenant: demo-tenant");
            
            // Create tenant admin
            User tenantAdmin = User.builder()
                    .username("demo-admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@demo-tenant.com")
                    .tenantId("demo-tenant")
                    .role(UserRole.TENANT_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(tenantAdmin);
            log.info("Created tenant admin: demo-admin/admin123");
            
            // Create tenant user
            User tenantUser = User.builder()
                    .username("demo-user")
                    .password(passwordEncoder.encode("user123"))
                    .email("user@demo-tenant.com")
                    .tenantId("demo-tenant")
                    .role(UserRole.TENANT_USER)
                    .active(true)
                    .build();
            userRepository.save(tenantUser);
            log.info("Created tenant user: demo-user/user123");
        }
        
        // Create tenant1 for policy-driven workflow demo
        if (!tenantRepository.existsByTenantId("tenant1")) {
            Tenant tenant1 = Tenant.builder()
                    .tenantId("tenant1")
                    .name("Tenant 1 Company")
                    .description("Tenant 1 - Validation Service")
                    .active(true)
                    .build();
            tenantRepository.save(tenant1);
            log.info("Created tenant1: tenant1");
            
            User tenant1Admin = User.builder()
                    .username("tenant1-admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@tenant1.com")
                    .tenantId("tenant1")
                    .role(UserRole.TENANT_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(tenant1Admin);
            log.info("Created tenant1 admin: tenant1-admin/admin123");
        }
        
        // Create tenant2 for policy-driven workflow demo
        if (!tenantRepository.existsByTenantId("tenant2")) {
            Tenant tenant2 = Tenant.builder()
                    .tenantId("tenant2")
                    .name("Tenant 2 Company")
                    .description("Tenant 2 - Fraud + Risk Services")
                    .active(true)
                    .build();
            tenantRepository.save(tenant2);
            log.info("Created tenant2: tenant2");
            
            User tenant2Admin = User.builder()
                    .username("tenant2-admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@tenant2.com")
                    .tenantId("tenant2")
                    .role(UserRole.TENANT_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(tenant2Admin);
            log.info("Created tenant2 admin: tenant2-admin/admin123");
        }
    }
}
