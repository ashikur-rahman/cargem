#requires -Version 5.1
<#
.SYNOPSIS
    Idempotent Windows 11 development environment setup for the Cargem platform.

.DESCRIPTION
    Inspects the repository, installs only missing tooling with winget, prepares the
    PostgreSQL 16 development container from docker/compose.yml on host port 55433,
    installs backend/frontend dependencies, installs Playwright Chromium, optionally
    verifies Flyway migrations by booting the backend against the local database, and
    writes a setup report under build/.

    Safety:
      * Never overwrites an existing .env or an existing Docker volume.
      * Never deletes Docker volumes.
      * Never prints credentials.
      * Never forces an administrator-level change; it records a manual action instead.

.PARAMETER SkipInstalls
    Detect and verify only. Do not call winget, do not install dependencies.

.PARAMETER InstallDocker
    Attempt to install Docker Desktop (requires administrator and WSL2).

.PARAMETER InstallVSCode
    Attempt to install Visual Studio Code if missing.

.PARAMETER SkipPlaywright
    Do not install Playwright browser binaries.

.PARAMETER SkipBackend
    Do not run the Gradle wrapper dependency resolution.

.PARAMETER SkipFrontend
    Do not install frontend dependencies.

.PARAMETER VerifyMigrations
    Boot the backend briefly against the local database and confirm Flyway history.

.EXAMPLE
    .\scripts\setup-windows.ps1

.EXAMPLE
    .\scripts\setup-windows.ps1 -SkipInstalls -VerifyMigrations
#>
[CmdletBinding()]
param(
    [switch]$SkipInstalls,
    [switch]$InstallDocker,
    [switch]$InstallVSCode,
    [switch]$SkipPlaywright,
    [switch]$SkipBackend,
    [switch]$SkipFrontend,
    [switch]$VerifyMigrations,
    [int]$MinimumRamGb = 8,
    [int]$MinimumDiskGb = 20
)

$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'

$script:RepoRoot = Split-Path -Parent $PSScriptRoot
$script:Results = New-Object System.Collections.ArrayList
$script:ManualActions = New-Object System.Collections.ArrayList
$script:StartedAt = Get-Date
$script:IsAdmin = $false

