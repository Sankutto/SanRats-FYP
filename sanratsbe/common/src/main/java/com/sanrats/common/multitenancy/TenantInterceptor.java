package com.sanrats.common.multitenancy;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * HTTP interceptor that extracts tenant ID from request headers
 * and sets up the tenant context for the request lifecycle.
 * 
 * Flow:
 * 1. Request arrives with X-Tenant-ID header
 * 2. preHandle() validates the tenant and sets TenantContext
 * 3. Request processing happens with correct schema
 * 4. afterCompletion() clears TenantContext (prevents memory leaks)
 */
@Slf4j
@Component
public class TenantInterceptor implements HandlerInterceptor {

    public static final String TENANT_HEADER = "X-Tenant-ID";

    private final TenantSchemaResolver schemaResolver;

    /**
     * Paths that don't require tenant ID (e.g., health checks, actuator).
     */
    @Value("${multitenancy.excluded-paths:/actuator/**,/health,/info}")
    private String excludedPathsConfig;

    private Set<String> excludedPaths;

    @Autowired
    public TenantInterceptor(TenantSchemaResolver schemaResolver) {
        this.schemaResolver = schemaResolver;
    }

    /**
     * Called before the request handler is executed.
     * Extracts and validates tenant ID, sets up TenantContext.
     * 
     * @return true to continue processing, false to abort
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String path = request.getRequestURI();
        
        // Skip tenant validation for excluded paths
        if (isExcludedPath(path)) {
            log.debug("Path {} is excluded from tenant validation", path);
            return true;
        }

        String tenantId = request.getHeader(TENANT_HEADER);
        log.debug("Received request to {} with tenant header: {}", path, tenantId);

        // Validate tenant ID is provided
        if (tenantId == null || tenantId.isBlank()) {
            log.warn("Missing tenant ID header for request to {}", path);
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\": \"Missing required header: " + TENANT_HEADER + "\"}");
            return false;
        }

        // Validate tenant exists
        if (!schemaResolver.isValidTenant(tenantId)) {
            log.warn("Invalid tenant ID: {} for request to {}", tenantId, path);
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\": \"Invalid tenant: " + tenantId + "\"}");
            return false;
        }

        // Set tenant context for this request thread
        TenantContext.setCurrentTenant(tenantId);
        log.info("Set tenant context to: {} for request to {}", tenantId, path);
        
        return true;
    }

    /**
     * Called after request processing completes (success or failure).
     * Clears the tenant context to prevent memory leaks.
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        TenantContext.clear();
        log.debug("Cleared tenant context after request to {}", request.getRequestURI());
    }

    /**
     * Check if a path should be excluded from tenant validation.
     * 
     * @param path The request URI path
     * @return true if the path should skip tenant validation
     */
    private boolean isExcludedPath(String path) {
        // Initialize excluded paths on first use
        if (excludedPaths == null) {
            excludedPaths = Set.of(excludedPathsConfig.split(","));
        }

        for (String pattern : excludedPaths) {
            pattern = pattern.trim();
            if (pattern.endsWith("/**")) {
                // Wildcard pattern: /actuator/** matches /actuator/health
                String prefix = pattern.substring(0, pattern.length() - 3);
                if (path.startsWith(prefix)) {
                    return true;
                }
            } else if (path.equals(pattern)) {
                // Exact match
                return true;
            }
        }
        
        return false;
    }
}
