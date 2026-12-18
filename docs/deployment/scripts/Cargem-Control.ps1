#requires -Version 5.1
<#
.SYNOPSIS
    Day-to-day control of the Cargem containers on the server.

.PARAMETER Action
    Status   containers, health, disk use of the volumes, last backup
    Apply    apply a changed .env (recreates only the containers whose settings changed)
    Restart  restart all containers
    Stop     stop all containers (data is kept)
    Start    start them again
    Logs     last 200 lines of the backend log (-Service to pick another: frontend, postgres, mailpit)

.EXAMPLE
    .\Cargem-Control.ps1 -Action Status
.EXAMPLE
    .\Cargem-Control.ps1 -Action Logs -Service frontend
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Status', 'Apply', 'Restart', 'Stop', 'Start', 'Logs')][string]$Action,
    [ValidateSet('backend', 'frontend', 'postgres', 'mailpit')][string]$Service = 'backend',
    [string]$AppRoot = 'C:\cargem\cargem-platform',
    [string]$BackupRoot = 'C:\cargem-backups'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
. "$PSScriptRoot\Cargem.Common.ps1"

if (-not (Test-DockerReady)) { Write-Fail 'Docker is not running.'; exit 1 }

switch ($Action) {
    'Status' {
        Write-Step 'Containers'
        [void](Invoke-Compose -AppRoot $AppRoot -Arguments @('ps'))
        Write-Step 'Health'
        $port = (Read-DotEnv -Path (Join-Path $AppRoot '.env'))['APP_PORT']
        if (-not $port) { $port = '8089' }
        if (Wait-ForHealth -Url "http://localhost:$port/api/v1/meta/health" -TimeoutSeconds 10) { Write-Ok "App answers on port $port" }
        else { Write-Fail "App does not answer on port $port" }
        Write-Step 'Code'
        $c = (& git -C $AppRoot log -1 --format='%h %cd %s' --date=format:'%d/%m/%Y %H:%M')
        Write-Host "    $c"
        Write-Step 'Last backup'
        $log = Join-Path $BackupRoot 'backup.log'
        if (Test-Path $log) { Get-Content $log -Tail 3 | ForEach-Object { Write-Host "    $_" } } else { Write-Warn 'No backup has run yet.' }
        if (Get-Service -Name cloudflared -ErrorAction SilentlyContinue) {
            Write-Step 'Cloudflare tunnel'
            Write-Host ('    cloudflared service: ' + (Get-Service cloudflared).Status)
        }
    }
    'Apply'   { exit (Invoke-Compose -AppRoot $AppRoot -Arguments @('up', '-d')) }
    'Restart' { exit (Invoke-Compose -AppRoot $AppRoot -Arguments @('restart')) }
    'Stop'    { exit (Invoke-Compose -AppRoot $AppRoot -Arguments @('stop')) }
    'Start'   { exit (Invoke-Compose -AppRoot $AppRoot -Arguments @('start')) }
    'Logs'    { exit (Invoke-Compose -AppRoot $AppRoot -Arguments @('logs', '--tail', '200', $Service)) }
}
