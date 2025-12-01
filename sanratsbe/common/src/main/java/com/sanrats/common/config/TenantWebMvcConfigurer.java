package com.sanrats.common.config;

import com.sanrats.common.multitenancy.TenantInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC configuration that registers the tenant interceptor.
 * 
 * This configuration is automatically picked up by Spring Boot when
 * the common module is included as a dependency.
 * 
 * Services can extend this class if they need to add additional interceptors,
 * or they can create their own WebMvcConfigurer that also registers the
 * TenantInterceptor.
 */
@Slf4j
@Configuration
public class TenantWebMvcConfigurer implements WebMvcConfigurer {

    private final TenantInterceptor tenantInterceptor;

    @Autowired
    public TenantWebMvcConfigurer(TenantInterceptor tenantInterceptor) {
        this.tenantInterceptor = tenantInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        log.info("Registering TenantInterceptor for all API paths");
        
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**")           // Intercept all API paths
                .excludePathPatterns(                  // Exclude health/info endpoints
                        "/actuator/**",
                        "/health",
                        "/info",
                        "/error"
                );
    }
}
