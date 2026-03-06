package com.workflow.engine.config;

import lombok.RequiredArgsConstructor;
import org.flowable.common.engine.impl.history.HistoryLevel;
import org.flowable.spring.SpringProcessEngineConfiguration;
import org.flowable.spring.boot.EngineConfigurationConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Flowable Process Engine Configuration.
 * 
 * Key configurations:
 * - Enables async executor for background jobs
 * - Configures tenant interceptor for multi-tenancy
 * - Sets up PostgreSQL as the backing database
 * 
 * Multi-tenancy approach:
 * - Logical isolation (single database, tenant_id column)
 * - All process definitions, instances, tasks have tenant_id
 * - Flowable's built-in tenant support is leveraged
 */
@Configuration
public class FlowableConfig {

    /**
     * Configure Flowable engine with custom settings.
     */
    @Bean
    public EngineConfigurationConfigurer<SpringProcessEngineConfiguration> processEngineConfigurer() {
        return engineConfiguration -> {
            // Enable async executor
            engineConfiguration.setAsyncExecutorActivate(true);
            
            // Set default tenant value - Flowable will use this when no tenant is specified
            // Note: We handle tenant context via TenantContext and service layer
            engineConfiguration.setDefaultTenantValue("default");
            
            // Disable fallback to default tenant - enforce strict tenant isolation
            engineConfiguration.setFallbackToDefaultTenant(false);
            
            // History level - useful for audit and analytics
            // FULL captures all process execution details
            engineConfiguration.setHistoryLevel(HistoryLevel.FULL);
        };
    }
}
