-- ============================================================================
-- SEED CUSTOMIZATIONS AND BINDINGS
-- ============================================================================
-- This migration seeds the customization services and creates bindings
-- between tenants and their customizations.
-- 
-- Note: The customization services must be running at these endpoints
-- for the system to work. This seed data assumes the customization
-- services will be created in Phase 6.
-- ============================================================================

-- ============================================================================
-- TECHCORP CUSTOMIZATIONS (Port 8090)
-- ============================================================================

-- TechCorp Employee Validation (requires GitHub username)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'tech-employee-validation',
    'TechCorp Employee Validator',
    'Validates that new employees have a GitHub username in their metadata',
    'http://localhost:8090/api/v1/employee/validate',
    'http://localhost:8090/actuator/health',
    ARRAY['employee.validation.rules'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    3000,
    1,
    '{"requireGithub": true}',
    '{
        "additionalFields": [
            {
                "name": "githubUsername",
                "label": "GitHub Username",
                "type": "text",
                "required": true,
                "placeholder": "e.g., john-doe",
                "helpText": "Your GitHub username is required for repository access"
            }
        ]
    }'
);

-- TechCorp Employee Onboarding
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'tech-employee-onboarding',
    'TechCorp Onboarding Workflow',
    'Creates GitHub account, assigns laptop, sends Slack invite after employee creation',
    'http://localhost:8090/api/v1/employee/onboard',
    'http://localhost:8090/actuator/health',
    ARRAY['employee.onboarding.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    5000,
    2,
    '{"createGithubAccount": true, "assignLaptop": true, "sendSlackInvite": true}',
    '{
        "showOnboardingStatus": true,
        "onboardingSteps": ["GitHub Account", "Laptop Assignment", "Slack Invite"]
    }'
);

-- TechCorp Leave Balance (Unlimited PTO)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'tech-leave-balance',
    'TechCorp Unlimited PTO',
    'Implements unlimited PTO policy - tracks usage but does not limit days',
    'http://localhost:8090/api/v1/leave/balance',
    'http://localhost:8090/actuator/health',
    ARRAY['leave.balance.calculation'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    3000,
    1,
    '{"unlimited": true, "trackUsage": true}',
    '{
        "showUnlimitedPTO": true,
        "hideBalanceCounter": true,
        "displayMessage": "Unlimited PTO - Take the time you need!"
    }'
);

-- TechCorp Leave Approval
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'tech-leave-approval',
    'TechCorp Leave Approval',
    'Checks that backup is assigned for project coverage before approving leave',
    'http://localhost:8090/api/v1/leave/approve',
    'http://localhost:8090/actuator/health',
    ARRAY['leave.approval.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_001',
    5000,
    1,
    '{"requireBackup": true}',
    '{
        "showBackupField": true,
        "backupFieldRequired": true,
        "backupFieldLabel": "Coverage Backup"
    }'
);

-- ============================================================================
-- HEALTHCARE CUSTOMIZATIONS (Port 8091)
-- ============================================================================

-- HealthCare Employee Validation (requires medical license)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'healthcare-employee-validation',
    'HealthCare License Validator',
    'Validates that medical staff have valid license numbers',
    'http://localhost:8091/api/v1/employee/validate',
    'http://localhost:8091/actuator/health',
    ARRAY['employee.validation.rules'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    3000,
    1,
    '{"requireLicense": true, "verifyLicense": false}',
    '{
        "additionalFields": [
            {
                "name": "licenseNumber",
                "label": "Medical License Number",
                "type": "text",
                "required": true,
                "pattern": "^[A-Z]{2}[0-9]{6}$",
                "helpText": "Format: XX000000 (e.g., MD123456)"
            },
            {
                "name": "specialization",
                "label": "Medical Specialization",
                "type": "select",
                "required": true,
                "options": ["General Practice", "Cardiology", "Neurology", "Pediatrics", "Surgery"]
            }
        ]
    }'
);

