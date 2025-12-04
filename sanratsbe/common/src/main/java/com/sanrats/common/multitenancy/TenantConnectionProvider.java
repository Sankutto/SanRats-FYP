package com.sanrats.common.multitenancy;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Hibernate multi-tenant connection provider using SCHEMA strategy.
 * 
 * This class provides database connections to Hibernate and sets the
 * appropriate PostgreSQL schema (search_path) based on the current tenant.
 * 
 * Flow:
 * 1. Hibernate needs a connection
 * 2. Calls getConnection(tenantId) with the ID from TenantIdentifierResolver
 * 3. We get a connection from the pool
 * 4. We set the search_path to the tenant's schema
 * 5. Return the connection for Hibernate to use
 * 6. When done, releaseConnection() resets the search_path
 */
@Slf4j
@Component
public class TenantConnectionProvider implements MultiTenantConnectionProvider<String> {

    private final DataSource dataSource;
    private final TenantSchemaResolver schemaResolver;

    @Autowired
    public TenantConnectionProvider(DataSource dataSource, TenantSchemaResolver schemaResolver) {
        this.dataSource = dataSource;
        this.schemaResolver = schemaResolver;
    }

    /**
     * Get a connection for a specific tenant.
     * Sets the PostgreSQL search_path to the tenant's schema.
     * 
     * @param tenantIdentifier The tenant ID (e.g., "tenant_001")
     * @return A connection with search_path set to the tenant's schema
     */
    @Override
    public Connection getConnection(String tenantIdentifier) throws SQLException {
        Connection connection = dataSource.getConnection();
        
        String schema = schemaResolver.resolveSchema(tenantIdentifier);
        log.debug("Getting connection for tenant: {} -> schema: {}", tenantIdentifier, schema);
        
        // Set PostgreSQL search_path to the tenant's schema
        // This makes all unqualified table references go to this schema
        connection.createStatement().execute("SET search_path TO " + schema);
        
        return connection;
    }

    /**
     * Release a tenant-specific connection back to the pool.
     * Resets the search_path to public schema before returning.
     * 
     * @param tenantIdentifier The tenant ID
     * @param connection The connection to release
     */
    @Override
    public void releaseConnection(String tenantIdentifier, Connection connection) throws SQLException {
        log.debug("Releasing connection for tenant: {}", tenantIdentifier);
        
        // Reset to public schema before returning to pool
        // This ensures connections are clean for the next user
        connection.createStatement().execute("SET search_path TO public");
        
        connection.close();
    }

    /**
     * Get a connection without any tenant context.
     * Used for schema management operations.
     */
    @Override
    public Connection getAnyConnection() throws SQLException {
        log.debug("Getting any connection (no tenant context)");
        return dataSource.getConnection();
    }

    /**
     * Release a non-tenant-specific connection.
     */
    @Override
    public void releaseAnyConnection(Connection connection) throws SQLException {
        log.debug("Releasing any connection");
        connection.close();
    }

    /**
     * Whether connections can be aggressively released.
     * We return false to maintain connection state within transactions.
     */
    @Override
    public boolean supportsAggressiveRelease() {
        return false;
    }

    /**
     * Check if this provider is unwrappable to a given class.
     */
    @Override
    public boolean isUnwrappableAs(Class<?> unwrapType) {
        return false;
    }

    /**
     * Unwrap to a specific type.
     */
    @Override
    public <T> T unwrap(Class<T> unwrapType) {
        return null;
    }
}
