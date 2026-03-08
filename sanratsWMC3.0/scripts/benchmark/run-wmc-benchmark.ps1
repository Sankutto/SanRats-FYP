param(
    [string]$BaseUrl = "http://localhost:8081",
    [string]$TenantId = "SYSTEM",
    [string]$ProcessKey = "policyDrivenApproval6.0",
    [int]$Iterations = 20,
    [string]$BearerToken = ""
)

$ErrorActionPreference = "Stop"

function Start-WorkflowInstance {
    param(
        [string]$baseUrl,
        [string]$tenantId,
        [string]$processKey,
        [int]$index
    )

    $payload = @{
        processKey = $processKey
        businessKey = "bench-$index"
        variables = @{
            amount = 1000 + $index
            approved = $true
        }
        startedBy = "benchmark-runner"
    } | ConvertTo-Json -Depth 6

    $headers = @{}
    if ($BearerToken) {
        $headers["Authorization"] = "Bearer $BearerToken"
    }

    Invoke-RestMethod `
        -Method Post `
        -Uri "$baseUrl/api/tenants/$tenantId/process/start" `
        -Headers $headers `
        -ContentType "application/json" `
        -Body $payload
}

Write-Host "Running benchmark: iterations=$Iterations tenant=$TenantId processKey=$ProcessKey"
$results = @()

for ($i = 1; $i -le $Iterations; $i++) {
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    try {
        $resp = Start-WorkflowInstance -baseUrl $BaseUrl -tenantId $TenantId -processKey $ProcessKey -index $i
        $sw.Stop()
        $results += [PSCustomObject]@{
            Iteration = $i
            Success = $true
            DurationMs = $sw.ElapsedMilliseconds
            ProcessInstanceId = $resp.id
        }
        Write-Host "[$i/$Iterations] OK durationMs=$($sw.ElapsedMilliseconds) instance=$($resp.id)"
    } catch {
        $sw.Stop()
        $results += [PSCustomObject]@{
            Iteration = $i
            Success = $false
            DurationMs = $sw.ElapsedMilliseconds
            ProcessInstanceId = ""
        }
        Write-Warning "[$i/$Iterations] FAILED durationMs=$($sw.ElapsedMilliseconds) error=$($_.Exception.Message)"
    }
}

$successCount = ($results | Where-Object { $_.Success }).Count
$avg = [Math]::Round((($results | Measure-Object DurationMs -Average).Average), 2)
$p95Index = [Math]::Ceiling($results.Count * 0.95) - 1
$sorted = $results | Sort-Object DurationMs
$p95 = if ($sorted.Count -gt 0) { $sorted[[Math]::Max($p95Index, 0)].DurationMs } else { 0 }

Write-Host ""
Write-Host "Benchmark summary"
Write-Host "Success: $successCount / $Iterations"
Write-Host "Avg duration (ms): $avg"
Write-Host "p95 duration (ms): $p95"

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$outFile = "benchmark-results-$timestamp.csv"
$results | Export-Csv -Path $outFile -NoTypeInformation
Write-Host "Saved raw results: $outFile"
