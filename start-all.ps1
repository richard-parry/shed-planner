param(
    [switch]$Build,
    [ValidateSet('1', '2', '3', '4', '5')]
    [string]$Option,
    [ValidateSet('cpu', 'gpu')]
    [string]$Profile
)

$ErrorActionPreference = 'Stop'

$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location -Path $RootDir

function Read-StartupOption {
    while ($true) {
        Write-Host ''
        Write-Host '============================================================' -ForegroundColor Cyan
        Write-Host '  Shed Planner - Startup Options' -ForegroundColor Cyan
        Write-Host '============================================================' -ForegroundColor Cyan
        Write-Host '  1) Start Shed services locally - no Docker or LocalAI'
        Write-Host '  2) Start Shed services locally - with Docker LocalAI'
        Write-Host '  3) Start Shed services in Docker - no LocalAI'
        Write-Host '  4) Start Shed services in Docker - with LocalAI'
        Write-Host '  5) Exit and do nothing'
        Write-Host '============================================================' -ForegroundColor Cyan
        $Choice = (Read-Host 'Select an option [1-5]').Trim()
        if ($Choice -in @('1', '2', '3', '4', '5')) {
            return $Choice
        }
        Write-Host "Invalid selection '$Choice'. Please enter a number from 1 to 5." -ForegroundColor Yellow
    }
}

function Read-LocalAiProfile {
    while ($true) {
        Write-Host ''
        Write-Host 'Select LocalAI profile:' -ForegroundColor Cyan
        Write-Host '  1) CPU (default - no GPU required)'
        Write-Host '  2) NVIDIA GPU (requires NVIDIA Container Toolkit)'
        $Choice = (Read-Host 'Select profile [1-2, default 1]').Trim()
        if ($Choice -eq '' -or $Choice -eq '1') {
            return 'cpu'
        }
        if ($Choice -eq '2') {
            return 'gpu'
        }
        Write-Host "Invalid selection '$Choice'. Please enter 1 or 2." -ForegroundColor Yellow
    }
}

$SelectedOption = if ($Option) { $Option } else { Read-StartupOption }

if ($SelectedOption -eq '5') {
    Write-Host 'Exiting without starting any services.' -ForegroundColor Yellow
    exit 0
}

$SelectedProfile = $null
if ($SelectedOption -in @('2', '4')) {
    $SelectedProfile = if ($Profile) { $Profile } else { Read-LocalAiProfile }
}

if ($SelectedOption -eq '3') {
    $env:SHED_LOCALAI_ENABLED = 'false'
    Write-Host ''
    Write-Host 'Starting Shed Planner services in Docker (LocalAI disabled)...' -ForegroundColor Cyan
    Write-Host 'Open http://localhost:8080 in your browser once ready.' -ForegroundColor Cyan
    & docker compose up --build
    exit $LASTEXITCODE
}

if ($SelectedOption -eq '4') {
    $env:SHED_LOCALAI_ENABLED = 'true'
    Write-Host ''
    Write-Host "Starting Shed Planner services and LocalAI ($SelectedProfile) in Docker..." -ForegroundColor Cyan
    Write-Host '  - JSF Front End: http://localhost:8080'
    Write-Host '  - LocalAI API:   http://localhost:8085'
    Write-Host 'Open http://localhost:8080 in your browser once ready.' -ForegroundColor Cyan
    & docker compose --profile $SelectedProfile up --build
    exit $LASTEXITCODE
}

$Services = @(
    @{
        Name = 'shed-planner-auth'
        Jar  = Join-Path $RootDir 'shed-planner-auth\target\shed-planner-auth-0.0.1-SNAPSHOT.jar'
        Url  = 'http://localhost:8081'
        Log  = Join-Path $RootDir 'logs\auth.log'
        Err  = Join-Path $RootDir 'logs\auth.err.log'
    },
    @{
        Name = 'shed-planner-service'
        Jar  = Join-Path $RootDir 'shed-planner-service\target\shed-planner-service-0.0.1-SNAPSHOT.jar'
        Url  = 'http://localhost:8082'
        Log  = Join-Path $RootDir 'logs\service.log'
        Err  = Join-Path $RootDir 'logs\service.err.log'
    },
    @{
        Name = 'shed-planner-jsf'
        Jar  = Join-Path $RootDir 'shed-planner-jsf\target\shed-planner-jsf-0.0.1-SNAPSHOT.jar'
        Url  = 'http://localhost:8080'
        Log  = Join-Path $RootDir 'logs\jsf.log'
        Err  = Join-Path $RootDir 'logs\jsf.err.log'
    }
)

$MissingJar = ($Services | Where-Object { -not (Test-Path $_.Jar) }).Count -gt 0
if ($Build -or $MissingJar) {
    Write-Host 'Building packaged JARs...' -ForegroundColor Cyan
    & mvn package '-DskipTests' '-Dpitest.skip=true'
    if ($LASTEXITCODE -ne 0) {
        throw "Maven package failed with exit code $LASTEXITCODE"
    }
}

