package com.sanrats.tabepm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

/**
 * TABEPM - Tenant-Aware Backend Extension Point Manager
 * 
 * This service manages:
 * - Tenant registry
 * - Extension point catalog
 * - Customization services catalog
 * - Bindings (tenant ↔ extension point ↔ customization)
 * - Resolution API for middleware
 * - Frontend configuration API
 * 
 * Port: 8085
 */
@Slf4j
@SpringBootApplication
public class TabepmApplication {

    public static void main(String[] args) {
        SpringApplication.run(TabepmApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        log.info("=========================================");
        log.info("  TABEPM Service Started Successfully");
        log.info("  Port: 8085");
        log.info("  Swagger UI: http://localhost:8085/swagger-ui.html");
        log.info("  API Docs: http://localhost:8085/api-docs");
        log.info("=========================================");
    }
}