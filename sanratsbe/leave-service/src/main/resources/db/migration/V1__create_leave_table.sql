CREATE TABLE leave_request (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(255),
    start_date VARCHAR(50),
    end_date VARCHAR(50),
    status VARCHAR(50),
    reason TEXT,
    metadata TEXT
);
