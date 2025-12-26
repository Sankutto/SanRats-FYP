-- =====================================================
-- V9: Create Leave Balance Table and Approval Columns
-- =====================================================
-- Creates leave_balance table in each tenant schema
-- Adds approval workflow columns to leave table
-- =====================================================

-- Function to create leave_balance table in a schema
CREATE OR REPLACE FUNCTION tabepm.create_leave_balance_table(schema_name TEXT) RETURNS VOID AS $$
BEGIN
    -- Drop existing table if it exists (to ensure clean schema)
    EXECUTE format('DROP TABLE IF EXISTS %I.leave_balance CASCADE', schema_name);
    
    EXECUTE format('
        CREATE TABLE %I.leave_balance (
            id BIGSERIAL PRIMARY KEY,
            employee_id BIGINT NOT NULL,
            leave_type VARCHAR(50) NOT NULL,
            year INTEGER NOT NULL,
            entitled_days INTEGER NOT NULL DEFAULT 0,
            used_days INTEGER NOT NULL DEFAULT 0,
            carried_over_days INTEGER NOT NULL DEFAULT 0,
            pending_days INTEGER NOT NULL DEFAULT 0,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            
            CONSTRAINT uq_%s_leave_balance_emp_type_year 
                UNIQUE (employee_id, leave_type, year),
            
            CONSTRAINT chk_%s_entitled_days_positive CHECK (entitled_days >= 0),
            CONSTRAINT chk_%s_used_days_positive CHECK (used_days >= 0),
            CONSTRAINT chk_%s_carried_over_days_positive CHECK (carried_over_days >= 0),
            CONSTRAINT chk_%s_pending_days_positive CHECK (pending_days >= 0)
        )', 
        schema_name, 
        schema_name, schema_name, schema_name, schema_name, schema_name
    );
    
    -- Create indexes
    EXECUTE format('
        CREATE INDEX IF NOT EXISTS idx_%s_leave_balance_employee_id 
        ON %I.leave_balance(employee_id)
    ', schema_name, schema_name);
    
    EXECUTE format('
        CREATE INDEX IF NOT EXISTS idx_%s_leave_balance_type_year 
        ON %I.leave_balance(leave_type, year)
    ', schema_name, schema_name);
    
    RAISE NOTICE 'Created leave_balance table in schema: %', schema_name;
END;
$$ LANGUAGE plpgsql;

-- Function to add approval columns to leave table
CREATE OR REPLACE FUNCTION tabepm.add_leave_approval_columns(schema_name TEXT) RETURNS VOID AS $$
BEGIN
    -- Add approved_by_name column
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS approved_by_name VARCHAR(255)
    ', schema_name);
    
    -- Add rejection_reason column
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS rejection_reason TEXT
    ', schema_name);
    
    -- Add current_approval_level for multi-level approval
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS current_approval_level INTEGER DEFAULT 0
    ', schema_name);
    
    -- Add required_approval_levels
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS required_approval_levels INTEGER DEFAULT 1
    ', schema_name);
    
    RAISE NOTICE 'Added approval columns to leave table in schema: %', schema_name;
END;
$$ LANGUAGE plpgsql;

-- Apply to all active tenant schemas
DO $$
DECLARE
    tenant_record RECORD;
BEGIN
    FOR tenant_record IN 
        SELECT schema_name FROM tabepm.tenants WHERE status = 'ACTIVE'
    LOOP
        -- First ensure the tenant schema exists
        EXECUTE format('CREATE SCHEMA IF NOT EXISTS %I', tenant_record.schema_name);
        
        -- Then create the leave_balance table
        PERFORM tabepm.create_leave_balance_table(tenant_record.schema_name);
        PERFORM tabepm.add_leave_approval_columns(tenant_record.schema_name);
    END LOOP;
END $$;

-- =====================================================
-- Helper function for initializing employee balances
-- =====================================================
CREATE OR REPLACE FUNCTION tabepm.initialize_employee_leave_balance(
    p_schema_name TEXT,
    p_employee_id BIGINT,
    p_year INTEGER DEFAULT EXTRACT(YEAR FROM CURRENT_DATE)::INTEGER
) RETURNS VOID AS $$
BEGIN
    -- Insert ANNUAL leave balance
    EXECUTE format('
        INSERT INTO %I.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
        VALUES ($1, ''ANNUAL'', $2, 20, 0, 0, 0)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING
    ', p_schema_name) USING p_employee_id, p_year;
    
    -- Insert SICK leave balance
    EXECUTE format('
        INSERT INTO %I.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
        VALUES ($1, ''SICK'', $2, 15, 0, 0, 0)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING
    ', p_schema_name) USING p_employee_id, p_year;
    
    -- Insert PERSONAL leave balance
    EXECUTE format('
        INSERT INTO %I.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
        VALUES ($1, ''PERSONAL'', $2, 5, 0, 0, 0)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING
    ', p_schema_name) USING p_employee_id, p_year;
    
    RAISE NOTICE 'Initialized leave balances for employee % in schema %', p_employee_id, p_schema_name;
END;
$$ LANGUAGE plpgsql;

-- =====================================================
-- Seed sample leave balances for existing employees
-- =====================================================

-- Function to safely seed leave balances
CREATE OR REPLACE FUNCTION tabepm.seed_leave_balances() RETURNS VOID AS $$
BEGIN
    -- tenant_001 (TechCorp)
    IF EXISTS (
        SELECT 1 FROM information_schema.tables 
        WHERE table_schema = 'tenant_001' AND table_name = 'employee'
    ) THEN
        INSERT INTO tenant_001.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
        SELECT 
            e.id,
            lt.leave_type,
            2024,
            CASE 
                WHEN lt.leave_type = 'ANNUAL' THEN 999  -- TechCorp: Unlimited PTO
                WHEN lt.leave_type = 'SICK' THEN 15
                WHEN lt.leave_type = 'PERSONAL' THEN 5
            END,
            0, 0, 0
        FROM tenant_001.employee e
        CROSS JOIN (VALUES ('ANNUAL'), ('SICK'), ('PERSONAL')) AS lt(leave_type)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING;
    END IF;

    -- tenant_002 (HealthCare Inc)
    IF EXISTS (
        SELECT 1 FROM information_schema.tables 
        WHERE table_schema = 'tenant_002' AND table_name = 'employee'
    ) THEN
        INSERT INTO tenant_002.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
        SELECT 
            e.id,
            lt.leave_type,
            2024,
            CASE 
                WHEN lt.leave_type = 'ANNUAL' THEN 25
                WHEN lt.leave_type = 'SICK' THEN 20
                WHEN lt.leave_type = 'PERSONAL' THEN 5
                WHEN lt.leave_type = 'MATERNITY' THEN 90
            END,
            0, 0, 0
        FROM tenant_002.employee e
        CROSS JOIN (VALUES ('ANNUAL'), ('SICK'), ('PERSONAL'), ('MATERNITY')) AS lt(leave_type)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING;
    END IF;

    -- tenant_003 (ManufacturingCo)
    IF EXISTS (
        SELECT 1 FROM information_schema.tables 
        WHERE table_schema = 'tenant_003' AND table_name = 'employee'
    ) THEN
        INSERT INTO tenant_003.leave_balance (employee_id, leave_type, year, entitled_days, used_days, carried_over_days, pending_days)
        SELECT 
            e.id,
            lt.leave_type,
            2024,
            CASE 
                WHEN lt.leave_type = 'ANNUAL' THEN 20
                WHEN lt.leave_type = 'SICK' THEN 12
                WHEN lt.leave_type = 'PERSONAL' THEN 3
            END,
            0, 0, 0
        FROM tenant_003.employee e
        CROSS JOIN (VALUES ('ANNUAL'), ('SICK'), ('PERSONAL')) AS lt(leave_type)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING;
    END IF;
    
    -- Also seed 2025 data if records exist
    IF EXISTS (
        SELECT 1 FROM information_schema.tables 
        WHERE table_schema = 'tenant_001' AND table_name = 'leave_balance'
    ) THEN
        INSERT INTO tenant_001.leave_balance (employee_id, leave_type, year, entitled_days)
        SELECT employee_id, leave_type, 2025, entitled_days FROM tenant_001.leave_balance WHERE year = 2024
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.tables 
        WHERE table_schema = 'tenant_002' AND table_name = 'leave_balance'
    ) THEN
        INSERT INTO tenant_002.leave_balance (employee_id, leave_type, year, entitled_days)
        SELECT employee_id, leave_type, 2025, entitled_days FROM tenant_002.leave_balance WHERE year = 2024
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.tables 
        WHERE table_schema = 'tenant_003' AND table_name = 'leave_balance'
    ) THEN
        INSERT INTO tenant_003.leave_balance (employee_id, leave_type, year, entitled_days)
        SELECT employee_id, leave_type, 2025, entitled_days FROM tenant_003.leave_balance WHERE year = 2024
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING;
    END IF;
END;
$$ LANGUAGE plpgsql;

-- Execute the seeding function
SELECT tabepm.seed_leave_balances();