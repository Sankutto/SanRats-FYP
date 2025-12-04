package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for User entity operations.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    /**
     * Find user by username.
     */
    Optional<User> findByUsername(String username);

    /**
     * Find user by email.
     */
    Optional<User> findByEmail(String email);

    /**
     * Find active user by username (for authentication).
     */
    @Query("SELECT u FROM User u WHERE u.username = :username AND u.isActive = true")
    Optional<User> findActiveByUsername(String username);

    /**
     * Find all users for a tenant.
     */
    @Query("SELECT u FROM User u WHERE u.tenant.tenantId = :tenantId")
    List<User> findByTenantId(String tenantId);

    /**
     * Find all active users for a tenant.
     */
    @Query("SELECT u FROM User u WHERE u.tenant.tenantId = :tenantId AND u.isActive = true")
    List<User> findActiveByTenantId(String tenantId);

    /**
     * Find users by role.
     */
    List<User> findByRole(String role);

    /**
     * Find all active users.
     */
    List<User> findByIsActiveTrue();

    /**
     * Check if username exists.
     */
    boolean existsByUsername(String username);

    /**
     * Check if email exists.
     */
    boolean existsByEmail(String email);

    /**
     * Count users by role.
     */
    long countByRole(String role);

    /**
     * Count active users.
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.isActive = true")
    long countActive();

    /**
     * Find all super admins.
     */
    @Query("SELECT u FROM User u WHERE u.role = 'SUPER_ADMIN' AND u.isActive = true")
    List<User> findActiveSuperAdmins();
}
