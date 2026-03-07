package com.workflow.engine.context;

import lombok.extern.slf4j.Slf4j;

/**
 * Thread-local storage for tenant ID.
 * 
 * Why ThreadLocal?
 * - Ensures tenant isolation across concurrent requests
 * - No need to pass tenant_id explicitly through every method
 * - Automatically scoped to the current HTTP request thread
 */
@Slf4j
public class TenantContext {
    
    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();
    
    public static void setTenantId(String tenantId) {
        log.debug("Setting tenant context: {}", tenantId);
        CURRENT_TENANT.set(tenantId);
    }
    
    public static String getTenantId() {
        return CURRENT_TENANT.get();
    }
    
    public static void clear() {
        log.debug("Clearing tenant context");
        CURRENT_TENANT.remove();
    }
    
    public static boolean isSet() {
        return CURRENT_TENANT.get() != null;
    }
}
