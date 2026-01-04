#!/usr/bin/env pwsh
# Complete Demo Setup Script
# This script sets up everything needed for the VIVA demo

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  VIVA Demo Complete Setup" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Step 1: Create Demo Tenant
Write-Host "📝 Step 1: Creating demo tenant..." -ForegroundColor Yellow

$tenantSql = @"
INSERT INTO tenant_configs (tenant_id, tenant_name, tier, status, allowed_routes, enabled_extensions, customization_config, created_by, updated_by)
VALUES ('demo-retail-corp', 'Demo Retail Corporation', 'enterprise', 'active', 
'[""GET /api/v1/products/*"", ""POST /api/v1/products/*"", ""GET /api/v1/inventory/*"", ""POST /api/v1/orders/*"", ""GET /api/v1/orders/*""]'::jsonb, 
'[""RETAIL-001"", ""RETAIL-002"", ""RETAIL-003""]'::jsonb, 
'{"rate_limit_per_minute": 800, "circuit_breaker_enabled": true}'::jsonb, 
'admin@sanrats.com', 'admin@sanrats.com')
ON CONFLICT (tenant_id) DO UPDATE SET tenant_name = EXCLUDED.tenant_name, updated_at = NOW();
SELECT tenant_id, tenant_name, tier, status FROM tenant_configs WHERE tenant_id = 'demo-retail-corp';
"@

$tenantSql | docker exec -i sanrats-postgres psql -U postgres -d sanratsdb 2>&1 | Out-Null

if ($LASTEXITCODE -eq 0) {
    Write-Host "   ✅ Demo tenant created successfully" -ForegroundColor Green
} else {
    Write-Host "   ❌ Failed to create tenant" -ForegroundColor Red
}

Write-Host ""

# Step 2: Add Customizations
Write-Host "📝 Step 2: Adding customizations..." -ForegroundColor Yellow

$customSql = @"
INSERT INTO customizations (tenant_id, customization_id, name, description, enabled, approval_status, created_at, updated_at)
VALUES 
('demo-retail-corp', 'RETAIL-001', 'Inventory Sync', 'Real-time inventory synchronization', true, 'approved', NOW(), NOW()),
('demo-retail-corp', 'RETAIL-002', 'Price Calculator', 'Dynamic pricing engine', true, 'approved', NOW(), NOW()),
('demo-retail-corp', 'RETAIL-003', 'Loyalty Points', 'Calculate loyalty points', true, 'approved', NOW(), NOW()),
('demo-retail-corp', 'RETAIL-INVALID', 'Test Invalid', 'Not in enabled_extensions', true, 'approved', NOW(), NOW())
ON CONFLICT (tenant_id, customization_id) DO UPDATE SET enabled = EXCLUDED.enabled, updated_at = NOW();
SELECT customization_id, name, enabled FROM customizations WHERE tenant_id = 'demo-retail-corp' ORDER BY customization_id;
"@

$customSql | docker exec -i sanrats-postgres psql -U postgres -d sanratsdb 2>&1 | Out-Null

if ($LASTEXITCODE -eq 0) {
    Write-Host "   ✅ Customizations added successfully" -ForegroundColor Green
} else {
    Write-Host "   ❌ Failed to add customizations" -ForegroundColor Red
}

Write-Host ""

# Step 3: Verify Setup
Write-Host "📝 Step 3: Verifying setup..." -ForegroundColor Yellow

$verifySql = @"
SELECT tc.tenant_id, tc.tenant_name, tc.tier, COUNT(c.customization_id) as total_customizations
FROM tenant_configs tc
LEFT JOIN customizations c ON tc.tenant_id = c.tenant_id
WHERE tc.tenant_id = 'demo-retail-corp'
GROUP BY tc.tenant_id, tc.tenant_name, tc.tier;
"@

$result = $verifySql | docker exec -i sanrats-postgres psql -U postgres -d sanratsdb -t

Write-Host $result
Write-Host ""

# Step 4: Display Demo Commands
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Demo Commands Ready!" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "🌐 Access Points:" -ForegroundColor Yellow
Write-Host "   Admin UI:     http://localhost:5927" -ForegroundColor Cyan
Write-Host "   Middleware:   http://localhost:8080" -ForegroundColor Cyan
Write-Host ""

Write-Host "✅ Valid Request (Will Succeed):" -ForegroundColor Green
Write-Host @"
curl -X POST http://localhost:8080/api/v1/products \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: demo-retail-corp" \
  -H "X-Customization-ID: RETAIL-001" \
  -H "X-Client-Version: 1.0.0" \
  -d '{"product_name":"Laptop","sku":"LAP-001","price":999.99,"stock":50}'
"@ -ForegroundColor Gray
Write-Host ""

Write-Host "❌ Invalid Request (Will Be Rejected):" -ForegroundColor Red
Write-Host @"
curl -X POST http://localhost:8080/api/v1/products \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: demo-retail-corp" \
  -H "X-Customization-ID: RETAIL-INVALID" \
  -H "X-Client-Version: 1.0.0" \
  -d '{"product_name":"Tablet","sku":"TAB-001","price":499.99,"stock":30}'
"@ -ForegroundColor Gray
Write-Host ""

Write-Host "📊 PowerShell Version (Valid Request):" -ForegroundColor Green
Write-Host @'
$headers = @{
    "Content-Type" = "application/json"
    "X-Tenant-ID" = "demo-retail-corp"
    "X-Customization-ID" = "RETAIL-001"
    "X-Client-Version" = "1.0.0"
}
$body = @{
    product_name = "Laptop"
    sku = "LAP-001"
    price = 999.99
    stock = 50
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:8080/api/v1/products" -Method POST -Headers $headers -Body $body
'@ -ForegroundColor Gray
Write-Host ""

Write-Host "📊 PowerShell Version (Invalid Request):" -ForegroundColor Red
Write-Host @'
$headers = @{
    "Content-Type" = "application/json"
    "X-Tenant-ID" = "demo-retail-corp"
    "X-Customization-ID" = "RETAIL-INVALID"
    "X-Client-Version" = "1.0.0"
}
$body = @{
    product_name = "Tablet"
    sku = "TAB-001"
    price = 499.99
    stock = 30
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:8080/api/v1/products" -Method POST -Headers $headers -Body $body
'@ -ForegroundColor Gray
Write-Host ""

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Setup Complete!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "📚 Next Steps:" -ForegroundColor Yellow
Write-Host "   1. Open Admin UI: http://localhost:5927" -ForegroundColor Cyan
Write-Host "   2. Review tenant 'demo-retail-corp'" -ForegroundColor Cyan
Write-Host "   3. Test valid request (RETAIL-001)" -ForegroundColor Cyan
Write-Host "   4. Test invalid request (RETAIL-INVALID)" -ForegroundColor Cyan
Write-Host "   5. View rejection in Observability dashboard" -ForegroundColor Cyan
Write-Host ""

Write-Host "📖 Documentation:" -ForegroundColor Yellow
Write-Host "   • ADMIN_UI_COMPLETE_GUIDE.md" -ForegroundColor Cyan
Write-Host "   • OPA_POLICIES_CUSTOMIZATION.md" -ForegroundColor Cyan
Write-Host "   • VIVA_PRESENTATION_SCRIPT.md" -ForegroundColor Cyan
Write-Host ""

Write-Host "Good luck with your VIVA! 🎓🚀" -ForegroundColor Green
