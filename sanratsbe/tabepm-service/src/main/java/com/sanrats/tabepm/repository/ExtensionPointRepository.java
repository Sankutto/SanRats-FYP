package com.sanrats.tabepm.repository;

import com.sanrats.tabepm.entity.ExtensionPoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for ExtensionPoint entity operations.
 */
@Repository
public interface ExtensionPointRepository extends JpaRepository<ExtensionPoint, Integer> {

    /**
     * Find extension point by its unique key.
     */
    Optional<ExtensionPoint> findByExtensionPointKey(String extensionPointKey);

    /**
     * Check if extension point exists by key.
     */
    boolean existsByExtensionPointKey(String extensionPointKey);

    /**
     * Find all extension points for a specific service.
     */
    List<ExtensionPoint> findByServiceName(String serviceName);

    /**
     * Find all active extension points.
     */
    List<ExtensionPoint> findByIsActiveTrue();

    /**
     * Find all active extension points for a specific service.
     */
    List<ExtensionPoint> findByServiceNameAndIsActiveTrue(String serviceName);

    /**
     * Find extension points by execution mode.
     */
    List<ExtensionPoint> findByExecutionMode(String executionMode);

    /**
     * Find extension points by layer.
     */
    List<ExtensionPoint> findByLayer(String layer);

    /**
     * Count active extension points.
     */
    @Query("SELECT COUNT(ep) FROM ExtensionPoint ep WHERE ep.isActive = true")
    long countActive();

    /**
     * Find active extension point by key.
     */
    @Query("SELECT ep FROM ExtensionPoint ep WHERE ep.extensionPointKey = :key AND ep.isActive = true")
    Optional<ExtensionPoint> findActiveByKey(String key);
}
