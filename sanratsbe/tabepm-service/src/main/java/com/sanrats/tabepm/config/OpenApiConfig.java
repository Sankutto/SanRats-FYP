package com.sanrats.tabepm.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI/Swagger configuration for TABEPM Service.
 * Provides organized API documentation for frontend developers.
 */
@Configuration
public class OpenApiConfig {

    @Value("${server.port:8085}")
    private int serverPort;

    @Bean
    public OpenAPI tabepmOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TABEPM Service API")
                        .description("""
                                **Tenant-Aware Backend Extension Point Manager**
                                
                                TABEPM provides APIs for managing tenant customizations in multi-tenant SaaS systems.
                                
                                ## API Categories
                                
                                - **Tenants** - Manage registered tenants
                                - **Extension Points** - Define customization hooks
                                - **Customizations** - Register customization services
                                - **Bindings** - Connect tenants to customizations
                                - **Configurations** - Manage tenant settings
                                - **Resolution** - Runtime resolution for middleware
                                - **Session** - Session-based APIs for SDK
                                - **Health** - Service health monitoring
                                - **Admin** - Cache and sync operations
                                """)
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("TABEPM Team")
                                .email("tabepm@sanrats.com"))
                        .license(new License()
                                .name("Proprietary")
                                .url("https://sanrats.com/license")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:" + serverPort)
                                .description("Development Server"),
                        new Server()
                                .url("https://api.sanrats.com/tabepm")
                                .description("Production Server")))
                .tags(List.of(
                        new Tag().name("Tenants").description("Tenant management operations"),
                        new Tag().name("Extension Points").description("Extension point definitions"),
                        new Tag().name("Customizations").description("Customization service catalog"),
                        new Tag().name("Bindings").description("Tenant-to-customization bindings"),
                        new Tag().name("Configurations").description("Tenant configuration management"),
                        new Tag().name("Resolution").description("Runtime resolution for middleware"),
                        new Tag().name("Session").description("Session-based APIs for SDK integration"),
                        new Tag().name("Health").description("Service health and monitoring"),
                        new Tag().name("Admin").description("Administrative operations")
                ));
    }
}