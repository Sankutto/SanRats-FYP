package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.SessionCustomizationDTO;
import com.sanrats.tabepm.dto.SessionCustomizationDTO.CustomizationKeyResponse;
import com.sanrats.tabepm.service.SessionCustomizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for session-based customization APIs.
 * 
 * These APIs are used in the login flow and by the SDK:
 * 1. GET /session/customization-key/{tenantId} - Called after login to get
 * customization key
 * 2. GET /session/customizations/{customizationKey} - Called by SDK to get all
 * bindings
 * 3. GET /session/validate/{customizationKey} - Validate a customization key
 */
@RestController
@RequestMapping("/api/v1/session")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Session APIs", description = "Session-based customization APIs for login and SDK")
public class SessionController {

    private final SessionCustomizationService sessionService;

    /**
     * Get customization key for a tenant.
     * This should be called by the auth service after successful login.
     * The returned customization key should be included in the login response
     * and stored by the frontend for subsequent requests.
     * 
     * @param tenantId the tenant ID from the authenticated user
     * @return customization key and tenant info
     */
    @GetMapping("/customization-key/{tenantId}")
    @Operation(summary = "Get customization key for tenant", description = "Returns the customization key for a tenant. "
            +
            "Called by auth service after login to include in login response.")
    public ResponseEntity<ApiResponse<CustomizationKeyResponse>> getCustomizationKey(
            @Parameter(description = "Tenant ID", example = "tenant_001") @PathVariable String tenantId) {

        log.info("Getting customization key for tenant: {}", tenantId);

        CustomizationKeyResponse response = sessionService.getCustomizationKeyForTenant(tenantId);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Get all session customizations by customization key.
     * This is called by the SDK on the first request for a session.
     * The SDK should cache this data locally for the session duration.
     * 
     * @param customizationKey the customization key from request header
     * @return all active bindings and their configuration
     */
    @GetMapping("/customizations/{customizationKey}")
    @Operation(summary = "Get all session customizations", description = "Returns all active bindings for a customization key. "
            +
            "Called by SDK on first request to cache locally.")
    public ResponseEntity<ApiResponse<SessionCustomizationDTO>> getSessionCustomizations(
            @Parameter(description = "Customization key", example = "techcorp-v2") @PathVariable String customizationKey) {

        log.info("Getting session customizations for key: {}", customizationKey);

        SessionCustomizationDTO response = sessionService.getSessionCustomizations(customizationKey);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Validate a customization key.
     * Can be used by middleware to validate X-Customization-ID header.
     * 
     * @param customizationKey the customization key to validate
     * @return validation result
     */
    @GetMapping("/validate/{customizationKey}")
    @Operation(summary = "Validate customization key", description = "Validates if a customization key exists and is active. "
            + "Can be used by middleware for header validation.")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateCustomizationKey(
            @Parameter(description = "Customization key", example = "techcorp-v2") @PathVariable String customizationKey) {

        log.debug("Validating customization key: {}", customizationKey);

        boolean isValid = sessionService.isValidCustomizationKey(customizationKey);

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("customizationKey", customizationKey);
        result.put("valid", isValid);
        if (isValid) {
            result.put("tenantId", sessionService.getTenantIdFromCustomizationKey(customizationKey));
        }

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get tenant ID from customization key.
     * Useful for resolving tenant from the customization key header.
     * 
     * @param customizationKey the customization key
     * @return tenant ID mapping
     */
    @GetMapping("/tenant/{customizationKey}")
    @Operation(summary = "Get tenant ID from customization key", description = "Returns the tenant ID associated with a customization key.")
    public ResponseEntity<ApiResponse<Map<String, String>>> getTenantFromKey(
            @Parameter(description = "Customization key", example = "techcorp-v2") @PathVariable String customizationKey) {

        log.debug("Getting tenant ID for customization key: {}", customizationKey);

        String tenantId = sessionService.getTenantIdFromCustomizationKey(customizationKey);

        Map<String, String> result = Map.of(
                "customizationKey", customizationKey,
                "tenantId", tenantId);

        return ResponseEntity.ok(ApiResponse.success(result));
    }
}