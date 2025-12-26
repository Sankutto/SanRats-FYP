package com.sanrats.customizations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * TechCorp Customizations Microservice.
 * 
 * Provides tenant-specific customization endpoints for:
 * - Employee validation (GitHub username required)
 * - Employee onboarding (Slack, GitHub, JIRA integration)
 * - Leave balance (Unlimited PTO tracking)
 * - Leave approval (Project-based workflow)
 * 
 * Port: 8091
 * Tenant: tenant_001 (TechCorp)
 */
@SpringBootApplication
public class TechCorpCustomizationsApplication {

    public static void main(String[] args) {
        SpringApplication.run(TechCorpCustomizationsApplication.class, args);
    }
}
