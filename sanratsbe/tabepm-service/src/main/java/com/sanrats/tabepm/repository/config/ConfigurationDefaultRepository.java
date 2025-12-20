package com.sanrats.tabepm.repository.config;

import com.sanrats.tabepm.entity.config.ConfigurationDefault;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for managing configuration defaults.
 */
@Repository
public interface ConfigurationDefaultRepository extends JpaRepository<ConfigurationDefault, UUID> {

    /**
     * Find a configuration by its key.
     */
    Optional<ConfigurationDefault> findByConfigKey(String configKey);

    /**
     * Check if a configuration key exists.
     */
    boolean existsByConfigKey(String configKey);

    /**
     * Find all configurations in a category.
     */
    List<ConfigurationDefault> findByCategory(String category);

    /**
     * Find all configurations by category ordered by key.
     */
    List<ConfigurationDefault> findByCategoryOrderByConfigKey(String category);

    /**
     * Find all editable configurations.
     */
    List<ConfigurationDefault> findByIsEditableTrue();

    /**
     * Find all non-editable (system) configurations.
     */
    List<ConfigurationDefault> findByIsEditableFalse();

    /**
     * Get all distinct categories.
     */
    @Query("SELECT DISTINCT cd.category FROM ConfigurationDefault cd ORDER BY cd.category")
    List<String> findAllCategories();

    /**
     * Find configurations by category and editable status.
     */
    List<ConfigurationDefault> findByCategoryAndIsEditable(String category, Boolean isEditable);

    /**
     * Search configurations by key pattern.
     */
    @Query("SELECT cd FROM ConfigurationDefault cd WHERE cd.configKey LIKE %:pattern%")
    List<ConfigurationDefault> searchByKeyPattern(@Param("pattern") String pattern);

    /**
     * Find all configurations ordered by category and key.
     */
    List<ConfigurationDefault> findAllByOrderByCategoryAscConfigKeyAsc();

    /**
     * Count configurations by category.
     */
    long countByCategory(String category);
}