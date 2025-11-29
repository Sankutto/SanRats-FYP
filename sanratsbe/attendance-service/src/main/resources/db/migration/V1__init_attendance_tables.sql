CREATE TABLE attendance (
    id SERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    clock_in TIMESTAMP,
    clock_out TIMESTAMP,
    total_hours DOUBLE PRECISION,
    metadata TEXT
);
