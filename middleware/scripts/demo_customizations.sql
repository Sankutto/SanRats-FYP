-- Demo customizations data
INSERT INTO customizations (customization_id, tenant_id, name, description, type, status, config, version) VALUES
('HEALTH-001', 'healthcare-corp', 'HIPAA Audit Logger', 'Custom audit logging for HIPAA compliance', 'Security', 'Approved', '{"retention_days": 2555, "encryption": "AES-256"}', '1.0.0'),
('HEALTH-002', 'healthcare-corp', 'Patient Data Masking', 'Automatic masking of sensitive patient data', 'Security', 'Approved', '{"mask_fields": ["ssn", "dob"], "mask_char": "*"}', '1.0.0'),
('FINTECH-001', 'fintech-startup', 'Fraud Detection Hook', 'Real-time fraud detection webhook', 'Integration', 'Approved', '{"webhook_url": "https://fraud.example.com/check", "timeout_ms": 5000}', '1.0.0'),
('ECOM-001', 'ecommerce-basic', 'Discount Engine', 'Custom discount calculation rules', 'Business Logic', 'Approved', '{"rules": [{"type": "percentage", "value": 10}]}', '1.0.0'),
('IOT-001', 'iot-solutions', 'Device Throttling', 'Rate limiting for IoT devices', 'Feature', 'Approved', '{"requests_per_minute": 100}', '1.0.0'),
('RETAIL-001', 'retail-express', 'Dynamic Pricing', 'Real-time price adjustments', 'Business Logic', 'Pending', '{"factors": ["demand", "inventory"]}', '1.0.0'),
('RETAIL-002', 'retail-express', 'Inventory Sync', 'Multi-warehouse inventory sync', 'Integration', 'Approved', '{"sync_interval": 300}', '1.0.0');
