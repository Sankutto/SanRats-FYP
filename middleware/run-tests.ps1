# SAN-RATS Middleware - Test Runner Script
# This script runs all tests locally with proper setup

param(
    [Parameter()]
    [ValidateSet('unit', 'integration', 'all', 'coverage')]
    [string]$TestType = 'all',
    
    [Parameter()]
    [switch]$SkipDocker,
    
    [Parameter()]
    [switch]$Verbose
)

$ErrorActionPreference = "Continue"
$ScriptDir = $PSScriptRoot
$CoverageDir = Join-Path $ScriptDir "coverage"

function Write-Success { Write-Host $args -ForegroundColor Green }
function Write-Info { Write-Host $args -ForegroundColor Cyan }
function Write-Warn { Write-Host $args -ForegroundColor Yellow }
function Write-Err { Write-Host $args -ForegroundColor Red }

Write-Info "=================================="
Write-Info "  SAN-RATS Middleware Test Runner"
Write-Info "=================================="
Write-Info ""

Write-Info "Checking prerequisites..."
$goVersion = go version 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Err "Go is not installed or not in PATH"
    exit 1
}
Write-Success "Go installed: $goVersion"

if (-not $SkipDocker) {
    $dockerStatus = docker ps 2>$null
    if ($LASTEXITCODE -ne 0) {
        Write-Warn "Docker is not running. Start Docker Desktop and try again."
        Write-Info "Or run with -SkipDocker to run unit tests only"
        exit 1
    }
    Write-Success "Docker is running"
}

if (-not (Test-Path $CoverageDir)) {
    New-Item -ItemType Directory -Path $CoverageDir | Out-Null
}

function Run-UnitTests {
    Write-Info ""
    Write-Info "Running Unit Tests..."
    Write-Info "========================"
    
    $testArgs = @(
        "./internal/policy",
        "./internal/registry",
        "./internal/resolution",
        "./pkg/opa",
        "-short"
    )
    
    if ($Verbose) {
        $testArgs += "-v"
    }
    
    if ($TestType -eq 'coverage' -or $TestType -eq 'all') {
        $testArgs += "-coverprofile=$CoverageDir/coverage_unit.out"
        $testArgs += "-covermode=atomic"
    }
    
    & go test $testArgs
    
    if ($LASTEXITCODE -eq 0) {
        Write-Success "Unit tests passed"
        return $true
    } else {
        Write-Err "Unit tests failed"
        return $false
    }
}

function Start-DockerServices {
    Write-Info ""
    Write-Info "Starting Docker test services..."
    Write-Info "================================="
    
    & docker-compose -f docker-compose.test.yml up -d postgres redis opa
    
    if ($LASTEXITCODE -ne 0) {
        Write-Err "Failed to start Docker services"
        return $false
    }
    
    Write-Info "Waiting for services to be healthy..."
    Start-Sleep -Seconds 10
    
    $containers = docker ps --filter "name=sanrats" --format "{{.Names}} - {{.Status}}"
    Write-Success "Services started:"
    $containers | ForEach-Object { Write-Info "  $_" }
    
    return $true
}

function Stop-DockerServices {
    Write-Info ""
    Write-Info "Stopping Docker services..."
    & docker-compose -f docker-compose.test.yml down -v | Out-Null
    Write-Success "Services stopped"
}

function Run-IntegrationTests {
    Write-Info ""
    Write-Info "Running Integration Tests..."
    Write-Info "============================="
    
    $env:DATABASE_URL = "postgresql://test:test@localhost:5432/testdb?sslmode=disable"
    $env:REDIS_ADDR = "localhost:6379"
    $env:OPA_URL = "http://localhost:8181"
    
    $testArgs = @(
        "./test/integration/...",
        "-timeout", "10m"
    )
    
    if ($Verbose) {
        $testArgs += "-v"
    }
    
    if ($TestType -eq 'coverage' -or $TestType -eq 'all') {
        $testArgs += "-coverprofile=$CoverageDir/coverage_integration.out"
    }
    
    & go test $testArgs
    
    if ($LASTEXITCODE -eq 0) {
        Write-Success "Integration tests passed"
        return $true
    } else {
        Write-Err "Integration tests failed"
        return $false
    }
}

function Generate-CoverageReport {
    Write-Info ""
    Write-Info "Generating Coverage Report..."
    Write-Info "=============================="
    
    $unitCoverage = Join-Path $CoverageDir "coverage_unit.out"
    
    if (-not (Test-Path $unitCoverage)) {
        Write-Warn "No coverage files found"
        return
    }
    
    Write-Info "Coverage by package:"
    & go tool cover -func=$unitCoverage | Select-Object -Last 10
    
    $htmlReport = Join-Path $CoverageDir "coverage.html"
    & go tool cover -html=$unitCoverage -o $htmlReport
    
    if (Test-Path $htmlReport) {
        Write-Success "Coverage report generated at: $htmlReport"
        Write-Info "Opening coverage report in browser..."
        Start-Process $htmlReport
    }
}

$overallSuccess = $true

try {
    Push-Location $ScriptDir
    
    switch ($TestType) {
        'unit' {
            $overallSuccess = Run-UnitTests
        }
        'integration' {
            if (-not $SkipDocker) {
                if (-not (Start-DockerServices)) {
                    exit 1
                }
            }
            $overallSuccess = Run-IntegrationTests
            if (-not $SkipDocker) {
                Stop-DockerServices
            }
        }
        'all' {
            $unitSuccess = Run-UnitTests
            
            $integrationSuccess = $true
            if (-not $SkipDocker) {
                if (Start-DockerServices) {
                    $integrationSuccess = Run-IntegrationTests
                    Stop-DockerServices
                } else {
                    $integrationSuccess = $false
                }
            }
            
            $overallSuccess = $unitSuccess -and $integrationSuccess
        }
        'coverage' {
            $unitSuccess = Run-UnitTests
            
            $integrationSuccess = $true
            if (-not $SkipDocker) {
                if (Start-DockerServices) {
                    $integrationSuccess = Run-IntegrationTests
                    Stop-DockerServices
                } else {
                    $integrationSuccess = $false
                }
            }
            
            $overallSuccess = $unitSuccess -and $integrationSuccess
            
            if ($overallSuccess) {
                Generate-CoverageReport
            }
        }
    }
    
    Write-Info ""
    Write-Info "=================================="
    if ($overallSuccess) {
        Write-Success "All tests passed successfully!"
    } else {
        Write-Err "Some tests failed"
    }
    Write-Info "=================================="
    Write-Info ""
    
} finally {
    Pop-Location
}

exit $(if ($overallSuccess) { 0 } else { 1 })
