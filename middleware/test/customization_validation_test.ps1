# Comprehensive Customization Validation Test Suite (PowerShell)
# Tests all scenarios for customization ID validation

$API_BASE = "http://localhost:8080/api/v1"
$MOCK_BACKEND = "http://localhost:8081"

# Test counters
$script:TESTS_PASSED = 0
$script:TESTS_FAILED = 0
$script:TOTAL_TESTS = 0

# Function to print test header
function Print-TestHeader {
    param($Number, $Description)
    Write-Host "`n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━" -ForegroundColor Blue
    $testLabel = "TEST $Number"
    Write-Host "$testLabel : $Description" -ForegroundColor Blue
    Write-Host "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━" -ForegroundColor Blue
}

# Function to assert HTTP status
function Assert-Status {
    param($Expected, $Actual, $TestName)
    
    $script:TOTAL_TESTS++
    
    if ($Actual -eq $Expected) {
        Write-Host "✓ PASS: $TestName (Status: $Actual)" -ForegroundColor Green
        $script:TESTS_PASSED++
    } else {
        Write-Host "✗ FAIL: $TestName (Expected: $Expected, Got: $Actual)" -ForegroundColor Red
        $script:TESTS_FAILED++
    }
}

# Function to check response contains text
function Assert-Contains {
    param($Text, $Response, $TestName)
    
    $script:TOTAL_TESTS++
    
    if ($Response -like "*$Text*") {
        Write-Host "✓ PASS: $TestName (Contains: '$Text')" -ForegroundColor Green
        $script:TESTS_PASSED++
    } else {
        Write-Host "✗ FAIL: $TestName (Should contain: '$Text')" -ForegroundColor Red
        $script:TESTS_FAILED++
    }
}

# Function to make HTTP request
function Invoke-TestRequest {
    param(
        [string]$Method = "GET",
        [string]$Endpoint,
        [hashtable]$Headers = @{},
        [string]$Body = $null
    )
    
    try {
        $params = @{
            Uri = "$API_BASE$Endpoint"
            Method = $Method
            Headers = $Headers
            UseBasicParsing = $true
        }
        
        if ($Body) {
            $params.Body = $Body
            if (-not $Headers.ContainsKey("Content-Type")) {
                $params.Headers["Content-Type"] = "application/json"
            }
        }
        
        $response = Invoke-WebRequest @params -ErrorAction Stop
        return @{
            Status = $response.StatusCode
            Body = $response.Content
        }
    } catch {
        $statusCode = 500
        if ($_.Exception.Response) {
            $statusCode = [int]$_.Exception.Response.StatusCode
        }
        
        $body = ""
        if ($_.Exception.Response) {
            $stream = $_.Exception.Response.GetResponseStream()
            $reader = New-Object System.IO.StreamReader($stream)
            $body = $reader.ReadToEnd()
        }
        
        return @{
            Status = $statusCode
            Body = $body
        }
    }
}

Write-Host "`n╔══════════════════════════════════════════════════════════════╗" -ForegroundColor Yellow
Write-Host "║   CUSTOMIZATION VALIDATION TEST SUITE                        ║" -ForegroundColor Yellow
Write-Host "║   Testing all scenarios for customization ID validation      ║" -ForegroundColor Yellow
Write-Host "╚══════════════════════════════════════════════════════════════╝" -ForegroundColor Yellow

Write-Host "`nWaiting for services to be ready..." -ForegroundColor Cyan
Start-Sleep -Seconds 2

# ============================================================================
# SCENARIO 1: Default Tenant (NO customizations configured)
# ============================================================================

Print-TestHeader "1.1" "Default Tenant WITHOUT Customization ID (SHOULD SUCCEED)"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{"X-Tenant-ID" = "default-tenant"}
Assert-Status 200 $result.Status "Request without customization ID to default tenant"
Write-Host "Response: $($result.Body.Substring(0, [Math]::Min(200, $result.Body.Length)))..."

Print-TestHeader "1.2" "Default Tenant WITH Customization ID (SHOULD FAIL)"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "default-tenant"
    "X-Customization-ID" = "CUST-001"
}
Assert-Status 400 $result.Status "Request with customization ID to tenant without customizations"
Assert-Contains "CUSTOMIZATION_NOT_SUPPORTED" $result.Body "Error code check"
Write-Host "Response: $($result.Body)"

# ============================================================================
# SCENARIO 2: Custom Tenant (HAS customizations configured)
# ============================================================================

Print-TestHeader "2.1" "Custom Tenant WITHOUT Customization ID (SHOULD FAIL)"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{"X-Tenant-ID" = "custom-tenant"}
Assert-Status 400 $result.Status "Request without customization ID to custom tenant"
Assert-Contains "CUSTOMIZATION_ID_REQUIRED" $result.Body "Error code check"
Write-Host "Response: $($result.Body)"

