package com.sanrats.tabepm.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, 
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = extractJwtFromRequest(request);
            if (StringUtils.hasText(jwt) && jwtService.validateToken(jwt)) {
                if (jwtService.isAccessToken(jwt)) {
                    setAuthenticationContext(jwt, request);
                }
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: {}", e.getMessage());
        }
        filterChain.doFilter(request, response);
    }

    private String extractJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }

    private void setAuthenticationContext(String jwt, HttpServletRequest request) {
        String userId = jwtService.extractUserId(jwt);
        String username = jwtService.extractUsername(jwt);
        String role = jwtService.extractRole(jwt);
        String tenantId = jwtService.extractTenantId(jwt);
        String customizationKey = jwtService.extractCustomizationKey(jwt);

        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));

        JwtUserPrincipal principal = JwtUserPrincipal.builder()
                .userId(userId).username(username).tenantId(tenantId)
                .customizationKey(customizationKey).role(role).build();

        UsernamePasswordAuthenticationToken authentication = 
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        request.setAttribute("userId", userId);
        request.setAttribute("tenantId", tenantId);
        request.setAttribute("customizationKey", customizationKey);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/v1/auth/login") || path.startsWith("/api/v1/auth/refresh") ||
               path.startsWith("/api/v1/session/") || path.startsWith("/api/v1/resolve/") ||
               path.startsWith("/actuator/") || path.startsWith("/swagger-ui") ||
               path.startsWith("/api-docs") || path.startsWith("/v3/api-docs");
    }
}
