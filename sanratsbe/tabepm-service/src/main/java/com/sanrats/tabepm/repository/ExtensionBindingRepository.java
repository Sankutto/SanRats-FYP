package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.ExtensionBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for ExtensionBinding entity operations.
 * This is the most performance-critical repository as it's used
 * for runtime resolution queries.
 */
@Repository
public interface ExtensionBindingRepository extends JpaRepository<ExtensionBinding, Integer> {

       /**
        * Find binding for a specific tenant and extension point.
        * This is the core resolution query.
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization c " +
                     "WHERE b.tenant.tenantId = :tenantId " +
                     "AND b.extensionPointKey = :extensionPointKey " +
                     "AND b.isActive = true " +
                     "AND c.status = 'ACTIVE'")
       Optional<ExtensionBinding> findActiveBinding(String tenantId, String extensionPointKey);

       /**
        * Find all bindings for a tenant.
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization " +
                     "WHERE b.tenant.tenantId = :tenantId")
       List<ExtensionBinding> findByTenantId(String tenantId);

       /**
        * Find all active bindings for a tenant.
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization c " +
                     "WHERE b.tenant.tenantId = :tenantId " +
                     "AND b.isActive = true " +
                     "AND c.status = 'ACTIVE'")
       List<ExtensionBinding> findActiveByTenantId(String tenantId);

       /**
        * Find all bindings for an extension point.
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization " +
                     "JOIN FETCH b.tenant " +
                     "WHERE b.extensionPointKey = :extensionPointKey")
       List<ExtensionBinding> findByExtensionPointKey(String extensionPointKey);

       /**
        * Find all bindings for a customization.
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.tenant " +
                     "WHERE b.customization.customizationId = :customizationId")
       List<ExtensionBinding> findByCustomizationId(String customizationId);

       /**
        * Find all active bindings (for cache sync).
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization c " +
                     "JOIN FETCH b.tenant t " +
                     "WHERE b.isActive = true " +
                     "AND c.status = 'ACTIVE' " +
                     "AND t.status = 'ACTIVE'")
       List<ExtensionBinding> findAllActiveBindings();

       /**
        * Check if binding exists for tenant and extension point.
        */
       boolean existsByTenantTenantIdAndExtensionPointKey(String tenantId, String extensionPointKey);

       /**
        * Check if binding exists for tenant, extension point, and customization.
        */
       @Query("SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END FROM ExtensionBinding b " +
                     "WHERE b.tenant.tenantId = :tenantId " +
                     "AND b.extensionPointKey = :extensionPointKey " +
                     "AND b.customization.customizationId = :customizationId")
       boolean existsBinding(String tenantId, String extensionPointKey, String customizationId);

       /**
        * Count bindings by tenant.
        */
       long countByTenantTenantId(String tenantId);

       /**
        * Count active bindings.
        */
       @Query("SELECT COUNT(b) FROM ExtensionBinding b WHERE b.isActive = true")
       long countActive();

       /**
        * Delete all bindings for a tenant.
        */
       void deleteByTenantTenantId(String tenantId);

       /**
        * Find binding by tenant and extension point (regardless of active status).
        */
       Optional<ExtensionBinding> findByTenantTenantIdAndExtensionPointKey(String tenantId, String extensionPointKey);

       /**
        * Find all bindings for a tenant with specific customization IDs.
        * Used by middleware for bulk access validation.
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization c " +
                     "JOIN FETCH b.tenant t " +
                     "WHERE b.tenant.tenantId = :tenantId " +
                     "AND b.customization.customizationId IN :customizationIds")
       List<ExtensionBinding> findByTenantIdAndCustomizationIds(String tenantId, List<String> customizationIds);

       /**
        * Find all active bindings for a tenant with specific customization IDs.
        * Used by middleware for bulk access validation (active only).
        */
       @Query("SELECT b FROM ExtensionBinding b " +
                     "JOIN FETCH b.customization c " +
                     "JOIN FETCH b.tenant t " +
                     "WHERE b.tenant.tenantId = :tenantId " +
                     "AND b.customization.customizationId IN :customizationIds " +
                     "AND b.isActive = true " +
                     "AND c.status = 'ACTIVE' " +
                     "AND t.status = 'ACTIVE'")
       List<ExtensionBinding> findActiveByTenantIdAndCustomizationIds(String tenantId, List<String> customizationIds);
}