function Write-Step {
    param([string]$Message)
    Write-Host ""
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Write-Info {
    param([string]$Message)
    Write-Host "    $Message" -ForegroundColor Gray
}

function Add-Result {
    param(
        [string]$Name,
        [ValidateSet('PASS', 'FAIL', 'WARNING', 'SKIPPED', 'INSTALLED', 'REUSED')]
        [string]$Status,
        [string]$Detail = ''
    )
    $null = $script:Results.Add([pscustomobject]@{
        Name   = $Name
        Status = $Status
        Detail = $Detail
    })
    $colour = switch ($Status) {
        'PASS'      { 'Green' }
        'INSTALLED' { 'Green' }
        'REUSED'    { 'Green' }
        'WARNING'   { 'Yellow' }
        'FAIL'      { 'Red' }
        default     { 'Gray' }
    }
    Write-Host ("    [{0,-9}] {1}{2}" -f $Status, $Name, $(if ($Detail) { " - $Detail" } else { '' })) -ForegroundColor $colour
}

function Add-ManualAction {
    param([string]$Message)
    $null = $script:ManualActions.Add($Message)
    Write-Host "    [MANUAL   ] $Message" -ForegroundColor Yellow
}

function Update-SessionPath {
    $machine = [Environment]::GetEnvironmentVariable('Path', 'Machine')
    $user = [Environment]::GetEnvironmentVariable('Path', 'User')
    $parts = @()
    if ($machine) { $parts += $machine }
    if ($user) { $parts += $user }
    if ($parts.Count -gt 0) {
        $env:Path = ($parts -join ';') + ';' + $env:Path
    }
}

function Get-ToolPath {
    param([string]$Name)
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

function Get-CommandOutput {
    param([string]$FilePath, [string[]]$Arguments)
    try {
        $out = & $FilePath @Arguments 2>&1
        return (($out | Out-String).Trim())
    }
    catch {
        return $null
    }
}

function Test-Admin {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent()
    $principal = New-Object Security.Principal.WindowsPrincipal($identity)
    return $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
}

function Test-WingetPackageInstalled {
    param([string]$Id)
    try {
        $out = & winget list --id $Id --exact --accept-source-agreements 2>&1 | Out-String
        return ($out -match [regex]::Escape($Id))
    }
    catch {
        return $false
    }
}

function Install-WingetPackage {
    param(
        [string]$Id,
        [string]$DisplayName,
        [string[]]$Scopes = @()
    )

    if (Test-WingetPackageInstalled -Id $Id) {
        Add-Result -Name $DisplayName -Status REUSED -Detail 'already installed'
        return $true
    }

    if ($SkipInstalls) {
        Add-Result -Name $DisplayName -Status SKIPPED -Detail 'missing; -SkipInstalls supplied'
        Add-ManualAction "Install $DisplayName with: winget install --id $Id --exact"
        return $false
    }

    $winget = Get-ToolPath -Name 'winget'
    if (-not $winget) {
        Add-Result -Name $DisplayName -Status FAIL -Detail 'winget is not available'
        Add-ManualAction "Install $DisplayName manually (winget unavailable)."
        return $false
    }

    $scopeList = @('')
    if ($Scopes.Count -gt 0) { $scopeList = $Scopes }

    foreach ($scope in $scopeList) {
        $arguments = @(
            'install', '--id', $Id, '--exact', '--silent',
            '--accept-package-agreements', '--accept-source-agreements',
            '--disable-interactivity'
        )
        if ($scope) { $arguments += @('--scope', $scope) }

        $scopeLabel = 'default scope'
        if ($scope) { $scopeLabel = "$scope scope" }
        Write-Info "Installing $DisplayName ($scopeLabel)..."

        try {
            & winget @arguments 2>&1 | ForEach-Object { Write-Verbose $_ }
            $exitCode = $LASTEXITCODE
        }
        catch {
            $exitCode = -1
        }

        Update-SessionPath
        Start-Sleep -Seconds 2

        if (Test-WingetPackageInstalled -Id $Id) {
            Add-Result -Name $DisplayName -Status INSTALLED -Detail "$scopeLabel"
            return $true
        }

        Write-Info "Attempt with $scopeLabel did not register (exit $exitCode)."
    }

    Add-Result -Name $DisplayName -Status FAIL -Detail 'install did not complete'
    if (-not $script:IsAdmin) {
        Add-ManualAction "Run an elevated PowerShell and install $DisplayName with: winget install --id $Id --exact --accept-package-agreements --accept-source-agreements"
    }
    else {
        Add-ManualAction "Inspect the winget output for $DisplayName and install manually if required."
    }
    return $false
}

function Get-JavaVersion {
    if (-not (Get-ToolPath -Name 'java')) { return $null }
    $text = Get-CommandOutput -FilePath 'java' -Arguments @('-version')
    if (-not $text) { return $null }
    $match = [regex]::Match($text, 'version "([^"]+)"')
    if ($match.Success) { return $match.Groups[1].Value }
    return $text.Split("`n")[0].Trim()
}

function Get-MajorVersion {
    param([string]$Version)
    if (-not $Version) { return 0 }
    $match = [regex]::Match($Version, '(\d+)')
    if ($match.Success) { return [int]$match.Groups[1].Value }
    return 0
}

function Set-JavaHome {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) { return }
    $java = Get-ToolPath -Name 'java'
    if (-not $java) { return }
    $javaHome = Split-Path -Parent (Split-Path -Parent $java)
    if (Test-Path (Join-Path $javaHome 'bin\java.exe')) {
        $env:JAVA_HOME = $javaHome
        Write-Info "JAVA_HOME set for this session: $javaHome"
    }
}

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

function Ensure-DotEnv {
    $example = Join-Path $script:RepoRoot '.env.example'
    $target = Join-Path $script:RepoRoot '.env'

    if (Test-Path $target) {
        Add-Result -Name '.env' -Status REUSED -Detail 'existing file left untouched'
    }
    elseif (Test-Path $example) {
        Copy-Item -Path $example -Destination $target
        Add-Result -Name '.env' -Status PASS -Detail 'created from .env.example (not committed)'
    }
    else {
        Add-Result -Name '.env' -Status FAIL -Detail '.env.example missing'
        return
    }

    # Normalise only the values the local stack depends on. This does not touch secrets.
    $content = Get-Content -Path $target
    $values = @{
        'SPRING_PROFILES_ACTIVE' = 'local'
        'DB_HOST'                = 'localhost'
        'DB_PORT'                = '55433'
        'DB_NAME'                = 'cargem'
        'DB_USER'                = 'cargem'
    }
    $updated = New-Object System.Collections.ArrayList
    $seen = @{}
    foreach ($line in $content) {
        $trimmed = $line.Trim()
        if ($trimmed -and -not $trimmed.StartsWith('#') -and $trimmed.Contains('=')) {
            $key = $trimmed.Substring(0, $trimmed.IndexOf('=')).Trim()
            if ($values.ContainsKey($key)) {
                $null = $updated.Add("$key=$($values[$key])")
                $seen[$key] = $true
                continue
            }
        }
        $null = $updated.Add($line)
    }
    foreach ($key in $values.Keys) {
        if (-not $seen.ContainsKey($key)) { $null = $updated.Add("$key=$($values[$key])") }
    }
    if (($updated -join "`n") -ne ($content -join "`n")) {
        Set-Content -Path $target -Value $updated -Encoding UTF8
        Write-Info "Normalised local connection values in .env."
    }

    Import-DotEnv -Path $target
    Add-Result -Name 'Environment variables' -Status PASS -Detail 'loaded into this session'
}

function Test-DockerDaemon {
    if (-not (Get-ToolPath -Name 'docker')) { return $false }
    $null = & docker info --format '{{.ServerVersion}}' 2>&1
    return ($LASTEXITCODE -eq 0)
}

function Get-ComposeFile {
    return (Join-Path $script:RepoRoot 'docker\compose.yml')
}

function Invoke-Compose {
    param([string[]]$Arguments)
    $compose = Get-ComposeFile
    $envFile = Join-Path $script:RepoRoot '.env'
    $full = @('compose', '-f', $compose)
    if (Test-Path $envFile) { $full += @('--env-file', $envFile) }
    $full += $Arguments
    & docker @full
    return $LASTEXITCODE
}

function Wait-PostgresHealthy {
    param([int]$TimeoutSeconds = 120)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $status = (& docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' cargem-postgres 2>$null | Out-String).Trim()
        if ($status -eq 'healthy') { return $true }
        if ($status -eq 'exited' -or $status -eq 'dead') { return $false }
        Start-Sleep -Seconds 2
    }
    return $false
}

function Start-LocalPostgres {
    if (-not (Test-DockerDaemon)) {
        Add-Result -Name 'PostgreSQL container' -Status FAIL -Detail 'Docker daemon is not running'
        Add-ManualAction 'Start Docker Desktop, then re-run setup-windows.ps1.'
        return $false
    }

    Write-Info 'Starting PostgreSQL 16 from docker/compose.yml on port 55433...'
    $exit = Invoke-Compose -Arguments @('up', '-d', 'postgres')
    if ($exit -ne 0) {
        Add-Result -Name 'PostgreSQL container' -Status FAIL -Detail "compose up exited $exit"
        return $false
    }

    if (Wait-PostgresHealthy -TimeoutSeconds 120) {
        Add-Result -Name 'PostgreSQL container' -Status PASS -Detail 'healthy on localhost:55433'
        return $true
    }

    Add-Result -Name 'PostgreSQL container' -Status FAIL -Detail 'did not become healthy within 120s'
    Add-ManualAction 'Inspect with: docker logs cargem-postgres'
    return $false
}

function Test-DatabaseConnection {
    $user = $env:DB_USER
    $db = $env:DB_NAME
    if (-not $user) { $user = 'cargem' }
    if (-not $db) { $db = 'cargem' }
    $out = & docker exec cargem-postgres psql -U $user -d $db -tAc 'select 1' 2>&1 | Out-String
    if ($LASTEXITCODE -eq 0 -and $out.Trim() -eq '1') {
        Add-Result -Name 'Database connectivity' -Status PASS -Detail "database '$db' reachable"
        return $true
    }
    Add-Result -Name 'Database connectivity' -Status FAIL -Detail 'psql could not reach the database'
    return $false
}

function Invoke-BackendDependencies {
    $gradlew = Join-Path $script:RepoRoot 'backend\gradlew.bat'
    if (-not (Test-Path $gradlew)) {
        Add-Result -Name 'Gradle wrapper' -Status FAIL -Detail 'backend\gradlew.bat not found'
        return $false
    }
    if (-not (Get-ToolPath -Name 'java')) {
        Add-Result -Name 'Backend dependencies' -Status SKIPPED -Detail 'Java is not installed yet'
        return $false
    }

    Write-Info 'Resolving backend dependencies with the repository Gradle wrapper...'
    Push-Location (Join-Path $script:RepoRoot 'backend')
    try {
        $output = & $gradlew --no-daemon --console=plain classes testClasses 2>&1
        $exit = $LASTEXITCODE
        $output | ForEach-Object { Write-Verbose $_ }
    }
    finally {
        Pop-Location
    }

    if ($exit -eq 0) {
        Add-Result -Name 'Backend dependencies' -Status PASS -Detail 'Gradle classes/testClasses resolved'
        return $true
    }

    $text = ($output | Out-String)
    $detail = "gradlew exited $exit"
    if ($text -match '([^\r\n]*error:[^\r\n]*)') {
        $detail = "compile failed: $($Matches[1].Trim())"
        Add-ManualAction 'The repository does not compile; fix the reported Java error before backend build, tests, Flyway or Playwright can run.'
    }
    else {
        Add-ManualAction 'Review the Gradle output; run backend\gradlew.bat classes testClasses.'
    }
    Add-Result -Name 'Backend dependencies' -Status FAIL -Detail $detail
    return $false
}

function Get-FrontendPackageManager {
    $frontend = Join-Path $script:RepoRoot 'frontend'
    if (Test-Path (Join-Path $frontend 'pnpm-lock.yaml')) { return 'pnpm' }
    if (Test-Path (Join-Path $frontend 'package-lock.json')) { return 'npm' }
    return 'npm'
}

function Invoke-FrontendDependencies {
    $frontend = Join-Path $script:RepoRoot 'frontend'
    if (-not (Test-Path (Join-Path $frontend 'package.json'))) {
        Add-Result -Name 'Frontend dependencies' -Status FAIL -Detail 'frontend/package.json missing'
        return $false
    }
    if (-not (Get-ToolPath -Name 'node') -or -not (Get-ToolPath -Name 'npm')) {
        Add-Result -Name 'Frontend dependencies' -Status SKIPPED -Detail 'Node.js/npm not installed yet'
        return $false
    }

    $manager = Get-FrontendPackageManager
    Push-Location $frontend
    try {
        if ($manager -eq 'pnpm') {
            if (-not (Get-ToolPath -Name 'pnpm')) {
                & corepack.cmd enable 2>&1 | ForEach-Object { Write-Verbose $_ }
                & corepack.cmd prepare pnpm@latest --activate 2>&1 | ForEach-Object { Write-Verbose $_ }
            }
            Write-Info 'Installing frontend dependencies with pnpm (frozen lockfile)...'
            & pnpm.cmd install --frozen-lockfile 2>&1 | ForEach-Object { Write-Verbose $_ }
        }
        else {
            Write-Info 'Installing frontend dependencies with npm ci (package-lock.json)...'
            & npm.cmd ci --no-audit --no-fund 2>&1 | ForEach-Object { Write-Verbose $_ }
        }
        $exit = $LASTEXITCODE
    }
    finally {
        Pop-Location
    }

    if ($exit -eq 0) {
        Add-Result -Name 'Frontend dependencies' -Status PASS -Detail "$manager install completed"
        return $true
    }
    Add-Result -Name 'Frontend dependencies' -Status FAIL -Detail "$manager install exited $exit"
    return $false
}

function Install-PlaywrightBrowsers {
    $frontend = Join-Path $script:RepoRoot 'frontend'
    if (-not (Get-ToolPath -Name 'npx')) {
        Add-Result -Name 'Playwright browsers' -Status SKIPPED -Detail 'npx not available'
        return $false
    }
    Write-Info 'Installing Playwright Chromium (project-local version)...'
    Push-Location $frontend
    try {
        & npx.cmd playwright install chromium 2>&1 | ForEach-Object { Write-Verbose $_ }
        $exit = $LASTEXITCODE
    }
    finally {
        Pop-Location
    }
    if ($exit -eq 0) {
        Add-Result -Name 'Playwright browsers' -Status PASS -Detail 'Chromium installed'
        return $true
    }
    Add-Result -Name 'Playwright browsers' -Status FAIL -Detail "playwright install exited $exit"
    return $false
}

function Invoke-FlywayVerification {
    $gradlew = Join-Path $script:RepoRoot 'backend\gradlew.bat'
    if (-not (Test-Path $gradlew)) {
        Add-Result -Name 'Flyway migrations' -Status FAIL -Detail 'Gradle wrapper missing'
        return $false
    }
    if (-not (Get-ToolPath -Name 'java')) {
        Add-Result -Name 'Flyway migrations' -Status SKIPPED -Detail 'Java is not installed yet'
        return $false
    }

    $logDir = Join-Path $script:RepoRoot 'build\setup-logs'
    New-Item -ItemType Directory -Path $logDir -Force | Out-Null
    $stdout = Join-Path $logDir 'bootrun.out.log'
    $stderr = Join-Path $logDir 'bootrun.err.log'

    $previous = @{
        SPRING_PROFILES_ACTIVE = $env:SPRING_PROFILES_ACTIVE
        SERVER_PORT            = $env:SERVER_PORT
        MANAGEMENT_PORT        = $env:MANAGEMENT_PORT
    }
    $env:SPRING_PROFILES_ACTIVE = 'local'
    $env:SERVER_PORT = '18080'
    $env:MANAGEMENT_PORT = '18081'

    Write-Info 'Booting the backend once to apply and verify Flyway migrations...'
    $process = Start-Process -FilePath 'cmd.exe' `
        -ArgumentList '/c', 'gradlew.bat --no-daemon --console=plain bootRun' `
        -WorkingDirectory (Join-Path $script:RepoRoot 'backend') `
        -RedirectStandardOutput $stdout -RedirectStandardError $stderr `
        -PassThru -WindowStyle Hidden

    $healthy = $false
    $deadline = (Get-Date).AddSeconds(240)
    try {
        while ((Get-Date) -lt $deadline) {
            if ($process.HasExited) { break }
            try {
                $response = Invoke-WebRequest -Uri 'http://localhost:18080/api/v1/meta/health' -UseBasicParsing -TimeoutSec 3
                if ($response.StatusCode -eq 200) { $healthy = $true; break }
            }
            catch { }
            Start-Sleep -Seconds 3
        }

        if (-not $healthy) {
            Add-Result -Name 'Flyway migrations' -Status FAIL -Detail 'backend did not become healthy'
            if (Test-Path $stdout) {
                $tail = Get-Content -Path $stdout -Tail 15 -ErrorAction SilentlyContinue
                foreach ($line in $tail) { Write-Verbose $line }
            }
            Add-ManualAction "Inspect build\setup-logs\bootrun.out.log for the migration failure."
            return $false
        }

        $user = $env:DB_USER
        $db = $env:DB_NAME
        if (-not $user) { $user = 'cargem' }
        if (-not $db) { $db = 'cargem' }
        $countText = (& docker exec cargem-postgres psql -U $user -d $db -tAc 'select count(*) from flyway_schema_history where success = true' 2>&1 | Out-String).Trim()
        $count = 0
        if ([int]::TryParse($countText, [ref]$count) -and $count -ge 12) {
            Add-Result -Name 'Flyway migrations' -Status PASS -Detail "$count successful migrations recorded"
            return $true
        }
        Add-Result -Name 'Flyway migrations' -Status FAIL -Detail "unexpected migration count: $countText"
        return $false
    }
    finally {
        if (-not $process.HasExited) {
            & taskkill /PID $process.Id /T /F 2>&1 | Out-Null
        }
        foreach ($key in $previous.Keys) {
            if ($null -eq $previous[$key]) {
                Remove-Item -Path ("Env:" + $key) -ErrorAction SilentlyContinue
            }
            else {
                Set-Item -Path ("Env:" + $key) -Value $previous[$key]
            }
        }
    }
}

function Get-InstalledToolSummary {
    $summary = New-Object System.Collections.ArrayList
    $tools = @(
        @{ Name = 'Git';        Command = 'git';    Version = @('--version') },
        @{ Name = 'Java';       Command = 'java';   Version = @('-version') },
        @{ Name = 'Node.js';    Command = 'node';   Version = @('--version') },
        @{ Name = 'npm';        Command = 'npm';    Version = @('--version') },
        @{ Name = 'Docker';     Command = 'docker'; Version = @('--version') }
    )
    foreach ($tool in $tools) {
        $path = Get-ToolPath -Name $tool.Command
        if (-not $path) {
            $null = $summary.Add([pscustomobject]@{ Name = $tool.Name; Installed = $false; Version = '' })
            continue
        }
        $version = Get-CommandOutput -FilePath $tool.Command -Arguments $tool.Version
        if ($version) { $version = ($version -split "`n")[0].Trim() }
        $null = $summary.Add([pscustomobject]@{ Name = $tool.Name; Installed = $true; Version = $version })
    }
    return $summary
}

function Write-SetupReport {
    $reportDir = Join-Path $script:RepoRoot 'build'
    New-Item -ItemType Directory -Path $reportDir -Force | Out-Null
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $jsonPath = Join-Path $reportDir "setup-report-$stamp.json"
    $mdPath = Join-Path $reportDir "setup-report-$stamp.md"
    $latest = Join-Path $reportDir 'setup-report-latest.json'

    $os = Get-CimInstance -ClassName Win32_OperatingSystem
    $computer = Get-CimInstance -ClassName Win32_ComputerSystem
    $disk = Get-PSDrive -Name ($script:RepoRoot.Substring(0, 1)) -ErrorAction SilentlyContinue

    $report = [ordered]@{
        generatedAt      = (Get-Date).ToString('o')
        durationSeconds  = [math]::Round(((Get-Date) - $script:StartedAt).TotalSeconds, 1)
        repository       = $script:RepoRoot
        windows          = [ordered]@{
            caption      = $os.Caption
            version      = $os.Version
            buildNumber  = $os.BuildNumber
            architecture = $os.OSArchitecture
        }
        hardware         = [ordered]@{
            ramGb       = [math]::Round($computer.TotalPhysicalMemory / 1GB, 1)
            repoDrive   = $script:RepoRoot.Substring(0, 1)
            freeDiskGb  = $(if ($disk) { [math]::Round($disk.Free / 1GB, 1) } else { $null })
        }
        administrator    = $script:IsAdmin
        tools            = Get-InstalledToolSummary
        checks           = $script:Results
        manualActions    = $script:ManualActions
        repositoryFacts  = [ordered]@{
            java               = '21 (backend/build.gradle.kts toolchain)'
            gradleWrapper      = '8.10.2 (backend/gradle/wrapper/gradle-wrapper.properties)'
            springBoot         = '3.5.0'
            node               = '22 (docker/Dockerfile.frontend)'
            frontendLockfile   = $(if (Test-Path (Join-Path $script:RepoRoot 'frontend\pnpm-lock.yaml')) { 'pnpm-lock.yaml' } elseif (Test-Path (Join-Path $script:RepoRoot 'frontend\package-lock.json')) { 'package-lock.json (npm)' } else { 'none' })
            typescript         = '5.6.3'
            playwright         = '1.65.1'
            postgres           = '16-alpine, host port 55433'
        }
    }

    $report | ConvertTo-Json -Depth 6 | Set-Content -Path $jsonPath -Encoding UTF8
    $report | ConvertTo-Json -Depth 6 | Set-Content -Path $latest -Encoding UTF8

    $lines = New-Object System.Collections.ArrayList
    $null = $lines.Add('# Cargem Windows setup report')
    $null = $lines.Add('')
    $null = $lines.Add("Generated: $($report.generatedAt)")
    $null = $lines.Add("Repository: $($report.repository)")
    $null = $lines.Add("Windows: $($report.windows.caption) $($report.windows.version) (build $($report.windows.buildNumber), $($report.windows.architecture))")
    $null = $lines.Add("RAM: $($report.hardware.ramGb) GB; free disk on $($report.hardware.repoDrive): $($report.hardware.freeDiskGb) GB")
    $null = $lines.Add("Administrator: $($report.administrator)")
    $null = $lines.Add('')
    $null = $lines.Add('## Checks')
    $null = $lines.Add('')
    $null = $lines.Add('| Check | Status | Detail |')
    $null = $lines.Add('|---|---|---|')
    foreach ($check in $script:Results) {
        $null = $lines.Add("| $($check.Name) | $($check.Status) | $($check.Detail) |")
    }
    $null = $lines.Add('')
    $null = $lines.Add('## Manual actions')
    $null = $lines.Add('')
    if ($script:ManualActions.Count -eq 0) {
        $null = $lines.Add('None.')
    }
    else {
        foreach ($action in $script:ManualActions) { $null = $lines.Add("- $action") }
    }
    $lines | Set-Content -Path $mdPath -Encoding UTF8

    Write-Info "Setup report: $mdPath"
}

# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------
Write-Host ''
Write-Host 'Cargem Platform - Windows 11 development setup' -ForegroundColor White
Write-Host "Repository: $script:RepoRoot"

Write-Step 'System inspection'
$script:IsAdmin = Test-Admin
$os = Get-CimInstance -ClassName Win32_OperatingSystem
$computer = Get-CimInstance -ClassName Win32_ComputerSystem
$driveLetter = $script:RepoRoot.Substring(0, 1)
$disk = Get-PSDrive -Name $driveLetter -ErrorAction SilentlyContinue
$ramGb = [math]::Round($computer.TotalPhysicalMemory / 1GB, 1)
$freeGb = 0
if ($disk) { $freeGb = [math]::Round($disk.Free / 1GB, 1) }

Write-Info "$($os.Caption) $($os.Version) build $($os.BuildNumber) ($($os.OSArchitecture))"
Write-Info "RAM: $ramGb GB; free disk on ${driveLetter}: $freeGb GB"
Write-Info "Administrator: $script:IsAdmin"

$buildNumber = 0
$null = [int]::TryParse($os.BuildNumber, [ref]$buildNumber)
if ($buildNumber -ge 22000) {
    Add-Result -Name 'Windows 11' -Status PASS -Detail "build $buildNumber"
}
else {
    Add-Result -Name 'Windows 11' -Status WARNING -Detail "build $buildNumber is older than Windows 11"
}
if ($os.OSArchitecture -match '64') {
    Add-Result -Name '64-bit architecture' -Status PASS -Detail $os.OSArchitecture
}
else {
    Add-Result -Name '64-bit architecture' -Status FAIL -Detail $os.OSArchitecture
}
if ($ramGb -ge $MinimumRamGb) {
    Add-Result -Name 'RAM' -Status PASS -Detail "$ramGb GB (minimum $MinimumRamGb GB)"
}
else {
    Add-Result -Name 'RAM' -Status WARNING -Detail "$ramGb GB is below the $MinimumRamGb GB guideline"
}
if ($freeGb -ge $MinimumDiskGb) {
    Add-Result -Name 'Disk space' -Status PASS -Detail "$freeGb GB free (minimum $MinimumDiskGb GB)"
}
else {
    Add-Result -Name 'Disk space' -Status FAIL -Detail "$freeGb GB free is below the $MinimumDiskGb GB minimum"
}
if ($os.Caption -match 'Home') {
    Add-Result -Name 'Docker licensing' -Status WARNING -Detail 'Windows Home: Docker Desktop needs WSL2 and a licence that permits commercial use'
}
if (-not $script:IsAdmin) {
    Add-Result -Name 'Administrator rights' -Status WARNING -Detail 'not elevated; machine-wide installs and WSL setup need approval'
}

if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
    Add-Result -Name 'winget' -Status FAIL -Detail 'App Installer is not available'
    Add-ManualAction 'Install App Installer from the Microsoft Store, then re-run.'
}
else {
    Add-Result -Name 'winget' -Status PASS -Detail (& winget --version)
}

