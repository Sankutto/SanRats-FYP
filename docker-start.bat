@echo off
REM SanRats Complete System - Docker Start Script

echo ========================================
echo SanRats Multi-Tenant HR Management System
echo ========================================
echo.

if "%1"=="" goto menu
if "%1"=="full" goto full
if "%1"=="dev" goto dev
if "%1"=="backend" goto backend
if "%1"=="frontend" goto frontend
if "%1"=="stop" goto stop
if "%1"=="status" goto status
if "%1"=="logs" goto logs
if "%1"=="clean" goto clean
goto help

:menu
echo Select deployment mode:
echo.
echo 1. Full System (All services)
echo 2. Development Mode (Infrastructure only)
echo 3. Backend Only (No frontend)
echo 4. Frontend + Middleware + Infrastructure
echo 5. Stop All Services
echo 6. Check Status
echo 7. View Logs
echo 8. Clean Everything (WARNING: Data loss!)
echo 9. Help
echo 0. Exit
echo.
set /p choice="Enter your choice: "

if "%choice%"=="1" goto full
if "%choice%"=="2" goto dev
if "%choice%"=="3" goto backend
if "%choice%"=="4" goto frontend
if "%choice%"=="5" goto stop
if "%choice%"=="6" goto status
if "%choice%"=="7" goto logs
if "%choice%"=="8" goto clean
if "%choice%"=="9" goto help
if "%choice%"=="0" goto end
goto menu

:full
echo.
echo Starting complete SanRats system...
echo This includes:
echo   - Infrastructure (PostgreSQL, Redis)
echo   - Backend Services (8 microservices)
echo   - Middleware (API Gateway)
echo   - Admin UI
echo.
docker-compose up -d
if %ERRORLEVEL% EQU 0 (
    echo.
    echo System started successfully!
    echo.
    echo Waiting for services to be healthy...
    timeout /t 60 /nobreak
    echo.
    call :show_endpoints
) else (
    echo.
    echo Failed to start system. Check the error above.
)
goto end

:dev
echo.
echo Starting development mode (infrastructure only)...
docker-compose -f docker-compose.dev.yml up -d
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Infrastructure started!
    echo PostgreSQL: localhost:5432
    echo Redis: localhost:6379
    echo.
    echo You can now run your services from your IDE.
) else (
    echo Failed to start infrastructure.
)
goto end

:backend
echo.
echo Starting backend services only...
docker-compose up -d postgres redis tabepm-service employee-service leave-service attendance-service payroll-service techcorp-customizations healthcare-customizations manufacturing-customizations
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Backend services started!
    timeout /t 30 /nobreak
    call :show_backend_endpoints
) else (
    echo Failed to start backend services.
)
goto end

:frontend
echo.
echo Starting frontend + middleware + infrastructure...
docker-compose up -d postgres redis middleware admin-ui
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Frontend stack started!
    echo Middleware: http://localhost:8080
    echo Admin UI: http://localhost:3001
) else (
    echo Failed to start frontend stack.
)
goto end

:stop
echo.
echo Stopping all services...
docker-compose down
if %ERRORLEVEL% EQU 0 (
    echo Services stopped successfully!
) else (
    echo Failed to stop services.
)
goto end

:status
echo.
echo Service Status:
docker-compose ps
echo.
echo Resource Usage:
docker stats --no-stream
goto end

:logs
echo.
set /p service="Enter service name (or leave empty for all): "
if "%service%"=="" (
    docker-compose logs -f
) else (
    docker-compose logs -f %service%
)
goto end

:clean
echo.
echo WARNING: This will remove all containers, networks, and volumes.
echo All data will be lost!
set /p confirm="Are you sure? (yes/no): "
if /i "%confirm%"=="yes" (
    echo.
    echo Cleaning up...
    docker-compose down -v
    docker system prune -f
    echo Cleanup completed!
) else (
    echo Cleanup cancelled.
)
goto end

:help
echo.
echo Usage: docker-start.bat [command]
echo.
echo Commands:
echo   full        Start complete system (all services)
echo   dev         Start development mode (infrastructure only)
echo   backend     Start backend services only
echo   frontend    Start frontend + middleware + infrastructure
echo   stop        Stop all services
echo   status      Check service status
echo   logs        View logs
echo   clean       Remove everything (WARNING: data loss!)
echo   help        Show this help
echo.
echo Examples:
echo   docker-start.bat full
echo   docker-start.bat dev
echo   docker-start.bat logs
echo.
goto end

:show_endpoints
echo Service Endpoints:
echo ==================
echo.
echo Infrastructure:
echo   PostgreSQL:     localhost:5432
echo   Redis:          localhost:6379
echo.
echo Backend Services:
echo   TABEPM:         http://localhost:8085
echo   Employee:       http://localhost:8081
echo   Leave:          http://localhost:8082
echo   Attendance:     http://localhost:8083
echo   Payroll:        http://localhost:8084
echo   TechCorp:       http://localhost:8091
echo   HealthCare:     http://localhost:8092
echo   Manufacturing:  http://localhost:8093
echo.
echo Middleware:
echo   API Gateway:    http://localhost:8080
echo.
echo Frontend:
echo   Admin UI:       http://localhost:3001
echo.
echo API Documentation:
echo   Swagger UI:     http://localhost:8085/swagger-ui.html
echo.
exit /b

:show_backend_endpoints
echo Backend Endpoints:
echo ==================
echo   TABEPM:         http://localhost:8085
echo   Employee:       http://localhost:8081
echo   Leave:          http://localhost:8082
echo   Attendance:     http://localhost:8083
echo   Payroll:        http://localhost:8084
echo.
exit /b

:end
echo.
pause
