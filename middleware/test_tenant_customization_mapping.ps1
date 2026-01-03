# Comprehensive Test: Tenant-Customization Mapping Validation

Write-Host "`n========== TENANT-CUSTOMIZATION MAPPING VALIDATION ==========" -ForegroundColor Yellow
Write-Host "Testing that requests are properly rejected when tenant has customizations but header is missing`n" -ForegroundColor Cyan

$baseUrl = "http://localhost:8080"
$passed = 0
$failed = 0

function Test-Request {
    param($Name, $TenantID, $CustomID, $ShouldPass, $ExpectedCode)
    
    Write-Host "Test: $Name" -ForegroundColor Cyan
    Write-Host "  Tenant: $TenantID" -ForegroundColor Gray
    Write-Host "  Customization: $(if($CustomID){"'$CustomID'"}else{'(none)'})" -ForegroundColor Gray
    
    $headers = @{"X-Tenant-ID" = $TenantID}
    if ($CustomID) { $headers["X-Customization-ID"] = $CustomID }
    
    try {
        $response = Invoke-WebRequest -Uri "$baseUrl/api/v1/proxy/employees" -Headers $headers -UseBasicParsing -ErrorAction Stop
        $status = $response.StatusCode
        $body = $null
        $code = $null
        try { $body = $response.Content | ConvertFrom-Json; $code = $body.code } catch {}
        
        if ($ShouldPass) {
            Write-Host "  ✅ PASS: Request accepted ($status - validation passed)" -ForegroundColor Green
            $script:passed++
        } else {
            Write-Host "  ❌ FAIL: Request should have been rejected but got $status" -ForegroundColor Red
            $script:failed++
        }
    } catch {
        $status = $_.Exception.Response.StatusCode.value__
        $body = $null
        $code = $null
        try { $body = $_.ErrorDetails.Message | ConvertFrom-Json; $code = $body.code } catch {}
        
        # 404 means validation passed (route not found, which is OK for validation tests)
        if ($status -eq 404 -and $ShouldPass) {
            Write-Host "  ✅ PASS: Validation passed (got 404 - route not configured)" -ForegroundColor Green
            $script:passed++
        } elseif (-not $ShouldPass -and $code -eq $ExpectedCode) {
            Write-Host "  ✅ PASS: Correctly rejected ($status - $code)" -ForegroundColor Green
            Write-Host "     Message: $($body.error)" -ForegroundColor DarkGray
            $script:passed++
        } else {
            Write-Host "  ❌ FAIL: Got $status - $code, Expected $(if($ShouldPass){'pass'}else{$ExpectedCode})" -ForegroundColor Red
            $script:failed++
        }
    }
    Write-Host ""
}

# ============================================================================
# SCENARIO 1: Default Tenant (no customizations configured)
# ============================================================================
Write-Host "--- SCENARIO 1: Default Tenant (no customizations) ---" -ForegroundColor Yellow

Test-Request `
    -Name "Default tenant without customization header" `
    -TenantID "default-tenant" `
    -CustomID $null `
    -ShouldPass $true `
    -ExpectedCode $null

Test-Request `
    -Name "Default tenant WITH customization header (should reject)" `
    -TenantID "default-tenant" `
    -CustomID "CUST-001" `
    -ShouldPass $false `
    -ExpectedCode "CUSTOMIZATION_NOT_SUPPORTED"

# ============================================================================
# SCENARIO 2: Custom Tenant (has customizations configured)
# ============================================================================
Write-Host "--- SCENARIO 2: Custom Tenant (has customizations) ---" -ForegroundColor Yellow

Test-Request `
    -Name "Custom tenant WITHOUT customization header (SHOULD REJECT)" `
    -TenantID "custom-tenant" `
    -CustomID $null `
    -ShouldPass $false `
    -ExpectedCode "CUSTOMIZATION_ID_REQUIRED"

Test-Request `
    -Name "Custom tenant with VALID customization (CUST-001)" `
    -TenantID "custom-tenant" `
    -CustomID "CUST-001" `
    -ShouldPass $true `
    -ExpectedCode $null

Test-Request `
    -Name "Custom tenant with VALID customization (CUST-002)" `
    -TenantID "custom-tenant" `
    -CustomID "CUST-002" `
    -ShouldPass $true `
    -ExpectedCode $null

Test-Request `
    -Name "Custom tenant with VALID customization (CUST-003)" `
    -TenantID "custom-tenant" `
    -CustomID "CUST-003" `
    -ShouldPass $true `
    -ExpectedCode $null

Test-Request `
    -Name "Custom tenant with INVALID customization (should reject)" `
    -TenantID "custom-tenant" `
    -CustomID "INVALID-CUST" `
    -ShouldPass $false `
    -ExpectedCode "INVALID_CUSTOMIZATION_ID"

Test-Request `
    -Name "Custom tenant with EMPTY customization (should reject)" `
    -TenantID "custom-tenant" `
    -CustomID "" `
    -ShouldPass $false `
    -ExpectedCode "CUSTOMIZATION_ID_REQUIRED"

# ============================================================================
# SCENARIO 3: Edge Cases
# ============================================================================
Write-Host "--- SCENARIO 3: Edge Cases ---" -ForegroundColor Yellow

Test-Request `
    -Name "Non-existent tenant without customization" `
    -TenantID "non-existent-tenant" `
    -CustomID $null `
    -ShouldPass $true `
    -ExpectedCode $null

Test-Request `
    -Name "Non-existent tenant with customization (should reject)" `
    -TenantID "non-existent-tenant" `
    -CustomID "CUST-001" `
    -ShouldPass $false `
    -ExpectedCode "CUSTOMIZATION_NOT_SUPPORTED"

# ============================================================================
# Summary
# ============================================================================
Write-Host "`n=========== TEST SUMMARY ===========" -ForegroundColor Yellow
Write-Host "Total Tests: $($passed + $failed)" -ForegroundColor White
Write-Host "Passed: $passed" -ForegroundColor Green
Write-Host "Failed: $failed" -ForegroundColor Red
$passRate = [math]::Round(($passed / ($passed + $failed)) * 100, 1)
Write-Host "Pass Rate: $passRate%" -ForegroundColor $(if($failed -eq 0){"Green"}else{"Yellow"})

if ($failed -eq 0) {
    Write-Host "`n✅ ALL TESTS PASSED!" -ForegroundColor Green
    Write-Host "`nVALIDATION CONFIRMED:" -ForegroundColor Cyan
    Write-Host "  • Tenants with customizations MUST provide customization ID" -ForegroundColor White
    Write-Host "  • Requests without customization ID are REJECTED with 400" -ForegroundColor White
    Write-Host "  • Tenant-to-customization mapping is properly enforced" -ForegroundColor White
    exit 0
} else {
    Write-Host "`n❌ SOME TESTS FAILED!" -ForegroundColor Red
    exit 1
}
