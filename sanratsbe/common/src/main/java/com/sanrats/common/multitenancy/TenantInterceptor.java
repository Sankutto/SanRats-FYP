package com.sanrats.common.multitenancy;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class TenantInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(TenantInterceptor.class);

    private final TenantResolver tenantResolver = new TenantResolver();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {

        String tenantId = tenantResolver.resolveTenant(request);

        if (tenantId == null) {
            LOGGER.warn("Request received without tenant header. URL={}", request.getRequestURI());
            return false;  // reject request OR allow; your choice (currently: reject)
        }

        LOGGER.debug("Tenant resolved: {}", tenantId);
        TenantContext.setTenantId(tenantId);
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request, 
            HttpServletResponse response, 
            Object handler, 
            Exception ex) throws Exception {

        TenantContext.clear();
    }
}
