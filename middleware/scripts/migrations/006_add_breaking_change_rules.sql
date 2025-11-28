-- Migration: Add breaking change rules and violations tables
-- Version: 006
-- Description: Policy-driven breaking change detection

-- Create breaking_change_rules table
CREATE TABLE IF NOT EXISTS breaking_change_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID REFERENCES tenants(id) ON DELETE CASCADE,
    rule_name VARCHAR(255) NOT NULL,
    rule_type VARCHAR(50) NOT NULL,
    description TEXT,
    severity VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    
    -- Policy definition
    policy_content TEXT,
    policy_query VARCHAR(255),
    
    -- Configuration
    rule_config JSONB DEFAULT '{}',
    
    -- Scope
    service_pattern VARCHAR(255),
    path_pattern VARCHAR(500),
    
    -- Metadata
    is_active BOOLEAN DEFAULT true,
    priority INTEGER DEFAULT 100,
    enforced_from TIMESTAMP,
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP
);

-- Create rule_violations table
CREATE TABLE IF NOT EXISTS rule_violations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_id UUID NOT NULL REFERENCES breaking_change_rules(id) ON DELETE CASCADE,
    schema_version_id VARCHAR(255) REFERENCES schema_versions(id) ON DELETE CASCADE,
    service_name VARCHAR(255) NOT NULL,
    old_version VARCHAR(50),
    new_version VARCHAR(50) NOT NULL,
    
    -- Violation details
    violation_type VARCHAR(100) NOT NULL,
    path VARCHAR(500),
    field VARCHAR(255),
    severity VARCHAR(20) NOT NULL,
    message TEXT NOT NULL,
    details JSONB DEFAULT '{}',
    
    -- Policy evaluation
    policy_decision BOOLEAN DEFAULT false,
    policy_output JSONB DEFAULT '{}',
    
    -- Resolution
    is_resolved BOOLEAN DEFAULT false,
    resolved_by VARCHAR(255),
    resolved_at TIMESTAMP,
    resolution TEXT,
    
    -- Metadata
    detected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes
