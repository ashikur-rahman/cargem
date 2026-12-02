#requires -Version 5.1
<#
.SYNOPSIS
    Verifies that this Windows machine can build, test and run the Cargem platform.

.DESCRIPTION
    Reports PASS, FAIL or WARNING for every required check and exits non-zero when a
    blocking check fails. It is read-only: it starts nothing and changes nothing except
    loading .env into the current process.

.EXAMPLE
    .\scripts\verify-environment.ps1
#>
[CmdletBinding()]
param()

$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'

$script:RepoRoot = Split-Path -Parent $PSScriptRoot
$script:Failures = New-Object System.Collections.ArrayList
$script:Warnings = New-Object System.Collections.ArrayList
$script:Passes = New-Object System.Collections.ArrayList

function Write-Check {
    param(
        [string]$Name,
        [ValidateSet('PASS', 'FAIL', 'WARNING', 'SKIPPED')]
        [string]$Status,
        [string]$Detail = ''
    )
    $colour = switch ($Status) {
        'PASS'    { 'Green' }
        'FAIL'    { 'Red' }
        'WARNING' { 'Yellow' }
        default   { 'Gray' }
    }
    Write-Host ("[{0,-7}] {1}{2}" -f $Status, $Name, $(if ($Detail) { " - $Detail" } else { '' })) -ForegroundColor $colour
    switch ($Status) {
        'PASS'    { $null = $script:Passes.Add($Name) }
        'FAIL'    { $null = $script:Failures.Add("$Name $Detail") }
        'WARNING' { $null = $script:Warnings.Add("$Name $Detail") }
    }
}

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

function Get-Output {
    param([string]$FilePath, [string[]]$Arguments)
    try {
        $out = & $FilePath @Arguments 2>&1
        return (($out | Out-String).Trim())
    }
    catch {
        return $null
    }
}

function Get-MajorVersion {
    param([string]$Version)
    if (-not $Version) { return 0 }
    $match = [regex]::Match($Version, '(\d+)')
    if ($match.Success) { return [int]$match.Groups[1].Value }
    return 0
}

function Import-DotEnv {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return $false }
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
    return $true
}

function Test-DockerDaemon {
    if (-not (Get-ToolPath -Name 'docker')) { return $false }
    $null = & docker info --format '{{.ServerVersion}}' 2>&1
    return ($LASTEXITCODE -eq 0)
}

function Get-FrontendPackageManager {
    $frontend = Join-Path $script:RepoRoot 'frontend'
    if (Test-Path (Join-Path $frontend 'pnpm-lock.yaml')) { return 'pnpm' }
    if (Test-Path (Join-Path $frontend 'package-lock.json')) { return 'npm' }
    return 'none'
}

Write-Host ''
Write-Host 'Cargem Platform - environment verification' -ForegroundColor White
Write-Host "Repository: $script:RepoRoot"
Write-Host ''

# Repository facts -----------------------------------------------------------
Write-Host 'Repository' -ForegroundColor Cyan
$required = @(
    'backend\build.gradle.kts',
    'backend\gradlew.bat',
    'backend\gradle\wrapper\gradle-wrapper.properties',
    'frontend\package.json',
    'docker\compose.yml',
    '.env.example'
)
$missing = @()
foreach ($relative in $required) {
    if (-not (Test-Path (Join-Path $script:RepoRoot $relative))) { $missing += $relative }
}
if ($missing.Count -eq 0) {
    Write-Check -Name 'Repository layout' -Status PASS -Detail 'required build and compose files present'
}
else {
    Write-Check -Name 'Repository layout' -Status FAIL -Detail ("missing: " + ($missing -join ', '))
}

$wrapperProps = Join-Path $script:RepoRoot 'backend\gradle\wrapper\gradle-wrapper.properties'
if (Test-Path $wrapperProps) {
    $wrapperText = Get-Content -Path $wrapperProps -Raw
    $match = [regex]::Match($wrapperText, 'gradle-([0-9.]+)-bin\.zip')
    if ($match.Success) {
        Write-Check -Name 'Gradle wrapper' -Status PASS -Detail "pinned to $($match.Groups[1].Value)"
    }
    else {
        Write-Check -Name 'Gradle wrapper' -Status WARNING -Detail 'distribution URL not recognised'
    }
}

