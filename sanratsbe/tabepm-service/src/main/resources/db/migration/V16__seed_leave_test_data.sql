-- =====================================================
-- V16: Seed Leave Test Data for All Tenants
-- =====================================================
-- This migration adds leave balance and leave request
-- test data for all tenants for demonstration purposes.
-- =====================================================

-- =====================================================
-- 1. TENANT_001 (TechCorp) LEAVE BALANCES
-- Policy: Unlimited PTO (999 days annual)
-- =====================================================
INSERT INTO tenant_001.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
VALUES
  (1, 'ANNUAL', 2026, 999, 5, 0, 2),
  (1, 'SICK', 2026, 12, 1, 0, 0),
  (2, 'ANNUAL', 2026, 999, 10, 0, 3),
  (2, 'SICK', 2026, 12, 0, 0, 0),
  (3, 'ANNUAL', 2026, 999, 2, 0, 0),
  (3, 'SICK', 2026, 12, 3, 0, 1)
ON CONFLICT (employee_id, leave_type, year) DO NOTHING;

-- =====================================================
-- 2. TENANT_002 (HealthCare) LEAVE BALANCES
-- Policy: Tenure-based leave with medical leave type
-- =====================================================
INSERT INTO tenant_002.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
VALUES
  (1, 'ANNUAL', 2026, 25, 8, 3, 2),
  (1, 'SICK', 2026, 15, 2, 0, 0),
  (1, 'MEDICAL', 2026, 10, 0, 0, 5),
  (2, 'ANNUAL', 2026, 20, 5, 2, 0),
  (2, 'SICK', 2026, 15, 1, 0, 0),
  (2, 'MEDICAL', 2026, 10, 2, 0, 0),
  (3, 'ANNUAL', 2026, 22, 10, 0, 3),
  (3, 'SICK', 2026, 15, 0, 0, 0),
  (3, 'MEDICAL', 2026, 10, 5, 0, 0)
ON CONFLICT (employee_id, leave_type, year) DO NOTHING;

-- =====================================================
-- 3. TENANT_003 (Manufacturing) LEAVE BALANCES
-- Policy: Shift-based leave with shift swap option
-- =====================================================
INSERT INTO tenant_003.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
VALUES
  (1, 'ANNUAL', 2026, 18, 4, 2, 1),
  (1, 'SICK', 2026, 10, 0, 0, 0),
  (1, 'SHIFT_SWAP', 2026, 5, 2, 0, 0),
  (2, 'ANNUAL', 2026, 18, 6, 0, 2),
  (2, 'SICK', 2026, 10, 1, 0, 0),
  (2, 'SHIFT_SWAP', 2026, 5, 0, 0, 1),
  (3, 'ANNUAL', 2026, 18, 3, 1, 0),
  (3, 'SICK', 2026, 10, 2, 0, 0),
  (3, 'SHIFT_SWAP', 2026, 5, 1, 0, 0)
ON CONFLICT (employee_id, leave_type, year) DO NOTHING;

-- =====================================================
-- 4. TENANT_001 (TechCorp) LEAVE REQUESTS
-- Customization: Project-based approval workflow
-- =====================================================
INSERT INTO tenant_001.leave (employee_id, leave_type, start_date, end_date, days_count, status, reason, approved_by, approved_at, metadata, current_approval_level, required_approval_levels)
VALUES
  (1, 'ANNUAL', '2026-01-25', '2026-01-26', 2, 'PENDING', 'Family vacation', NULL, NULL,
   '{"projectId": "PROJ-001", "hasDeadlines": false}', 0, 2),
  (1, 'SICK', '2026-01-10', '2026-01-10', 1, 'APPROVED', 'Not feeling well', 2, '2026-01-10 09:00:00',
   '{}', 1, 1),
  (2, 'ANNUAL', '2026-02-01', '2026-02-03', 3, 'PENDING', 'Personal time off', NULL, NULL,
   '{"projectId": "PROJ-002", "hasDeadlines": true}', 0, 2),
  (2, 'ANNUAL', '2026-01-05', '2026-01-06', 2, 'APPROVED', 'New Year extended break', 3, '2026-01-04 14:00:00',
   '{"projectId": "PROJ-001", "hasDeadlines": false}', 2, 2),
  (3, 'SICK', '2026-01-15', '2026-01-15', 1, 'PENDING', 'Doctor appointment', NULL, NULL,
   '{}', 0, 1);

-- =====================================================
-- 5. TENANT_002 (HealthCare) LEAVE REQUESTS
-- Customization: Committee approval for extended leave
-- =====================================================
INSERT INTO tenant_002.leave (employee_id, leave_type, start_date, end_date, days_count, status, reason, approved_by, approved_at, metadata, current_approval_level, required_approval_levels)
VALUES
  (1, 'ANNUAL', '2026-01-27', '2026-01-28', 2, 'PENDING', 'Wedding anniversary', NULL, NULL,
   '{"committeeApprovalRequired": true, "department": "Nursing"}', 0, 3),
  (1, 'MEDICAL', '2026-02-10', '2026-02-14', 5, 'PENDING', 'Medical procedure', NULL, NULL,
   '{"medicalCertificate": true, "emergencyContact": "555-0123"}', 0, 2),
  (2, 'SICK', '2026-01-08', '2026-01-08', 1, 'APPROVED', 'Flu symptoms', 1, '2026-01-08 08:30:00',
   '{}', 1, 1),
  (3, 'ANNUAL', '2026-02-05', '2026-02-07', 3, 'PENDING', 'Conference attendance', NULL, NULL,
   '{"committeeApprovalRequired": false, "department": "Surgery"}', 1, 2);

-- =====================================================
-- 6. TENANT_003 (Manufacturing) LEAVE REQUESTS
-- Customization: Shift-based and production-aware
-- =====================================================
INSERT INTO tenant_003.leave (employee_id, leave_type, start_date, end_date, days_count, status, reason, approved_by, approved_at, metadata, current_approval_level, required_approval_levels)
VALUES
  (1, 'ANNUAL', '2026-01-29', '2026-01-29', 1, 'PENDING', 'Personal day', NULL, NULL,
   '{"shift": "MORNING", "productionLine": "LINE-A", "peakSeason": false}', 0, 1),
  (1, 'SHIFT_SWAP', '2026-01-22', '2026-01-22', 1, 'APPROVED', 'Shift swap with Sarah', 3, '2026-01-21 16:00:00',
   '{"originalShift": "MORNING", "newShift": "EVENING"}', 1, 1),
  (2, 'ANNUAL', '2026-02-02', '2026-02-03', 2, 'PENDING', 'Moving house', NULL, NULL,
   '{"shift": "NIGHT", "productionLine": "LINE-B", "peakSeason": true}', 0, 2),
  (2, 'SHIFT_SWAP', '2026-01-30', '2026-01-30', 1, 'PENDING', 'Need to attend parent meeting', NULL, NULL,
   '{"originalShift": "NIGHT", "targetEmployee": "Tom Hardy"}', 0, 1),
  (3, 'SICK', '2026-01-12', '2026-01-13', 2, 'APPROVED', 'Back pain', 1, '2026-01-12 07:00:00',
   '{"medicalNote": true}', 1, 1);

-- =====================================================
-- VERIFICATION
-- =====================================================
-- Run these to verify data was inserted:
-- SELECT * FROM tenant_001.leave_balance;
-- SELECT * FROM tenant_001.leave;
-- SELECT * FROM tenant_002.leave_balance;
-- SELECT * FROM tenant_002.leave;
-- SELECT * FROM tenant_003.leave_balance;
-- SELECT * FROM tenant_003.leave;
