@echo off
REM SanRats Backend - Docker Management Script for Windows

echo ================================
echo SanRats Backend - Docker Manager
echo ================================
echo.

if "%1"=="" goto menu
if "%1"=="start" goto start
if "%1"=="stop" goto stop
if "%1"=="restart" goto restart
if "%1"=="logs" goto logs
if "%1"=="status" goto status
if "%1"=="build" goto build
if "%1"=="clean" goto clean
if "%1"=="dev" goto dev
goto help

:menu
echo 1. Start all services
echo 2. Stop all services
echo 3. Restart all services
echo 4. View logs
echo 5. Check status
echo 6. Build services
echo 7. Clean (remove containers and volumes)
echo 8. Start dev mode (infrastructure only)
echo 9. Help
echo 0. Exit
echo.
set /p choice="Enter your choice: "

if "%choice%"=="1" goto start
if "%choice%"=="2" goto stop
if "%choice%"=="3" goto restart
if "%choice%"=="4" goto logs
if "%choice%"=="5" goto status
if "%choice%"=="6" goto build
if "%choice%"=="7" goto clean
if "%choice%"=="8" goto dev
if "%choice%"=="9" goto help
if "%choice%"=="0" goto end
goto menu

:start
echo.
echo Starting all services...
docker-compose up -d
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Services started successfully!
    echo.
    echo Waiting for services to be healthy...
    timeout /t 30 /nobreak
    echo.
    echo Service Status:
    docker-compose ps
) else (
    echo.
    echo Failed to start services. Check the error above.
)
goto end

:stop
echo.
echo Stopping all services...
docker-compose down
if %ERRORLEVEL% EQU 0 (
    echo Services stopped successfully!
) else (
    echo Failed to stop services. Check the error above.
)
goto end

:restart
echo.
echo Restarting all services...
docker-compose restart
if %ERRORLEVEL% EQU 0 (
    echo Services restarted successfully!
) else (
    echo Failed to restart services. Check the error above.
)
goto end

:logs
echo.
echo Fetching logs (press Ctrl+C to exit)...
docker-compose logs -f
goto end

:status
echo.
echo Service Status:
docker-compose ps
echo.
echo Resource Usage:
docker stats --no-stream
goto end

:build
echo.
echo Building all services (this may take several minutes)...
docker-compose build --parallel
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Build completed successfully!
) else (
    echo.
    echo Build failed. Check the error above.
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

:dev
echo.
echo Starting development mode (infrastructure only)...
docker-compose -f docker-compose.dev.yml up -d
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Infrastructure services started!
    echo PostgreSQL: localhost:5432
    echo Redis: localhost:6379
    echo.
    echo You can now run your services from your IDE.
) else (
    echo.
    echo Failed to start infrastructure. Check the error above.
)
goto end

:help
echo.
echo Usage: docker-manage.bat [command]
echo.
echo Commands:
echo   start       Start all services
echo   stop        Stop all services
echo   restart     Restart all services
echo   logs        View logs (follow mode)
echo   status      Check service status and resource usage
echo   build       Build all services
echo   clean       Remove containers and volumes (WARNING: data loss!)
echo   dev         Start dev mode (infrastructure only)
echo   help        Show this help message
echo.
echo Examples:
echo   docker-manage.bat start
echo   docker-manage.bat logs
echo   docker-manage.bat
echo.
goto end

:end
echo.
pause
