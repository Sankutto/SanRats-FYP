-- ============================================================================
-- TABEPM SCHEMA CREATION
-- ============================================================================
-- This migration creates the tabepm schema for platform-level configuration.
-- The tabepm schema stores:
--   - Tenant registry
--   - Extension point definitions
--   - Customization catalog
--   - Binding registry (tenant ↔ extension point ↔ customization)
--   - User authentication
--   - Audit logs
-- ============================================================================

-- Create the tabepm schema
CREATE SCHEMA IF NOT EXISTS tabepm;

-- ============================================================================
-- TENANTS TABLE
-- ============================================================================
-- Stores information about each tenant in the system.
-- Each tenant has their own data schema (tenant_001, tenant_002, etc.)

CREATE TABLE tabepm.tenants (
    tenant_id VARCHAR(50) PRIMARY KEY,
    tenant_name VARCHAR(255) NOT NULL,
    industry VARCHAR(100),
    schema_name VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(20) DEFAULT 'ACTIVE' NOT NULL,
    plan_tier VARCHAR(50) DEFAULT 'STANDARD',
    config JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Status must be one of these values
    CONSTRAINT chk_tenant_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED', 'PENDING'))
);

COMMENT ON TABLE tabepm.tenants IS 'Registry of all tenants in the system';
COMMENT ON COLUMN tabepm.tenants.tenant_id IS 'Unique identifier for the tenant (e.g., tenant_001)';
COMMENT ON COLUMN tabepm.tenants.schema_name IS 'PostgreSQL schema name where tenant data is stored';
COMMENT ON COLUMN tabepm.tenants.status IS 'ACTIVE, INACTIVE, SUSPENDED, or PENDING';
COMMENT ON COLUMN tabepm.tenants.plan_tier IS 'Subscription tier: BASIC, STANDARD, ENTERPRISE';
COMMENT ON COLUMN tabepm.tenants.config IS 'Tenant-specific configuration as JSON';

-- ============================================================================
-- EXTENSION POINTS TABLE
-- ============================================================================
-- Defines all available extension points in the system.
-- Extension points are predefined by the SaaS provider.

CREATE TABLE tabepm.extension_points (
    id SERIAL PRIMARY KEY,
    extension_point_key VARCHAR(100) UNIQUE NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    method_name VARCHAR(100),
    layer VARCHAR(50) NOT NULL DEFAULT 'BUSINESS_LOGIC',
    execution_mode VARCHAR(20) NOT NULL,
    description TEXT,
    input_schema JSONB,
    output_schema JSONB,
    default_timeout_ms INT DEFAULT 5000,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Execution mode must be valid
    CONSTRAINT chk_execution_mode CHECK (execution_mode IN ('BEFORE', 'AFTER', 'REPLACE')),
    -- Layer must be valid
    CONSTRAINT chk_layer CHECK (layer IN ('BUSINESS_LOGIC', 'DATABASE', 'API'))
);

COMMENT ON TABLE tabepm.extension_points IS 'Catalog of all extension points available in the platform';
COMMENT ON COLUMN tabepm.extension_points.extension_point_key IS 'Unique key for the extension point (e.g., employee.validation.rules)';
COMMENT ON COLUMN tabepm.extension_points.service_name IS 'Backend service that owns this extension point';
COMMENT ON COLUMN tabepm.extension_points.execution_mode IS 'BEFORE (pre-processing), AFTER (post-processing), or REPLACE (full override)';
COMMENT ON COLUMN tabepm.extension_points.input_schema IS 'JSON Schema for input validation';
COMMENT ON COLUMN tabepm.extension_points.output_schema IS 'JSON Schema for output validation';

-- ============================================================================
-- CUSTOMIZATIONS TABLE
-- ============================================================================
-- Catalog of all customization services that can be bound to extension points.

CREATE TABLE tabepm.customizations (
    customization_id VARCHAR(100) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    service_endpoint VARCHAR(500) NOT NULL,
    health_check_endpoint VARCHAR(500),
    supported_extension_points TEXT[] NOT NULL,
    version VARCHAR(20) DEFAULT '1.0.0',
    status VARCHAR(20) DEFAULT 'ACTIVE',
    owner_tenant_id VARCHAR(50) REFERENCES tabepm.tenants(tenant_id) ON DELETE SET NULL,
    timeout_ms INT DEFAULT 5000,
    retry_count INT DEFAULT 1,
    config JSONB DEFAULT '{}',
    ui_hints JSONB DEFAULT '{}',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Status must be valid
    CONSTRAINT chk_customization_status CHECK (status IN ('PENDING', 'ACTIVE', 'DEPRECATED', 'DISABLED'))
);

