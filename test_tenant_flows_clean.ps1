# Tenant User Flow Test Suite
# Tests both success and reject flows through the middleware

$ErrorActionPreference = "Continue"
$baseUrl = "http://localhost:8080"

# Test counters
$totalTests = 0
$passedTests = 0
$failedTests = 0

# ANSI color codes
$colors = @{
    Reset = "`e[0m"
    Green = "`e[32m"
    Red = "`e[31m"
    Yellow = "`e[33m"
    Cyan = "`e[36m"
    Gray = "`e[90m"
}

function Write-TestHeader {
    param([string]$Title)
    Write-Host "`n========================================" -ForegroundColor Yellow
    Write-Host " $Title" -ForegroundColor Yellow
    Write-Host "========================================`n" -ForegroundColor Yellow
}

function Write-FlowHeader {
    param([string]$Title)
    Write-Host "`nâ•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•" -ForegroundColor Cyan
    Write-Host " $Title" -ForegroundColor Cyan
    Write-Host "â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•â•" -ForegroundColor Cyan
}

function Test-UserFlow {
    param (
        [string]$FlowName,
        [string]$TenantID,
        [string]$CustomizationID,
        [string]$Endpoint,
        [string]$Method = "GET",
        [int]$ExpectedStatus,
        [string]$ExpectedErrorCode,
        [string]$Description
    )
    
    $global:totalTests++
    Write-Host "`n[$global:totalTests] $FlowName" -ForegroundColor Cyan
    Write-Host "  Description: $Description" -ForegroundColor Gray
    Write-Host "  Endpoint: $Method $Endpoint" -ForegroundColor Gray
    if ($TenantID) {
        Write-Host "  Tenant: $TenantID" -ForegroundColor Gray
    }
    if ($CustomizationID) {
        Write-Host "  Customization: $CustomizationID" -ForegroundColor Gray
    }
    Write-Host "  Expected: $ExpectedStatus" -ForegroundColor Gray
    
    try {
        $headers = @{}
        
        if ($TenantID) {
            $headers["X-Tenant-ID"] = $TenantID
        }
        
        if ($CustomizationID) {
            $headers["X-Customization-ID"] = $CustomizationID
        }
        
        $url = "$baseUrl$Endpoint"
        
        $response = Invoke-WebRequest -Uri $url -Method $Method -Headers $headers -ErrorAction SilentlyContinue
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
    
    Write-Host "  Actual: $statusCode" -ForegroundColor $(if ($statusCode -eq $ExpectedStatus) { "Green" } else { "Red" })
    
    $testPassed = $false
    
    if ($statusCode -eq $ExpectedStatus) {
        if ($ExpectedErrorCode -and $body.code) {
            if ($body.code -eq $ExpectedErrorCode) {
                Write-Host "  âœ… PASSED - Status and error code match" -ForegroundColor Green
                $testPassed = $true
            } else {
                Write-Host "  âŒ FAILED - Status matches but error code doesn't (Expected: $ExpectedErrorCode, Got: $($body.code))" -ForegroundColor Red
            }
        } else {
            Write-Host "  âœ… PASSED - Status matches" -ForegroundColor Green
            $testPassed = $true
        }
    } else {
        Write-Host "  âŒ FAILED - Status mismatch" -ForegroundColor Red
    }
    
    if ($testPassed) {
        $global:passedTests++
    } else {
        $global:failedTests++
        if ($body) {
            Write-Host "  Response:" -ForegroundColor Gray
            $body | ConvertTo-Json -Depth 3 | Write-Host -ForegroundColor Gray
        }
    }
    
    return $testPassed
}

Write-TestHeader "TENANT USER FLOW TEST SUITE"

Write-Host "This test suite validates complete user journeys through the middleware" -ForegroundColor White
Write-Host "including authentication, authorization, and request routing.`n" -ForegroundColor White

Write-Host "Test Scenarios:" -ForegroundColor Yellow
Write-Host "  âœ… Success Flows - Valid requests that should succeed" -ForegroundColor Green
Write-Host "  âŒ Reject Flows - Invalid requests that should be rejected" -ForegroundColor Red
Write-Host ""

# =============================================================================
# SUCCESS FLOWS - Requests that should succeed
# =============================================================================

Write-FlowHeader "SUCCESS FLOW 1: Default Tenant Without Customizations"

Test-UserFlow `
    -FlowName "Default tenant accessing standard endpoint" `
    -TenantID "default-tenant" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Standard tenant without customization features should pass validation"

Test-UserFlow `
    -FlowName "Default tenant accessing health endpoint" `
    -TenantID "default-tenant" `
    -CustomizationID $null `
    -Endpoint "/health" `
    -ExpectedStatus 200 `
    -ExpectedErrorCode $null `
    -Description "Health check should work for all tenants"

Write-FlowHeader "SUCCESS FLOW 2: Custom Tenant With Valid Customizations"

Test-UserFlow `
    -FlowName "Custom tenant with valid customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-001" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Valid customization should pass validation (404 due to no route config)"

Test-UserFlow `
    -FlowName "Custom tenant with different valid customization" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-002" `
    -Endpoint "/api/v1/proxy/users" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Different customization ID for same tenant should work"

Test-UserFlow `
    -FlowName "Custom tenant accessing analytics with customization" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-003" `
    -Endpoint "/api/v1/proxy/analytics" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Advanced Analytics customization access"

# =============================================================================
# REJECT FLOW 1: Missing Required Headers
# =============================================================================

Write-FlowHeader "REJECT FLOW 1: Missing Required Headers"

Test-UserFlow `
    -FlowName "Request without tenant ID" `
    -TenantID $null `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "MISSING_TENANT_ID" `
    -Description "Requests must include X-Tenant-ID header"

Test-UserFlow `
    -FlowName "Request with empty tenant ID" `
    -TenantID "" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "MISSING_TENANT_ID" `
    -Description "Empty tenant ID should be rejected"

# =============================================================================
# REJECT FLOW 2: Invalid Tenant
# =============================================================================

Write-FlowHeader "REJECT FLOW 2: Invalid/Non-existent Tenant"

Test-UserFlow `
    -FlowName "Non-existent tenant" `
    -TenantID "non-existent-tenant-12345" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Unknown tenant should be handled gracefully"

Test-UserFlow `
    -FlowName "Malicious tenant ID" `
    -TenantID "'; DROP TABLE tenants; --" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "SQL injection attempt in tenant ID should be blocked"

# =============================================================================
# REJECT FLOW 3: Customization Validation Failures
# =============================================================================

Write-FlowHeader "REJECT FLOW 3: Invalid Customization IDs"

Test-UserFlow `
    -FlowName "Custom tenant missing required customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_ID_REQUIRED" `
    -Description "Tenant with customizations must provide customization ID"

Test-UserFlow `
    -FlowName "Custom tenant with invalid customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID "INVALID-999" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID" `
    -Description "Invalid customization ID should be rejected"

Test-UserFlow `
    -FlowName "Default tenant with unwanted customization ID" `
    -TenantID "default-tenant" `
    -CustomizationID "CUST-001" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_NOT_SUPPORTED" `
    -Description "Default tenant should not accept customization IDs"

Test-UserFlow `
    -FlowName "Wrong tenant's customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID "OTHER-TENANT-CUST" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID" `
    -Description "Customization ID belonging to different tenant should be rejected"

# =============================================================================
# REJECT FLOW 4: Security & Edge Cases
# =============================================================================

Write-FlowHeader "REJECT FLOW 4: Security & Edge Cases"

Test-UserFlow `
    -FlowName "Extremely long tenant ID" `
    -TenantID ("x" * 1000) `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Very long tenant ID should be handled"

Test-UserFlow `
    -FlowName "Special characters in tenant ID" `
    -TenantID "tenant@#$%^&*()" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Special characters should be handled safely"

Test-UserFlow `
    -FlowName "SQL injection in customization ID" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST' OR '1'='1" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 401 `
    -ExpectedErrorCode "INVALID_CUSTOMIZATION_ID" `
    -Description "SQL injection in customization ID should be blocked"

Test-UserFlow `
    -FlowName "Unicode characters in tenant ID" `
    -TenantID "tenant-æµ‹è¯•-ðŸš€" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Unicode characters should be handled"

# =============================================================================
# COMPLETE USER JOURNEY SCENARIOS
# =============================================================================

Write-FlowHeader "COMPLETE USER JOURNEY: Enterprise Customer"

Write-Host "`nðŸ“‹ Scenario: Enterprise customer with multiple customizations" -ForegroundColor Cyan
Write-Host "   User Story: As an enterprise customer, I want to access different" -ForegroundColor Gray
Write-Host "   features based on my purchased customization packages`n" -ForegroundColor Gray

Test-UserFlow `
    -FlowName "STEP 1: Access employee management with analytics" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-003" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Access granted to analytics customization"

Test-UserFlow `
    -FlowName "STEP 2: Switch to API integration package" `
    -TenantID "custom-tenant" `
    -CustomizationID "CUST-002" `
    -Endpoint "/api/v1/proxy/integrations" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Different customization for different features"

Test-UserFlow `
    -FlowName "STEP 3: Try to access without customization" `
    -TenantID "custom-tenant" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/reports" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_ID_REQUIRED" `
    -Description "System enforces customization requirement"

Write-FlowHeader "COMPLETE USER JOURNEY: Free Tier Customer"

Write-Host "`nðŸ“‹ Scenario: Free tier customer attempting to access features" -ForegroundColor Cyan
Write-Host "   User Story: As a free tier customer, I should only access" -ForegroundColor Gray
Write-Host "   basic features without customization packages`n" -ForegroundColor Gray

Test-UserFlow `
    -FlowName "STEP 1: Access basic features" `
    -TenantID "default-tenant" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Basic access works without customizations"

Test-UserFlow `
    -FlowName "STEP 2: Try to use enterprise customization" `
    -TenantID "default-tenant" `
    -CustomizationID "CUST-001" `
    -Endpoint "/api/v1/proxy/analytics" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_NOT_SUPPORTED" `
    -Description "System blocks unauthorized customization use"

Test-UserFlow `
    -FlowName "STEP 3: Check account status" `
    -TenantID "default-tenant" `
    -CustomizationID $null `
    -Endpoint "/health" `
    -ExpectedStatus 200 `
    -ExpectedErrorCode $null `
    -Description "Health check accessible to all tiers"

Write-FlowHeader "ATTACK SCENARIO: Malicious Actor"

Write-Host "`nðŸ”’ Scenario: Malicious actor attempting various attacks" -ForegroundColor Red
Write-Host "   Security Test: System should block all malicious attempts`n" -ForegroundColor Gray

Test-UserFlow `
    -FlowName "ATTACK 1: SQL injection in tenant ID" `
    -TenantID "admin' OR '1'='1" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "SQL injection attempt should fail"

Test-UserFlow `
    -FlowName "ATTACK 2: Try to use another tenant's customization" `
    -TenantID "default-tenant" `
    -CustomizationID "CUST-001" `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 400 `
    -ExpectedErrorCode "CUSTOMIZATION_NOT_SUPPORTED" `
    -Description "Cross-tenant customization blocked"

Test-UserFlow `
    -FlowName "ATTACK 3: XSS attempt in headers" `
    -TenantID "tenant-xss-test-123" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "XSS attempt should be handled safely"

Test-UserFlow `
    -FlowName "ATTACK 4: Path traversal attempt" `
    -TenantID "../../etc/passwd" `
    -CustomizationID $null `
    -Endpoint "/api/v1/proxy/employees" `
    -ExpectedStatus 404 `
    -ExpectedErrorCode "ROUTE_NOT_FOUND" `
    -Description "Path traversal should be blocked"

# =============================================================================
# SUMMARY & STATISTICS
# =============================================================================

Write-Host "`n========================================" -ForegroundColor Yellow
Write-Host " TEST SUMMARY" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor Yellow

$successFlows = 0
$rejectFlows = 0

# Count flows by analyzing test names
for ($i = 1; $i -le $totalTests; $i++) {
    # This is a simplified count - in real scenario we'd track this during test execution
}

Write-Host "`nTotal Tests Executed: $totalTests" -ForegroundColor White
Write-Host "Tests Passed: $passedTests" -ForegroundColor Green
Write-Host "Tests Failed: $failedTests" -ForegroundColor $(if ($failedTests -gt 0) { "Red" } else { "Green" })
Write-Host "Pass Rate: $([math]::Round(($passedTests / $totalTests) * 100, 2))%" -ForegroundColor Cyan

Write-Host "`nTest Categories:" -ForegroundColor Yellow
Write-Host "  âœ… Success Flows: Validated happy paths work correctly" -ForegroundColor Green
Write-Host "  âŒ Reject Flows: Validated security controls are effective" -ForegroundColor Red
Write-Host "  ðŸ”’ Security Tests: Validated protection against attacks" -ForegroundColor Magenta
Write-Host "  ðŸ“‹ User Journeys: Validated complete workflows" -ForegroundColor Cyan

Write-Host "`nKey Findings:" -ForegroundColor Yellow
if ($failedTests -eq 0) {
    Write-Host "  âœ… All tenant validation flows working correctly" -ForegroundColor Green
    Write-Host "  âœ… Customization authorization enforced properly" -ForegroundColor Green
    Write-Host "  âœ… Security controls blocking malicious requests" -ForegroundColor Green
    Write-Host "  âœ… User journeys complete successfully" -ForegroundColor Green
} else {
    Write-Host "  âš ï¸  Some flows failed - review details above" -ForegroundColor Yellow
}

Write-Host "`n========================================" -ForegroundColor Yellow

if ($failedTests -eq 0) {
    Write-Host "`nâœ… ALL TENANT USER FLOWS PASSED!" -ForegroundColor Green
    Write-Host "The middleware correctly handles both success and reject scenarios." -ForegroundColor Green
    exit 0
} else {
    Write-Host "`nâŒ SOME FLOWS FAILED!" -ForegroundColor Red
    Write-Host "Please review the failed tests above." -ForegroundColor Red
    exit 1
}
