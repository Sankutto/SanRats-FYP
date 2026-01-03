# Quick verification that demo endpoints work

Write-Host "`n=== Testing Demo Endpoints ===" -ForegroundColor Cyan

$baseUrl = "http://localhost:8080"
$passed = 0
$failed = 0

function Quick-Test {
    param($Name, $TenantID, $CustomID, $ExpectedStatus)
    
    Write-Host "`nTest: $Name" -ForegroundColor Yellow
    $headers = @{"X-Tenant-ID" = $TenantID}
    if ($CustomID) { $headers["X-Customization-ID"] = $CustomID }
    
    try {
        $r = Invoke-WebRequest -Uri "$baseUrl/api/v1/proxy/employees" -Headers $headers -UseBasicParsing -ErrorAction Stop
        if ($r.StatusCode -eq $ExpectedStatus) {
            Write-Host "  ✅ PASS: Got $($r.StatusCode)" -ForegroundColor Green
            $script:passed++
        } else {
            Write-Host "  ❌ FAIL: Got $($r.StatusCode), expected $ExpectedStatus" -ForegroundColor Red
            $script:failed++
        }
    } catch {
        $status = $_.Exception.Response.StatusCode.value__
        if ($status -eq $ExpectedStatus) {
            Write-Host "  ✅ PASS: Got $status" -ForegroundColor Green
            $script:passed++
        } else {
            Write-Host "  ❌ FAIL: Got $status, expected $ExpectedStatus" -ForegroundColor Red
            $script:failed++
        }
    }
}

# Test key scenarios
Quick-Test "Default tenant without customization" "default-tenant" $null 404
Quick-Test "Custom tenant with CUST-001" "custom-tenant" "CUST-001" 404
Quick-Test "Custom tenant WITHOUT customization (should reject)" "custom-tenant" $null 400
Quick-Test "Default tenant WITH customization (should reject)" "default-tenant" "CUST-001" 400
Quick-Test "Invalid customization (should reject)" "custom-tenant" "INVALID" 401

Write-Host "`n=== Summary ===" -ForegroundColor Cyan
Write-Host "Passed: $passed" -ForegroundColor Green
Write-Host "Failed: $failed" -ForegroundColor Red

if ($failed -eq 0) {
    Write-Host "`n✅ All demo endpoints working correctly!" -ForegroundColor Green
    Write-Host "Open http://localhost:5927/demo/validation in your browser" -ForegroundColor Cyan
} else {
    Write-Host "`n❌ Some tests failed" -ForegroundColor Red
}
