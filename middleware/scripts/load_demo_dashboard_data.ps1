#!/usr/bin/env pwsh
# Load Demo Dashboard Data for VIVA Presentation
# This script populates the middleware dashboard with comprehensive demo data

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Loading Demo Dashboard Data" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Database connection parameters (from .env or defaults)
$DB_HOST = if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }
$DB_PORT = if ($env:DB_PORT) { $env:DB_PORT } else { "5432" }
$DB_NAME = if ($env:DB_NAME) { $env:DB_NAME } else { "api_gateway" }
$DB_USER = if ($env:DB_USER) { $env:DB_USER } else { "postgres" }
$DB_PASSWORD = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "postgres" }

Write-Host "📊 Database Configuration:" -ForegroundColor Yellow
Write-Host "   Host: ${DB_HOST}:${DB_PORT}" -ForegroundColor Gray
Write-Host "   Database: $DB_NAME" -ForegroundColor Gray
Write-Host "   User: $DB_USER" -ForegroundColor Gray
Write-Host ""

# Set PostgreSQL password environment variable
$env:PGPASSWORD = $DB_PASSWORD

# SQL file path
$SQL_FILE = Join-Path $PSScriptRoot "setup_demo_dashboard_data.sql"

if (-not (Test-Path $SQL_FILE)) {
    Write-Host "❌ Error: SQL file not found at $SQL_FILE" -ForegroundColor Red
    exit 1
}

Write-Host "📁 SQL File: $SQL_FILE" -ForegroundColor Green
Write-Host ""

# Check if psql is available
$psqlCommand = Get-Command psql -ErrorAction SilentlyContinue
if (-not $psqlCommand) {
    Write-Host "❌ Error: 'psql' command not found." -ForegroundColor Red
    Write-Host "   Please install PostgreSQL client tools or ensure they're in your PATH." -ForegroundColor Yellow
    Write-Host ""
    Write-Host "   Download from: https://www.postgresql.org/download/" -ForegroundColor Cyan
    exit 1
}

Write-Host "⏳ Executing SQL script..." -ForegroundColor Yellow
Write-Host ""

# Execute the SQL file
try {
    $output = psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -f $SQL_FILE 2>&1
    
    if ($LASTEXITCODE -eq 0) {
        Write-Host "✅ Demo data loaded successfully!" -ForegroundColor Green
        Write-Host ""
        Write-Host "========================================" -ForegroundColor Cyan
        Write-Host "  Dashboard Data Summary" -ForegroundColor Cyan
        Write-Host "========================================" -ForegroundColor Cyan
        Write-Host ""
        Write-Host "📊 Created Data:" -ForegroundColor Yellow
        Write-Host "   ✓ 5 Demo Tenants (different tiers & statuses)" -ForegroundColor Green
        Write-Host "   ✓ Tenant Configurations (rate limits, circuit breakers)" -ForegroundColor Green
        Write-Host "   ✓ 11 Customizations across tenants" -ForegroundColor Green
        Write-Host "   ✓ ~5,500 Metrics Logs (24h activity)" -ForegroundColor Green
        Write-Host "   ✓ System Health Status" -ForegroundColor Green
        Write-Host "   ✓ Route-based Policies" -ForegroundColor Green
        Write-Host ""
        Write-Host "🎯 Demo Tenants:" -ForegroundColor Yellow
        Write-Host "   1. healthcare-corp      (Enterprise - Active)" -ForegroundColor Cyan
        Write-Host "   2. fintech-startup      (Pro - Active)" -ForegroundColor Cyan
        Write-Host "   3. ecommerce-basic      (Basic - Active)" -ForegroundColor Cyan
        Write-Host "   4. edu-services         (Pro - Suspended)" -ForegroundColor Cyan
        Write-Host "   5. iot-solutions        (Enterprise - Active)" -ForegroundColor Cyan
        Write-Host ""
        Write-Host "🌐 Access Dashboard:" -ForegroundColor Yellow
        Write-Host "   http://localhost:5173" -ForegroundColor Cyan
        Write-Host ""
        Write-Host "📋 For detailed verification, check the SQL output above." -ForegroundColor Gray
        Write-Host ""
    } else {
        Write-Host "❌ Error loading demo data!" -ForegroundColor Red
        Write-Host ""
        Write-Host "Output:" -ForegroundColor Yellow
        Write-Host $output -ForegroundColor Gray
        exit 1
    }
} catch {
    Write-Host "❌ Exception occurred: $_" -ForegroundColor Red
    exit 1
} finally {
    # Clear password from environment
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
}

Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
