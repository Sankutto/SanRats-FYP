package com.sanrats.common.multitenancy;

import org.springframework.stereotype.Component;

/**
 * Utility class to resolve schema names from tenant IDs.
 */
@Component
public class TenantSchemaResolver {

    /**
     * Resolve schema name from tenant ID.
     * In our design, schema name equals tenant ID.
     * 
     * @param tenantId The tenant identifier (e.g., "tenant_001")
     * @return The schema name (e.g., "tenant_001")
     */
    public String resolveSchema(String tenantId) {
        if (tenantId == null || tenantId.trim().isEmpty()) {
            return "public";
        }
        return tenantId;
    }

    /**
     * Get the current tenant's schema name.
     * 
     * @return The current schema name or "public" if no tenant context
     */
    public String getCurrentSchema() {
        return resolveSchema(TenantContext.getTenantId());
    }

    /**
     * Check if a schema name is valid tenant schema.
     * 
     * @param schemaName The schema name to validate
     * @return true if valid tenant schema format
     */
    public boolean isValidTenantSchema(String schemaName) {
        if (schemaName == null || schemaName.trim().isEmpty()) {
            return false;
        }
        // Valid format: tenant_XXX where XXX is a number
        return schemaName.matches("tenant_\\d+");
    }
}