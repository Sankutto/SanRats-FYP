package com.sanrats.tabepm.sdk.context;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

/**
 * Utility to access the current HTTP request context.
 * 
 * <p>
 * Used by the SDK to extract headers like X-Tenant-ID and X-Customization-ID
 * from the current request.
 * </p>
 */
@Slf4j
@Component
public class RequestContextHolder {

    // Standard header names
    public static final String HEADER_TENANT_ID = "X-Tenant-ID";
    public static final String HEADER_CUSTOMIZATION_ID = "X-Customization-ID";
    public static final String HEADER_USER_ID = "X-User-ID";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";
    public static final String HEADER_REQUEST_ID = "X-Request-ID";

    /**
     * Get the current HTTP servlet request.
     * 
     * @return Optional containing the request, or empty if not in a request context
     */
    public Optional<HttpServletRequest> getCurrentRequest() {
        try {
            RequestAttributes attributes = org.springframework.web.context.request.RequestContextHolder
                    .getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes) {
                return Optional.of(((ServletRequestAttributes) attributes).getRequest());
            }
        } catch (Exception e) {
            log.debug("Could not get current request: {}", e.getMessage());
        }
        return Optional.empty();
    }

    /**
     * Get a header value from the current request.
     * 
     * @param headerName the header name
     * @return Optional containing the header value, or empty if not found
     */
    public Optional<String> getHeader(String headerName) {
        return getCurrentRequest()
                .map(request -> request.getHeader(headerName));
    }

    /**
     * Get the tenant ID from the current request.
     * 
     * @return Optional containing the tenant ID
     */
    public Optional<String> getTenantId() {
        return getHeader(HEADER_TENANT_ID);
    }

    /**
     * Get the customization key from the current request.
     * 
     * @return Optional containing the customization key
     */
    public Optional<String> getCustomizationKey() {
        return getHeader(HEADER_CUSTOMIZATION_ID);
    }

    /**
     * Get the user ID from the current request.
     * 
     * @return Optional containing the user ID
     */
    public Optional<String> getUserId() {
        return getHeader(HEADER_USER_ID);
    }

    /**
     * Get the user role from the current request.
     * 
     * @return Optional containing the user role
     */
    public Optional<String> getUserRole() {
        return getHeader(HEADER_USER_ROLE);
    }

    /**
     * Get the correlation ID from the current request.
     * 
     * @return Optional containing the correlation ID
     */
    public Optional<String> getCorrelationId() {
        return getHeader(HEADER_CORRELATION_ID);
    }

    /**
     * Get the request ID from the current request.
     * 
     * @return Optional containing the request ID
     */
    public Optional<String> getRequestId() {
        return getHeader(HEADER_REQUEST_ID);
    }

    /**
     * Check if we're currently in a request context.
     * 
     * @return true if in a request context
     */
    public boolean isInRequestContext() {
        return getCurrentRequest().isPresent();
    }
}