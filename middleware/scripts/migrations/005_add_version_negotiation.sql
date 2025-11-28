-- Migration: Add version negotiation support
-- Description: Adds tenant version configuration, version usage tracking, and backend versioning

-- Create tenant_version_configs table
CREATE TABLE IF NOT EXISTS tenant_version_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL UNIQUE REFERENCES tenants(id) ON DELETE CASCADE,
    preferred_api_version VARCHAR(20) DEFAULT 'v1',
    fallback_api_version VARCHAR(20) DEFAULT 'v1',
    enabled_features JSONB DEFAULT '[]'::jsonb,
    rollout_percentage INTEGER DEFAULT 100 CHECK (rollout_percentage >= 0 AND rollout_percentage <= 100),
    migration_status VARCHAR(50) DEFAULT 'stable',
    migration_started_at TIMESTAMP,
    migration_completed_at TIMESTAMP,
    metadata JSONB DEFAULT '{}'::jsonb,
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    deleted_at TIMESTAMP
);

CREATE INDEX idx_tenant_version_configs_tenant_id ON tenant_version_configs(tenant_id);
CREATE INDEX idx_tenant_version_configs_deleted_at ON tenant_version_configs(deleted_at);

-- Create version_usage_stats table
CREATE TABLE IF NOT EXISTS version_usage_stats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    api_version VARCHAR(20) NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    request_count BIGINT DEFAULT 0,
    error_count BIGINT DEFAULT 0,
    last_used_at TIMESTAMP DEFAULT NOW(),
    date DATE NOT NULL,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    deleted_at TIMESTAMP
);

CREATE INDEX idx_version_usage_stats_tenant_id ON version_usage_stats(tenant_id);
CREATE INDEX idx_version_usage_stats_api_version ON version_usage_stats(api_version);
CREATE INDEX idx_version_usage_stats_service_name ON version_usage_stats(service_name);
CREATE INDEX idx_version_usage_stats_date ON version_usage_stats(date);
CREATE INDEX idx_version_usage_stats_deleted_at ON version_usage_stats(deleted_at);

-- Add unique constraint for daily aggregation
CREATE UNIQUE INDEX idx_version_usage_unique ON version_usage_stats(tenant_id, api_version, service_name, date)
WHERE deleted_at IS NULL;

-- Add supported_versions and features to backends table
ALTER TABLE backends ADD COLUMN IF NOT EXISTS supported_versions JSONB DEFAULT '["v1"]'::jsonb;
ALTER TABLE backends ADD COLUMN IF NOT EXISTS features JSONB DEFAULT '[]'::jsonb;
ALTER TABLE backends ADD COLUMN IF NOT EXISTS metadata JSONB DEFAULT '{}'::jsonb;

CREATE INDEX idx_backends_supported_versions ON backends USING GIN (supported_versions);
CREATE INDEX idx_backends_features ON backends USING GIN (features);

-- Create function to update updated_at timestamp
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Add triggers for updated_at
DROP TRIGGER IF EXISTS update_tenant_version_configs_updated_at ON tenant_version_configs;
CREATE TRIGGER update_tenant_version_configs_updated_at
    BEFORE UPDATE ON tenant_version_configs
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

DROP TRIGGER IF EXISTS update_version_usage_stats_updated_at ON version_usage_stats;
CREATE TRIGGER update_version_usage_stats_updated_at
    BEFORE UPDATE ON version_usage_stats
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Insert sample data for testing
INSERT INTO tenant_version_configs (tenant_id, preferred_api_version, fallback_api_version, enabled_features, rollout_percentage)
SELECT 
    id,
    'v1',
    'v1',
    '["pagination", "filtering"]'::jsonb,
    100
FROM tenants
ON CONFLICT (tenant_id) DO NOTHING;

COMMENT ON TABLE tenant_version_configs IS 'Stores per-tenant API version preferences and migration settings';
COMMENT ON TABLE version_usage_stats IS 'Tracks API version usage statistics for analytics and migration planning';
COMMENT ON COLUMN backends.supported_versions IS 'Array of API versions this backend supports (e.g., ["v1", "v2"])';
COMMENT ON COLUMN backends.features IS 'Array of features this backend supports (e.g., ["pagination", "filtering"])';
