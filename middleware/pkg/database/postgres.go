package database

import (
	"fmt"
	"time"

	"sanrats-middleware/internal/config"

	"gorm.io/driver/postgres"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"
)

func NewPostgresConnection(cfg config.DatabaseConfig) (*gorm.DB, error) {
	dsn := fmt.Sprintf(
		"host=%s port=%d user=%s password=%s dbname=%s sslmode=%s",
		cfg.Host, cfg.Port, cfg.User, cfg.Password, cfg.DBName, cfg.SSLMode,
	)

	db, err := gorm.Open(postgres.Open(dsn), &gorm.Config{
		Logger: logger.Default.LogMode(logger.Info),
		NowFunc: func() time.Time {
			return time.Now().UTC()
		},
	})

	if err != nil {
		return nil, fmt.Errorf("failed to connect to database: %w", err)
	}

	sqlDB, err := db.DB()
	if err != nil {
		return nil, fmt.Errorf("failed to get database instance: %w", err)
	}

	// Connection pool settings
	sqlDB.SetMaxOpenConns(cfg.MaxOpenConns)
	sqlDB.SetMaxIdleConns(cfg.MaxIdleConns)
	sqlDB.SetConnMaxLifetime(cfg.ConnMaxLifetime * time.Second)

	// Test connection
	if err := sqlDB.Ping(); err != nil {
		return nil, fmt.Errorf("failed to ping database: %w", err)
	}

	return db, nil
}

