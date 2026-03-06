package com.workflow.customengine.config;

import com.workflow.customengine.model.User;
import com.workflow.customengine.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Override
    public void run(String... args) {
        // Create super admin
        if (!userRepository.existsByUsername("admin")) {
            User superAdmin = User.builder()
                    .username("admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@platform.com")
                    .tenantId("system")
                    .role(User.UserRole.SUPER_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(superAdmin);
            log.info("✅ Created super admin: admin/admin123");
        }
        
        // Create tenant1 admin
        if (!userRepository.existsByUsername("tenant1-admin")) {
            User tenant1Admin = User.builder()
                    .username("tenant1-admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@tenant1.com")
                    .tenantId("tenant1")
                    .role(User.UserRole.TENANT_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(tenant1Admin);
            log.info("✅ Created tenant1 admin: tenant1-admin/admin123");
        }
        
        // Create tenant2 admin
        if (!userRepository.existsByUsername("tenant2-admin")) {
            User tenant2Admin = User.builder()
                    .username("tenant2-admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@tenant2.com")
                    .tenantId("tenant2")
                    .role(User.UserRole.TENANT_ADMIN)
                    .active(true)
                    .build();
            userRepository.save(tenant2Admin);
            log.info("✅ Created tenant2 admin: tenant2-admin/admin123");
        }
    }
}
