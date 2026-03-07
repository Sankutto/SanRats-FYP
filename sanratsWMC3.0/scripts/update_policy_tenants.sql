-- Align WMC policy tenant IDs with RATS tenant IDs
-- Run this against WMC database if policies were seeded with tenant1/tenant2.

UPDATE injection_policies
SET tenant_id = 'tenant_001'
WHERE tenant_id = 'tenant1';

UPDATE injection_policies
SET tenant_id = 'tenant_002'
WHERE tenant_id = 'tenant2';