func RunMigrations(db *gorm.DB) error {
	// Check if migrations have been run by checking for tenant_configs table
	var exists bool
	err := db.Raw("SELECT EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'tenant_configs')").Scan(&exists).Error
	if err != nil {
		return fmt.Errorf("failed to check if migrations exist: %w", err)
	}

	// If tables don't exist, run the initial schema migration
	if !exists {
		fmt.Println("Running initial database schema migration...")
		migrationSQL := `
-- ============================================================================
-- Initial Schema Migration
-- Creates all core tables with correct schema matching Go models
-- ============================================================================

BEGIN;

-- ============================================================================
-- TENANT CONFIGS TABLE
-- Core tenant configuration with all features
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenant_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) UNIQUE NOT NULL,
    tenant_name VARCHAR(255) NOT NULL,
    tier VARCHAR(50) NOT NULL DEFAULT 'basic',
    status VARCHAR(50) NOT NULL DEFAULT 'active',
    allowed_routes JSONB DEFAULT '[]'::jsonb,
    blocked_routes JSONB DEFAULT '[]'::jsonb,
    route_patterns JSONB DEFAULT '[]'::jsonb,
    enabled_extensions JSONB DEFAULT '[]'::jsonb,
    customization_config JSONB DEFAULT '{}'::jsonb,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_tenant_configs_tenant_id ON tenant_configs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_tenant_configs_status ON tenant_configs(status);
CREATE INDEX IF NOT EXISTS idx_tenant_configs_tier ON tenant_configs(tier);

-- ============================================================================
-- POLICY TEMPLATES TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) UNIQUE NOT NULL,
    category VARCHAR(100) NOT NULL,
    description TEXT,
    template_content TEXT NOT NULL,
    policy_scope VARCHAR(50) DEFAULT 'TENANT',
    parameter_schema JSONB DEFAULT '{}'::jsonb,
    example_parameters JSONB DEFAULT '{}'::jsonb,
    version VARCHAR(50) DEFAULT 'v1.0.0',
    is_system_defined BOOLEAN DEFAULT false,
    is_active BOOLEAN DEFAULT true,
    tags TEXT[],
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_templates_category ON policy_templates(category);
CREATE INDEX IF NOT EXISTS idx_policy_templates_is_active ON policy_templates(is_active);

-- ============================================================================
-- TENANT POLICY BINDINGS TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenant_policy_bindings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    template_id UUID NOT NULL REFERENCES policy_templates(id) ON DELETE CASCADE,
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    parameters JSONB DEFAULT '{}'::jsonb,
    enabled BOOLEAN DEFAULT true,
    priority INTEGER DEFAULT 100,
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    rollout_percentage INTEGER DEFAULT 100,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_tenant_policy_bindings_tenant_id ON tenant_policy_bindings(tenant_id);
CREATE INDEX IF NOT EXISTS idx_tenant_policy_bindings_template_id ON tenant_policy_bindings(template_id);

-- ============================================================================
-- POLICY GENERATION LOGS TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_generation_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    binding_id UUID REFERENCES tenant_policy_bindings(id) ON DELETE CASCADE,
    tenant_id VARCHAR(255) NOT NULL,
    template_id UUID REFERENCES policy_templates(id) ON DELETE SET NULL,
    template_name VARCHAR(255),
    status VARCHAR(50) NOT NULL,
    generated_policy TEXT,
    parameters_used JSONB,
    error_message TEXT,
    generation_time_ms INTEGER,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_generation_logs_binding_id ON policy_generation_logs(binding_id);
CREATE INDEX IF NOT EXISTS idx_policy_generation_logs_tenant_id ON policy_generation_logs(tenant_id);

-- ============================================================================
-- ENDPOINT VERSION REQUIREMENTS TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS endpoint_version_requirements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    min_backend_version VARCHAR(50),
    max_backend_version VARCHAR(50),
    recommended_version VARCHAR(50),
    deprecation_date TIMESTAMP,
    is_deprecated BOOLEAN DEFAULT false,
    breaking_changes JSONB DEFAULT '[]'::jsonb,
    migration_guide TEXT,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    UNIQUE(endpoint_pattern, method)
);

CREATE INDEX IF NOT EXISTS idx_endpoint_version_requirements_pattern ON endpoint_version_requirements(endpoint_pattern);

-- ============================================================================
-- TENANT ROUTE POLICIES TABLE
-- ============================================================================
CREATE TABLE IF NOT EXISTS tenant_route_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    route_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    allowed BOOLEAN DEFAULT true,
    require_auth BOOLEAN DEFAULT true,
    allowed_roles JSONB DEFAULT '[]'::jsonb,
    custom_rate_limit INTEGER,
    description TEXT,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_tenant_route_policies_tenant_id ON tenant_route_policies(tenant_id);

-- ============================================================================
-- POLICY VERSIONS TABLE
-- For versioned OPA policies with approval workflow
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_versions (
    id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    version VARCHAR(255) NOT NULL,
    rego_content TEXT NOT NULL,
    author VARCHAR(255) NOT NULL,
    changelog TEXT,
    approval_status VARCHAR(20) DEFAULT 'draft',
    approved_by VARCHAR(255),
    approved_at TIMESTAMP,
    rejected_by VARCHAR(255),
    rejected_at TIMESTAMP,
    rejection_reason TEXT,
    is_active BOOLEAN DEFAULT false,
    is_shadow BOOLEAN DEFAULT false,
    rollout_percentage INTEGER DEFAULT 0,
    evaluation_count BIGINT DEFAULT 0,
    decision_divergence DOUBLE PRECISION DEFAULT 0,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    activated_at TIMESTAMP,
    deactivated_at TIMESTAMP,
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_version_name ON policy_versions(name, version);
CREATE INDEX IF NOT EXISTS idx_policy_version_approval_status ON policy_versions(approval_status);
CREATE INDEX IF NOT EXISTS idx_policy_version_is_active ON policy_versions(is_active);

-- ============================================================================
-- POLICY VIOLATIONS TABLE
-- For tracking policy violations
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_violations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(255) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    user_id VARCHAR(255),
    violation_reason TEXT,
    request_payload JSONB,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_violations_tenant_id ON policy_violations(tenant_id);
CREATE INDEX IF NOT EXISTS idx_policy_violations_policy_name ON policy_violations(policy_name);

-- ============================================================================
-- POLICY BINDINGS TABLE
-- For binding policies to endpoints
-- ============================================================================
CREATE TABLE IF NOT EXISTS policy_bindings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    endpoint_pattern VARCHAR(500) NOT NULL,
    method VARCHAR(10) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    enabled BOOLEAN DEFAULT true,
    priority INTEGER DEFAULT 100,
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_policy_bindings_endpoint ON policy_bindings(endpoint_pattern);
CREATE INDEX IF NOT EXISTS idx_policy_bindings_policy_name ON policy_bindings(policy_name);

-- ============================================================================
-- Insert Sample Data
-- ============================================================================
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, created_by, updated_by)
VALUES 
    ('techcorp', 'TechCorp', 'enterprise', 'active', 'system', 'system'),
    ('healthco', 'HealthCo', 'basic', 'active', 'system', 'system')
ON CONFLICT (tenant_id) DO NOTHING;

INSERT INTO policy_templates (name, category, description, template_content, is_system_defined, is_active, tags, created_by, updated_by)
VALUES 
    ('rate_limiting', 'SECURITY', 'Rate limiting policy for API endpoints', 
     'package policy.rate_limiting\ndefault allow = true\nrate_limit_exceeded { input.request_count > {{MAX_REQUESTS_PER_MINUTE}} }', 
     true, true, ARRAY['security', 'rate-limit']::TEXT[], 'system', 'system'),
    ('auth_required', 'SECURITY', 'Authentication required policy', 
     'package policy.auth_required\ndefault allow = false\nallow { input.user.authenticated == true }', 
     true, true, ARRAY['security', 'auth']::TEXT[], 'system', 'system'),
    ('role_based_access', 'ACCESS_CONTROL', 'Role-based access control policy', 
     'package policy.rbac\ndefault allow = false\nallow { some role; input.user.roles[_] == "{{REQUIRED_ROLE}}" }', 
     true, true, ARRAY['security', 'rbac', 'authorization']::TEXT[], 'system', 'system')
ON CONFLICT (name) DO NOTHING;

COMMIT;
`
		if err := db.Exec(migrationSQL).Error; err != nil {
			return fmt.Errorf("failed to run initial schema migration: %w", err)
		}
		fmt.Println("✓ Initial schema migration completed successfully")
	} else {
		fmt.Println("Database tables already exist, skipping migration")
	}

	// Idempotent: ensures the customization-binding tables exist regardless of when
	// the deployment was first bootstrapped. The handler at /api/cache/refresh and
	// the customization validator both depend on these two tables.
	bindingSchemaSQL := `
BEGIN;

CREATE TABLE IF NOT EXISTS customizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customization_id VARCHAR(255) UNIQUE NOT NULL,
    tenant_id VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    type VARCHAR(100),
    status VARCHAR(50) DEFAULT 'Pending',
    config JSONB DEFAULT '{}'::jsonb,
    version VARCHAR(50),
    created_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    updated_at TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'UTC'),
    approved_at TIMESTAMP,
    approved_by VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_customizations_tenant_id ON customizations(tenant_id);
CREATE INDEX IF NOT EXISTS idx_customizations_status ON customizations(status);

CREATE TABLE IF NOT EXISTS customization_version_bindings (
    id SERIAL PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    customization_id VARCHAR(255) NOT NULL,
    expected_version VARCHAR(50) NOT NULL,
    binding_source VARCHAR(50) NOT NULL,
    confidence DECIMAL(5,2) DEFAULT 1.0,
    is_active BOOLEAN DEFAULT TRUE,
    expires_at TIMESTAMP,
    last_verified TIMESTAMP,
    verification_data JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP,
    UNIQUE(tenant_id, customization_id)
);

CREATE INDEX IF NOT EXISTS idx_cvb_tenant_customization ON customization_version_bindings(tenant_id, customization_id);
CREATE INDEX IF NOT EXISTS idx_cvb_is_active ON customization_version_bindings(is_active);
CREATE INDEX IF NOT EXISTS idx_cvb_deleted_at ON customization_version_bindings(deleted_at);

INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, created_by, updated_by)
VALUES ('manufacturing', 'Manufacturing', 'enterprise', 'active', 'system', 'system')
ON CONFLICT (tenant_id) DO NOTHING;

INSERT INTO customizations (customization_id, tenant_id, name, description, type, status, version)
VALUES
    ('TC-001', 'techcorp', 'TechCorp SSO Integration', 'Enterprise SSO via SAML', 'Integration', 'Approved', '1.0.0'),
    ('HC-001', 'healthco', 'HIPAA Audit Logger', 'Custom audit logging for HIPAA compliance', 'Security', 'Approved', '1.0.0'),
    ('MFG-001', 'manufacturing', 'Shift-Based Attendance', 'Three-shift rotational attendance rules', 'Business Logic', 'Approved', '1.0.0')
ON CONFLICT (customization_id) DO NOTHING;

INSERT INTO customization_version_bindings (tenant_id, customization_id, expected_version, binding_source, confidence, is_active, last_verified)
VALUES
    ('techcorp', 'TC-001', '1.0.0', 'manual', 1.0, TRUE, NOW()),
    ('healthco', 'HC-001', '1.0.0', 'manual', 1.0, TRUE, NOW()),
    ('manufacturing', 'MFG-001', '1.0.0', 'manual', 1.0, TRUE, NOW())
ON CONFLICT (tenant_id, customization_id) DO NOTHING;

COMMIT;
`
	if err := db.Exec(bindingSchemaSQL).Error; err != nil {
		return fmt.Errorf("failed to ensure customization binding schema: %w", err)
	}
	fmt.Println("✓ Customization binding schema ensured")

	return nil
}
