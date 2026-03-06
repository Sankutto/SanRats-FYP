package com.workflow.engine.filter;

import com.workflow.engine.context.TenantContext;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Servlet filter to ensure tenant context is set.
 * 
 * This filter works in conjunction with JwtAuthenticationFilter:
 * - JWT filter sets tenant from token
 * - This filter ensures fallback to header if needed
 * - Clears context after request
 */
@Slf4j
@Component
@Order(2)  // Run after JwtAuthenticationFilter
public class TenantFilter implements Filter {
    
    private static final String TENANT_HEADER = "X-Tenant-ID";
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        
        try {
            // If JWT didn't set tenant (e.g., public endpoints), try header
            if (!TenantContext.isSet()) {
                String tenantId = httpRequest.getHeader(TENANT_HEADER);
                if (tenantId != null && !tenantId.isBlank()) {
                    TenantContext.setTenantId(tenantId);
                    log.debug("Tenant set from header: {}", tenantId);
                }
            }
            
            chain.doFilter(request, response);
            
        } finally {
            TenantContext.clear();
        }
    }
}
