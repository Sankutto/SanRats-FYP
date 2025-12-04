package com.sanrats.tabepm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * User entity representing an authenticated user in the TABEPM system.
 */
@Entity
@Table(name = "users", schema = "tabepm")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id")
    private Tenant tenant;

    @Column(name = "tenant_id", insertable = false, updatable = false)
    private String tenantId;

    @Column(name = "role", nullable = false, length = 50)
    private String role;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Check if user is a super admin (platform-wide access).
     */
    public boolean isSuperAdmin() {
        return Role.SUPER_ADMIN.name().equals(role);
    }

    /**
     * Check if user is a tenant admin.
     */
    public boolean isTenantAdmin() {
        return Role.TENANT_ADMIN.name().equals(role);
    }

    /**
     * Check if user can access the specified tenant.
     */
    public boolean canAccessTenant(String targetTenantId) {
        if (isSuperAdmin()) {
            return true;
        }
        return tenantId != null && tenantId.equals(targetTenantId);
    }

    /**
     * Valid role values.
     */
    public enum Role {
        SUPER_ADMIN,   // Platform administrator - all access
        TENANT_ADMIN,  // Tenant administrator - own tenant only
        USER           // Regular user - read-only
    }
}
