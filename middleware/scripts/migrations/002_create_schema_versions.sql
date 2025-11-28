-- Migration: 002_create_schema_versions
-- Description: Create schema_versions table for OpenAPI schema storage
-- Date: 2025-11-20

-- Create schema_versions table
CREATE TABLE IF NOT EXISTS schema_versions (
    id VARCHAR(255) PRIMARY KEY,
    service_name VARCHAR(255) NOT NULL,
    version VARCHAR(50) NOT NULL,
    api_version VARCHAR(50) NOT NULL,
    openapi_spec JSONB NOT NULL,
    schema_hash VARCHAR(64) NOT NULL,
    breaking_changes TEXT[],
    previous_version VARCHAR(50),
    registered_at TIMESTAMP NOT NULL DEFAULT NOW(),
    registered_by VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_schema_service_version UNIQUE (service_name, version)
);

-- Create indexes for efficient lookups
CREATE INDEX IF NOT EXISTS idx_schema_service_version ON schema_versions(service_name, version);
CREATE INDEX IF NOT EXISTS idx_schema_api_version ON schema_versions(api_version);
CREATE INDEX IF NOT EXISTS idx_schema_hash ON schema_versions(schema_hash);
CREATE INDEX IF NOT EXISTS idx_schema_is_active ON schema_versions(is_active);

-- Create GIN index for JSONB spec searching (optional, for advanced queries)
CREATE INDEX IF NOT EXISTS idx_schema_spec_gin ON schema_versions USING GIN (openapi_spec);

-- Add foreign key constraint from backends to schema_versions
ALTER TABLE backends 
ADD CONSTRAINT fk_backends_schema_id 
FOREIGN KEY (schema_id) 
REFERENCES schema_versions(id) 
ON DELETE SET NULL;

-- Add comments for documentation
COMMENT ON TABLE schema_versions IS 'Stores versioned OpenAPI 3.x schemas for services';
COMMENT ON COLUMN schema_versions.id IS 'UUID primary key';
COMMENT ON COLUMN schema_versions.service_name IS 'Name of the microservice (e.g., user-service)';
COMMENT ON COLUMN schema_versions.version IS 'Semantic version of the schema (e.g., 2.0.0)';
COMMENT ON COLUMN schema_versions.api_version IS 'API version identifier (e.g., v2)';
COMMENT ON COLUMN schema_versions.openapi_spec IS 'Full OpenAPI 3.x specification as JSON';
COMMENT ON COLUMN schema_versions.schema_hash IS 'SHA-256 hash of openapi_spec for deduplication';
COMMENT ON COLUMN schema_versions.breaking_changes IS 'Array of breaking change identifiers detected';
COMMENT ON COLUMN schema_versions.previous_version IS 'Link to previous schema version';
COMMENT ON COLUMN schema_versions.registered_by IS 'User or system that registered the schema';
COMMENT ON COLUMN schema_versions.is_active IS 'Whether this schema version is currently active';
