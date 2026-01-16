@echo off
REM SanRats Docker Image Management Script for Windows
REM This script helps manage Docker images in GitHub Container Registry

setlocal enabledelayedexpansion

REM Configuration
set "REGISTRY=ghcr.io"
set "OWNER=sankutto"
set "IMAGE_PREFIX=sanrats"

REM Colors not fully supported in CMD, using echo messages
set "INFO=[INFO]"
set "SUCCESS=[SUCCESS]"
set "WARNING=[WARNING]"
set "ERROR=[ERROR]"

REM Main command handler
if "%1"=="" goto :usage
if "%1"=="login" goto :login
if "%1"=="list" goto :list_images
if "%1"=="pull" goto :pull_images
if "%1"=="tag" goto :tag_local
if "%1"=="info" goto :show_info
if "%1"=="cleanup" goto :cleanup
if "%1"=="trigger" goto :trigger_build
if "%1"=="help" goto :usage
goto :unknown_command

:login
echo.
echo === Login to GitHub Container Registry ===
echo.
if "%GITHUB_TOKEN%"=="" (
    echo %WARNING% GITHUB_TOKEN not found in environment
    echo %INFO% Please set GITHUB_TOKEN environment variable or use 'gh auth token'
    for /f "tokens=*" %%i in ('gh auth token') do set GITHUB_TOKEN=%%i
)
echo %GITHUB_TOKEN% | docker login ghcr.io -u %GITHUB_USERNAME% --password-stdin
echo %SUCCESS% Logged in to %REGISTRY%
goto :end

:list_images
echo.
echo === Available SanRats Images ===
echo.
echo Middleware:
echo   %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-middleware
echo.
echo Admin Frontend:
echo   %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-admin
echo.
echo Backend Services:
echo   %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-backend
echo.
echo %INFO% Use 'docker images' to see locally pulled images
goto :end

:pull_images
set "tag=%2"
if "%tag%"=="" set "tag=latest"
set "services=%3"
if "%services%"=="" set "services=all"

echo.
echo === Pulling Images (tag: %tag%) ===
echo.

if "%services%"=="all" goto :pull_all
if "%services%"=="middleware" goto :pull_middleware
if "%services%"=="admin" goto :pull_admin
if "%services%"=="backend" goto :pull_backend

:pull_all
echo %INFO% Pulling middleware...
docker pull %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-middleware:%tag%
echo %SUCCESS% Middleware pulled

echo %INFO% Pulling admin frontend...
docker pull %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-admin:%tag%
echo %SUCCESS% Admin frontend pulled

echo %INFO% Pulling backend services...
docker pull %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-backend:%tag%
echo %SUCCESS% Backend services pulled

echo %SUCCESS% All images pulled successfully
goto :end

:pull_middleware
echo %INFO% Pulling middleware...
docker pull %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-middleware:%tag%
echo %SUCCESS% Middleware pulled
goto :end

:pull_admin
echo %INFO% Pulling admin frontend...
docker pull %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-admin:%tag%
echo %SUCCESS% Admin frontend pulled
goto :end

:pull_backend
echo %INFO% Pulling backend services...
docker pull %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-backend:%tag%
echo %SUCCESS% Backend services pulled
goto :end

:tag_local
set "remote_tag=%2"
set "local_tag=%3"
if "%remote_tag%"=="" set "remote_tag=latest"
if "%local_tag%"=="" set "local_tag=local"

echo.
echo === Tagging Images for Local Use ===
echo.

echo %INFO% Tagging middleware...
docker tag %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-middleware:%remote_tag% sanrats-middleware:%local_tag%

echo %INFO% Tagging admin...
docker tag %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-admin:%remote_tag% sanrats-admin:%local_tag%

echo %INFO% Tagging backend...
docker tag %REGISTRY%/%OWNER%/%IMAGE_PREFIX%-backend:%remote_tag% sanrats-backend:%local_tag%

echo %SUCCESS% Images tagged as 'sanrats-*:%local_tag%'
goto :end

:show_info
set "service=%2"
set "tag=%3"
if "%tag%"=="" set "tag=latest"

echo.
echo === Image Information: %service% ===
echo.

set "image=%REGISTRY%/%OWNER%/%IMAGE_PREFIX%-%service%:%tag%"

docker image inspect %image% >nul 2>&1
if errorlevel 1 (
    echo %WARNING% Image not found locally. Pull it first with:
    echo   %0 pull %tag% %service%
    goto :end
)

echo Image: %image%
echo.
docker image inspect %image% --format="Size: {{.Size}} bytes"
echo.
docker image inspect %image% --format="Created: {{.Created}}"
echo.
docker image inspect %image% --format="Architecture: {{.Architecture}}"
goto :end

:cleanup
echo.
echo === Cleanup Old Images ===
echo.

echo %INFO% Removing dangling images...
docker image prune -f

echo %INFO% Listing SanRats images...
docker images | findstr /i "sanrats %OWNER%"

echo.
set /p confirm="Do you want to remove all SanRats images? (y/N): "
if /i "%confirm%"=="y" (
    for /f "tokens=1,2" %%a in ('docker images ^| findstr /i "sanrats %OWNER%"') do (
        docker rmi %%a:%%b
    )
    echo %SUCCESS% Cleanup complete
) else (
    echo %INFO% Cleanup cancelled
)
goto :end

:trigger_build
set "services=%2"
if "%services%"=="" set "services=all"

echo.
echo === Triggering Docker Build Workflow ===
echo.

echo %INFO% Checking for GitHub CLI...
where gh >nul 2>&1
if errorlevel 1 (
    echo %ERROR% GitHub CLI ^(gh^) is not installed.
    echo %INFO% Install from: https://cli.github.com/
    goto :end
)

echo %INFO% Triggering build for: %services%
gh workflow run docker-publish.yml -f services=%services%

echo %SUCCESS% Workflow triggered
echo %INFO% Monitor progress at: https://github.com/%OWNER%/SanRats-FYP/actions
goto :end

:usage
echo.
echo SanRats Docker Image Management
echo.
echo Usage: %0 ^<command^> [options]
echo.
echo Commands:
echo     login                       Login to GitHub Container Registry
echo     list                        List available images
echo     pull ^<tag^> [services]       Pull images ^(default: latest, all^)
echo     tag ^<remote_tag^> ^<local_tag^> Tag images for local use
echo     info ^<service^> [tag]        Show image information
echo     cleanup                     Clean up old images
echo     trigger [services]          Trigger GitHub workflow build
echo     help                        Show this help message
echo.
echo Services:
echo     all, middleware, admin, backend
echo.
echo Examples:
echo     %0 login
echo     %0 pull latest
echo     %0 pull v1.0.0 middleware
echo     %0 tag latest dev
echo     %0 info middleware latest
echo     %0 trigger middleware,admin
echo     %0 cleanup
echo.
echo Environment Variables:
echo     GITHUB_TOKEN                GitHub personal access token
echo     GITHUB_USERNAME             GitHub username
echo.
goto :end

:unknown_command
echo %ERROR% Unknown command: %1
echo.
goto :usage

:end
endlocal