-- HealthCare Employee Onboarding
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'healthcare-employee-onboarding',
    'HealthCare Onboarding Workflow',
    'Schedules orientation, assigns mentor, initiates HIPAA training',
    'http://localhost:8091/api/v1/employee/onboard',
    'http://localhost:8091/actuator/health',
    ARRAY['employee.onboarding.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    5000,
    2,
    '{"scheduleOrientation": true, "assignMentor": true, "hipaaTraining": true}',
    '{
        "showOnboardingStatus": true,
        "onboardingSteps": ["Orientation Scheduled", "Mentor Assigned", "HIPAA Training"]
    }'
);

-- HealthCare Leave Balance (Tenure-based accrual)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'healthcare-leave-balance',
    'HealthCare Tenure-Based Leave',
    'Calculates leave based on tenure with carry-over rules',
    'http://localhost:8091/api/v1/leave/balance',
    'http://localhost:8091/actuator/health',
    ARRAY['leave.balance.calculation'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    3000,
    1,
    '{"baseAllocation": 15, "tenureBonus": 1, "maxCarryOver": 10}',
    '{
        "showTenureBonus": true,
        "showCarryOver": true,
        "accrualDescription": "+1 day per year of service, max 10 days carry-over"
    }'
);

-- HealthCare Leave Approval (Multi-level committee)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'healthcare-leave-approval',
    'HealthCare Committee Approval',
    'Multi-level approval process with department head and committee review',
    'http://localhost:8091/api/v1/leave/approve',
    'http://localhost:8091/actuator/health',
    ARRAY['leave.approval.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_002',
    5000,
    1,
    '{"requireManagerApproval": true, "requireCommitteeForLongLeave": true, "longLeaveDays": 5}',
    '{
        "showApprovalChain": true,
        "approvalLevels": ["Direct Manager", "Department Head", "HR Committee (5+ days)"]
    }'
);

-- ============================================================================
-- MANUFACTURING CUSTOMIZATIONS (Port 8092)
-- ============================================================================

-- Manufacturing Employee Validation (requires safety certification)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'manufacturing-employee-validation',
    'ManufacturingCo Safety Validator',
    'Validates that employees have required safety certifications',
    'http://localhost:8092/api/v1/employee/validate',
    'http://localhost:8092/actuator/health',
    ARRAY['employee.validation.rules'],
    '1.0.0',
    'ACTIVE',
    'tenant_003',
    3000,
    1,
    '{"requireSafetyCert": true}',
    '{
        "additionalFields": [
            {
                "name": "safetyCertificationId",
                "label": "Safety Certification ID",
                "type": "text",
                "required": true,
                "helpText": "OSHA 10/30 certification number"
            },
            {
                "name": "shiftPreference",
                "label": "Preferred Shift",
                "type": "select",
                "required": true,
                "options": ["Day", "Evening", "Night"]
            }
        ]
    }'
);

-- Manufacturing Employee Onboarding
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'manufacturing-employee-onboarding',
    'ManufacturingCo Onboarding Workflow',
    'Assigns safety training, PPE, and production line',
    'http://localhost:8092/api/v1/employee/onboard',
    'http://localhost:8092/actuator/health',
    ARRAY['employee.onboarding.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_003',
    5000,
    2,
    '{"assignSafetyTraining": true, "issuePPE": true, "assignProductionLine": true}',
    '{
        "showOnboardingStatus": true,
        "onboardingSteps": ["Safety Training", "PPE Issued", "Production Line Assigned"]
    }'
);

-- Manufacturing Leave Balance (Shift-based allocation)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'manufacturing-leave-balance',
    'ManufacturingCo Shift-Based Leave',
    'Calculates leave based on shift type with different allocations',
    'http://localhost:8092/api/v1/leave/balance',
    'http://localhost:8092/actuator/health',
    ARRAY['leave.balance.calculation'],
    '1.0.0',
    'ACTIVE',
    'tenant_003',
    3000,
    1,
    '{"dayShiftDays": 18, "eveningShiftDays": 20, "nightShiftDays": 22}',
    '{
        "showShiftBonus": true,
        "shiftDescription": "Night shift gets extra days for health considerations"
    }'
);

