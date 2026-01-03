#!/usr/bin/env pwsh
# Docker Setup Validation Script for SanRats Backend

$ErrorActionPreference = "Continue"

Write-Host "================================" -ForegroundColor Blue
Write-Host "SanRats Backend - Docker Setup Validation" -ForegroundColor Blue
Write-Host "================================" -ForegroundColor Blue
Write-Host ""

$allPassed = $true

# Function to print test results
function Test-Result {
    param(
        [bool]$passed,
        [string]$testName
    )
    if ($passed) {
        Write-Host "[PASS] " -ForegroundColor Green -NoNewline
        Write-Host $testName
    } else {
        Write-Host "[FAIL] " -ForegroundColor Red -NoNewline
        Write-Host $testName
        $script:allPassed = $false
    }
}

# Test 1: Docker is installed
Write-Host "Testing prerequisites..." -ForegroundColor Yellow
try {
    $dockerVersion = docker --version 2>&1
    Test-Result ($LASTEXITCODE -eq 0) "Docker is installed: $dockerVersion"
} catch {
    Test-Result $false "Docker is installed"
}

# Test 2: Docker is running
try {
    docker info 2>&1 | Out-Null
    Test-Result ($LASTEXITCODE -eq 0) "Docker daemon is running"
} catch {
    Test-Result $false "Docker daemon is running"
}

# Test 3: Docker Compose is available
try {
    $composeVersion = docker-compose --version 2>&1
    Test-Result ($LASTEXITCODE -eq 0) "Docker Compose is available: $composeVersion"
} catch {
    Test-Result $false "Docker Compose is available"
}

Write-Host ""
Write-Host "Testing Docker configuration files..." -ForegroundColor Yellow

# Test 4: Dockerfile exists
$dockerfileExists = Test-Path "Dockerfile"
Test-Result $dockerfileExists "Dockerfile exists"

# Test 5: docker-compose.yml exists
$composeExists = Test-Path "docker-compose.yml"
Test-Result $composeExists "docker-compose.yml exists"

# Test 6: docker-compose.dev.yml exists
$composeDevExists = Test-Path "docker-compose.dev.yml"
Test-Result $composeDevExists "docker-compose.dev.yml exists"

# Test 7: .dockerignore exists
$dockerignoreExists = Test-Path ".dockerignore"
Test-Result $dockerignoreExists ".dockerignore exists"

# Test 8: .env.example exists
$envExampleExists = Test-Path ".env.example"
Test-Result $envExampleExists ".env.example exists"

# Test 9: Init scripts exist
$initScriptsExist = Test-Path "docker/init-scripts/init-tenants.sql"
Test-Result $initScriptsExist "Database init scripts exist"

Write-Host ""
Write-Host "Testing docker-compose.yml syntax..." -ForegroundColor Yellow

# Test 10: Validate docker-compose.yml
try {
    docker-compose config 2>&1 | Out-Null
    Test-Result ($LASTEXITCODE -eq 0) "docker-compose.yml syntax is valid"
} catch {
    Test-Result $false "docker-compose.yml syntax is valid"
}

Write-Host ""
Write-Host "Checking ports availability..." -ForegroundColor Yellow

# Test 11: Check if ports are available
$requiredPorts = @(5432, 6379, 8081, 8082, 8083, 8084, 8085, 8091, 8092, 8093)
foreach ($port in $requiredPorts) {
    try {
        $connection = Test-NetConnection -ComputerName localhost -Port $port -WarningAction SilentlyContinue -InformationLevel Quiet
        $portAvailable = -not $connection
        Test-Result $portAvailable "Port $port is available"
    } catch {
        # Port is available if connection fails
        Test-Result $true "Port $port is available"
    }
}

Write-Host ""
Write-Host "Checking Maven configuration..." -ForegroundColor Yellow

# Test 12: pom.xml exists
$pomExists = Test-Path "pom.xml"
Test-Result $pomExists "Parent pom.xml exists"

# Test 13: Required modules exist
$modules = @(
    "common",
    "extension-point-sdk",
    "tabepm-service",
    "employee-service",
    "leave-service",
    "attendance-service",
    "payroll-service",
    "techcorp-customizations",
    "healthcare-customizations",
    "manufacturing-customizations"
)

foreach ($module in $modules) {
    $moduleExists = Test-Path "$module/pom.xml"
    Test-Result $moduleExists "Module $module/pom.xml exists"
}

Write-Host ""
Write-Host "================================" -ForegroundColor Blue

if ($allPassed) {
    Write-Host "All checks passed! ✅" -ForegroundColor Green
    Write-Host ""
    Write-Host "You can now start the services with:" -ForegroundColor Cyan
    Write-Host "  docker-compose up -d" -ForegroundColor White
    Write-Host ""
    Write-Host "Or use the helper script:" -ForegroundColor Cyan
    Write-Host "  .\docker-manage.bat start" -ForegroundColor White
    exit 0
} else {
    Write-Host "Some checks failed! ❌" -ForegroundColor Red
    Write-Host ""
    Write-Host "Please fix the issues above before proceeding." -ForegroundColor Yellow
    exit 1
}
