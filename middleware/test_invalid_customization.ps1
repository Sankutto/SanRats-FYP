# Test script for validating invalid customization ID rejection
# This tests the middleware's customization validation logic

$ErrorActionPreference = "Continue"
$baseUrl = "http://localhost:8080"

Write-Host "`n========================================" -ForegroundColor Yellow
Write-Host " INVALID CUSTOMIZATION ID TEST SUITE" -ForegroundColor Yellow
Write-Host "========================================`n" -ForegroundColor Yellow

# Test counters
$totalTests = 0
$passedTests = 0
$failedTests = 0

function Test-Endpoint {
    param (
        [string]$TestName,
        [string]$TenantID,
        [string]$CustomizationID,
        [int]$ExpectedStatus,
        [string]$ExpectedErrorCode
    )
    
    $global:totalTests++
    Write-Host "`n[$global:totalTests] Testing: $TestName" -ForegroundColor Cyan
    Write-Host "  Tenant: $TenantID" -ForegroundColor Gray
    if ($CustomizationID) {
        Write-Host "  Customization: $CustomizationID" -ForegroundColor Gray
    } else {
        Write-Host "  Customization: (none)" -ForegroundColor Gray
    }
    Write-Host "  Expected Status: $ExpectedStatus" -ForegroundColor Gray
    
    try {
        $headers = @{
            "X-Tenant-ID" = $TenantID
        }
        
        if ($CustomizationID) {
            $headers["X-Customization-ID"] = $CustomizationID
        }
        
        $url = "$baseUrl/api/v1/proxy/employees"
        
        $response = Invoke-WebRequest -Uri $url -Method GET -Headers $headers -ErrorAction SilentlyContinue
        $statusCode = $response.StatusCode
        $body = $response.Content | ConvertFrom-Json
        
    } catch {
        $statusCode = $_.Exception.Response.StatusCode.value__
        try {
            $body = $_.ErrorDetails.Message | ConvertFrom-Json
        } catch {
            $body = $null
        }
    }
    
    Write-Host "  Actual Status: $statusCode" -ForegroundColor $(if ($statusCode -eq $ExpectedStatus) { "Green" } else { "Red" })
    
    if ($statusCode -eq $ExpectedStatus) {
        if ($ExpectedErrorCode -and $body.code -eq $ExpectedErrorCode) {
            Write-Host "  ✅ PASSED - Status and error code match" -ForegroundColor Green
            $global:passedTests++
            
            # Display error response details
            if ($body) {
                Write-Host "  Response:" -ForegroundColor Gray
                Write-Host "    Code: $($body.code)" -ForegroundColor Gray
                Write-Host "    Error: $($body.error)" -ForegroundColor Gray
                if ($body.details) {
                    Write-Host "    Details:" -ForegroundColor Gray
                    $body.details | ConvertTo-Json -Compress | Write-Host -ForegroundColor Gray
                }
            }
        } elseif (-not $ExpectedErrorCode) {
            Write-Host "  ✅ PASSED - Status matches" -ForegroundColor Green
            $global:passedTests++
        } else {
            Write-Host "  ❌ FAILED - Status matches but error code doesn't (Expected: $ExpectedErrorCode, Got: $($body.code))" -ForegroundColor Red
            $global:failedTests++
        }
    } else {
        Write-Host "  ❌ FAILED - Status mismatch (Expected: $ExpectedStatus, Got: $statusCode)" -ForegroundColor Red
        $global:failedTests++
        if ($body) {
            Write-Host "  Response:" -ForegroundColor Gray
            $body | ConvertTo-Json | Write-Host -ForegroundColor Gray
        }
    }
}

Write-Host "Testing Middleware Customization Validation Logic..." -ForegroundColor White
Write-Host "Database State:" -ForegroundColor Yellow
Write-Host "  - default-tenant: has_customizations = false" -ForegroundColor Gray
Write-Host "  - custom-tenant: has_customizations = true" -ForegroundColor Gray
Write-Host "  - Valid Customizations: CUST-001, CUST-002, CUST-003, CUST-999" -ForegroundColor Gray
Write-Host ""

# =============================================================================
# TEST SUITE 1: Invalid Customization ID for Tenant WITH Customizations
# =============================================================================
Write-Host "`n═══════════════════════════════════════════════════════" -ForegroundColor Yellow
Write-Host " TEST SUITE 1: Invalid Customization IDs" -ForegroundColor Yellow
Write-Host "═══════════════════════════════════════════════════════" -ForegroundColor Yellow

Test-Endpoint `
    -TestName "Invalid customization ID: INVALID-001" `
    -TenantID "custom-tenant" `
    -CustomizationID "INVALID-001" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

Test-Endpoint `
    -TestName "Invalid customization ID: WRONG-ID-999" `
    -TenantID "custom-tenant" `
    -CustomizationID "WRONG-ID-999" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

