#requires -Version 5.1
<#
.SYNOPSIS
    Backs up the Cargem database and uploaded files to C:\cargem-backups (or another folder).

.DESCRIPTION
    Writes two files per run, named with the date and time:
      cargem-db-YYYYMMDD-HHMM.dump        pg_dump custom format of the whole database (restore with Restore-Cargem.ps1)
      cargem-uploads-YYYYMMDD-HHMM.tgz    every uploaded file (documents, signed PDFs, photos)
    The dump is checked with pg_restore --list before the run counts as good. The app keeps running.
    Files older than -KeepDays are removed from the backup folder (only files this script names).

.PARAMETER BackupRoot
    Default C:\cargem-backups.

.PARAMETER CopyTo
    Optional second place for the same files, e.g. a NAS share (\\nas\backups\cargem) or a OneDrive
    folder. A backup that only exists on the server is lost with the server.

.PARAMETER KeepDays
    Default 30.

.EXAMPLE
    .\Backup-Cargem.ps1
.EXAMPLE
    .\Backup-Cargem.ps1 -CopyTo '\\nas\backups\cargem' -KeepDays 60
#>
[CmdletBinding()]
param(
    [string]$AppRoot = 'C:\cargem\cargem-platform',
    [string]$BackupRoot = 'C:\cargem-backups',
    [string]$CopyTo,
    [int]$KeepDays = 30,
    [string]$Label
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
. "$PSScriptRoot\Cargem.Common.ps1"

if (-not (Test-Path $BackupRoot)) { New-Item -ItemType Directory -Path $BackupRoot -Force | Out-Null }
$stamp = Get-Date -Format 'yyyyMMdd-HHmm'
if ($Label) { $stamp = "$stamp-$Label" }
$logPath = Join-Path $BackupRoot 'backup.log'
function Write-Log { param([string]$m) Add-Content -Path $logPath -Value ("{0}  {1}" -f (Get-Date -Format 's'), $m) }

$db = Get-DbSettings -AppRoot $AppRoot
$dbFile = Join-Path $BackupRoot "cargem-db-$stamp.dump"
$upFile = Join-Path $BackupRoot "cargem-uploads-$stamp.tgz"
$failed = $false

Write-Step "Database backup -> $dbFile"
if (-not (Test-DockerReady)) { Write-Fail 'Docker is not running.'; Write-Log 'FAILED docker not running'; exit 1 }

$tmp = "/tmp/cargem-db-$stamp.dump"
$code = Invoke-Docker -Arguments @('exec', $script:PgContainer, 'pg_dump', '-U', $db.User, '-d', $db.Name, '-Fc', '-f', $tmp)
if ($code -eq 0) {
    $code = Invoke-Docker -Arguments @('exec', $script:PgContainer, 'sh', '-c', "pg_restore --list $tmp > /dev/null")
    if ($code -ne 0) { Write-Fail 'The dump could not be read back by pg_restore.'; $failed = $true }
    else {
        $code = Invoke-Docker -Arguments @('cp', "$($script:PgContainer):$tmp", (Convert-ToDockerPath $dbFile))
        if ($code -ne 0) { Write-Fail 'docker cp of the dump failed.'; $failed = $true }
    }
    [void](Invoke-Docker -Arguments @('exec', $script:PgContainer, 'rm', '-f', $tmp))
}
else { Write-Fail 'pg_dump failed.'; $failed = $true }

if (-not $failed) {
    $size = [math]::Round((Get-Item $dbFile).Length / 1MB, 2)
    Write-Ok "Database: $size MB, verified with pg_restore --list"
}

Write-Step "Uploaded files -> $upFile"
$tmpUp = "/tmp/cargem-uploads-$stamp.tgz"
$code = Invoke-Docker -Arguments @('exec', $script:BackendContainer, 'tar', 'czf', $tmpUp, '-C', '/data/uploads', '.')
if ($code -eq 0) {
    $code = Invoke-Docker -Arguments @('cp', "$($script:BackendContainer):$tmpUp", (Convert-ToDockerPath $upFile))
    if ($code -ne 0) { Write-Fail 'docker cp of the uploads archive failed.'; $failed = $true }
    else { Write-Ok ("Uploads: {0} MB" -f [math]::Round((Get-Item $upFile).Length / 1MB, 2)) }
    [void](Invoke-Docker -Arguments @('exec', $script:BackendContainer, 'rm', '-f', $tmpUp))
}
else { Write-Fail 'Archiving /data/uploads failed (is cargem-backend running?).'; $failed = $true }

if ($CopyTo -and -not $failed) {
    Write-Step "Second copy -> $CopyTo"
    try {
        if (-not (Test-Path $CopyTo)) { New-Item -ItemType Directory -Path $CopyTo -Force | Out-Null }
        Copy-Item -Path $dbFile, $upFile -Destination $CopyTo -Force
        Write-Ok 'Copied'
    }
    catch { Write-Fail "Copy failed: $($_.Exception.Message)"; $failed = $true }
}

Write-Step "Removing backups older than $KeepDays days"
$cutoff = (Get-Date).AddDays(-$KeepDays)
$old = Get-ChildItem -Path $BackupRoot -File |
    Where-Object { $_.Name -match '^cargem-(db|uploads)-\d{8}-\d{4}.*\.(dump|tgz)$' -and $_.LastWriteTime -lt $cutoff }
foreach ($f in $old) { Remove-Item -Path $f.FullName -Force; Write-Ok "Removed $($f.Name)" }
if (-not $old) { Write-Ok 'Nothing to remove' }

if ($failed) { Write-Log "FAILED $stamp"; Write-Host 'Backup FAILED.' -ForegroundColor Red; exit 1 }
Write-Log "OK $stamp db=$dbFile uploads=$upFile"
Write-Host 'Backup complete.' -ForegroundColor Green
exit 0
