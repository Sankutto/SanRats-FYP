package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.Customization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Customization entity operations.
 */
@Repository
public interface CustomizationRepository extends JpaRepository<Customization, String> {

    /**
     * Find all customizations by status.
     */
    List<Customization> findByStatus(String status);

    /**
     * Find all active customizations.
     */
    @Query("SELECT c FROM Customization c WHERE c.status = 'ACTIVE'")
    List<Customization> findAllActive();

    /**
     * Find customizations owned by a specific tenant.
     */
    @Query("SELECT c FROM Customization c WHERE c.ownerTenant.tenantId = :tenantId")
    List<Customization> findByOwnerTenantId(String tenantId);

    /**
     * Find active customizations owned by a specific tenant.
     */
    @Query("SELECT c FROM Customization c WHERE c.ownerTenant.tenantId = :tenantId AND c.status = 'ACTIVE'")
    List<Customization> findActiveByOwnerTenantId(String tenantId);

    /**
     * Find customizations that support a specific extension point.
     * Note: This uses native query because of the array column.
     */
    @Query(value = "SELECT * FROM tabepm.customizations c WHERE :extensionPointKey = ANY(c.supported_extension_points)",
           nativeQuery = true)
    List<Customization> findBySupportedExtensionPoint(String extensionPointKey);

    /**
     * Find active customizations that support a specific extension point.
     */
    @Query(value = "SELECT * FROM tabepm.customizations c " +
                   "WHERE :extensionPointKey = ANY(c.supported_extension_points) " +
                   "AND c.status = 'ACTIVE'",
           nativeQuery = true)
    List<Customization> findActiveBySupportedExtensionPoint(String extensionPointKey);

    /**
     * Check if customization exists and is active.
     */
    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Customization c " +
           "WHERE c.customizationId = :customizationId AND c.status = 'ACTIVE'")
    boolean existsAndActive(String customizationId);

    /**
     * Count customizations by status.
     */
    long countByStatus(String status);

    /**
     * Find customization by name (case-insensitive).
     */
    Optional<Customization> findByNameIgnoreCase(String name);
}
