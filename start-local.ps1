<#
.SYNOPSIS
    Starts shed-planner-service and shed-planner-jsf locally with health checks and log files.
.DESCRIPTION
    Launches shed-planner-service (default port 8082) followed by shed-planner-jsf (default port 8080),
    writing output to logs\shed-planner-service.log and logs\shed-planner-jsf.log.
    In default foreground mode, waits until Ctrl+C and terminates both process trees cleanly.
#>
param(
    [int]$ServicePort = 8082,
    [int]$JsfPort = 8080,
    [string]$CommonAuthUrl = $(if ($env:COMMON_AUTH_URL) { $env:COMMON_AUTH_URL } else { 'http://localhost:9000' }),
    [int]$HealthTimeoutSeconds = 120,
    [switch]$NewWindows,
    [switch]$Background
)

$ErrorActionPreference = 'Stop'
$RepoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$LogsDir = Join-Path $RepoRoot 'logs'

function Assert-CommandAvailable {
    param([string]$Name)
    if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) {
        throw "Required command '$Name' was not found on PATH."
    }
}

function Test-HttpHealth {
    param([string]$Url)
    try {
        $resp = Invoke-RestMethod -Uri $Url -TimeoutSec 3 -Method Get -ErrorAction Stop
        return ($resp -and $resp.status -eq 'UP')
    } catch {
        return $false
    }
}

function Wait-ForServiceHealth {
    param(
        [string]$Name,
        [string]$HealthUrl,
        [System.Diagnostics.Process]$Process,
        [string]$LogFile,
        [int]$TimeoutSeconds
    )
    Write-Host "Waiting for $Name at $HealthUrl ..." -ForegroundColor Cyan
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if ($Process -and $Process.HasExited) {
            Write-Host "$Name exited unexpectedly (exit code $($Process.ExitCode)). Recent log output:" -ForegroundColor Red
            if (Test-Path $LogFile) {
                Get-Content $LogFile -Tail 40
            }
            throw "$Name failed to start."
        }
        if (Test-HttpHealth -Url $HealthUrl) {
            Write-Host "$Name is UP ($HealthUrl)." -ForegroundColor Green
            return
        }
        Start-Sleep -Seconds 2
    }
    throw "Timed out after ${TimeoutSeconds}s waiting for $Name ($HealthUrl). Check $LogFile."
}

function Stop-ProcessTree {
    param(
        [string]$Name,
        [System.Diagnostics.Process]$Process
    )
    if ($Process -and -not $Process.HasExited) {
        Write-Host "Stopping $Name (PID $($Process.Id))..." -ForegroundColor Yellow
        & taskkill /PID $Process.Id /T /F 2>$null | Out-Null
    }
}

Assert-CommandAvailable -Name 'java'
Assert-CommandAvailable -Name 'mvn'

if (-not (Test-Path $LogsDir)) {
    New-Item -ItemType Directory -Path $LogsDir | Out-Null
}

$authHealthUrl = $CommonAuthUrl.TrimEnd('/') + '/actuator/health'
if (-not (Test-HttpHealth -Url $authHealthUrl)) {
    Write-Warning "common-auth does not appear reachable at $authHealthUrl. Ensure auth-service is running before signing in."
}

$serviceLog = Join-Path $LogsDir 'shed-planner-service.log'
$serviceErrLog = Join-Path $LogsDir 'shed-planner-service.err.log'
$jsfLog = Join-Path $LogsDir 'shed-planner-jsf.log'
$jsfErrLog = Join-Path $LogsDir 'shed-planner-jsf.err.log'

$env:COMMON_AUTH_URL = $CommonAuthUrl
$env:SHED_PLANNER_BASE_URL = "http://localhost:$ServicePort"