Print-TestHeader "2.2" "Custom Tenant WITH VALID Customization ID (SHOULD SUCCEED)"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "custom-tenant"
    "X-Customization-ID" = "CUST-001"
}
Assert-Status 200 $result.Status "Request with valid customization ID"
Write-Host "Response: $($result.Body.Substring(0, [Math]::Min(200, $result.Body.Length)))..."

Print-TestHeader "2.3" "Custom Tenant WITH INVALID Customization ID (SHOULD FAIL)"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "custom-tenant"
    "X-Customization-ID" = "INVALID-999"
}
Assert-Status 401 $result.Status "Request with invalid customization ID"
Assert-Contains "INVALID_CUSTOMIZATION_ID" $result.Body "Error code check"
Write-Host "Response: $($result.Body)"

# ============================================================================
# SCENARIO 3: Multiple Valid Customization IDs
# ============================================================================

Print-TestHeader "3.1" "Custom Tenant - Test Multiple Valid Customization IDs"
$validCustomizations = @("CUST-001", "CUST-002", "CUST-003", "CUST-999")
foreach ($custId in $validCustomizations) {
    Write-Host "`n  Testing: $custId" -ForegroundColor Cyan
    $result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{
        "X-Tenant-ID" = "custom-tenant"
        "X-Customization-ID" = $custId
    }
    Assert-Status 200 $result.Status "  Customization ID: $custId"
}

# ============================================================================
# SCENARIO 4: Edge Cases
# ============================================================================

Print-TestHeader "4.1" "Missing Tenant ID (SHOULD FAIL - handled by tenant context middleware)"
$result = Invoke-TestRequest -Endpoint "/proxy/users"
Write-Host "Status: $($result.Status)"
Write-Host "Response: $($result.Body)"

Print-TestHeader "4.2" "Empty Customization ID Header"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "custom-tenant"
    "X-Customization-ID" = ""
}
Assert-Status 400 $result.Status "Empty customization ID should be treated as missing"
Write-Host "Response: $($result.Body)"

Print-TestHeader "4.3" "Case Sensitivity Test"
$result = Invoke-TestRequest -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "custom-tenant"
    "X-Customization-ID" = "cust-001"
}
Assert-Status 401 $result.Status "Lowercase customization ID should fail (case-sensitive)"
Write-Host "Response: $($result.Body)"

# ============================================================================
# SCENARIO 5: Different HTTP Methods
# ============================================================================

Print-TestHeader "5.1" "POST Request - Default Tenant Without Customization"
$result = Invoke-TestRequest -Method POST -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "default-tenant"
} -Body '{"name":"test"}'
Assert-Status 200 $result.Status "POST to default tenant without customization ID"

Print-TestHeader "5.2" "POST Request - Custom Tenant With Valid Customization"
$result = Invoke-TestRequest -Method POST -Endpoint "/proxy/users" -Headers @{
    "X-Tenant-ID" = "custom-tenant"
    "X-Customization-ID" = "CUST-001"
} -Body '{"name":"test"}'
Assert-Status 200 $result.Status "POST to custom tenant with valid customization ID"

Print-TestHeader "5.3" "PUT Request - Custom Tenant Without Customization (SHOULD FAIL)"
$result = Invoke-TestRequest -Method PUT -Endpoint "/proxy/users/1" -Headers @{
    "X-Tenant-ID" = "custom-tenant"
} -Body '{"name":"test"}'
Assert-Status 400 $result.Status "PUT to custom tenant without customization ID"

# ============================================================================
# Test Summary
# ============================================================================

Write-Host "`n╔══════════════════════════════════════════════════════════════╗" -ForegroundColor Yellow
Write-Host "║                      TEST SUMMARY                            ║" -ForegroundColor Yellow
Write-Host "╚══════════════════════════════════════════════════════════════╝" -ForegroundColor Yellow

Write-Host "`nTotal Tests:  " -NoNewline
Write-Host "$script:TOTAL_TESTS" -ForegroundColor Blue

Write-Host "Passed:       " -NoNewline
Write-Host "$script:TESTS_PASSED" -ForegroundColor Green

Write-Host "Failed:       " -NoNewline
Write-Host "$script:TESTS_FAILED" -ForegroundColor Red

if ($script:TESTS_FAILED -eq 0) {
    Write-Host "`n[PASS] ALL TESTS PASSED!" -ForegroundColor Green
    exit 0
} else {
    Write-Host "`n[FAIL] SOME TESTS FAILED" -ForegroundColor Red
    exit 1
}