$frontendManager = Get-FrontendPackageManager
if ($frontendManager -eq 'npm') {
    Write-Check -Name 'Frontend lockfile' -Status PASS -Detail 'package-lock.json (npm)'
}
elseif ($frontendManager -eq 'pnpm') {
    Write-Check -Name 'Frontend lockfile' -Status PASS -Detail 'pnpm-lock.yaml (pnpm)'
}
else {
    Write-Check -Name 'Frontend lockfile' -Status WARNING -Detail 'no lockfile found'
}

# Environment file -----------------------------------------------------------
if (Import-DotEnv -Path (Join-Path $script:RepoRoot '.env')) {
    Write-Check -Name '.env' -Status PASS -Detail 'present and loaded (contents not printed)'
}
else {
    Write-Check -Name '.env' -Status WARNING -Detail 'missing; run scripts\setup-windows.ps1'
}
if ($env:DB_PORT -eq '55433') {
    Write-Check -Name 'DB_PORT' -Status PASS -Detail '55433 (matches docker/compose.yml)'
}
elseif ($env:DB_PORT) {
    Write-Check -Name 'DB_PORT' -Status WARNING -Detail "set to $($env:DB_PORT); compose publishes 55433"
}
else {
    Write-Check -Name 'DB_PORT' -Status WARNING -Detail 'not set; local profile falls back to 5433'
}

# Tooling --------------------------------------------------------------------
Write-Host ''
Write-Host 'Tooling' -ForegroundColor Cyan

$git = Get-ToolPath -Name 'git'
if ($git) {
    Write-Check -Name 'Git' -Status PASS -Detail (Get-Output -FilePath 'git' -Arguments @('--version'))
}
else {
    Write-Check -Name 'Git' -Status FAIL -Detail 'not found on PATH'
}

$java = Get-ToolPath -Name 'java'
if ($java) {
    $javaText = Get-Output -FilePath 'java' -Arguments @('-version')
    $javaMatch = [regex]::Match($javaText, 'version "([^"]+)"')
    $javaVersion = $null
    if ($javaMatch.Success) { $javaVersion = $javaMatch.Groups[1].Value }
    if ((Get-MajorVersion $javaVersion) -eq 21) {
        Write-Check -Name 'Java 21' -Status PASS -Detail $javaVersion
    }
    else {
        Write-Check -Name 'Java 21' -Status FAIL -Detail "found '$javaVersion'; Gradle toolchain requires 21"
    }
}
else {
    Write-Check -Name 'Java 21' -Status FAIL -Detail 'not found on PATH'
}

$node = Get-ToolPath -Name 'node'
$npm = Get-ToolPath -Name 'npm.cmd'
if ($node) {
    $nodeVersion = Get-Output -FilePath 'node' -Arguments @('--version')
    $npmVersion = $null
    if ($npm) { $npmVersion = Get-Output -FilePath 'npm.cmd' -Arguments @('--version') }
    if ((Get-MajorVersion $nodeVersion) -eq 22) {
        Write-Check -Name 'Node.js 22' -Status PASS -Detail "$nodeVersion (npm $npmVersion)"
    }
    elseif ((Get-MajorVersion $nodeVersion) -gt 22) {
        Write-Check -Name 'Node.js 22' -Status WARNING -Detail "found $nodeVersion; Dockerfile pins Node 22"
    }
    else {
        Write-Check -Name 'Node.js 22' -Status FAIL -Detail "found $nodeVersion; Dockerfile pins Node 22"
    }
}
else {
    Write-Check -Name 'Node.js' -Status FAIL -Detail 'not found on PATH'
}

if ($frontendManager -eq 'pnpm') {
    $pnpm = Get-ToolPath -Name 'pnpm.cmd'
    if ($pnpm) {
        Write-Check -Name 'pnpm' -Status PASS -Detail (Get-Output -FilePath 'pnpm.cmd' -Arguments @('--version'))
    }
    else {
        Write-Check -Name 'pnpm' -Status FAIL -Detail 'pnpm-lock.yaml present but pnpm is unavailable'
    }
}
else {
    if ($npm) {
        Write-Check -Name 'Package manager' -Status PASS -Detail 'npm with package-lock.json (pnpm not used by this repo)'
    }
    else {
        Write-Check -Name 'Package manager' -Status FAIL -Detail 'npm not found'
    }
}

