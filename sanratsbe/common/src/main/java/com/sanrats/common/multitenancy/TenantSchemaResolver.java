package com.sanrats.common.multitenancy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Resolves tenant IDs to PostgreSQL schema names.
 * 
 * This component:
 * 1. Maps tenant identifiers to database schema names
 * 2. Validates tenant IDs to prevent SQL injection
 * 3. Provides a list of valid tenants (for POC, hardcoded; later from DB)
 * 
 * Schema naming convention:
 * - Tenant ID "tenant_001" -> Schema "tenant_001"
 * - Default tenant -> Schema "public"
 */
@Slf4j
@Component
public class TenantSchemaResolver {

    /**
     * Valid tenant IDs for POC.
     * In production, this would be loaded from the tabepm.tenants table.
     */
    private static final Set<String> VALID_TENANTS = Set.of(
            "tenant_001",  // TechCorp
            "tenant_002",  // HealthCare Inc
            "tenant_003"   // ManufacturingCo
    );

    /**
     * Regex pattern for valid schema names.
     * Only allows alphanumeric characters and underscores.
     * Prevents SQL injection attacks.
     */
    private static final Pattern VALID_SCHEMA_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    /**
     * Default schema when no tenant is specified.
     */
    @Value("${multitenancy.default-schema:public}")
    private String defaultSchema;

    /**
     * Resolve a tenant ID to a PostgreSQL schema name.
     * 
     * @param tenantId The tenant identifier
     * @return The schema name to use
     * @throws IllegalArgumentException if the tenant ID is invalid
     */
    public String resolveSchema(String tenantId) {
        if (tenantId == null || tenantId.equals(TenantContext.DEFAULT_TENANT)) {
            log.debug("Using default schema: {}", defaultSchema);
            return defaultSchema;
        }

        // Validate schema name format to prevent SQL injection
        if (!VALID_SCHEMA_PATTERN.matcher(tenantId).matches()) {
            log.error("Invalid tenant ID format: {}", tenantId);
            throw new IllegalArgumentException("Invalid tenant ID format: " + tenantId);
        }

        // For POC, schema name matches tenant ID
        // In production, this might involve a lookup table
        String schema = tenantId;
        log.debug("Resolved tenant {} to schema {}", tenantId, schema);
        
        return schema;
    }

    /**
     * Check if a tenant ID is valid.
     * 
     * @param tenantId The tenant identifier to check
     * @return true if the tenant exists
     */
    public boolean isValidTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return false;
        }
        
        // For POC, check against hardcoded list
        // In production, query tabepm.tenants table
        boolean valid = VALID_TENANTS.contains(tenantId);
        log.debug("Tenant {} valid: {}", tenantId, valid);
        
        return valid;
    }

    /**
     * Get all valid tenant IDs.
     * 
     * @return Set of valid tenant identifiers
     */
    public Set<String> getValidTenants() {
        return VALID_TENANTS;
    }

    /**
     * Check if a schema exists in the database.
     * This would be used during tenant onboarding.
     * 
     * @param schema The schema name to check
     * @return true if the schema exists
     */
    public boolean schemaExists(String schema) {
        // For POC, assume schemas exist if tenant is valid
        // In production, query information_schema.schemata
        return isValidTenant(schema);
    }
}
