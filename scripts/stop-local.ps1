#requires -Version 5.1
<#
.SYNOPSIS
    Stops the Cargem local development containers without deleting data.

.DESCRIPTION
    Runs `docker compose stop` by default, which leaves containers and named volumes in
    place. With -RemoveContainers it runs `docker compose down` (without -v), removing the
    containers and network but keeping the pgdata and uploads volumes. This script refuses
    to delete volumes.

.PARAMETER RemoveContainers
    Remove the project containers and network after stopping. Volumes are preserved.

.EXAMPLE
    .\scripts\stop-local.ps1

.EXAMPLE
    .\scripts\stop-local.ps1 -RemoveContainers
#>
[CmdletBinding()]
param(
    [switch]$RemoveContainers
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
        Set-Item -Path ("Env:" + $key) -Value $value
    }
}

if (-not (Get-ToolPath -Name 'docker')) {
    Write-Host 'Docker is not installed; nothing to stop.' -ForegroundColor Yellow
    exit 0
}

$null = & docker info --format '{{.ServerVersion}}' 2>&1
if ($LASTEXITCODE -ne 0) {
    Write-Host 'Docker daemon is not running; project containers are already stopped.' -ForegroundColor Yellow
    exit 0
}

Import-DotEnv -Path (Join-Path $script:RepoRoot '.env')
$compose = Join-Path $script:RepoRoot 'docker\compose.yml'
$envFile = Join-Path $script:RepoRoot '.env'
$arguments = @('compose', '-f', $compose)
if (Test-Path $envFile) { $arguments += @('--env-file', $envFile) }

if ($RemoveContainers) {
    $arguments += @('down')
    Write-Host 'Removing project containers and network (volumes preserved)...' -ForegroundColor Cyan
}
else {
    $arguments += @('stop')
    Write-Host 'Stopping project containers (containers and volumes preserved)...' -ForegroundColor Cyan
}

& docker @arguments
if ($LASTEXITCODE -ne 0) {
    Write-Host 'docker compose stop/down failed.' -ForegroundColor Red
    exit 1
}

Write-Host ''
Write-Host 'Project containers stopped. Database volume pgdata and uploads volume were not deleted.' -ForegroundColor Green
Write-Host 'Restart with: .\scripts\start-local.ps1'
exit 0
