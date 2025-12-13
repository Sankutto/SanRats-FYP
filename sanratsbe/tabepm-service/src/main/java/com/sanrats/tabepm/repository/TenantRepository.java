package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Tenant entity operations.
 */
@Repository
public interface TenantRepository extends JpaRepository<Tenant, String> {

    /**
     * Find tenant by schema name.
     */
    Optional<Tenant> findBySchemaName(String schemaName);

    /**
     * Find tenant by customization key.
     * Used during session initialization to resolve tenant from customization key.
     */
    Optional<Tenant> findByCustomizationKey(String customizationKey);

    /**
     * Check if customization key exists.
     */
    boolean existsByCustomizationKey(String customizationKey);

    /**
     * Find all active tenants.
     */
    List<Tenant> findByStatus(String status);

    /**
     * Find all active tenants.
     */
    @Query("SELECT t FROM Tenant t WHERE t.status = 'ACTIVE'")
    List<Tenant> findAllActive();

    /**
     * Find tenants by industry.
     */
    List<Tenant> findByIndustry(String industry);

    /**
     * Find tenants by plan tier.
     */
    List<Tenant> findByPlanTier(String planTier);

    /**
     * Check if tenant exists and is active.
     */
    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM Tenant t " +
            "WHERE t.tenantId = :tenantId AND t.status = 'ACTIVE'")
    boolean existsAndActive(String tenantId);

    /**
     * Count tenants by status.
     */
    long countByStatus(String status);
}