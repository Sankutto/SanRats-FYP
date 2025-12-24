package com.sanrats.common.multitenancy;

/**
 * ThreadLocal holder for tenant context information.
 * This is the SINGLE SOURCE OF TRUTH for tenant context across ALL services.
 * 
 * The SDK and all other modules should use this class - do NOT create
 * duplicates.
 * 
 * Usage:
 * 
 * <pre>
 * // Set context (in interceptor)
 * TenantContext.setTenantId("tenant_001");
 * TenantContext.setCustomizationKey("techcorp-v2");
 * 
 * // Get context (anywhere in the request thread)
 * String tenantId = TenantContext.getTenantId();
 * String customizationKey = TenantContext.getCustomizationKey();
 * 
 * // Clear context (at end of request)
 * TenantContext.clear();
 * </pre>
 */
public class TenantContext {

    private static final ThreadLocal<TenantInfo> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {
        // Utility class - no instantiation
    }

    // ==================== Tenant ID ====================

    public static void setTenantId(String tenantId) {
        getOrCreateInfo().setTenantId(tenantId);
    }

    public static String getTenantId() {
        TenantInfo info = CURRENT_TENANT.get();
        return info != null ? info.getTenantId() : null;
    }

    // ==================== Customization Key ====================

    public static void setCustomizationKey(String customizationKey) {
        getOrCreateInfo().setCustomizationKey(customizationKey);
    }

    public static String getCustomizationKey() {
        TenantInfo info = CURRENT_TENANT.get();
        return info != null ? info.getCustomizationKey() : null;
    }

    // ==================== User ID ====================

    public static void setUserId(String userId) {
        getOrCreateInfo().setUserId(userId);
    }

    public static String getUserId() {
        TenantInfo info = CURRENT_TENANT.get();
        return info != null ? info.getUserId() : null;
    }

    // ==================== Request ID ====================

    public static void setRequestId(String requestId) {
        getOrCreateInfo().setRequestId(requestId);
    }

    public static String getRequestId() {
        TenantInfo info = CURRENT_TENANT.get();
        return info != null ? info.getRequestId() : null;
    }

    // ==================== Utility Methods ====================

    /**
     * Clear the tenant context. Must be called at end of each request.
     */
    public static void clear() {
        CURRENT_TENANT.remove();
    }

    /**
     * Check if tenant context is available.
     */
    public static boolean hasTenantContext() {
        return getTenantId() != null;
    }

    private static TenantInfo getOrCreateInfo() {
        TenantInfo info = CURRENT_TENANT.get();
        if (info == null) {
            info = new TenantInfo();
            CURRENT_TENANT.set(info);
        }
        return info;
    }

    // ==================== Inner Class ====================

    /**
     * Holds all tenant-related context information for a request.
     */
    public static class TenantInfo {
        private String tenantId;
        private String customizationKey;
        private String userId;
        private String requestId;

        public String getTenantId() {
            return tenantId;
        }

        public void setTenantId(String tenantId) {
            this.tenantId = tenantId;
        }

        public String getCustomizationKey() {
            return customizationKey;
        }

        public void setCustomizationKey(String customizationKey) {
            this.customizationKey = customizationKey;
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getRequestId() {
            return requestId;
        }

        public void setRequestId(String requestId) {
            this.requestId = requestId;
        }
    }
}