package com.sanrats.tabepm.service;

import com.sanrats.tabepm.dto.AuthDTO;
import com.sanrats.tabepm.dto.AuthDTO.*;
import com.sanrats.tabepm.entity.Tenant;
import com.sanrats.tabepm.entity.User;
import com.sanrats.tabepm.exception.ResourceNotFoundException;
import com.sanrats.tabepm.exception.ValidationException;
import com.sanrats.tabepm.repository.TenantRepository;
import com.sanrats.tabepm.repository.UserRepository;
import com.sanrats.tabepm.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final CacheService cacheService;

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_DURATION_MINUTES = 30;

    @Transactional
    public LoginResponse login(LoginRequest request, String ipAddress, String userAgent) {
        log.info("Login attempt for user: {}", request.getUsername());

        User user = userRepository.findByUsernameOrEmail(request.getUsername(), request.getUsername())
                .orElseThrow(() -> new ValidationException("Invalid username or password"));

        if (isAccountLocked(user)) {
            throw new ValidationException("Account is locked. Please try again later.");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            handleFailedLogin(user);
            throw new ValidationException("Invalid username or password");
        }

        if (!user.isActive()) {
            throw new ValidationException("Account is inactive.");
        }

        Tenant tenant = tenantRepository.findById(user.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));

        if (!tenant.isActive()) {
            throw new ValidationException("Tenant account is inactive.");
        }

        resetFailedAttempts(user);
        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtService.generateAccessToken(
                user.getId().toString(), user.getUsername(), user.getTenantId(),
                tenant.getCustomizationKey(), user.getRole());
        String refreshToken = jwtService.generateRefreshToken(user.getId().toString(), user.getUsername());

        auditService.logLogin(user.getUsername(), ipAddress, userAgent);

        log.info("Login successful: user={}, tenant={}, customizationKey={}",
                user.getUsername(), tenant.getTenantId(), tenant.getCustomizationKey());

        return LoginResponse.of(accessToken, refreshToken, jwtService.getExpirationInSeconds(),
                buildUserInfo(user), buildTenantInfo(tenant));
    }

    @Transactional
    public RefreshTokenResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        if (!jwtService.validateToken(refreshToken) || !jwtService.isRefreshToken(refreshToken)) {
            throw new ValidationException("Invalid refresh token");
        }

        String userId = jwtService.extractUserId(refreshToken);
        String username = jwtService.extractUsername(refreshToken);

        User user = userRepository.findById(java.util.UUID.fromString(userId))
                .orElseThrow(() -> new ValidationException("User not found"));

        Tenant tenant = tenantRepository.findById(user.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));

        String newAccessToken = jwtService.generateAccessToken(userId, username,
                user.getTenantId(), tenant.getCustomizationKey(), user.getRole());
        String newRefreshToken = jwtService.generateRefreshToken(userId, username);

        return RefreshTokenResponse.builder()
                .accessToken(newAccessToken).refreshToken(newRefreshToken)
                .tokenType("Bearer").expiresIn(jwtService.getExpirationInSeconds()).build();
    }

    @Transactional
    public void logout(String userId, LogoutRequest request) {
        log.info("Logout for user: {}", userId);
        User user = userRepository.findById(java.util.UUID.fromString(userId)).orElse(null);
        if (user != null) {
            Tenant tenant = tenantRepository.findById(user.getTenantId()).orElse(null);
            if (tenant != null) {
                cacheService.invalidateSessionCustomizations(tenant.getCustomizationKey());
            }
        }
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser(String userId) {
        User user = userRepository.findById(java.util.UUID.fromString(userId))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Tenant tenant = tenantRepository.findById(user.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));

        return CurrentUserResponse.builder()
                .user(buildUserInfo(user)).tenant(buildTenantInfo(tenant))
                .lastLogin(user.getLastLogin()).build();
    }

    @Transactional
    public void changePassword(String userId, PasswordChangeRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new ValidationException("New password and confirmation do not match");
        }

        User user = userRepository.findById(java.util.UUID.fromString(userId))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ValidationException("Current password is incorrect");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        log.info("Password changed for user: {}", user.getUsername());
    }

    public TokenValidationResponse validateAccessToken(String token) {
        try {
            if (!jwtService.validateToken(token) || !jwtService.isAccessToken(token) || 
                jwtService.isTokenExpired(token)) {
                return TokenValidationResponse.builder().valid(false).reason("Invalid or expired token").build();
            }
            return TokenValidationResponse.builder().valid(true)
                    .userId(jwtService.extractUserId(token))
                    .tenantId(jwtService.extractTenantId(token))
                    .customizationKey(jwtService.extractCustomizationKey(token))
                    .role(jwtService.extractRole(token))
                    .expiresAt(jwtService.extractExpiration(token).getTime()).build();
        } catch (Exception e) {
            return TokenValidationResponse.builder().valid(false).reason(e.getMessage()).build();
        }
    }

    private boolean isAccountLocked(User user) {
        if (user.getAccountLocked() == null || !user.getAccountLocked()) return false;
        if (user.getLockExpiresAt() != null && user.getLockExpiresAt().isBefore(LocalDateTime.now())) {
            user.setAccountLocked(false);
            user.setLockExpiresAt(null);
            user.setFailedLoginAttempts(0);
            userRepository.save(user);
            return false;
        }
        return true;
    }

    private void handleFailedLogin(User user) {
        int attempts = (user.getFailedLoginAttempts() != null ? user.getFailedLoginAttempts() : 0) + 1;
        user.setFailedLoginAttempts(attempts);
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setAccountLocked(true);
            user.setLockExpiresAt(LocalDateTime.now().plusMinutes(LOCKOUT_DURATION_MINUTES));
        }
        userRepository.save(user);
    }

    private void resetFailedAttempts(User user) {
        if (user.getFailedLoginAttempts() != null && user.getFailedLoginAttempts() > 0) {
            user.setFailedLoginAttempts(0);
            user.setAccountLocked(false);
            user.setLockExpiresAt(null);
        }
    }

    private UserInfo buildUserInfo(User user) {
        return UserInfo.builder().userId(user.getId().toString()).username(user.getUsername())
                .email(user.getEmail()).fullName(user.getFullName()).role(user.getRole())
                .permissions(getPermissionsForRole(user.getRole())).build();
    }

    private TenantInfo buildTenantInfo(Tenant tenant) {
        return TenantInfo.builder().tenantId(tenant.getTenantId()).tenantName(tenant.getTenantName())
                .customizationKey(tenant.getCustomizationKey()).industry(tenant.getIndustry())
                .planTier(tenant.getPlanTier()).build();
    }

    private List<String> getPermissionsForRole(String role) {
        List<String> permissions = new ArrayList<>();
        switch (role) {
            case "SUPER_ADMIN": permissions.addAll(List.of("admin:*", "tenant:*", "binding:*", "config:*")); break;
            case "TENANT_ADMIN": permissions.addAll(List.of("tenant:read", "binding:*", "config:*")); break;
            default: permissions.addAll(List.of("tenant:read", "config:read"));
        }
        return permissions;
    }
}
