package com.sanrats.common.multitenancy;

import lombok.extern.slf4j.Slf4j;

/**
 * Thread-local storage for tenant context.
 * Each HTTP request thread has its own tenant ID.
 * 
 * Usage:
 * - TenantInterceptor sets the tenant ID at request start
 * - Hibernate's TenantIdentifierResolver reads it for schema resolution
 * - TenantInterceptor clears it at request end
 */
@Slf4j
public class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();

    /**
     * Default tenant used when no tenant is specified.
     * This should only happen in non-tenant-aware contexts (e.g., health checks).
     */
    public static final String DEFAULT_TENANT = "public";

    /**
     * Set the current tenant ID for this thread.
     * 
     * @param tenantId The tenant identifier (e.g., "tenant_001")
     */
    public static void setCurrentTenant(String tenantId) {
        log.debug("Setting current tenant to: {}", tenantId);
        CURRENT_TENANT.set(tenantId);
    }

    /**
     * Get the current tenant ID for this thread.
     * 
     * @return The tenant ID, or DEFAULT_TENANT if not set
     */
    public static String getCurrentTenant() {
        String tenant = CURRENT_TENANT.get();
        if (tenant == null) {
            log.debug("No tenant set, returning default: {}", DEFAULT_TENANT);
            return DEFAULT_TENANT;
        }
        return tenant;
    }

    /**
     * Check if a tenant has been set for this thread.
     * 
     * @return true if a tenant ID has been set
     */
    public static boolean hasTenant() {
        return CURRENT_TENANT.get() != null;
    }

    /**
     * Clear the tenant context for this thread.
     * Must be called at the end of each request to prevent memory leaks.
     */
    public static void clear() {
        log.debug("Clearing tenant context");
        CURRENT_TENANT.remove();
    }
}
