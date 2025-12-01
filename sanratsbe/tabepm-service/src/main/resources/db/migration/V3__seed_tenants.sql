-- ============================================================================
-- SEED TENANTS
-- ============================================================================
-- This migration seeds the 3 test tenants for the POC.
-- Each tenant represents a different industry with different customization needs.
-- ============================================================================

-- ============================================================================
-- TENANT 001: TechCorp
-- ============================================================================
-- Technology company with:
-- - GitHub username requirement for employees
-- - Unlimited PTO policy
-- - Project-based leave approval

INSERT INTO tabepm.tenants (
    tenant_id,
    tenant_name,
    industry,
    schema_name,
    status,
    plan_tier,
    config
) VALUES (
    'tenant_001',
    'TechCorp',
    'Technology',
    'tenant_001',
    'ACTIVE',
    'ENTERPRISE',
    '{
        "features": {
            "unlimitedPTO": true,
            "githubIntegration": true,
            "slackIntegration": true
        },
        "branding": {
            "primaryColor": "#4A90D9",
            "logo": "/assets/techcorp-logo.png"
        },
        "settings": {
            "timezone": "America/Los_Angeles",
            "dateFormat": "MM/DD/YYYY",
            "defaultLeaveApprover": "manager"
        }
    }'
);

-- ============================================================================
-- TENANT 002: HealthCare Inc
-- ============================================================================
-- Healthcare organization with:
-- - Medical license verification for employees
-- - Tenure-based leave accrual
-- - Multi-level approval committees

INSERT INTO tabepm.tenants (
    tenant_id,
    tenant_name,
    industry,
    schema_name,
    status,
    plan_tier,
    config
) VALUES (
    'tenant_002',
    'HealthCare Inc',
    'Healthcare',
    'tenant_002',
    'ACTIVE',
    'ENTERPRISE',
    '{
        "features": {
            "licenseVerification": true,
            "hipaaCompliance": true,
            "multiLevelApproval": true
        },
        "branding": {
            "primaryColor": "#2E8B57",
            "logo": "/assets/healthcare-logo.png"
        },
        "settings": {
            "timezone": "America/New_York",
            "dateFormat": "DD/MM/YYYY",
            "leaveAccrualRate": "monthly",
            "carryOverLimit": 10
        },
        "compliance": {
            "requiredCertifications": ["medical_license", "hipaa_training"],
            "auditRetentionDays": 2555
        }
    }'
);

-- ============================================================================
-- TENANT 003: ManufacturingCo
-- ============================================================================
-- Manufacturing company with:
-- - Safety certification requirements
-- - Shift-based leave allocation
-- - Production schedule-aware approvals

INSERT INTO tabepm.tenants (
    tenant_id,
    tenant_name,
    industry,
    schema_name,
    status,
    plan_tier,
    config
) VALUES (
    'tenant_003',
    'ManufacturingCo',
    'Manufacturing',
    'tenant_003',
    'ACTIVE',
    'STANDARD',
    '{
        "features": {
            "safetyCompliance": true,
            "shiftManagement": true,
            "productionScheduling": true
        },
        "branding": {
            "primaryColor": "#FF6B35",
            "logo": "/assets/manufacturing-logo.png"
        },
        "settings": {
            "timezone": "America/Chicago",
            "dateFormat": "YYYY-MM-DD",
            "shifts": ["Day", "Evening", "Night"],
            "productionLines": ["A", "B", "C"]
        },
        "safety": {
            "requiredCertifications": ["osha_10", "forklift", "first_aid"],
            "safetyCheckRequired": true
        }
    }'
);

-- ============================================================================
-- VERIFICATION
-- ============================================================================
-- Run this to verify tenants were created:
-- SELECT tenant_id, tenant_name, industry, status, plan_tier FROM tabepm.tenants;
