#requires -Version 5.1
<#
.SYNOPSIS
    Updates the server to the latest pushed code of its branch.

.DESCRIPTION
    backup -> git pull (fast-forward only) -> rebuild images -> restart -> wait for health.
    New database migrations run by themselves when the backend starts. Staff are signed out for the
    one or two minutes the backend restarts, so run it outside opening hours.

    If anything fails it prints the commit you were on and the backup to go back to.

.EXAMPLE
    .\Update-Cargem.ps1
#>
[CmdletBinding()]
param(
    [string]$AppRoot = 'C:\cargem\cargem-platform',
    [string]$BackupRoot = 'C:\cargem-backups',
    [switch]$SkipBackup
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
. "$PSScriptRoot\Cargem.Common.ps1"

if (-not (Test-DockerReady)) { Write-Fail 'Docker is not running.'; exit 1 }

$before = (& git -C $AppRoot rev-parse HEAD).Trim()
$branch = (& git -C $AppRoot rev-parse --abbrev-ref HEAD).Trim()
Write-Step "Current version: $branch @ $($before.Substring(0, 7))"

$dirty = & git -C $AppRoot status --porcelain --untracked-files=no
if ($dirty) {
    Write-Fail 'Files in the server copy were edited by hand. Undo or commit them first:'
    $dirty | ForEach-Object { Write-Host "      $_" }
    exit 1
}

if (-not $SkipBackup) {
    Write-Step 'Backup before the update'
    & "$PSScriptRoot\Backup-Cargem.ps1" -AppRoot $AppRoot -BackupRoot $BackupRoot -Label 'before-update'
    if ($LASTEXITCODE -ne 0) { Write-Fail 'Backup failed; the update was not started.'; exit 1 }
}

Write-Step "Pulling $branch"
& git -C $AppRoot fetch origin $branch
if ($LASTEXITCODE -ne 0) { Write-Fail 'git fetch failed.'; exit 1 }
& git -C $AppRoot merge --ff-only "origin/$branch"
if ($LASTEXITCODE -ne 0) { Write-Fail 'The branch cannot be fast-forwarded (history was rewritten?). Nothing changed.'; exit 1 }
$after = (& git -C $AppRoot rev-parse HEAD).Trim()
if ($after -eq $before) { Write-Ok 'Already up to date. Rebuilding anyway is not needed.'; exit 0 }
& git -C $AppRoot log --oneline "$before..$after" | Select-Object -First 30 | ForEach-Object { Write-Host "      $_" }

$newMigrations = & git -C $AppRoot diff --name-only $before $after -- 'backend/src/main/resources/db/migration'
if ($newMigrations) { Write-Warn ("{0} database migration file(s) in this update; they run on start." -f @($newMigrations).Count) }

Write-Step 'Rebuilding the images'
if ((Invoke-Compose -AppRoot $AppRoot -Arguments @('build')) -ne 0) {
    Write-Fail "Build failed. The old containers are still running. To return the code: git -C $AppRoot reset --hard $before"
    exit 1
}

Write-Step 'Restarting'
if ((Invoke-Compose -AppRoot $AppRoot -Arguments @('up', '-d')) -ne 0) { Write-Fail 'docker compose up failed.'; exit 1 }
Write-Host '    Waiting for health' -NoNewline
if (-not (Wait-ForHealth -TimeoutSeconds 600)) {
    Write-Fail 'The new version did not become healthy.'
    Write-Host "    Logs:      docker logs --tail 200 cargem-backend"
    Write-Host "    Go back:   1. git -C $AppRoot reset --hard $before"
    Write-Host "               2. .\Install-Cargem.ps1 -Branch $branch   (rebuilds and starts the previous version)"
    Write-Host "               3. If this update had migrations, restore the 'before-update' backup with"
    Write-Host "                  Restore-Cargem.ps1 (guide section 11)."
    exit 1
}
Write-Ok "Running $branch @ $($after.Substring(0, 7))"

# Old image layers pile up with every build; remove the dangling ones (never volumes).
[void](Invoke-Docker -Arguments @('image', 'prune', '-f'))
Write-Host 'Update complete.' -ForegroundColor Green
exit 0