$docker = Get-ToolPath -Name 'docker'
if ($docker) {
    Write-Check -Name 'Docker' -Status PASS -Detail (Get-Output -FilePath 'docker' -Arguments @('--version'))
    if (Test-DockerDaemon) {
        Write-Check -Name 'Docker daemon' -Status PASS -Detail 'running'
        $compose = Get-Output -FilePath 'docker' -Arguments @('compose', 'version', '--short')
        if ($compose) {
            Write-Check -Name 'Docker Compose' -Status PASS -Detail $compose
        }
        else {
            Write-Check -Name 'Docker Compose' -Status FAIL -Detail 'compose plugin unavailable'
        }
    }
    else {
        Write-Check -Name 'Docker daemon' -Status FAIL -Detail 'not running; start Docker Desktop'
        Write-Check -Name 'Docker Compose' -Status SKIPPED -Detail 'daemon not running'
    }
}
else {
    Write-Check -Name 'Docker' -Status FAIL -Detail 'not found on PATH'
    Write-Check -Name 'Docker Compose' -Status SKIPPED -Detail 'Docker missing'
}

$code = Get-ToolPath -Name 'code'
if ($code) {
    Write-Check -Name 'Visual Studio Code' -Status PASS -Detail 'available on PATH'
}
else {
    Write-Check -Name 'Visual Studio Code' -Status WARNING -Detail 'not on PATH; optional'
}

$null = & wsl.exe --status 2>&1
$wslExit = $LASTEXITCODE
if ($wslExit -ne 0) {
    Write-Check -Name 'WSL2' -Status WARNING -Detail 'not installed; required before Docker Desktop'
}
else {
    Write-Check -Name 'WSL2' -Status PASS -Detail 'installed'
}

# Database -------------------------------------------------------------------
Write-Host ''
Write-Host 'Database' -ForegroundColor Cyan

