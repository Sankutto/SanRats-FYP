-- Migration: 003_create_tenant_version_configs
-- Description: Create tenant_version_configs table for tenant version preferences
-- Date: 2025-11-20

-- Create tenant_version_configs table
CREATE TABLE IF NOT EXISTS tenant_version_configs (
    id VARCHAR(255) PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL UNIQUE,
    preferred_api_version VARCHAR(50) NOT NULL,
    fallback_api_version VARCHAR(50),
    pinned_backend_version VARCHAR(50),
    enabled_features TEXT[],
    rollout_percentage INTEGER NOT NULL DEFAULT 100 CHECK (rollout_percentage >= 0 AND rollout_percentage <= 100),
    migration_status VARCHAR(50) NOT NULL DEFAULT 'NOT_STARTED',
    migrated_at TIMESTAMP,
    migration_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Create indexes for efficient lookups
CREATE INDEX IF NOT EXISTS idx_tenant_version_config_tenant_id ON tenant_version_configs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_tenant_version_preferred ON tenant_version_configs(preferred_api_version);
CREATE INDEX IF NOT EXISTS idx_tenant_version_migration_status ON tenant_version_configs(migration_status);

-- Add foreign key constraint to tenants table (if exists)
-- Uncomment if you have a tenants table:
-- ALTER TABLE tenant_version_configs 
-- ADD CONSTRAINT fk_tenant_version_config_tenant_id 
-- FOREIGN KEY (tenant_id) 
-- REFERENCES tenants(id) 
-- ON DELETE CASCADE;

-- Add check constraint for migration status enum
ALTER TABLE tenant_version_configs 
ADD CONSTRAINT chk_migration_status 
CHECK (migration_status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'FAILED', 'ROLLED_BACK'));

-- Add comments for documentation
COMMENT ON TABLE tenant_version_configs IS 'Stores version preferences and migration state for each tenant';
COMMENT ON COLUMN tenant_version_configs.id IS 'UUID primary key';
COMMENT ON COLUMN tenant_version_configs.tenant_id IS 'Foreign key to tenants table';
COMMENT ON COLUMN tenant_version_configs.preferred_api_version IS 'Tenant preferred API version (e.g., v2)';
COMMENT ON COLUMN tenant_version_configs.fallback_api_version IS 'Fallback version if preferred unavailable';
COMMENT ON COLUMN tenant_version_configs.pinned_backend_version IS 'Optional: pin to specific backend version';
COMMENT ON COLUMN tenant_version_configs.enabled_features IS 'Array of enabled features for this tenant';
COMMENT ON COLUMN tenant_version_configs.rollout_percentage IS 'Percentage of traffic to route to preferred version (0-100)';
COMMENT ON COLUMN tenant_version_configs.migration_status IS 'Current migration status';
COMMENT ON COLUMN tenant_version_configs.migrated_at IS 'Timestamp of completed migration';
COMMENT ON COLUMN tenant_version_configs.migration_notes IS 'Admin notes about migration process';