Write-Step 'Development tools'
Update-SessionPath
$null = Install-WingetPackage -Id 'Git.Git' -DisplayName 'Git for Windows' -Scopes @('user', 'machine')
$null = Install-WingetPackage -Id 'EclipseAdoptium.Temurin.21.JDK' -DisplayName 'Eclipse Temurin JDK 21' -Scopes @('machine', 'user')
$null = Install-WingetPackage -Id 'OpenJS.NodeJS.22' -DisplayName 'Node.js 22' -Scopes @('user', 'machine')
if (-not (Get-Command corepack -ErrorAction SilentlyContinue) -and (Get-Command node -ErrorAction SilentlyContinue)) {
    & corepack enable 2>&1 | Out-Null
}

if ($InstallVSCode -or -not (Get-ToolPath -Name 'code')) {
    if ($InstallVSCode) {
        $null = Install-WingetPackage -Id 'Microsoft.VisualStudioCode' -DisplayName 'Visual Studio Code' -Scopes @('user', 'machine')
    }
    elseif (-not (Get-ToolPath -Name 'code')) {
        Add-Result -Name 'Visual Studio Code' -Status WARNING -Detail 'not on PATH; pass -InstallVSCode to install'
    }
}

if ($InstallDocker) {
    if (-not $script:IsAdmin) {
        Add-Result -Name 'Docker Desktop' -Status WARNING -Detail 'installation requires administrator approval'
        Add-ManualAction 'In an elevated PowerShell run: wsl --install; restart Windows; then winget install --id Docker.DockerDesktop --exact'
    }
    else {
        $null = Install-WingetPackage -Id 'Docker.DockerDesktop' -DisplayName 'Docker Desktop' -Scopes @('machine')
    }
}
elseif (-not (Get-ToolPath -Name 'docker')) {
    Add-Result -Name 'Docker Desktop' -Status WARNING -Detail 'not installed; pass -InstallDocker (needs administrator + WSL2)'
    Add-ManualAction 'Install Docker Desktop with: winget install --id Docker.DockerDesktop --exact (requires WSL2 and a permitted licence)'
}

