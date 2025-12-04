package com.sanrats.tabepm.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration for TABEPM Service.
 * 
 * For development (Phase 2), all endpoints are publicly accessible.
 * Phase 8 will implement:
 * - JWT-based authentication
 * - Role-based authorization (SUPER_ADMIN, TENANT_ADMIN, USER)
 * - Endpoint security based on roles
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Configure security filter chain.
     * Currently permits all requests for development.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Disable CSRF (API is stateless)
                .csrf(AbstractHttpConfigurer::disable)

                // Stateless session
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Permit all requests for development
                .authorizeHttpRequests(auth -> auth
                        // Actuator endpoints
                        .requestMatchers("/actuator/**").permitAll()
                        // Swagger UI and API docs
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/api-docs/**", "/v3/api-docs/**")
                        .permitAll()
                        // Health endpoints
                        .requestMatchers("/api/v1/health/**").permitAll()
                        // Resolution endpoint (called by middleware)
                        .requestMatchers("/api/v1/resolve/**").permitAll()
                        // All other endpoints - permit for now (Phase 8 will secure)
                        .anyRequest().permitAll());

        return http.build();
    }

    /**
     * Password encoder for hashing passwords.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}