-- Migration: 001_add_backend_versioning
-- Description: Add version-aware fields to backends table
-- Date: 2025-11-20

-- Add new columns to backends table
ALTER TABLE backends 
ADD COLUMN IF NOT EXISTS service_version VARCHAR(50),
ADD COLUMN IF NOT EXISTS api_version VARCHAR(50),
ADD COLUMN IF NOT EXISTS schema_id VARCHAR(255),
ADD COLUMN IF NOT EXISTS compatible_api_versions TEXT[],
ADD COLUMN IF NOT EXISTS supported_features TEXT[],
ADD COLUMN IF NOT EXISTS breaking_changes TEXT[];

-- Create indexes for version fields
CREATE INDEX IF NOT EXISTS idx_backends_service_version ON backends(service_version);
CREATE INDEX IF NOT EXISTS idx_backends_api_version ON backends(api_version);
CREATE INDEX IF NOT EXISTS idx_backends_schema_id ON backends(schema_id);

-- Add comments for documentation
COMMENT ON COLUMN backends.service_version IS 'Semantic version of the backend service (e.g., 2.0.0)';
COMMENT ON COLUMN backends.api_version IS 'API version identifier (e.g., v2)';
COMMENT ON COLUMN backends.schema_id IS 'Foreign key to schema_versions table';
COMMENT ON COLUMN backends.compatible_api_versions IS 'Array of compatible API versions (e.g., [v2, v2.0, v2.0.0])';
COMMENT ON COLUMN backends.supported_features IS 'Array of supported features (e.g., [pagination, filtering])';
COMMENT ON COLUMN backends.breaking_changes IS 'Array of breaking change identifiers from previous version';