CREATE INDEX idx_rule_tenant ON breaking_change_rules(tenant_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_rule_type ON breaking_change_rules(rule_type) WHERE is_active = true;
CREATE INDEX idx_rule_active ON breaking_change_rules(is_active) WHERE deleted_at IS NULL;

CREATE INDEX idx_violation_rule ON rule_violations(rule_id);
CREATE INDEX idx_violation_schema ON rule_violations(schema_version_id);
CREATE INDEX idx_violation_service ON rule_violations(service_name);
CREATE INDEX idx_violation_resolved ON rule_violations(is_resolved);
CREATE INDEX idx_violation_detected ON rule_violations(detected_at);

-- Add trigger for updated_at
CREATE OR REPLACE FUNCTION update_breaking_change_rules_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trigger_breaking_change_rules_updated_at
    BEFORE UPDATE ON breaking_change_rules
    FOR EACH ROW
    EXECUTE FUNCTION update_breaking_change_rules_updated_at();

CREATE TRIGGER trigger_rule_violations_updated_at
    BEFORE UPDATE ON rule_violations
    FOR EACH ROW
    EXECUTE FUNCTION update_breaking_change_rules_updated_at();

-- Insert default global rules

-- Rule 1: Block endpoint removal (CRITICAL)
INSERT INTO breaking_change_rules (rule_name, rule_type, description, severity, rule_config, service_pattern, path_pattern, priority, created_by)
VALUES (
    'Block Endpoint Removal',
    'ENDPOINT',
    'Prevents removal of existing API endpoints without major version bump',
    'CRITICAL',
    '{"block_endpoint_removal": true}',
    '*',
    '*',
    10,
    'system'
);

-- Rule 2: Block new required fields in requests (CRITICAL)
INSERT INTO breaking_change_rules (rule_name, rule_type, description, severity, rule_config, service_pattern, path_pattern, priority, created_by)
VALUES (
    'Block New Required Fields',
    'FIELD',
    'Prevents adding new required fields to request schemas',
    'CRITICAL',
    '{"block_new_required_fields": true}',
    '*',
    '*',
    20,
    'system'
);

-- Rule 3: Protect response fields (HIGH)
INSERT INTO breaking_change_rules (rule_name, rule_type, description, severity, rule_config, service_pattern, path_pattern, priority, created_by)
VALUES (
    'Protect Response Fields',
    'FIELD',
    'Warns when response fields are removed',
    'HIGH',
    '{"protect_response_fields": true}',
    '*',
    '*',
    30,
    'system'
);

-- Rule 4: Block incompatible type changes (CRITICAL)
INSERT INTO breaking_change_rules (rule_name, rule_type, description, severity, rule_config, service_pattern, path_pattern, priority, created_by)
VALUES (
    'Block Type Changes',
    'TYPE_CHANGE',
    'Prevents incompatible data type changes in fields',
    'CRITICAL',
    '{}',
    '*',
    '*',
    40,
    'system'
);

-- Rule 5: Protect unauthenticated access (HIGH)
INSERT INTO breaking_change_rules (rule_name, rule_type, description, severity, rule_config, service_pattern, path_pattern, priority, created_by)
VALUES (
    'Protect Unauthenticated Access',
    'AUTHENTICATION',
    'Warns when adding authentication to previously public endpoints',
    'HIGH',
    '{"protect_unauthenticated_access": true}',
    '*',
    '*',
    50,
    'system'
);

-- Rule 6: Protect enum values (MEDIUM)
INSERT INTO breaking_change_rules (rule_name, rule_type, description, severity, rule_config, service_pattern, path_pattern, priority, created_by)
VALUES (
    'Protect Enum Values',
    'CONTRACT',
    'Warns when enum values are removed',
    'MEDIUM',
    '{"protect_enum_values": true}',
    '*',
    '*',
    60,
    'system'
);

-- Add field_dependencies and endpoint_dependencies to tenant_customizations config
COMMENT ON COLUMN tenant_customizations.config IS 'Customization configuration including field_dependencies, endpoint_dependencies, type_dependencies for breaking change detection';

-- Create view for active rules summary
CREATE OR REPLACE VIEW active_breaking_change_rules AS
SELECT 
    r.id,
    r.rule_name,
    r.rule_type,
    r.severity,
    CASE 
        WHEN r.tenant_id IS NULL THEN 'Global'
        ELSE t.name
    END as scope,
    r.service_pattern,
    r.priority,
    COUNT(v.id) as violation_count,
    COUNT(CASE WHEN v.is_resolved = false THEN 1 END) as unresolved_count
FROM breaking_change_rules r
LEFT JOIN tenants t ON r.tenant_id = t.id
LEFT JOIN rule_violations v ON v.rule_id = r.id
WHERE r.is_active = true 
  AND r.deleted_at IS NULL
  AND (r.enforced_from IS NULL OR r.enforced_from <= CURRENT_TIMESTAMP)
GROUP BY r.id, r.rule_name, r.rule_type, r.severity, r.tenant_id, t.name, r.service_pattern, r.priority
ORDER BY r.priority ASC;

-- Create view for violation dashboard
CREATE OR REPLACE VIEW violation_dashboard AS
SELECT 
    v.id,
    v.service_name,
    v.new_version,
    r.rule_name,
    v.violation_type,
    v.severity,
    v.message,
    v.is_resolved,
    v.detected_at,
    CASE 
        WHEN r.tenant_id IS NULL THEN 'Global'
        ELSE t.name
    END as rule_scope
FROM rule_violations v
JOIN breaking_change_rules r ON v.rule_id = r.id
LEFT JOIN tenants t ON r.tenant_id = t.id
ORDER BY v.detected_at DESC;
