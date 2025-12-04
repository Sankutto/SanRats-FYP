package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for AuditLog entity operations.
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /**
     * Find audit logs for a specific entity.
     */
    List<AuditLog> findByEntityTypeAndEntityIdOrderByPerformedAtDesc(String entityType, String entityId);

    /**
     * Find audit logs by entity type.
     */
    Page<AuditLog> findByEntityType(String entityType, Pageable pageable);

    /**
     * Find audit logs by action.
     */
    Page<AuditLog> findByAction(String action, Pageable pageable);

    /**
     * Find audit logs by user.
     */
    Page<AuditLog> findByPerformedBy(String performedBy, Pageable pageable);

    /**
     * Find audit logs within a time range.
     */
    @Query("SELECT a FROM AuditLog a WHERE a.performedAt BETWEEN :start AND :end ORDER BY a.performedAt DESC")
    List<AuditLog> findByTimeRange(LocalDateTime start, LocalDateTime end);

    /**
     * Find recent audit logs.
     */
    @Query("SELECT a FROM AuditLog a ORDER BY a.performedAt DESC")
    Page<AuditLog> findRecent(Pageable pageable);

    /**
     * Find audit logs for a tenant (by searching entity IDs).
     */
    @Query("SELECT a FROM AuditLog a WHERE " +
           "(a.entityType = 'TENANT' AND a.entityId = :tenantId) OR " +
           "(a.entityType = 'BINDING' AND CAST(a.newValue AS string) LIKE %:tenantId%) " +
           "ORDER BY a.performedAt DESC")
    Page<AuditLog> findByTenantId(String tenantId, Pageable pageable);

    /**
     * Count audit logs by action.
     */
    long countByAction(String action);

    /**
     * Count audit logs by entity type.
     */
    long countByEntityType(String entityType);

    /**
     * Delete audit logs older than a specific date (for cleanup).
     */
    void deleteByPerformedAtBefore(LocalDateTime before);
}
