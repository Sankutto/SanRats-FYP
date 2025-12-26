package com.sanrats.customizations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ManufacturingCo Customizations Microservice.
 * 
 * Provides tenant-specific customization endpoints for:
 * - Employee validation (Shift assignment, safety certification)
 * - Leave eligibility (Production calendar, blackout periods)
 * 
 * Port: 8093
 * Tenant: tenant_003 (ManufacturingCo)
 */
@SpringBootApplication
public class ManufacturingCustomizationsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ManufacturingCustomizationsApplication.class, args);
    }
}