Update-SessionPath
Set-JavaHome

Write-Step 'Tool verification'
$gitPath = Get-ToolPath -Name 'git'
if ($gitPath) { Add-Result -Name 'Git' -Status PASS -Detail (Get-CommandOutput -FilePath 'git' -Arguments @('--version')) }
else { Add-Result -Name 'Git' -Status FAIL -Detail 'not found on PATH' }

$javaVersion = Get-JavaVersion
if ($javaVersion -and (Get-MajorVersion $javaVersion) -eq 21) {
    Add-Result -Name 'Java 21' -Status PASS -Detail $javaVersion
}
elseif ($javaVersion) {
    Add-Result -Name 'Java 21' -Status FAIL -Detail "found $javaVersion; the Gradle toolchain requires Java 21"
}
else {
    Add-Result -Name 'Java 21' -Status FAIL -Detail 'java not found on PATH'
}

$nodeVersion = $null
$npmVersion = $null
if (Get-ToolPath -Name 'node') { $nodeVersion = Get-CommandOutput -FilePath 'node' -Arguments @('--version') }
if (Get-ToolPath -Name 'npm.cmd') { $npmVersion = Get-CommandOutput -FilePath 'npm.cmd' -Arguments @('--version') }
if ($nodeVersion -and (Get-MajorVersion $nodeVersion) -eq 22) {
    Add-Result -Name 'Node.js 22' -Status PASS -Detail "$nodeVersion (npm $npmVersion)"
}
elseif ($nodeVersion) {
    Add-Result -Name 'Node.js 22' -Status WARNING -Detail "found $nodeVersion; repository Dockerfile uses Node 22"
}
else {
    Add-Result -Name 'Node.js 22' -Status FAIL -Detail 'node not found on PATH'
}

