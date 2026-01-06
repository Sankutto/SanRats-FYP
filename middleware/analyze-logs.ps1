# Middleware Log Analysis Script
# Usage: .\analyze-logs.ps1 [-Type <rejection|error|all>] [-Since <time>] [-Export]

param(
    [Parameter(Mandatory=$false)]
    [ValidateSet("rejection", "error", "all", "auth", "validation")]
    [string]$Type = "all",
    
    [Parameter(Mandatory=$false)]
    [string]$Since = "1h",
    
    [Parameter(Mandatory=$false)]
    [switch]$Export,
    
    [Parameter(Mandatory=$false)]
    [switch]$Live,
    
    [Parameter(Mandatory=$false)]
    [switch]$Stats
)

$containerName = "sanrats-middleware"

Write-Host "==================================================" -ForegroundColor Cyan
Write-Host "  SanRats Middleware Log Analysis" -ForegroundColor Cyan
Write-Host "==================================================" -ForegroundColor Cyan
Write-Host ""

# Check if container is running
$containerRunning = docker ps --filter "name=$containerName" --format "{{.Names}}" | Select-String $containerName
if (-not $containerRunning) {
    Write-Host "ERROR: Container $containerName is not running!" -ForegroundColor Red
    Write-Host "Start it with: docker compose up -d" -ForegroundColor Yellow
    exit 1
}

Write-Host "Container: $containerName" -ForegroundColor Green
Write-Host "Time Range: Last $Since" -ForegroundColor Green
Write-Host "Log Type: $Type" -ForegroundColor Green
Write-Host ""

# Build log command
$logCmd = "docker logs --since $Since $containerName 2>&1"

if ($Live) {
    Write-Host "Starting live log stream (Ctrl+C to exit)..." -ForegroundColor Yellow
    Write-Host ""
    $logCmd = "docker logs -f --tail 50 $containerName 2>&1"
}

# Filter based on type
$filterPattern = switch ($Type) {
    "rejection" { "\[REJECTION\]" }
    "error" { '"level":"error"' }
    "auth" { "authorization|JWT|authentication" }
    "validation" { "validation|INVALID|MISSING" }
    "all" { "" }
}

# Execute and filter
if ($filterPattern) {
    if ($Live) {
        Invoke-Expression $logCmd | Select-String -Pattern $filterPattern
    } else {
        $logs = Invoke-Expression $logCmd | Select-String -Pattern $filterPattern
        
        if ($logs.Count -eq 0) {
            Write-Host "No logs found matching criteria." -ForegroundColor Yellow
        } else {
            Write-Host "Found $($logs.Count) matching log entries:" -ForegroundColor Green
            Write-Host ""
            $logs | ForEach-Object { Write-Host $_ }
        }
        
        # Show statistics if requested
        if ($Stats -and $logs.Count -gt 0) {
            Write-Host ""
            Write-Host "==================================================" -ForegroundColor Cyan
            Write-Host "  Statistics" -ForegroundColor Cyan
            Write-Host "==================================================" -ForegroundColor Cyan
            
            # Count by rejection code
            Write-Host ""
            Write-Host "Rejection Codes:" -ForegroundColor Yellow
            $logs | Select-String -Pattern '"rejection_code":"([^"]+)"' | ForEach-Object {
                if ($_.Matches.Groups[1].Value) {
                    $_.Matches.Groups[1].Value
                }
            } | Group-Object | Sort-Object Count -Descending | Format-Table Name, Count -AutoSize
            
            # Count by status code
            Write-Host "Status Codes:" -ForegroundColor Yellow
            $logs | Select-String -Pattern '"status_code":(\d+)' | ForEach-Object {
                if ($_.Matches.Groups[1].Value) {
                    $_.Matches.Groups[1].Value
                }
            } | Group-Object | Sort-Object Count -Descending | Format-Table Name, Count -AutoSize
            
            # Count by client IP
            Write-Host "Top Client IPs:" -ForegroundColor Yellow
            $logs | Select-String -Pattern '"client_ip":"([^"]+)"' | ForEach-Object {
                if ($_.Matches.Groups[1].Value) {
                    $_.Matches.Groups[1].Value
                }
            } | Group-Object | Sort-Object Count -Descending | Select-Object -First 10 | Format-Table Name, Count -AutoSize
        }
        
        # Export if requested
        if ($Export) {
            $timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
            $exportFile = "middleware_logs_$($Type)_$timestamp.txt"
            $logs | Out-File -FilePath $exportFile -Encoding UTF8
            Write-Host ""
            Write-Host "Logs exported to: $exportFile" -ForegroundColor Green
        }
    }
} else {
    # Show all logs
    Invoke-Expression $logCmd
}

Write-Host ""
Write-Host "==================================================" -ForegroundColor Cyan
Write-Host ""

# Show helpful commands
if (-not $Live) {
    Write-Host "Quick Commands:" -ForegroundColor Cyan
    Write-Host "  Live logs:       .\analyze-logs.ps1 -Live" -ForegroundColor Gray
    Write-Host "  Rejections only: .\analyze-logs.ps1 -Type rejection" -ForegroundColor Gray
    Write-Host "  With stats:      .\analyze-logs.ps1 -Type rejection -Stats" -ForegroundColor Gray
    Write-Host "  Export logs:     .\analyze-logs.ps1 -Type rejection -Export" -ForegroundColor Gray
    Write-Host "  Last 30 min:     .\analyze-logs.ps1 -Since 30m" -ForegroundColor Gray
    Write-Host ""
}