if (Test-DockerDaemon) {
    $containerStatus = (& docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' cargem-postgres 2>$null | Out-String).Trim()
    if ($containerStatus -eq 'healthy') {
        Write-Check -Name 'PostgreSQL container' -Status PASS -Detail 'cargem-postgres healthy'
    }
    elseif ($containerStatus) {
        Write-Check -Name 'PostgreSQL container' -Status FAIL -Detail "cargem-postgres state: $containerStatus"
    }
    else {
        Write-Check -Name 'PostgreSQL container' -Status WARNING -Detail 'not created; run scripts\start-local.ps1'
    }

    if ($containerStatus -eq 'healthy') {
        $user = $env:DB_USER
        $db = $env:DB_NAME
        if (-not $user) { $user = 'cargem' }
        if (-not $db) { $db = 'cargem' }
        $ping = (& docker exec cargem-postgres psql -U $user -d $db -tAc 'select 1' 2>&1 | Out-String).Trim()
        if ($ping -eq '1') {
            Write-Check -Name 'Database connectivity' -Status PASS -Detail "SELECT 1 succeeded on '$db'"
        }
        else {
            Write-Check -Name 'Database connectivity' -Status FAIL -Detail 'psql SELECT 1 failed'
        }

        $history = (& docker exec cargem-postgres psql -U $user -d $db -tAc "select count(*) from information_schema.tables where table_name = 'flyway_schema_history'" 2>&1 | Out-String).Trim()
        if ($history -eq '1') {
            $count = (& docker exec cargem-postgres psql -U $user -d $db -tAc 'select count(*) from flyway_schema_history where success = true' 2>&1 | Out-String).Trim()
            $countValue = 0
            if ([int]::TryParse($count, [ref]$countValue) -and $countValue -ge 12) {
                Write-Check -Name 'Flyway history' -Status PASS -Detail "$count successful migrations"
            }
            else {
                Write-Check -Name 'Flyway history' -Status WARNING -Detail "only $count successful migration(s) recorded"
            }
        }
        else {
            Write-Check -Name 'Flyway history' -Status WARNING -Detail 'not migrated yet; first backend start applies V1-V12'
        }
    }
    else {
        Write-Check -Name 'Database connectivity' -Status SKIPPED -Detail 'container not healthy'
        Write-Check -Name 'Flyway history' -Status SKIPPED -Detail 'container not healthy'
    }
}
else {
    Write-Check -Name 'PostgreSQL container' -Status SKIPPED -Detail 'Docker daemon unavailable'
    Write-Check -Name 'Database connectivity' -Status SKIPPED -Detail 'Docker daemon unavailable'
    Write-Check -Name 'Flyway history' -Status SKIPPED -Detail 'Docker daemon unavailable'
}

# Build readiness ------------------------------------------------------------
Write-Host ''
Write-Host 'Build readiness' -ForegroundColor Cyan

$gradlew = Join-Path $script:RepoRoot 'backend\gradlew.bat'
if ((Test-Path $gradlew) -and $java) {
    $versionOutput = $null
    Push-Location (Join-Path $script:RepoRoot 'backend')
    try {
        $versionOutput = & .\gradlew.bat --version --no-daemon --console=plain 2>&1 | Out-String
        $exit = $LASTEXITCODE
    }
    catch {
        $exit = -1
    }
    finally {
        Pop-Location
    }
    if ($exit -eq 0 -and $versionOutput -match 'Gradle 8\.10\.2') {
        Write-Check -Name 'Gradle ready' -Status PASS -Detail 'wrapper 8.10.2 runs with Java 21'
    }
    elseif ($exit -eq 0) {
        Write-Check -Name 'Gradle ready' -Status WARNING -Detail 'wrapper runs but version is unexpected'
    }
    else {
        Write-Check -Name 'Gradle ready' -Status FAIL -Detail 'gradlew.bat --version failed'
    }
}
else {
    Write-Check -Name 'Gradle ready' -Status SKIPPED -Detail 'Java or wrapper missing'
}

$frontend = Join-Path $script:RepoRoot 'frontend'
if ((Test-Path (Join-Path $frontend 'node_modules\vite')) -and (Test-Path (Join-Path $frontend 'node_modules\@playwright\test'))) {
    Write-Check -Name 'Frontend ready' -Status PASS -Detail 'node_modules present (vite, Playwright)'
}
elseif (Test-Path (Join-Path $frontend 'node_modules')) {
    Write-Check -Name 'Frontend ready' -Status WARNING -Detail 'node_modules incomplete; run setup-windows.ps1'
}
else {
    Write-Check -Name 'Frontend ready' -Status FAIL -Detail 'node_modules missing; run npm ci'
}

if (Test-Path (Join-Path $frontend 'node_modules\@playwright\test')) {
    $browserRoot = Join-Path $env:LOCALAPPDATA 'ms-playwright'
    $chromium = @()
    if (Test-Path $browserRoot) {
        $chromium = @(Get-ChildItem -Path $browserRoot -Directory -Filter 'chromium-*' -ErrorAction SilentlyContinue)
    }
    if ($chromium.Count -gt 0) {
        Write-Check -Name 'Playwright Chromium' -Status PASS -Detail $chromium[0].Name
    }
    else {
        Write-Check -Name 'Playwright Chromium' -Status WARNING -Detail 'browser not installed; run npx playwright install chromium'
    }
}
else {
    Write-Check -Name 'Playwright Chromium' -Status SKIPPED -Detail 'Playwright dependency missing'
}

# Summary --------------------------------------------------------------------
Write-Host ''
$total = $script:Passes.Count + $script:Failures.Count + $script:Warnings.Count
Write-Host ("Summary: {0} pass, {1} warning, {2} fail ({3} checks)." -f $script:Passes.Count, $script:Warnings.Count, $script:Failures.Count, $total) -ForegroundColor $(if ($script:Failures.Count -gt 0) { 'Red' } elseif ($script:Warnings.Count -gt 0) { 'Yellow' } else { 'Green' })

if ($script:Warnings.Count -gt 0) {
    Write-Host 'Warnings:' -ForegroundColor Yellow
    foreach ($warning in $script:Warnings) { Write-Host "  - $warning" -ForegroundColor Yellow }
}
if ($script:Failures.Count -gt 0) {
    Write-Host 'Failures:' -ForegroundColor Red
    foreach ($failure in $script:Failures) { Write-Host "  - $failure" -ForegroundColor Red }
    exit 1
}

exit 0
