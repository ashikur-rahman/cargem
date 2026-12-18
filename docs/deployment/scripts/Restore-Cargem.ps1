#requires -Version 5.1
<#
.SYNOPSIS
    Restores a Cargem database backup (and optionally the uploaded files) made by Backup-Cargem.ps1.

.DESCRIPTION
    THIS REPLACES THE CURRENT DATABASE. Everything entered since the backup was taken is lost.
    To protect against a wrong choice it first takes a fresh backup labelled 'before-restore',
    and it asks you to type RESTORE before it changes anything.

    Steps: safety backup -> stop backend -> drop and recreate the database -> pg_restore ->
    start backend (Flyway applies any newer migrations) -> wait for health -> unpack the uploads archive.

    Also used to move the data from the current machine to the new server (guide section 9).

.EXAMPLE
    .\Restore-Cargem.ps1 -DumpFile C:\cargem-backups\cargem-db-20261218-0200.dump -UploadsFile C:\cargem-backups\cargem-uploads-20261218-0200.tgz
#>
[CmdletBinding()]
param(
    [string]$AppRoot = 'C:\cargem\cargem-platform',
    [Parameter(Mandatory)][string]$DumpFile,
    [string]$UploadsFile,
    [string]$BackupRoot = 'C:\cargem-backups',
    [switch]$SkipSafetyBackup
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
. "$PSScriptRoot\Cargem.Common.ps1"

if (-not (Test-Path $DumpFile)) { Write-Fail "Not found: $DumpFile"; exit 1 }
if ($UploadsFile -and -not (Test-Path $UploadsFile)) { Write-Fail "Not found: $UploadsFile"; exit 1 }
if (-not (Test-DockerReady)) { Write-Fail 'Docker is not running.'; exit 1 }

$db = Get-DbSettings -AppRoot $AppRoot
Write-Host ''
Write-Host "This replaces database '$($db.Name)' with $DumpFile" -ForegroundColor Yellow
if ($UploadsFile) { Write-Host "and unpacks $UploadsFile into the uploads volume." -ForegroundColor Yellow }
$answer = Read-Host 'Type RESTORE to continue'
if ($answer -cne 'RESTORE') { Write-Host 'Cancelled. Nothing was changed.'; exit 0 }

if (-not $SkipSafetyBackup) {
    Write-Step 'Safety backup of the current data'
    & "$PSScriptRoot\Backup-Cargem.ps1" -AppRoot $AppRoot -BackupRoot $BackupRoot -Label 'before-restore' -KeepDays 36500
    if ($LASTEXITCODE -ne 0) { Write-Fail 'Safety backup failed; stopping without changing anything.'; exit 1 }
}

Write-Step 'Stopping the backend'
[void](Invoke-Compose -AppRoot $AppRoot -Arguments @('stop', 'backend'))

Write-Step 'Recreating the database'
$tmp = '/tmp/cargem-restore.dump'
if ((Invoke-Docker -Arguments @('cp', (Convert-ToDockerPath $DumpFile), "$($script:PgContainer):$tmp")) -ne 0) {
    Write-Fail 'Could not copy the dump into the database container.'; exit 1
}
$sql = "DROP DATABASE IF EXISTS `"$($db.Name)`" WITH (FORCE);"
if ((Invoke-Docker -Arguments @('exec', $script:PgContainer, 'psql', '-U', $db.User, '-d', 'postgres', '-v', 'ON_ERROR_STOP=1', '-c', $sql)) -ne 0) {
    Write-Fail 'DROP DATABASE failed.'; exit 1
}
if ((Invoke-Docker -Arguments @('exec', $script:PgContainer, 'createdb', '-U', $db.User, '-O', $db.User, $db.Name)) -ne 0) {
    Write-Fail 'createdb failed.'; exit 1
}
$code = Invoke-Docker -Arguments @('exec', $script:PgContainer, 'pg_restore', '-U', $db.User, '-d', $db.Name, '--no-owner', '--exit-on-error', $tmp)
[void](Invoke-Docker -Arguments @('exec', $script:PgContainer, 'rm', '-f', $tmp))
if ($code -ne 0) {
    Write-Fail 'pg_restore failed. The safety backup is in the backup folder (label before-restore).'
    exit 1
}
Write-Ok 'Database restored'

Write-Step 'Starting the backend'
[void](Invoke-Compose -AppRoot $AppRoot -Arguments @('start', 'backend'))
Write-Host '    Waiting for health' -NoNewline
if (-not (Wait-ForHealth -TimeoutSeconds 600)) { Write-Fail 'Backend did not become healthy. docker logs --tail 200 cargem-backend'; exit 1 }
Write-Ok 'Backend healthy'

if ($UploadsFile) {
    Write-Step 'Restoring uploaded files'
    $tmpUp = '/tmp/cargem-restore-uploads.tgz'
    if ((Invoke-Docker -Arguments @('cp', (Convert-ToDockerPath $UploadsFile), "$($script:BackendContainer):$tmpUp")) -ne 0) {
        Write-Fail 'Could not copy the uploads archive into the backend container.'; exit 1
    }
    # docker cp writes as root; let the backend's own user read it, then unpack as that user.
    [void](Invoke-Docker -Arguments @('exec', '-u', '0', $script:BackendContainer, 'chmod', '644', $tmpUp))
    $code = Invoke-Docker -Arguments @('exec', $script:BackendContainer, 'tar', 'xzf', $tmpUp, '-C', '/data/uploads')
    [void](Invoke-Docker -Arguments @('exec', '-u', '0', $script:BackendContainer, 'rm', '-f', $tmpUp))
    if ($code -ne 0) { Write-Fail 'Unpacking the uploads failed.'; exit 1 }
    Write-Ok 'Uploads restored'
}

Write-Host 'Restore complete. Sign in and check a few recent records.' -ForegroundColor Green
exit 0
