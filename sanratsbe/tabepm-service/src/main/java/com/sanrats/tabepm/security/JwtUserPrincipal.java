package com.sanrats.tabepm.security;

import lombok.*;
import java.io.Serializable;
import java.security.Principal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JwtUserPrincipal implements Principal, Serializable {
    private static final long serialVersionUID = 1L;
    private String userId;
    private String username;
    private String tenantId;
    private String customizationKey;
    private String role;

    @Override
    public String getName() { return username; }

    public boolean hasRole(String requiredRole) {
        return role != null && role.equals(requiredRole);
    }

    public boolean isSuperAdmin() { return hasRole("SUPER_ADMIN"); }

    public boolean isTenantAdmin() { return hasRole("TENANT_ADMIN") || isSuperAdmin(); }

    public boolean canAccessTenant(String targetTenantId) {
        if (isSuperAdmin()) return true;
        return tenantId != null && tenantId.equals(targetTenantId);
    }
}
