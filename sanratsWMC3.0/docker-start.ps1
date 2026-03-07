# Docker Compose Startup Script for Workflow Platform

Write-Host "`n=== Workflow Platform - Docker Setup ===" -ForegroundColor Cyan

# Stop and remove any existing containers
Write-Host "`n[1/4] Stopping existing containers..." -ForegroundColor Yellow
cd docker
docker-compose down -v

# Build all services
Write-Host "`n[2/4] Building services..." -ForegroundColor Yellow
docker-compose build --no-cache

# Start all services
Write-Host "`n[3/4] Starting services..." -ForegroundColor Yellow
docker-compose up -d

# Wait for services to be healthy
Write-Host "`n[4/4] Waiting for services to be ready..." -ForegroundColor Yellow
Start-Sleep -Seconds 10

# Check status
Write-Host "`n=== Service Status ===" -ForegroundColor Cyan
docker-compose ps

Write-Host "`n=== Access URLs ===" -ForegroundColor Green
Write-Host "Frontend UI:        http://localhost:3000" -ForegroundColor White
Write-Host "Custom Engine:      http://localhost:8081" -ForegroundColor White
Write-Host "PostgreSQL:         localhost:5432 (workflow_db/workflow_user)" -ForegroundColor White
Write-Host "RabbitMQ Management: http://localhost:15672 (admin/admin)" -ForegroundColor White

Write-Host "`n=== Next Steps ===" -ForegroundColor Yellow
Write-Host "1. Open http://localhost:3000/login in your browser"
Write-Host "2. Login with any username/password (e.g., 'admin' / 'password')"
Write-Host "3. Go to http://localhost:3000/deploy to upload BPMN"
Write-Host "`nTo view logs: docker-compose logs -f"
Write-Host "To stop: docker-compose down"
Write-Host ""
