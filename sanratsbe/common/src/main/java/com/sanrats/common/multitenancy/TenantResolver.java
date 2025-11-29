package com.sanrats.common.multitenancy;

import jakarta.servlet.http.HttpServletRequest;

public class TenantResolver {

    public static final String TENANT_HEADER = "X-Tenant-ID";

    public String resolveTenant(HttpServletRequest request) {
        String tenantId = request.getHeader(TENANT_HEADER);
        return (tenantId == null || tenantId.isBlank()) ? null : tenantId.trim();
    }
}