COMMENT ON TABLE tabepm.customizations IS 'Catalog of customization services that implement tenant-specific logic';
COMMENT ON COLUMN tabepm.customizations.customization_id IS 'Unique identifier for the customization';
COMMENT ON COLUMN tabepm.customizations.service_endpoint IS 'HTTP endpoint to invoke the customization';
COMMENT ON COLUMN tabepm.customizations.health_check_endpoint IS 'Endpoint to check service health';
COMMENT ON COLUMN tabepm.customizations.supported_extension_points IS 'Array of extension point keys this customization supports';
COMMENT ON COLUMN tabepm.customizations.owner_tenant_id IS 'If tenant-owned, the owning tenant; NULL if provider-owned';
COMMENT ON COLUMN tabepm.customizations.ui_hints IS 'Hints for frontend to render UI differently';

-- ============================================================================
-- EXTENSION BINDINGS TABLE
-- ============================================================================
-- Maps tenants to extension points and their customizations.
-- This is the core table that determines which customization runs for which tenant.

CREATE TABLE tabepm.extension_bindings (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(50) NOT NULL REFERENCES tabepm.tenants(tenant_id) ON DELETE CASCADE,
    extension_point_key VARCHAR(100) NOT NULL,
    customization_id VARCHAR(100) NOT NULL REFERENCES tabepm.customizations(customization_id) ON DELETE CASCADE,
    priority INT DEFAULT 0,
    is_active BOOLEAN DEFAULT TRUE,
    fallback_policy VARCHAR(50) DEFAULT 'USE_DEFAULT',
    timeout_override_ms INT,
    conditions JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- One binding per tenant per extension point
    CONSTRAINT uq_tenant_extension_point UNIQUE (tenant_id, extension_point_key),
    -- Fallback policy must be valid
    CONSTRAINT chk_fallback_policy CHECK (fallback_policy IN ('USE_DEFAULT', 'FAIL', 'RETRY', 'SKIP'))
);

COMMENT ON TABLE tabepm.extension_bindings IS 'Bindings between tenants, extension points, and customizations';
COMMENT ON COLUMN tabepm.extension_bindings.priority IS 'Priority when multiple bindings exist (higher = first)';
COMMENT ON COLUMN tabepm.extension_bindings.fallback_policy IS 'What to do if customization fails: USE_DEFAULT, FAIL, RETRY, SKIP';
COMMENT ON COLUMN tabepm.extension_bindings.conditions IS 'Optional JSON conditions for conditional binding activation';

-- ============================================================================
-- USERS TABLE
-- ============================================================================
-- User accounts for authentication and authorization.

CREATE TABLE tabepm.users (
    id SERIAL PRIMARY KEY,
    username VARCHAR(100) UNIQUE NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(50) REFERENCES tabepm.tenants(tenant_id) ON DELETE SET NULL,
    role VARCHAR(50) NOT NULL,
    is_active BOOLEAN DEFAULT TRUE,
    last_login_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Role must be valid
    CONSTRAINT chk_user_role CHECK (role IN ('SUPER_ADMIN', 'TENANT_ADMIN', 'USER'))
);

COMMENT ON TABLE tabepm.users IS 'User accounts for TABEPM administration';
COMMENT ON COLUMN tabepm.users.tenant_id IS 'Associated tenant; NULL for SUPER_ADMIN';
COMMENT ON COLUMN tabepm.users.role IS 'SUPER_ADMIN (all access), TENANT_ADMIN (own tenant), USER (read-only)';

-- ============================================================================
-- AUDIT LOG TABLE
-- ============================================================================
-- Tracks all changes to TABEPM entities for compliance and debugging.

