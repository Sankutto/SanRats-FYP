-- ============================================================================
-- PAYROLL SEED DATA FOR TESTING
-- ============================================================================
-- Seeds initial payroll records for all 3 tenants to enable immediate
-- testing of the Python Payroll Service with extension points.
-- ============================================================================

-- Tenant 001: TechCorp - Higher salaries, stock compensation
INSERT INTO tenant_001.payroll (employee_id, pay_period_start, pay_period_end, base_salary, deductions, bonuses, net_pay, status, metadata)
VALUES
    (1, '2026-01-01', '2026-01-15', 8500.00, 2890.00, 3500.00, 9110.00, 'PROCESSED',
     '{"calculationType": "TOTAL_COMPENSATION", "includesEquity": true}'::jsonb),
    (2, '2026-01-01', '2026-01-15', 9200.00, 3128.00, 4000.00, 10072.00, 'PROCESSED',
     '{"calculationType": "TOTAL_COMPENSATION", "includesEquity": true}'::jsonb),
    (3, '2026-01-01', '2026-01-15', 7800.00, 2652.00, 2000.00, 7148.00, 'PROCESSED',
     '{"calculationType": "TOTAL_COMPENSATION", "includesEquity": true}'::jsonb),
    (1, '2026-01-16', '2026-01-31', 8500.00, 2890.00, 3500.00, 9110.00, 'PENDING',
     '{"calculationType": "TOTAL_COMPENSATION", "includesEquity": true}'::jsonb)
ON CONFLICT DO NOTHING;

-- Tenant 002: HealthCare Inc - Shift differentials
INSERT INTO tenant_002.payroll (employee_id, pay_period_start, pay_period_end, base_salary, deductions, bonuses, net_pay, status, metadata)
VALUES
    (1, '2026-01-01', '2026-01-15', 6500.00, 3120.00, 1500.00, 4880.00, 'PROCESSED',
     '{"calculationType": "SHIFT_DIFFERENTIAL", "shiftType": "NIGHT"}'::jsonb),
    (2, '2026-01-01', '2026-01-15', 7200.00, 3456.00, 1800.00, 5544.00, 'PROCESSED',
     '{"calculationType": "SHIFT_DIFFERENTIAL", "shiftType": "DAY"}'::jsonb),
    (3, '2026-01-01', '2026-01-15', 5500.00, 2640.00, 500.00, 3360.00, 'PROCESSED',
     '{"calculationType": "STANDARD", "shiftType": "DAY"}'::jsonb),
    (1, '2026-01-16', '2026-01-31', 6500.00, 3120.00, 1500.00, 4880.00, 'PENDING',
     '{"calculationType": "SHIFT_DIFFERENTIAL", "shiftType": "NIGHT"}'::jsonb)
ON CONFLICT DO NOTHING;

-- Tenant 003: ManufacturingCo - Piece-rate, union rates
INSERT INTO tenant_003.payroll (employee_id, pay_period_start, pay_period_end, base_salary, deductions, bonuses, net_pay, status, metadata)
VALUES
    (1, '2026-01-01', '2026-01-15', 4500.00, 1800.00, 1600.00, 4300.00, 'PROCESSED',
     '{"calculationType": "PIECE_RATE", "unitsProduced": 480, "shiftType": "DAY"}'::jsonb),
    (2, '2026-01-01', '2026-01-15', 4500.00, 1800.00, 1400.00, 4100.00, 'PROCESSED',
     '{"calculationType": "PIECE_RATE", "unitsProduced": 420, "shiftType": "EVENING"}'::jsonb),
    (3, '2026-01-01', '2026-01-15', 4200.00, 1680.00, 1000.00, 3520.00, 'PROCESSED',
     '{"calculationType": "STANDARD", "shiftType": "DAY"}'::jsonb),
    (1, '2026-01-16', '2026-01-31', 4500.00, 1800.00, 1600.00, 4300.00, 'PENDING',
     '{"calculationType": "PIECE_RATE", "unitsProduced": 490, "shiftType": "DAY"}'::jsonb)
ON CONFLICT DO NOTHING;

COMMIT;
