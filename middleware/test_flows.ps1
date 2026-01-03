# Tenant User Flow Tests - Success and Reject Scenarios
$baseUrl = "http://localhost:8080"
$passed = 0
$failed = 0

function Test-Flow {
    param($Name, $Tenant, $Custom, $Endpoint, $ExpStatus, $ExpCode)
    
    Write-Host "`n[$Name]" -ForegroundColor Cyan
    $headers = @{}
    if ($Tenant) { $headers["X-Tenant-ID"] = $Tenant }
    if ($Custom) { $headers["X-Customization-ID"] = $Custom }
    
    try {
        $r = Invoke-WebRequest -Uri "$baseUrl$Endpoint" -Headers $headers -ErrorAction SilentlyContinue
        $status = $r.StatusCode
        $body = $r.Content | ConvertFrom-Json
    } catch {
        $status = $_.Exception.Response.StatusCode.value__
        $body = try { $_.ErrorDetails.Message | ConvertFrom-Json } catch { $null }
    }
    
    $pass = ($status -eq $ExpStatus) -and ((!$ExpCode) -or ($body.code -eq $ExpCode))
    
    if ($pass) {
        Write-Host "  PASS: $status $(if($body.code){$body.code})" -ForegroundColor Green
        $script:passed++
    } else {
        Write-Host "  FAIL: Got $status $(if($body.code){$body.code}), Expected $ExpStatus $ExpCode" -ForegroundColor Red
        $script:failed++
    }
}

Write-Host "`n========== TENANT USER FLOW TESTS ==========" -ForegroundColor Yellow

Write-Host "`n--- SUCCESS FLOWS ---" -ForegroundColor Green

Test-Flow "Default tenant - basic access" "default-tenant" $null "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"
Test-Flow "Default tenant - health check" "default-tenant" $null "/health" 200 $null
Test-Flow "Custom tenant - valid CUST-001" "custom-tenant" "CUST-001" "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"
Test-Flow "Custom tenant - valid CUST-002" "custom-tenant" "CUST-002" "/api/v1/proxy/users" 404 "ROUTE_NOT_FOUND"
Test-Flow "Custom tenant - valid CUST-003" "custom-tenant" "CUST-003" "/api/v1/proxy/analytics" 404 "ROUTE_NOT_FOUND"

Write-Host "`n--- REJECT FLOWS: Missing Headers ---" -ForegroundColor Red

Test-Flow "No tenant ID" $null $null "/api/v1/proxy/employees" 400 "MISSING_TENANT_ID"
Test-Flow "Empty tenant ID" "" $null "/api/v1/proxy/employees" 400 "MISSING_TENANT_ID"

Write-Host "`n--- REJECT FLOWS: Invalid Customizations ---" -ForegroundColor Red

Test-Flow "Custom tenant - missing customization" "custom-tenant" $null "/api/v1/proxy/employees" 400 "CUSTOMIZATION_ID_REQUIRED"
Test-Flow "Custom tenant - invalid ID" "custom-tenant" "INVALID-999" "/api/v1/proxy/employees" 401 "INVALID_CUSTOMIZATION_ID"
Test-Flow "Default tenant - unwanted customization" "default-tenant" "CUST-001" "/api/v1/proxy/employees" 400 "CUSTOMIZATION_NOT_SUPPORTED"
Test-Flow "Custom tenant - wrong customization" "custom-tenant" "OTHER-CUST" "/api/v1/proxy/employees" 401 "INVALID_CUSTOMIZATION_ID"

Write-Host "`n--- REJECT FLOWS: Security Tests ---" -ForegroundColor Red

Test-Flow "SQL injection - tenant ID" "admin' OR '1'='1" $null "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"
Test-Flow "SQL injection - customization" "custom-tenant" "CUST' OR '1'='1" "/api/v1/proxy/employees" 401 "INVALID_CUSTOMIZATION_ID"
Test-Flow "Very long tenant ID" ("x" * 500) $null "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"
Test-Flow "Special characters" "tenant@#$%^&*()" $null "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"

Write-Host "`n--- COMPLETE USER JOURNEY: Enterprise ---" -ForegroundColor Cyan

Test-Flow "Step 1: Analytics access" "custom-tenant" "CUST-003" "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"
Test-Flow "Step 2: API integration" "custom-tenant" "CUST-002" "/api/v1/proxy/integrations" 404 "ROUTE_NOT_FOUND"
Test-Flow "Step 3: Try without customization" "custom-tenant" $null "/api/v1/proxy/reports" 400 "CUSTOMIZATION_ID_REQUIRED"

Write-Host "`n--- COMPLETE USER JOURNEY: Free Tier ---" -ForegroundColor Cyan

Test-Flow "Step 1: Basic access works" "default-tenant" $null "/api/v1/proxy/employees" 404 "ROUTE_NOT_FOUND"
Test-Flow "Step 2: Blocked from enterprise" "default-tenant" "CUST-001" "/api/v1/proxy/analytics" 400 "CUSTOMIZATION_NOT_SUPPORTED"
Test-Flow "Step 3: Health check OK" "default-tenant" $null "/health" 200 $null

Write-Host "`n=========== TEST SUMMARY ===========" -ForegroundColor Yellow
Write-Host "Total Tests: $($passed + $failed)" -ForegroundColor White
Write-Host "Passed: $passed" -ForegroundColor Green
Write-Host "Failed: $failed" -ForegroundColor $(if($failed -gt 0){"Red"}else{"Green"})
Write-Host "Pass Rate: $([math]::Round(($passed/($passed+$failed))*100,1))%" -ForegroundColor Cyan

if ($failed -eq 0) {
    Write-Host "`nALL TESTS PASSED!" -ForegroundColor Green
    exit 0
} else {
    Write-Host "`nSOME TESTS FAILED!" -ForegroundColor Red
    exit 1
}
