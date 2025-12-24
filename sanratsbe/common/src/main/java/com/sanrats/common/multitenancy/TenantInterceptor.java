package com.sanrats.common.multitenancy;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

/**
 * Interceptor that extracts tenant context from HTTP headers.
 * 
 * Expected headers:
 * - X-Tenant-ID: The tenant identifier (required for tenant operations)
 * - X-Customization-Key: The customization bundle key (optional)
 * - X-User-ID: The user identifier (optional)
 * - X-Request-ID: Request correlation ID (optional, generated if missing)
 */
@Component
public class TenantInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(TenantInterceptor.class);

    public static final String TENANT_ID_HEADER = "X-Tenant-ID";
    public static final String CUSTOMIZATION_KEY_HEADER = "X-Customization-Key";
    public static final String USER_ID_HEADER = "X-User-ID";
    public static final String REQUEST_ID_HEADER = "X-Request-ID";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) throws Exception {

        // Extract tenant ID
        String tenantId = request.getHeader(TENANT_ID_HEADER);
        if (tenantId != null && !tenantId.trim().isEmpty()) {
            TenantContext.setTenantId(tenantId.trim());
            log.debug("Tenant context set: {}", tenantId);
        } else {
            log.trace("No tenant ID header in request to {}", request.getRequestURI());
        }

        // Extract customization key
        String customizationKey = request.getHeader(CUSTOMIZATION_KEY_HEADER);
        if (customizationKey != null && !customizationKey.trim().isEmpty()) {
            TenantContext.setCustomizationKey(customizationKey.trim());
            log.debug("Customization key set: {}", customizationKey);
        }

        // Extract user ID
        String userId = request.getHeader(USER_ID_HEADER);
        if (userId != null && !userId.trim().isEmpty()) {
            TenantContext.setUserId(userId.trim());
        }

        // Extract or generate request ID
        String requestId = request.getHeader(REQUEST_ID_HEADER);
        if (requestId == null || requestId.trim().isEmpty()) {
            requestId = UUID.randomUUID().toString();
        }
        TenantContext.setRequestId(requestId.trim());

        // Add request ID to response for tracing
        response.setHeader(REQUEST_ID_HEADER, requestId);

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
            Object handler, Exception ex) throws Exception {
        // Clear context to prevent memory leaks
        TenantContext.clear();
        log.trace("Tenant context cleared after request to {}", request.getRequestURI());
    }
}