if ($NewWindows) {
    $serviceCmd = "Set-Location '$RepoRoot'; `$env:SERVER_PORT='$ServicePort'; `$env:COMMON_AUTH_URL='$CommonAuthUrl'; mvn -pl shed-planner-service spring-boot:run"
    $jsfCmd = "Set-Location '$RepoRoot'; `$env:SERVER_PORT='$JsfPort'; `$env:COMMON_AUTH_URL='$CommonAuthUrl'; `$env:SHED_PLANNER_BASE_URL='http://localhost:$ServicePort'; mvn -pl shed-planner-jsf spring-boot:run"
    Start-Process -FilePath 'powershell.exe' -ArgumentList '-NoExit', '-Command', $serviceCmd | Out-Null
    Start-Process -FilePath 'powershell.exe' -ArgumentList '-NoExit', '-Command', $jsfCmd | Out-Null
    Write-Host "Launched shed-planner-service (port $ServicePort) and shed-planner-jsf (port $JsfPort) in separate windows." -ForegroundColor Green
    return
}

$serviceProc = $null
$jsfProc = $null

try {
    Write-Host "Starting shed-planner-service on port $ServicePort ..." -ForegroundColor Cyan
    $env:SERVER_PORT = "$ServicePort"
    $serviceProc = Start-Process -FilePath 'mvn.cmd' `
        -ArgumentList '-pl', 'shed-planner-service', 'spring-boot:run' `
        -WorkingDirectory $RepoRoot `
        -RedirectStandardOutput $serviceLog `
        -RedirectStandardError $serviceErrLog `
        -PassThru `
        -NoNewWindow

    Wait-ForServiceHealth `
        -Name 'shed-planner-service' `
        -HealthUrl "http://localhost:$ServicePort/actuator/health" `
        -Process $serviceProc `
        -LogFile $serviceLog `
        -TimeoutSeconds $HealthTimeoutSeconds

    Write-Host "Starting shed-planner-jsf on port $JsfPort ..." -ForegroundColor Cyan
    $env:SERVER_PORT = "$JsfPort"
    $jsfProc = Start-Process -FilePath 'mvn.cmd' `
        -ArgumentList '-pl', 'shed-planner-jsf', 'spring-boot:run' `
        -WorkingDirectory $RepoRoot `
        -RedirectStandardOutput $jsfLog `
        -RedirectStandardError $jsfErrLog `
        -PassThru `
        -NoNewWindow

    Wait-ForServiceHealth `
        -Name 'shed-planner-jsf' `
        -HealthUrl "http://localhost:$JsfPort/actuator/health" `
        -Process $jsfProc `
        -LogFile $jsfLog `
        -TimeoutSeconds $HealthTimeoutSeconds

    Write-Host ''
    Write-Host 'Shed Planner is running:' -ForegroundColor Green
    Write-Host "  UI (shed-planner-jsf):       http://localhost:$JsfPort"
    Write-Host "  API (shed-planner-service):  http://localhost:$ServicePort"
    Write-Host "  common-auth:                 $CommonAuthUrl"
    Write-Host "  Service log:                 $serviceLog"
    Write-Host "  JSF log:                     $jsfLog"

    if ($Background) {
        Write-Host "Detached mode: service PID $($serviceProc.Id), JSF PID $($jsfProc.Id)." -ForegroundColor Yellow
        return
    }

    Write-Host ''
    Write-Host 'Press Ctrl+C to stop both services.' -ForegroundColor Yellow
    while (-not $serviceProc.HasExited -and -not $jsfProc.HasExited) {
        Start-Sleep -Seconds 1
    }
    if ($serviceProc.HasExited) {
        Write-Host "shed-planner-service exited (code $($serviceProc.ExitCode))." -ForegroundColor Red
    }
    if ($jsfProc.HasExited) {
        Write-Host "shed-planner-jsf exited (code $($jsfProc.ExitCode))." -ForegroundColor Red
    }
} finally {
    if (-not $Background) {
        Stop-ProcessTree -Name 'shed-planner-jsf' -Process $jsfProc
        Stop-ProcessTree -Name 'shed-planner-service' -Process $serviceProc
    }
}
