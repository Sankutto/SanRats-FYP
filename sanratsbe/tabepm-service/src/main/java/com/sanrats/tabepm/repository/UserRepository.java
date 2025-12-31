package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    @Query("SELECT u FROM User u WHERE LOWER(u.username) = LOWER(:username) OR LOWER(u.email) = LOWER(:email)")
    Optional<User> findByUsernameOrEmail(@Param("username") String username, @Param("email") String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    List<User> findByTenantId(String tenantId);

    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.status = 'ACTIVE'")
    List<User> findActiveByTenantId(@Param("tenantId") String tenantId);

    List<User> findByRole(String role);

    List<User> findByTenantIdAndRole(String tenantId, String role);

    @Modifying
    @Query("UPDATE User u SET u.failedLoginAttempts = 0, u.accountLocked = false, u.lockExpiresAt = null WHERE u.id = :userId")
    int resetFailedAttempts(@Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE User u SET u.lastLogin = :loginTime WHERE u.id = :userId")
    int updateLastLogin(@Param("userId") UUID userId, @Param("loginTime") LocalDateTime loginTime);

    long countByTenantId(String tenantId);

    long countByRole(String role);

    /**
     * Count active users.
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.status = 'ACTIVE'")
    long countActive();
}
