package com.sanrats.tabepm.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import java.util.Optional;

@Component
public class SecurityHelper {

    public Optional<JwtUserPrincipal> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return Optional.empty();
        Object principal = auth.getPrincipal();
        if (principal instanceof JwtUserPrincipal) return Optional.of((JwtUserPrincipal) principal);
        return Optional.empty();
    }

    public Optional<String> getCurrentUserId() {
        return getCurrentUser().map(JwtUserPrincipal::getUserId);
    }

    public Optional<String> getCurrentUsername() {
        return getCurrentUser().map(JwtUserPrincipal::getUsername);
    }

    public Optional<String> getCurrentTenantId() {
        return getCurrentUser().map(JwtUserPrincipal::getTenantId);
    }

    public Optional<String> getCurrentCustomizationKey() {
        return getCurrentUser().map(JwtUserPrincipal::getCustomizationKey);
    }

    public boolean isSuperAdmin() {
        return getCurrentUser().map(JwtUserPrincipal::isSuperAdmin).orElse(false);
    }

    public boolean canAccessTenant(String tenantId) {
        return getCurrentUser().map(u -> u.canAccessTenant(tenantId)).orElse(false);
    }

    public String getUsernameForAudit() {
        return getCurrentUsername().orElse("anonymous");
    }

    public String getUserIdForAudit() {
        return getCurrentUserId().orElse("anonymous");
    }

    public JwtUserPrincipal requireAuthentication() {
        return getCurrentUser().orElseThrow(() -> new SecurityException("Authentication required"));
    }
}
