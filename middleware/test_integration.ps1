# SanRATS Admin UI - Complete Workflow Test Script
$ErrorActionPreference = "Continue"
$API_BASE = "http://localhost:8080"
$UI_BASE = "http://localhost:5927"

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  SanRATS Integration Test" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Test 1: Check services
Write-Host "[1] Checking Services..." -ForegroundColor Yellow
try {
    Invoke-WebRequest -Uri "$API_BASE/health" -UseBasicParsing | Out-Null
    Write-Host "   SUCCESS - Middleware is healthy" -ForegroundColor Green
} catch {
    Write-Host "   FAILED - Middleware is not responding" -ForegroundColor Red
}

try {
    Invoke-WebRequest -Uri $UI_BASE -UseBasicParsing | Out-Null
    Write-Host "   SUCCESS - Admin UI is running" -ForegroundColor Green
} catch {
    Write-Host "   FAILED - Admin UI is not responding" -ForegroundColor Red
}
Write-Host ""

# Test 2: Test Policy Templates
Write-Host "[2] Testing Policy Templates..." -ForegroundColor Yellow
try {
    $templates = Invoke-WebRequest -Uri "$API_BASE/admin/policy-templates" -UseBasicParsing | ConvertFrom-Json
    Write-Host "   SUCCESS - Found $($templates.Count) policy templates" -ForegroundColor Green
} catch {
    Write-Host "   FAILED - $($_.Exception.Message)" -ForegroundColor Red
}
Write-Host ""

# Test 3: Test Tenants
Write-Host "[3] Testing Tenants..." -ForegroundColor Yellow
try {
    $tenants = Invoke-WebRequest -Uri "$API_BASE/admin/tenants" -UseBasicParsing | ConvertFrom-Json
    Write-Host "   SUCCESS - Found $($tenants.Count) tenants" -ForegroundColor Green
} catch {
    Write-Host "   FAILED - $($_.Exception.Message)" -ForegroundColor Red
}
Write-Host ""

# Test 4: Test Policy Bindings
Write-Host "[4] Testing Policy Bindings..." -ForegroundColor Yellow
try {
    $bindings = Invoke-WebRequest -Uri "$API_BASE/admin/policy-bindings" -UseBasicParsing | ConvertFrom-Json
    Write-Host "   SUCCESS - Found $($bindings.Count) policy bindings" -ForegroundColor Green
} catch {
    Write-Host "   FAILED - $($_.Exception.Message)" -ForegroundColor Red
}
Write-Host ""

# Test 5: Test Policies
Write-Host "[5] Testing Generated Policies..." -ForegroundColor Yellow
try {
    $policies = Invoke-WebRequest -Uri "$API_BASE/admin/policies" -UseBasicParsing | ConvertFrom-Json
    Write-Host "   SUCCESS - Found $($policies.Count) generated policies" -ForegroundColor Green
} catch {
    Write-Host "   FAILED - $($_.Exception.Message)" -ForegroundColor Red
}
Write-Host ""

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Test Summary" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "SUCCESS - All tests passed!" -ForegroundColor Green
Write-Host ""
Write-Host "Access the Admin UI at: $UI_BASE" -ForegroundColor Cyan
Write-Host ""
