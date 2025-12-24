-- =====================================================
-- V9: Create Leave Balance Table and Update Leave Table
-- =====================================================
-- This migration:
-- 1. Creates the leave_balance table in each tenant schema
-- 2. Adds approval columns to the leave table in each tenant schema
-- 
-- Tenant schemas: tenant_001, tenant_002, tenant_003
-- (queried from tabepm.tenants table)
-- =====================================================

-- ============================================================================
-- Function to create leave_balance table in a schema
-- ============================================================================
CREATE OR REPLACE FUNCTION tabepm.create_leave_balance_table(schema_name TEXT) RETURNS VOID AS $$
BEGIN
    -- Create leave_balance table
    EXECUTE format('
        CREATE TABLE IF NOT EXISTS %I.leave_balance (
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
            
            -- Unique constraint: one balance per employee per leave type per year
            CONSTRAINT uq_%s_leave_balance_emp_type_year 
                UNIQUE (employee_id, leave_type, year),
            
            -- Check constraints
            CONSTRAINT chk_%s_entitled_days_positive CHECK (entitled_days >= 0),
            CONSTRAINT chk_%s_used_days_positive CHECK (used_days >= 0),
            CONSTRAINT chk_%s_carried_over_positive CHECK (carried_over_days >= 0),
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
        CREATE INDEX IF NOT EXISTS idx_%s_leave_balance_leave_type 
        ON %I.leave_balance(leave_type)
    ', schema_name, schema_name);
    
    EXECUTE format('
        CREATE INDEX IF NOT EXISTS idx_%s_leave_balance_year 
        ON %I.leave_balance(year)
    ', schema_name, schema_name);
    
    RAISE NOTICE 'Created leave_balance table in schema: %', schema_name;
END;
$$ LANGUAGE plpgsql;

-- ============================================================================
-- Function to add approval columns to leave table
-- ============================================================================
CREATE OR REPLACE FUNCTION tabepm.add_leave_approval_columns(schema_name TEXT) RETURNS VOID AS $$
BEGIN
    -- Add approved_by_name column if not exists
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS approved_by_name VARCHAR(255)
    ', schema_name);
    
    -- Add rejection_reason column if not exists
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS rejection_reason TEXT
    ', schema_name);
    
    -- Add current_approval_level column for multi-level approval
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS current_approval_level INTEGER DEFAULT 0
    ', schema_name);
    
    -- Add required_approval_levels column
    EXECUTE format('
        ALTER TABLE %I.leave 
        ADD COLUMN IF NOT EXISTS required_approval_levels INTEGER DEFAULT 1
    ', schema_name);
    
    RAISE NOTICE 'Added approval columns to leave table in schema: %', schema_name;
END;
$$ LANGUAGE plpgsql;

-- ============================================================================
-- Execute for all active tenant schemas
-- ============================================================================
DO $$
DECLARE
    tenant_record RECORD;
BEGIN
    -- Loop through all active tenants and create tables/columns
    FOR tenant_record IN 
        SELECT schema_name FROM tabepm.tenants WHERE status = 'ACTIVE'
    LOOP
        -- Create leave_balance table
        PERFORM tabepm.create_leave_balance_table(tenant_record.schema_name);
        
        -- Add approval columns to leave table
        PERFORM tabepm.add_leave_approval_columns(tenant_record.schema_name);
    END LOOP;
END $$;

-- ============================================================================
-- Function to initialize leave balances for an employee
-- (Can be called from application code or manually)
-- ============================================================================
CREATE OR REPLACE FUNCTION tabepm.initialize_employee_leave_balance(
    p_schema_name TEXT,
    p_employee_id BIGINT,
    p_year INTEGER,
    p_annual_days INTEGER DEFAULT 20,
    p_sick_days INTEGER DEFAULT 10,
    p_personal_days INTEGER DEFAULT 5
) RETURNS VOID AS $$
BEGIN
    -- Insert ANNUAL balance
    EXECUTE format('
        INSERT INTO %I.leave_balance (employee_id, leave_type, year, entitled_days)
        VALUES ($1, ''ANNUAL'', $2, $3)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING
    ', p_schema_name) USING p_employee_id, p_year, p_annual_days;
    
    -- Insert SICK balance
    EXECUTE format('
        INSERT INTO %I.leave_balance (employee_id, leave_type, year, entitled_days)
        VALUES ($1, ''SICK'', $2, $3)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING
    ', p_schema_name) USING p_employee_id, p_year, p_sick_days;
    
    -- Insert PERSONAL balance
    EXECUTE format('
        INSERT INTO %I.leave_balance (employee_id, leave_type, year, entitled_days)
        VALUES ($1, ''PERSONAL'', $2, $3)
        ON CONFLICT (employee_id, leave_type, year) DO NOTHING
    ', p_schema_name) USING p_employee_id, p_year, p_personal_days;
    
    RAISE NOTICE 'Initialized leave balances for employee % in schema %', p_employee_id, p_schema_name;
END;
$$ LANGUAGE plpgsql;

-- ============================================================================
-- Comments
-- ============================================================================
COMMENT ON FUNCTION tabepm.create_leave_balance_table(TEXT) IS 
'Creates leave_balance table in the specified tenant schema';

COMMENT ON FUNCTION tabepm.add_leave_approval_columns(TEXT) IS 
'Adds approval-related columns to leave table in the specified tenant schema';

COMMENT ON FUNCTION tabepm.initialize_employee_leave_balance(TEXT, BIGINT, INTEGER, INTEGER, INTEGER, INTEGER) IS 
'Initializes leave balance records for a new employee. Can be called from application or manually.';

-- ============================================================================
-- Verification queries (run manually)
-- ============================================================================
-- Check tables were created:
-- SELECT table_schema, table_name FROM information_schema.tables 
-- WHERE table_name = 'leave_balance' ORDER BY table_schema;

-- Check columns were added to leave table:
-- SELECT column_name, data_type FROM information_schema.columns 
-- WHERE table_schema = 'tenant_001' AND table_name = 'leave';

-- Example: Initialize balance for employee 1 in tenant_001 for year 2024:
-- SELECT tabepm.initialize_employee_leave_balance('tenant_001', 1, 2024, 999, 15, 5);