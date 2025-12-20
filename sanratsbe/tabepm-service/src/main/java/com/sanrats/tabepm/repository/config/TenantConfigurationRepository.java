package com.sanrats.tabepm.repository.config;

import com.sanrats.tabepm.entity.config.TenantConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for managing tenant-specific configurations.
 */
@Repository
public interface TenantConfigurationRepository extends JpaRepository<TenantConfiguration, UUID> {

    /**
     * Find a specific configuration for a tenant.
     */
    Optional<TenantConfiguration> findByTenantIdAndConfigKey(String tenantId, String configKey);

    /**
     * Check if a tenant has a specific configuration override.
     */
    boolean existsByTenantIdAndConfigKey(String tenantId, String configKey);

    /**
     * Find all configurations for a tenant.
     */
    List<TenantConfiguration> findByTenantId(String tenantId);

    /**
     * Find all configurations for a tenant ordered by key.
     */
    List<TenantConfiguration> findByTenantIdOrderByConfigKey(String tenantId);

    /**
     * Find all overrides for a specific configuration key across all tenants.
     */
    List<TenantConfiguration> findByConfigKey(String configKey);

    /**
     * Delete a specific configuration override.
     */
    @Modifying
    @Query("DELETE FROM TenantConfiguration tc WHERE tc.tenantId = :tenantId AND tc.configKey = :configKey")
    int deleteByTenantIdAndConfigKey(@Param("tenantId") String tenantId, @Param("configKey") String configKey);

    /**
     * Delete all configurations for a tenant.
     */
    @Modifying
    @Query("DELETE FROM TenantConfiguration tc WHERE tc.tenantId = :tenantId")
    int deleteAllByTenantId(@Param("tenantId") String tenantId);

    /**
     * Count configurations for a tenant.
     */
    long countByTenantId(String tenantId);

    /**
     * Find configurations for a tenant that match a key pattern.
     */
    @Query("SELECT tc FROM TenantConfiguration tc WHERE tc.tenantId = :tenantId AND tc.configKey LIKE :pattern")
    List<TenantConfiguration> findByTenantIdAndConfigKeyLike(
            @Param("tenantId") String tenantId,
            @Param("pattern") String pattern);

    /**
     * Find configurations for a tenant in a specific category.
     * Uses join with ConfigurationDefault to filter by category.
     */
    @Query("SELECT tc FROM TenantConfiguration tc " +
            "JOIN tc.configurationDefault cd " +
            "WHERE tc.tenantId = :tenantId AND cd.category = :category")
    List<TenantConfiguration> findByTenantIdAndCategory(
            @Param("tenantId") String tenantId,
            @Param("category") String category);

    /**
     * Get all tenant IDs that have configuration overrides.
     */
    @Query("SELECT DISTINCT tc.tenantId FROM TenantConfiguration tc ORDER BY tc.tenantId")
    List<String> findAllTenantIds();

    /**
     * Update a configuration value.
     */
    @Modifying
    @Query("UPDATE TenantConfiguration tc SET tc.configValue = :value, tc.updatedBy = :updatedBy " +
            "WHERE tc.tenantId = :tenantId AND tc.configKey = :configKey")
    int updateConfigValue(
            @Param("tenantId") String tenantId,
            @Param("configKey") String configKey,
            @Param("value") String value,
            @Param("updatedBy") String updatedBy);
}