-- create employee schema and employee table
CREATE SCHEMA IF NOT EXISTS employee_schema;

CREATE TABLE IF NOT EXISTS employee_schema.employee (
  id BIGSERIAL PRIMARY KEY,
  full_name TEXT NOT NULL,
  email TEXT UNIQUE,
  department VARCHAR(100),
  metadata JSONB,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now(),
  updated_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);
