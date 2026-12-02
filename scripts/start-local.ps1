#requires -Version 5.1
<#
.SYNOPSIS
    Starts the Cargem local development dependencies (PostgreSQL, optional Mailpit).

.DESCRIPTION
    Uses the repository's docker/compose.yml and .env. It never creates, recreates or
    deletes the pgdata volume. After PostgreSQL is healthy it prints the exact commands
    for the backend and frontend, or launches them in separate windows with -WithApps.

.PARAMETER WithApps
    Also open separate PowerShell windows for the backend (Gradle bootRun) and frontend
    (Vite dev server).

.PARAMETER SkipMailpit
    Start only PostgreSQL.

.PARAMETER WaitSeconds
    How long to wait for the PostgreSQL health check.

.EXAMPLE
    .\scripts\start-local.ps1

.EXAMPLE
    .\scripts\start-local.ps1 -WithApps
#>
[CmdletBinding()]
param(
    [switch]$WithApps,
    [switch]$SkipMailpit,
    [int]$WaitSeconds = 120
)

$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'
$script:RepoRoot = Split-Path -Parent $PSScriptRoot

function Get-ToolPath {
    param([string]$Name)
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

function Update-SessionPath {
    $machine = [Environment]::GetEnvironmentVariable('Path', 'Machine')
    $user = [Environment]::GetEnvironmentVariable('Path', 'User')
    $parts = @()
    if ($machine) { $parts += $machine }
    if ($user) { $parts += $user }
    if ($parts.Count -gt 0) { $env:Path = ($parts -join ';') + ';' + $env:Path }
}

Update-SessionPath

function Import-DotEnv {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return }
    foreach ($line in Get-Content -Path $Path) {
        $trimmed = $line.Trim()
        if (-not $trimmed) { continue }
        if ($trimmed.StartsWith('#')) { continue }
        $index = $trimmed.IndexOf('=')
        if ($index -lt 1) { continue }
        $key = $trimmed.Substring(0, $index).Trim()
        $value = $trimmed.Substring($index + 1).Trim()
        if ($value.Length -ge 2) {
            $first = $value.Substring(0, 1)
            $last = $value.Substring($value.Length - 1, 1)
            if (($first -eq '"' -and $last -eq '"') -or ($first -eq "'" -and $last -eq "'")) {
                $value = $value.Substring(1, $value.Length - 2)
            }
        }
        Set-Item -Path ("Env:" + $key) -Value $value
    }
}

function Test-DockerDaemon {
    if (-not (Get-ToolPath -Name 'docker')) { return $false }
    $null = & docker info --format '{{.ServerVersion}}' 2>&1
    return ($LASTEXITCODE -eq 0)
}

function Invoke-Compose {
    param([string[]]$Arguments)
    $compose = Join-Path $script:RepoRoot 'docker\compose.yml'
    $envFile = Join-Path $script:RepoRoot '.env'
    $full = @('compose', '-f', $compose)
    if (Test-Path $envFile) { $full += @('--env-file', $envFile) }
    $full += $Arguments
    & docker @full
    return $LASTEXITCODE
}

function Wait-PostgresHealthy {
    param([int]$TimeoutSeconds)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $status = (& docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' cargem-postgres 2>$null | Out-String).Trim()
        if ($status -eq 'healthy') { return $true }
        if ($status -eq 'exited' -or $status -eq 'dead') { return $false }
        Start-Sleep -Seconds 2
    }
    return $false
}

if (-not (Get-ToolPath -Name 'docker')) {
    Write-Host 'Docker is not installed. Run scripts\setup-windows.ps1 as an administrator.' -ForegroundColor Red
    exit 1
}
if (-not (Test-DockerDaemon)) {
    Write-Host 'Docker daemon is not running. Start Docker Desktop and try again.' -ForegroundColor Red
    exit 1
}

Import-DotEnv -Path (Join-Path $script:RepoRoot '.env')
if (-not $env:DB_PORT) { $env:DB_PORT = '55433' }
if (-not $env:DB_NAME) { $env:DB_NAME = 'cargem' }
if (-not $env:DB_USER) { $env:DB_USER = 'cargem' }

$services = @('postgres')
if (-not $SkipMailpit) { $services += 'mailpit' }

Write-Host 'Starting local Cargem services...' -ForegroundColor Cyan
Write-Host ("  docker compose up -d " + ($services -join ' '))
$exit = Invoke-Compose -Arguments (@('up', '-d') + $services)
if ($exit -ne 0) {
    Write-Host 'docker compose up failed.' -ForegroundColor Red
    exit 1
}

Write-Host 'Waiting for PostgreSQL to become healthy...' -ForegroundColor Cyan
if (-not (Wait-PostgresHealthy -TimeoutSeconds $WaitSeconds)) {
    Write-Host 'PostgreSQL did not become healthy in time. Inspect: docker logs cargem-postgres' -ForegroundColor Red
    exit 1
}
Write-Host 'PostgreSQL is healthy on localhost:55433.' -ForegroundColor Green

if ($WithApps) {
    $backend = Join-Path $script:RepoRoot 'backend'
    $frontend = Join-Path $script:RepoRoot 'frontend'
    Write-Host 'Opening backend and frontend windows...' -ForegroundColor Cyan
    Start-Process -FilePath 'powershell.exe' -WorkingDirectory $backend -ArgumentList @(
        '-NoExit', '-NoProfile', '-Command', '.\gradlew.bat bootRun --console=plain'
    )
    Start-Process -FilePath 'powershell.exe' -WorkingDirectory $frontend -ArgumentList @(
        '-NoExit', '-NoProfile', '-Command', 'npm.cmd run dev'
    )
}

Write-Host ''
Write-Host 'Local environment is ready.' -ForegroundColor Green
Write-Host 'Start the backend (from the backend directory):'
Write-Host '  .\gradlew.bat bootRun'
Write-Host 'Start the frontend (from the frontend directory):'
Write-Host '  npm run dev'
Write-Host ''
Write-Host 'URLs:'
Write-Host '  Frontend        http://localhost:5173'
Write-Host '  Backend API     http://localhost:8080'
Write-Host '  Health          http://localhost:8080/api/v1/meta/health'
if (-not $SkipMailpit) { Write-Host '  Mailpit         http://localhost:8025' }
Write-Host ''
Write-Host 'Stop everything with: .\scripts\stop-local.ps1'
exit 0
