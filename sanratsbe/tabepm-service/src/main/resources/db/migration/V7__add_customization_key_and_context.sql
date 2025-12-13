-- V7__add_customization_key_and_context.sql
-- Adds customization_key to tenants and context_template to extension_points

-- ============================================================================
-- 1. Add customization_key column to tenants
-- ============================================================================

-- Add the column (nullable first for existing data)
ALTER TABLE tabepm.tenants 
ADD COLUMN IF NOT EXISTS customization_key VARCHAR(100);

-- Update existing tenants with default customization keys
UPDATE tabepm.tenants SET customization_key = 'techcorp-v2' WHERE tenant_id = 'tenant_001' AND customization_key IS NULL;
UPDATE tabepm.tenants SET customization_key = 'healthcare-v1' WHERE tenant_id = 'tenant_002' AND customization_key IS NULL;
UPDATE tabepm.tenants SET customization_key = 'manufacturing-v1' WHERE tenant_id = 'tenant_003' AND customization_key IS NULL;

-- For any other tenants that might exist, generate a default key
UPDATE tabepm.tenants 
SET customization_key = tenant_id || '-default-v1' 
WHERE customization_key IS NULL;

-- Make it NOT NULL after populating
ALTER TABLE tabepm.tenants ALTER COLUMN customization_key SET NOT NULL;

-- Add unique constraint
ALTER TABLE tabepm.tenants 
ADD CONSTRAINT uk_tenants_customization_key UNIQUE (customization_key);

-- Create index for fast lookup by customization key
CREATE INDEX IF NOT EXISTS idx_tenants_customization_key 
ON tabepm.tenants(customization_key);

-- Add comment explaining the column
COMMENT ON COLUMN tabepm.tenants.customization_key IS 
'Unique key identifying the tenant''s customization set. Used for session-based caching and can be versioned (e.g., techcorp-v1, techcorp-v2).';

-- ============================================================================
-- 2. Add context_template column to extension_points
-- ============================================================================

-- Add context_template column with default value
ALTER TABLE tabepm.extension_points
ADD COLUMN IF NOT EXISTS context_template JSONB DEFAULT '{
    "requiredFields": ["tenantId", "userId", "requestId"],
    "optionalFields": ["previousResults", "headers", "correlationId"],
    "payloadType": "object"
}'::jsonb;

-- Add comment explaining the column
COMMENT ON COLUMN tabepm.extension_points.context_template IS 
'JSON template defining required and optional context fields for this extension point. Used by SDK to validate context before calling customizations.';

-- ============================================================================
-- 3. Update extension_points with specific context templates
-- ============================================================================

-- Employee validation - needs employee data in payload
UPDATE tabepm.extension_points 
SET context_template = '{
    "requiredFields": ["tenantId", "userId", "requestId"],
    "optionalFields": ["previousResults", "headers"],
    "payloadType": "CreateEmployeeRequest",
    "payloadSchema": {
        "type": "object",
        "properties": {
            "firstName": {"type": "string"},
            "lastName": {"type": "string"},
            "email": {"type": "string"}
        }
    }
}'::jsonb
WHERE extension_point_key = 'employee.validation.rules';

-- Employee onboarding - needs saved employee in payload
UPDATE tabepm.extension_points 
SET context_template = '{
    "requiredFields": ["tenantId", "userId", "requestId"],
    "optionalFields": ["previousResults", "headers"],
    "payloadType": "Employee",
    "payloadSchema": {
        "type": "object",
        "properties": {
            "id": {"type": "string"},
            "firstName": {"type": "string"},
            "lastName": {"type": "string"},
            "email": {"type": "string"},
            "status": {"type": "string"}
        }
    }
}'::jsonb
WHERE extension_point_key = 'employee.onboarding.workflow';

-- Leave balance calculation - needs employee ID and leave type
UPDATE tabepm.extension_points 
SET context_template = '{
    "requiredFields": ["tenantId", "userId", "requestId"],
    "optionalFields": ["previousResults"],
    "payloadType": "LeaveBalanceRequest",
    "payloadSchema": {
        "type": "object",
        "properties": {
            "employeeId": {"type": "string"},
            "leaveType": {"type": "string"},
            "year": {"type": "integer"}
        }
    }
}'::jsonb
WHERE extension_point_key = 'leave.balance.calculation';

-- Leave approval workflow - needs leave request in payload
UPDATE tabepm.extension_points 
SET context_template = '{
    "requiredFields": ["tenantId", "userId", "requestId"],
    "optionalFields": ["previousResults"],
    "payloadType": "LeaveApprovalRequest",
    "payloadSchema": {
        "type": "object",
        "properties": {
            "leaveRequestId": {"type": "string"},
            "employeeId": {"type": "string"},
            "approverAction": {"type": "string"},
            "comments": {"type": "string"}
        }
    }
}'::jsonb
WHERE extension_point_key = 'leave.approval.workflow';

-- ============================================================================
-- End of V7 migration
-- ============================================================================