Test-Endpoint `
    -TestName "Invalid customization ID: random-string" `
    -TenantID "custom-tenant" `
    -CustomizationID "random-string" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

Test-Endpoint `
    -TestName "Invalid customization ID: empty string" `
    -TenantID "custom-tenant" `
    -CustomizationID "" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_ID_REQUIRED"

Test-Endpoint `
    -TestName "SQL Injection attempt in customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-001' OR '1'='1" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

# =============================================================================
# TEST SUITE 2: Valid Customization IDs (Should PASS)
# =============================================================================
Write-Host "`n═══════════════════════════════════════════════════════" -ForegroundColor Yellow
Write-Host " TEST SUITE 2: Valid Customization IDs (Control)" -ForegroundColor Yellow
Write-Host "═══════════════════════════════════════════════════════" -ForegroundColor Yellow

Test-Endpoint `
    -TestName "Valid customization ID: CUST-001" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-001" `
    -ExpectedStatus 200 `
    -ExpectedErrorCode $null

Test-Endpoint `
    -TestName "Valid customization ID: CUST-002" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-002" `
    -ExpectedStatus 200 `
    -ExpectedErrorCode $null

Test-Endpoint `
    -TestName "Valid customization ID: CUST-999" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-999" `
    -ExpectedStatus 200 `
    -ExpectedErrorCode $null

# =============================================================================
# TEST SUITE 3: Missing Customization ID for Tenant WITH Customizations
# =============================================================================
Write-Host "`n═══════════════════════════════════════════════════════" -ForegroundColor Yellow
Write-Host " TEST SUITE 3: Missing Customization ID" -ForegroundColor Yellow
Write-Host "═══════════════════════════════════════════════════════" -ForegroundColor Yellow

Test-Endpoint `
    -TestName "Missing customization ID for custom-tenant" `
    -TenantID "custom-tenant" `
    -CustomizationID $null `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_ID_REQUIRED"

# =============================================================================
# TEST SUITE 4: Customization ID for Default Tenant (Should Reject)
# =============================================================================
Write-Host "`n═══════════════════════════════════════════════════════" -ForegroundColor Yellow
Write-Host " TEST SUITE 4: Customization ID for Default Tenant" -ForegroundColor Yellow
Write-Host "═══════════════════════════════════════════════════════" -ForegroundColor Yellow

Test-Endpoint `
    -TestName "Customization ID provided for default-tenant (should reject)" `
    -TenantID "default-tenant" `
    -CustomizationID "CUST-001" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_NOT_SUPPORTED"

# =============================================================================
# TEST SUITE 5: Non-existent Tenant
# =============================================================================
Write-Host "`n═══════════════════════════════════════════════════════" -ForegroundColor Yellow
Write-Host " TEST SUITE 5: Non-existent Tenant" -ForegroundColor Yellow
Write-Host "═══════════════════════════════════════════════════════" -ForegroundColor Yellow

Test-Endpoint `
    -TestName "Non-existent tenant with customization ID" `
    -TenantID "non-existent-tenant" `
    -CustomizationID "CUST-001" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_NOT_SUPPORTED"

# =============================================================================
# TEST SUITE 6: Edge Cases
# =============================================================================
Write-Host "`n═══════════════════════════════════════════════════════" -ForegroundColor Yellow
Write-Host " TEST SUITE 6: Edge Cases" -ForegroundColor Yellow
Write-Host "═══════════════════════════════════════════════════════" -ForegroundColor Yellow

Test-Endpoint `
    -TestName "Very long customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID ("X" * 500) `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

Test-Endpoint `
    -TestName "Special characters in customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-@#$%^&*()" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

Test-Endpoint `
    -TestName "Case sensitivity test (lowercase valid ID)" `
    -TenantID "custom-tenant" `
    -CustomizationID "cust-001" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID"

# =============================================================================
# SUMMARY
# =============================================================================
Write-Host "`n========================================" -ForegroundColor Yellow
Write-Host " TEST SUMMARY" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor Yellow
Write-Host "Total Tests: $totalTests" -ForegroundColor White
Write-Host "Passed: $passedTests" -ForegroundColor Green
Write-Host "Failed: $failedTests" -ForegroundColor $(if ($failedTests -gt 0) { "Red" } else { "Green" })

if ($failedTests -eq 0) {
    Write-Host "`n✅ ALL TESTS PASSED!" -ForegroundColor Green
    Write-Host "The middleware correctly rejects invalid customization IDs." -ForegroundColor Green
    exit 0
} else {
    Write-Host "`n❌ SOME TESTS FAILED!" -ForegroundColor Red
    Write-Host "Please review the failed tests above." -ForegroundColor Red
    exit 1
}