-- Manufacturing Leave Approval (Production schedule aware)
INSERT INTO tabepm.customizations (
    customization_id,
    name,
    description,
    service_endpoint,
    health_check_endpoint,
    supported_extension_points,
    version,
    status,
    owner_tenant_id,
    timeout_ms,
    retry_count,
    config,
    ui_hints
) VALUES (
    'manufacturing-leave-approval',
    'ManufacturingCo Production-Aware Approval',
    'Checks production schedule and staffing levels before approving leave',
    'http://localhost:8092/api/v1/leave/approve',
    'http://localhost:8092/actuator/health',
    ARRAY['leave.approval.workflow'],
    '1.0.0',
    'ACTIVE',
    'tenant_003',
    5000,
    1,
    '{"checkProductionSchedule": true, "minStaffingLevel": 80}',
    '{
        "showProductionImpact": true,
        "productionWarning": "Leave may be delayed if production schedule is affected"
    }'
);

-- ============================================================================
-- BINDINGS: TENANT 001 (TechCorp)
-- ============================================================================

INSERT INTO tabepm.extension_bindings (
    tenant_id,
    extension_point_key,
    customization_id,
    priority,
    is_active,
    fallback_policy
) VALUES
    ('tenant_001', 'employee.validation.rules', 'tech-employee-validation', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'employee.onboarding.workflow', 'tech-employee-onboarding', 1, true, 'SKIP'),
    ('tenant_001', 'leave.balance.calculation', 'tech-leave-balance', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'leave.approval.workflow', 'tech-leave-approval', 1, true, 'USE_DEFAULT');

-- ============================================================================
-- BINDINGS: TENANT 002 (HealthCare Inc)
-- ============================================================================

INSERT INTO tabepm.extension_bindings (
    tenant_id,
    extension_point_key,
    customization_id,
    priority,
    is_active,
    fallback_policy
) VALUES
    ('tenant_002', 'employee.validation.rules', 'healthcare-employee-validation', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'employee.onboarding.workflow', 'healthcare-employee-onboarding', 1, true, 'SKIP'),
    ('tenant_002', 'leave.balance.calculation', 'healthcare-leave-balance', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'leave.approval.workflow', 'healthcare-leave-approval', 1, true, 'USE_DEFAULT');

-- ============================================================================
-- BINDINGS: TENANT 003 (ManufacturingCo)
-- ============================================================================

INSERT INTO tabepm.extension_bindings (
    tenant_id,
    extension_point_key,
    customization_id,
    priority,
    is_active,
    fallback_policy
) VALUES
    ('tenant_003', 'employee.validation.rules', 'manufacturing-employee-validation', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'employee.onboarding.workflow', 'manufacturing-employee-onboarding', 1, true, 'SKIP'),
    ('tenant_003', 'leave.balance.calculation', 'manufacturing-leave-balance', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'leave.approval.workflow', 'manufacturing-leave-approval', 1, true, 'USE_DEFAULT');

-- ============================================================================
-- VERIFICATION
-- ============================================================================
-- Run these to verify the data was seeded correctly:
--
-- Customizations:
-- SELECT customization_id, name, status, owner_tenant_id FROM tabepm.customizations;
--
-- Bindings:
-- SELECT b.tenant_id, b.extension_point_key, c.name as customization_name, b.is_active
-- FROM tabepm.extension_bindings b
-- JOIN tabepm.customizations c ON b.customization_id = c.customization_id
-- ORDER BY b.tenant_id, b.extension_point_key;
--
-- Resolution query (what the middleware will use):
-- SELECT 
--     b.tenant_id,
--     b.extension_point_key,
--     c.customization_id,
--     c.service_endpoint,
--     c.timeout_ms,
--     b.fallback_policy
-- FROM tabepm.extension_bindings b
-- JOIN tabepm.customizations c ON b.customization_id = c.customization_id
-- WHERE b.tenant_id = 'tenant_001' 
--   AND b.extension_point_key = 'employee.validation.rules'
--   AND b.is_active = true
--   AND c.status = 'ACTIVE';
