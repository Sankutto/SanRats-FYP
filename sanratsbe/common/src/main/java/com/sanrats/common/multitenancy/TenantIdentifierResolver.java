package com.sanrats.common.multitenancy;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Hibernate tenant identifier resolver.
 * 
 * This class is called by Hibernate to determine which tenant (schema)
 * should be used for the current database operation.
 * 
 * It reads the tenant ID from TenantContext, which was set by TenantInterceptor
 * when the HTTP request arrived.
 */
@Slf4j
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<String> {

    /**
     * Resolve the current tenant identifier.
     * 
     * Called by Hibernate before every database operation to determine
     * which schema to use.
     * 
     * @return The current tenant ID, or default tenant if not set
     */
    @Override
    public String resolveCurrentTenantIdentifier() {
        String tenantId = TenantContext.getCurrentTenant();
        log.trace("Resolving tenant identifier: {}", tenantId);
        return tenantId;
    }

    /**
     * Should Hibernate validate that every database operation has a tenant?
     * 
     * When true, Hibernate will call resolveCurrentTenantIdentifier() and
     * verify it returns a non-null value before proceeding.
     * 
     * We return false to allow flexibility for health checks and other
     * non-tenant-specific operations that might use the default schema.
     * 
     * @return false to allow operations without explicit tenant
     */
    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }
}