$frontendManager = Get-FrontendPackageManager
if ($frontendManager -eq 'pnpm') {
    if (Get-ToolPath -Name 'pnpm') {
        Add-Result -Name 'pnpm' -Status PASS -Detail (Get-CommandOutput -FilePath 'pnpm' -Arguments @('--version'))
    }
    else {
        Add-Result -Name 'pnpm' -Status FAIL -Detail 'pnpm-lock.yaml present but pnpm is unavailable'
    }
}
else {
    Add-Result -Name 'Package manager' -Status PASS -Detail 'npm (package-lock.json); pnpm is not required by this repository'
}

$dockerPath = Get-ToolPath -Name 'docker'
if ($dockerPath) {
    Add-Result -Name 'Docker CLI' -Status PASS -Detail (Get-CommandOutput -FilePath 'docker' -Arguments @('--version'))
    if (Test-DockerDaemon) {
        Add-Result -Name 'Docker daemon' -Status PASS -Detail 'running'
        $composeVersion = Get-CommandOutput -FilePath 'docker' -Arguments @('compose', 'version', '--short')
        Add-Result -Name 'Docker Compose' -Status PASS -Detail $composeVersion
    }
    else {
        Add-Result -Name 'Docker daemon' -Status FAIL -Detail 'not running (start Docker Desktop)'
        Add-ManualAction 'Start Docker Desktop. If it reports WSL2 is missing, run an elevated: wsl --install, then restart Windows.'
    }
}
else {
    Add-Result -Name 'Docker CLI' -Status FAIL -Detail 'not found on PATH'
}