$LogDir = Join-Path $RootDir 'logs'
if (-not (Test-Path $LogDir)) {
    New-Item -ItemType Directory -Path $LogDir | Out-Null
}

function Wait-ForHealth {
    param(
        [hashtable]$Service,
        [System.Diagnostics.Process]$Process,
        [int]$TimeoutSeconds = 60
    )

    $HealthUrl = "$($Service.Url)/actuator/health"
    $Deadline = (Get-Date).AddSeconds($TimeoutSeconds)

    while ((Get-Date) -lt $Deadline) {
        if ($Process.HasExited) {
            Write-Host "$($Service.Name) exited unexpectedly (exit code $($Process.ExitCode))." -ForegroundColor Red
            if (Test-Path $Service.Err) {
                Write-Host '--- stderr tail ---' -ForegroundColor Yellow
                Get-Content -Path $Service.Err -Tail 30
            }
            if (Test-Path $Service.Log) {
                Write-Host '--- stdout tail ---' -ForegroundColor Yellow
                Get-Content -Path $Service.Log -Tail 30
            }
            throw "$($Service.Name) failed to start."
        }

        try {
            $Response = Invoke-WebRequest -Uri $HealthUrl -UseBasicParsing -TimeoutSec 2
            if ($Response.StatusCode -eq 200) {
                return
            }
        } catch {
            Start-Sleep -Milliseconds 750
        }
    }

    throw "Timed out waiting for $($Service.Name) at $HealthUrl after ${TimeoutSeconds}s."
}

$StartedProcesses = @()
$StartedLocalAi = $false

try {
    if ($SelectedOption -eq '2') {
        Write-Host "Starting Docker LocalAI ($SelectedProfile profile) on http://localhost:8085..." -ForegroundColor Cyan
        & docker compose -f docker-compose.localai.yml --profile $SelectedProfile up -d
        if ($LASTEXITCODE -ne 0) {
            throw "Failed to start Docker LocalAI (exit code $LASTEXITCODE)"
        }
        $StartedLocalAi = $true
        $env:SHED_LOCALAI_ENABLED = 'true'
        $env:SHED_LOCALAI_BASE_URL = 'http://localhost:8085'
    } else {
        $env:SHED_LOCALAI_ENABLED = 'false'
    }

    foreach ($Service in $Services) {
        Write-Host "Starting $($Service.Name) ($($Service.Url))..." -ForegroundColor Cyan
        $Proc = Start-Process -FilePath 'java' `
            -ArgumentList @('-jar', $Service.Jar) `
            -WorkingDirectory $RootDir `
            -RedirectStandardOutput $Service.Log `
            -RedirectStandardError $Service.Err `
            -PassThru `
            -NoNewWindow

        $StartedProcesses += @{ Service = $Service; Process = $Proc }
        Wait-ForHealth -Service $Service -Process $Proc
        Write-Host "$($Service.Name) is UP." -ForegroundColor Green
    }

    Write-Host ''
    Write-Host 'All 3 Shed Planner services are running:' -ForegroundColor Green
    Write-Host '  - Auth Service:    http://localhost:8081  (logs\auth.log)'
    Write-Host '  - Planner Service: http://localhost:8082  (logs\service.log)'
    Write-Host '  - JSF Front End:   http://localhost:8080  (logs\jsf.log)'
    if ($StartedLocalAi) {
        Write-Host "  - LocalAI ($SelectedProfile):   http://localhost:8085  (Docker)"
    } else {
        Write-Host '  - LocalAI:         disabled'
    }
    Write-Host ''
    Write-Host 'Open http://localhost:8080 in your browser.' -ForegroundColor Cyan
    Write-Host 'Press Ctrl+C to stop all services.' -ForegroundColor Yellow

    while ($true) {
        foreach ($Entry in $StartedProcesses) {
            if ($Entry.Process.HasExited) {
                throw "$($Entry.Service.Name) stopped unexpectedly (exit code $($Entry.Process.ExitCode))."
            }
        }
        Start-Sleep -Seconds 1
    }
} finally {
    if ($StartedProcesses.Count -gt 0) {
        Write-Host ''
        Write-Host 'Stopping Shed Planner services...' -ForegroundColor Yellow
        [array]::Reverse($StartedProcesses)
        foreach ($Entry in $StartedProcesses) {
            if (-not $Entry.Process.HasExited) {
                Write-Host "Stopping $($Entry.Service.Name) (PID $($Entry.Process.Id))..."
                Stop-Process -Id $Entry.Process.Id -Force -ErrorAction SilentlyContinue
            }
        }
        Write-Host 'All local services stopped.' -ForegroundColor Green
    }
    if ($StartedLocalAi) {
        Write-Host "Stopping Docker LocalAI ($SelectedProfile profile)..." -ForegroundColor Yellow
        & docker compose -f docker-compose.localai.yml --profile $SelectedProfile down
    }
}
