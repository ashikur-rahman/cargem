#requires -Version 5.1
<#
.SYNOPSIS
    Registers the nightly Cargem backup as a Windows scheduled task.

.DESCRIPTION
    Creates (or replaces) the task "Cargem nightly backup", which runs Backup-Cargem.ps1 every day at
    -At (default 02:00) as the current Windows user. It runs as this user because Docker Desktop belongs
    to the signed-in user; the server is set to sign this user in automatically (guide step 3), so the
    task also runs after a reboot.

    The containers themselves need no task: they have restart: unless-stopped and come back by
    themselves whenever Docker starts.

.EXAMPLE
    .\Register-CargemTasks.ps1 -CopyTo '\\nas\backups\cargem'
#>
[CmdletBinding()]
param(
    [string]$AppRoot = 'C:\cargem\cargem-platform',
    [string]$BackupRoot = 'C:\cargem-backups',
    [string]$CopyTo,
    [int]$KeepDays = 30,
    [string]$At = '02:00'
)

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\Cargem.Common.ps1"

$script = Join-Path $PSScriptRoot 'Backup-Cargem.ps1'
$arguments = "-NoProfile -ExecutionPolicy Bypass -File `"$script`" -AppRoot `"$AppRoot`" -BackupRoot `"$BackupRoot`" -KeepDays $KeepDays"
if ($CopyTo) { $arguments += " -CopyTo `"$CopyTo`"" }
if ($env:CARGEM_DOCKER_MODE -eq 'wsl') {
    # The task does not inherit this window's variables; pass the Docker mode through a wrapper command.
    $arguments = "-NoProfile -ExecutionPolicy Bypass -Command `"`$env:CARGEM_DOCKER_MODE='wsl'; `$env:CARGEM_WSL_DISTRO='$(Get-WslDistro)'; & '$script' -AppRoot '$AppRoot' -BackupRoot '$BackupRoot' -KeepDays $KeepDays"
    if ($CopyTo) { $arguments += " -CopyTo '$CopyTo'" }
    $arguments += '; exit $LASTEXITCODE"'
}

$action = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument $arguments -WorkingDirectory $PSScriptRoot
$trigger = New-ScheduledTaskTrigger -Daily -At $At
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Hours 2) `
    -RestartCount 2 -RestartInterval (New-TimeSpan -Minutes 15)
$principal = New-ScheduledTaskPrincipal -UserId "$env:USERDOMAIN\$env:USERNAME" -LogonType Interactive -RunLevel Limited

Register-ScheduledTask -TaskName 'Cargem nightly backup' -TaskPath '\Cargem\' -Action $action -Trigger $trigger `
    -Settings $settings -Principal $principal -Force | Out-Null

Write-Ok "Task '\Cargem\Cargem nightly backup' runs daily at $At and writes to $BackupRoot"
Write-Host '    Run it once now to check:  Start-ScheduledTask -TaskPath ''\Cargem\'' -TaskName ''Cargem nightly backup'''
Write-Host "    Then look at:              $BackupRoot\backup.log"