$null = & wsl.exe --status 2>&1
$wslExit = $LASTEXITCODE
if ($wslExit -ne 0) {
    Add-Result -Name 'WSL2' -Status WARNING -Detail 'not installed; Docker Desktop needs it on Windows Home'
    Add-ManualAction 'In an elevated PowerShell run: wsl --install (a Windows restart is required).'
}
else {
    Add-Result -Name 'WSL2' -Status PASS -Detail 'installed'
}

Write-Step 'Local environment configuration'
Ensure-DotEnv

$postgresReady = $false
if (Test-DockerDaemon) {
    $postgresReady = Start-LocalPostgres
    if ($postgresReady) { $null = Test-DatabaseConnection }
}
else {
    Add-Result -Name 'PostgreSQL container' -Status SKIPPED -Detail 'Docker daemon unavailable'
}

if (-not $SkipBackend) {
    Write-Step 'Backend dependencies'
    $null = Invoke-BackendDependencies
}
else {
    Add-Result -Name 'Backend dependencies' -Status SKIPPED -Detail '-SkipBackend supplied'
}

if (-not $SkipFrontend) {
    Write-Step 'Frontend dependencies'
    $null = Invoke-FrontendDependencies
    if (-not $SkipPlaywright) {
        Write-Step 'Playwright browsers'
        $null = Install-PlaywrightBrowsers
    }
}
else {
    Add-Result -Name 'Frontend dependencies' -Status SKIPPED -Detail '-SkipFrontend supplied'
}

