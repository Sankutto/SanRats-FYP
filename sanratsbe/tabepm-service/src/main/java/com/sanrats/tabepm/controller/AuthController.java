package com.sanrats.tabepm.controller;

import com.sanrats.tabepm.dto.ApiResponse;
import com.sanrats.tabepm.dto.AuthDTO.*;
import com.sanrats.tabepm.security.JwtUserPrincipal;
import com.sanrats.tabepm.security.SecurityHelper;
import com.sanrats.tabepm.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "User authentication and token management")
public class AuthController {

    private final AuthService authService;
    private final SecurityHelper securityHelper;

    @PostMapping("/login")
    @Operation(summary = "User login", description = "Authenticate and get tokens with customization key")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String ipAddress = getClientIpAddress(httpRequest);
        String userAgent = httpRequest.getHeader("User-Agent");
        LoginResponse response = authService.login(request, ipAddress, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh token", description = "Get new access token using refresh token")
    public ResponseEntity<ApiResponse<RefreshTokenResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {
        RefreshTokenResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed", response));
    }

    @PostMapping("/logout")
    @Operation(summary = "User logout")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestBody(required = false) LogoutRequest request) {
        String userId = securityHelper.getUserIdForAudit();
        authService.logout(userId, request != null ? request : new LogoutRequest());
        return ResponseEntity.ok(ApiResponse.success("Logout successful", null));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user profile")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<ApiResponse<CurrentUserResponse>> getCurrentUser() {
        String userId = securityHelper.getCurrentUserId()
                .orElseThrow(() -> new SecurityException("Not authenticated"));
        CurrentUserResponse response = authService.getCurrentUser(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        String userId = securityHelper.getCurrentUserId()
                .orElseThrow(() -> new SecurityException("Not authenticated"));
        authService.changePassword(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully", null));
    }

    @PostMapping("/validate")
    @Operation(summary = "Validate token (for middleware)")
    public ResponseEntity<ApiResponse<TokenValidationResponse>> validateToken(
            @RequestHeader("Authorization") String authHeader) {
        String token = authHeader != null && authHeader.startsWith("Bearer ")
                ? authHeader.substring(7)
                : authHeader;
        TokenValidationResponse response = authService.validateAccessToken(token);
        return ResponseEntity.ok(response.isValid()
                ? ApiResponse.success(response)
                : ApiResponse.<TokenValidationResponse>builder().success(false)
                        .message(response.getReason()).data(response).build());
    }

    @GetMapping("/customization-key")
    @Operation(summary = "Get customization key for current user")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<ApiResponse<CustomizationKeyInfo>> getCustomizationKey() {
        JwtUserPrincipal user = securityHelper.requireAuthentication();
        CustomizationKeyInfo info = new CustomizationKeyInfo(user.getTenantId(), user.getCustomizationKey());
        return ResponseEntity.ok(ApiResponse.success(info));
    }

    private String getClientIpAddress(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty())
            return xForwardedFor.split(",")[0].trim();
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty())
            return xRealIp;
        return request.getRemoteAddr();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomizationKeyInfo {
        private String tenantId;
        private String customizationKey;
    }
}
