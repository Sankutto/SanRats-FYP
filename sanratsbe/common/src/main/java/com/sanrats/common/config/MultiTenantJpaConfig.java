package com.sanrats.common.config;

import com.sanrats.common.multitenancy.TenantConnectionProvider;
import com.sanrats.common.multitenancy.TenantIdentifierResolver;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * Hibernate JPA configuration for multi-tenancy support.
 * 
 * This configuration:
 * 1. Sets Hibernate to use SCHEMA-based multi-tenancy
 * 2. Registers our custom TenantConnectionProvider
 * 3. Registers our custom TenantIdentifierResolver
 * 
 * With this setup:
 * - Each tenant's data lives in a separate PostgreSQL schema
 * - Hibernate automatically switches schemas based on TenantContext
 * - No changes needed to entity classes or repositories
 */
@Slf4j
@Configuration
public class MultiTenantJpaConfig {

    private final TenantConnectionProvider tenantConnectionProvider;
    private final TenantIdentifierResolver tenantIdentifierResolver;

    @Autowired
    public MultiTenantJpaConfig(
            TenantConnectionProvider tenantConnectionProvider,
            TenantIdentifierResolver tenantIdentifierResolver) {
        this.tenantConnectionProvider = tenantConnectionProvider;
        this.tenantIdentifierResolver = tenantIdentifierResolver;
    }

    /**
     * Customize Hibernate properties for multi-tenancy.
     * 
     * This bean is automatically picked up by Spring Boot's auto-configuration
     * and adds our multi-tenancy settings to the Hibernate configuration.
     */
    @Bean
    public HibernatePropertiesCustomizer hibernatePropertiesCustomizer() {
        return (Map<String, Object> hibernateProperties) -> {
            log.info("Configuring Hibernate for SCHEMA-based multi-tenancy");
            
            // Use SCHEMA strategy (each tenant has their own schema in same database)
            hibernateProperties.put(AvailableSettings.MULTI_TENANT_CONNECTION_PROVIDER, tenantConnectionProvider);
            hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, tenantIdentifierResolver);
            
            // Disable schema validation/update since we manage schemas manually
            // Flyway handles migrations for us
            hibernateProperties.put(AvailableSettings.HBM2DDL_AUTO, "none");
            
            // Show SQL for debugging (disable in production)
            hibernateProperties.put(AvailableSettings.SHOW_SQL, "true");
            hibernateProperties.put(AvailableSettings.FORMAT_SQL, "true");
            
            log.info("Multi-tenancy configuration complete");
        };
    }
}