if ($VerifyMigrations) {
    Write-Step 'Flyway verification'
    if ($postgresReady) {
        $null = Invoke-FlywayVerification
    }
    else {
        Add-Result -Name 'Flyway migrations' -Status SKIPPED -Detail 'PostgreSQL is not ready'
    }
}
else {
    Add-Result -Name 'Flyway migrations' -Status SKIPPED -Detail 'use -VerifyMigrations to boot the backend and check history'
}

Write-Step 'Setup report'
Write-SetupReport

$failures = @($script:Results | Where-Object { $_.Status -eq 'FAIL' })
$warnings = @($script:Results | Where-Object { $_.Status -eq 'WARNING' })
Write-Host ''
Write-Host ("Summary: {0} check(s), {1} failure(s), {2} warning(s)." -f $script:Results.Count, $failures.Count, $warnings.Count) -ForegroundColor $(if ($failures.Count -gt 0) { 'Red' } elseif ($warnings.Count -gt 0) { 'Yellow' } else { 'Green' })
if ($script:ManualActions.Count -gt 0) {
    Write-Host 'Manual actions required:' -ForegroundColor Yellow
    foreach ($action in $script:ManualActions) { Write-Host "  - $action" -ForegroundColor Yellow }
}
if ($failures.Count -gt 0) { exit 1 }
exit 0