CREATE TABLE tabepm.audit_log (
    id BIGSERIAL PRIMARY KEY,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    action VARCHAR(20) NOT NULL,
    old_value JSONB,
    new_value JSONB,
    performed_by VARCHAR(100),
    performed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ip_address VARCHAR(50),
    user_agent TEXT,
    
    -- Entity type must be valid
    CONSTRAINT chk_entity_type CHECK (entity_type IN ('TENANT', 'EXTENSION_POINT', 'CUSTOMIZATION', 'BINDING', 'USER')),
    -- Action must be valid
    CONSTRAINT chk_audit_action CHECK (action IN ('CREATE', 'UPDATE', 'DELETE', 'BIND', 'UNBIND', 'ACTIVATE', 'DEACTIVATE', 'LOGIN'))
);

COMMENT ON TABLE tabepm.audit_log IS 'Audit trail of all changes to TABEPM configuration';
COMMENT ON COLUMN tabepm.audit_log.entity_type IS 'Type of entity modified';
COMMENT ON COLUMN tabepm.audit_log.entity_id IS 'ID of the modified entity';
COMMENT ON COLUMN tabepm.audit_log.action IS 'Type of action performed';

-- ============================================================================
-- INDEXES
-- ============================================================================

-- Tenant lookups
CREATE INDEX idx_tenants_status ON tabepm.tenants(status);
CREATE INDEX idx_tenants_industry ON tabepm.tenants(industry);

-- Extension point lookups
CREATE INDEX idx_extension_points_service ON tabepm.extension_points(service_name);
CREATE INDEX idx_extension_points_active ON tabepm.extension_points(is_active);

-- Customization lookups
CREATE INDEX idx_customizations_status ON tabepm.customizations(status);
CREATE INDEX idx_customizations_owner ON tabepm.customizations(owner_tenant_id);

-- Binding lookups (most important for performance)
CREATE INDEX idx_bindings_tenant ON tabepm.extension_bindings(tenant_id);
CREATE INDEX idx_bindings_extension_point ON tabepm.extension_bindings(extension_point_key);
CREATE INDEX idx_bindings_active ON tabepm.extension_bindings(is_active);
CREATE INDEX idx_bindings_customization ON tabepm.extension_bindings(customization_id);
-- Composite index for resolution queries
CREATE INDEX idx_bindings_tenant_ep_active ON tabepm.extension_bindings(tenant_id, extension_point_key, is_active);

-- User lookups
CREATE INDEX idx_users_tenant ON tabepm.users(tenant_id);
CREATE INDEX idx_users_role ON tabepm.users(role);
CREATE INDEX idx_users_active ON tabepm.users(is_active);

-- Audit log lookups
CREATE INDEX idx_audit_entity ON tabepm.audit_log(entity_type, entity_id);
CREATE INDEX idx_audit_time ON tabepm.audit_log(performed_at);
CREATE INDEX idx_audit_user ON tabepm.audit_log(performed_by);

-- ============================================================================
-- FUNCTIONS
-- ============================================================================

-- Function to automatically update the updated_at timestamp
CREATE OR REPLACE FUNCTION tabepm.update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

-- ============================================================================
-- TRIGGERS
-- ============================================================================

-- Auto-update updated_at for tenants
CREATE TRIGGER update_tenants_updated_at
    BEFORE UPDATE ON tabepm.tenants
    FOR EACH ROW
    EXECUTE FUNCTION tabepm.update_updated_at_column();

-- Auto-update updated_at for customizations
CREATE TRIGGER update_customizations_updated_at
    BEFORE UPDATE ON tabepm.customizations
    FOR EACH ROW
    EXECUTE FUNCTION tabepm.update_updated_at_column();

-- Auto-update updated_at for bindings
CREATE TRIGGER update_bindings_updated_at
    BEFORE UPDATE ON tabepm.extension_bindings
    FOR EACH ROW
    EXECUTE FUNCTION tabepm.update_updated_at_column();

-- Auto-update updated_at for users
CREATE TRIGGER update_users_updated_at
    BEFORE UPDATE ON tabepm.users
    FOR EACH ROW
    EXECUTE FUNCTION tabepm.update_updated_at_column();

-- ============================================================================
-- VERIFICATION
-- ============================================================================
-- Run these queries to verify the schema was created correctly:
-- SELECT table_name FROM information_schema.tables WHERE table_schema = 'tabepm';
-- \dt tabepm.*
