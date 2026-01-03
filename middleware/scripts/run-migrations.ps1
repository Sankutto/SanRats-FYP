#!/usr/bin/env pwsh
# Database Migration Runner
# Runs SQL migration files in order

$ErrorActionPreference = "Stop"

# Configuration
$DB_HOST = if ($env:POSTGRES_HOST) { $env:POSTGRES_HOST } else { "localhost" }
$DB_PORT = if ($env:POSTGRES_PORT) { $env:POSTGRES_PORT } else { "5432" }
$DB_NAME = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { "sanratsdb" }
$DB_USER = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "postgres" }
$DB_PASSWORD = if ($env:POSTGRES_PASSWORD) { $env:POSTGRES_PASSWORD } else { "root" }

$MIGRATIONS_DIR = "scripts/migrations"

Write-Host "================================" -ForegroundColor Cyan
Write-Host "Database Migration Runner" -ForegroundColor Cyan
Write-Host "================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Database: $DB_HOST:$DB_PORT/$DB_NAME" -ForegroundColor Yellow
Write-Host "Migrations Directory: $MIGRATIONS_DIR" -ForegroundColor Yellow
Write-Host ""

# Check if running in Docker
$USE_DOCKER = $false
if (Get-Command docker -ErrorAction SilentlyContinue) {
    $containerRunning = docker ps --filter "name=sanrats-postgres" --format "{{.Names}}" 2>$null
    if ($containerRunning) {
        $USE_DOCKER = $true
        Write-Host "✓ Using Docker container: $containerRunning" -ForegroundColor Green
    }
}

# Function to run SQL file
function Run-Migration {
    param (
        [string]$FilePath
    )
    
    $fileName = Split-Path -Leaf $FilePath
    Write-Host "Running migration: $fileName" -ForegroundColor Cyan
    
    try {
        if ($USE_DOCKER) {
            Get-Content $FilePath | docker compose exec -T postgres psql -U $DB_USER -d $DB_NAME
        } else {
            # Direct connection (requires psql installed)
            $env:PGPASSWORD = $DB_PASSWORD
            Get-Content $FilePath | psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME
        }
        Write-Host "✓ $fileName completed successfully" -ForegroundColor Green
        return $true
    } catch {
        Write-Host "✗ $fileName failed: $_" -ForegroundColor Red
        return $false
    }
}

# Get all migration files
if (-not (Test-Path $MIGRATIONS_DIR)) {
    Write-Host "Error: Migrations directory not found: $MIGRATIONS_DIR" -ForegroundColor Red
    exit 1
}

$migrations = Get-ChildItem -Path $MIGRATIONS_DIR -Filter "*.sql" | Sort-Object Name

if ($migrations.Count -eq 0) {
    Write-Host "No migration files found in $MIGRATIONS_DIR" -ForegroundColor Yellow
    exit 0
}

Write-Host "Found $($migrations.Count) migration files" -ForegroundColor Cyan
Write-Host ""

# Run initial schema first
$initMigration = $migrations | Where-Object { $_.Name -match "^000_init_schema\.sql$" }
if ($initMigration) {
    if (-not (Run-Migration -FilePath $initMigration.FullName)) {
        Write-Host ""
        Write-Host "Migration failed. Stopping..." -ForegroundColor Red
        exit 1
    }
    Write-Host ""
}

# Run other migrations
$otherMigrations = $migrations | Where-Object { $_.Name -notmatch "^000_init_schema\.sql$" }
foreach ($migration in $otherMigrations) {
    # Skip if user wants to run only init
    if ($args -contains "--init-only") {
        continue
    }
    
    if (-not (Run-Migration -FilePath $migration.FullName)) {
        Write-Host ""
        Write-Host "Migration failed: $($migration.Name)" -ForegroundColor Red
        Write-Host "You may need to manually review and fix this migration." -ForegroundColor Yellow
        Write-Host ""
        # Don't exit, continue with other migrations
    }
    Write-Host ""
}

Write-Host "================================" -ForegroundColor Cyan
Write-Host "Migration process completed" -ForegroundColor Green
Write-Host "================================" -ForegroundColor Cyan
