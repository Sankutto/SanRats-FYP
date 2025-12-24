package com.sanrats.common.config;

import com.sanrats.common.multitenancy.TenantInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC configuration that registers the TenantInterceptor.
 * This ensures tenant context is extracted from headers for every request.
 */
@Configuration
public class TenantWebMvcConfigurer implements WebMvcConfigurer {

    private final TenantInterceptor tenantInterceptor;

    public TenantWebMvcConfigurer(TenantInterceptor tenantInterceptor) {
        this.tenantInterceptor = tenantInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/health",
                        "/api/health/**",
                        "/actuator/**",
                        "/swagger-ui/**",
                        "/v3/api-docs/**");
    }
}