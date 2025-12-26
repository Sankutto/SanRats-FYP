package com.sanrats.customizations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * HealthCare Inc Customizations Microservice.
 * 
 * Provides tenant-specific customization endpoints for:
 * - Employee validation (HIPAA compliance, medical licenses)
 * - Leave balance (Tenure-based accrual)
 * - Leave approval (Multi-level committee workflow)
 * 
 * Port: 8092
 * Tenant: tenant_002 (HealthCare Inc)
 */
@SpringBootApplication
public class HealthCareCustomizationsApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealthCareCustomizationsApplication.class, args);
    }
}
