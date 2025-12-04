package com.sanrats.tabepm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main application class for TABEPM Service.
 * 
 * TABEPM (Tenant-Aware Backend Extension Point Manager) is responsible for:
 * - Managing tenant registry
 * - Managing extension point definitions
 * - Managing customization catalog
 * - Managing bindings between tenants, extension points, and customizations
 * - Resolving extension points at runtime (for middleware)
 * - Providing tenant configuration to frontend
 * - Health checking customization services
 * - Synchronizing with middleware cache
 */
@Slf4j
@SpringBootApplication
@EnableCaching
@EnableAsync
@EnableScheduling
public class TabepmApplication {

    public static void main(String[] args) {
        SpringApplication.run(TabepmApplication.class, args);

        log.info("=================================================");
        log.info("  TABEPM Service started successfully!");
        log.info("  Port: 8085");
        log.info("  Swagger UI: http://localhost:8085/swagger-ui.html");
        log.info("  API Docs: http://localhost:8085/api-docs");
        log.info("  Health: http://localhost:8085/actuator/health");
        log.info("=================================================");
    }
}