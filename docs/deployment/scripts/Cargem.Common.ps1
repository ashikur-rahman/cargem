#requires -Version 5.1
<#
    Shared helpers for the Cargem server scripts. Dot-source it; do not run it directly.

        . "$PSScriptRoot\Cargem.Common.ps1"

    Docker is reached in one of two ways:
      * Docker Desktop (Windows 10/11 Pro): the 'docker' command is on PATH.
      * Docker Engine inside WSL2 (Windows Server): set $env:CARGEM_DOCKER_MODE = 'wsl' and, if the
        distribution is not 'Ubuntu', $env:CARGEM_WSL_DISTRO. Windows paths are converted to /mnt/c/...
#>

$script:CargemProject = 'cargem'          # Compose project name: volumes are cargem_pgdata and cargem_uploads
$script:PgContainer = 'cargem-postgres'
$script:BackendContainer = 'cargem-backend'
$script:FrontendContainer = 'cargem-frontend'

function Write-Step { param([string]$Message) Write-Host ''; Write-Host "==> $Message" -ForegroundColor Cyan }
function Write-Ok   { param([string]$Message) Write-Host "    OK   $Message" -ForegroundColor Green }
function Write-Warn { param([string]$Message) Write-Host "    WARN $Message" -ForegroundColor Yellow }
function Write-Fail { param([string]$Message) Write-Host "    FAIL $Message" -ForegroundColor Red }

function Get-DockerMode {
    if ($env:CARGEM_DOCKER_MODE -eq 'wsl') { return 'wsl' }
    return 'desktop'
}

function Get-WslDistro {
    if ($env:CARGEM_WSL_DISTRO) { return $env:CARGEM_WSL_DISTRO }
    return 'Ubuntu'
}

function Convert-ToDockerPath {
    <# Converts C:\x\y to /mnt/c/x/y when Docker runs inside WSL; returns the path unchanged otherwise. #>
    param([Parameter(Mandatory)][string]$Path)
    if ((Get-DockerMode) -ne 'wsl') { return $Path }
    $full = [System.IO.Path]::GetFullPath($Path)
    if ($full -match '^([A-Za-z]):\\(.*)$') {
        $drive = $Matches[1].ToLower()
        $rest = $Matches[2] -replace '\\', '/'
        return "/mnt/$drive/$rest"
    }
    throw "Cannot convert path for WSL: $Path"
}

function Invoke-Docker {
    <# Runs docker with the given arguments and returns its exit code. Output goes to the console. #>
    param([Parameter(Mandatory)][string[]]$Arguments)
    $ErrorActionPreference = 'Continue'
    if ((Get-DockerMode) -eq 'wsl') {
        & wsl.exe -d (Get-WslDistro) -- docker @Arguments | Out-Host
    }
    else {
        & docker @Arguments | Out-Host
    }
    return $LASTEXITCODE
}

function Get-DockerOutput {
    <# Runs docker and returns its text output (for small, text-only results). #>
    param([Parameter(Mandatory)][string[]]$Arguments)
    # Windows PowerShell 5.1 turns redirected stderr into an error; keep that from stopping the caller.
    $ErrorActionPreference = 'Continue'
    if ((Get-DockerMode) -eq 'wsl') {
        return (& wsl.exe -d (Get-WslDistro) -- docker @Arguments 2>$null)
    }
    return (& docker @Arguments 2>$null)
}

function Test-DockerReady {
    $out = Get-DockerOutput -Arguments @('info', '--format', '{{.ServerVersion}}')
    return ($LASTEXITCODE -eq 0 -and $out)
}

function Get-ComposeArguments {
    <# The compose prefix every script uses: base file, server override, .env and the project name. #>
    param([Parameter(Mandatory)][string]$AppRoot)
    $base = Join-Path $AppRoot 'docker\compose.yml'
    $override = Join-Path $AppRoot 'docs\deployment\compose.server.yml'
    $envFile = Join-Path $AppRoot '.env'
    foreach ($f in @($base, $override, $envFile)) {
        if (-not (Test-Path $f)) { throw "Missing file: $f" }
    }
    $result = @('compose', '-p', $script:CargemProject,
        '-f', (Convert-ToDockerPath $base),
        '-f', (Convert-ToDockerPath $override))
    # Public-IP mode (guide section 8b): only when PUBLIC_DOMAIN is set in .env.
    if (Test-PublicMode -AppRoot $AppRoot) {
        $public = Join-Path $AppRoot 'docs\deployment\compose.public.yml'
        if (-not (Test-Path $public)) { throw "Missing file: $public" }
        $result += @('-f', (Convert-ToDockerPath $public))
    }
    return $result + @('--env-file', (Convert-ToDockerPath $envFile))
}

function Test-PublicMode {
    param([Parameter(Mandatory)][string]$AppRoot)
    $map = Read-DotEnv -Path (Join-Path $AppRoot '.env')
    return [bool]$map['PUBLIC_DOMAIN']
}

function Invoke-Compose {
    param([Parameter(Mandatory)][string]$AppRoot, [Parameter(Mandatory)][string[]]$Arguments)
    $prefix = Get-ComposeArguments -AppRoot $AppRoot
    return (Invoke-Docker -Arguments ($prefix + $Arguments))
}

function Read-DotEnv {
    <# Returns the .env file as a hashtable. Values are never printed by these scripts. #>
    param([Parameter(Mandatory)][string]$Path)
    $map = @{}
    if (-not (Test-Path $Path)) { return $map }
    foreach ($line in Get-Content -Path $Path) {
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith('#')) { continue }
        $i = $t.IndexOf('=')
        if ($i -lt 1) { continue }
        $k = $t.Substring(0, $i).Trim()
        $v = $t.Substring($i + 1).Trim()
        if ($v.Length -ge 2 -and (($v[0] -eq '"' -and $v[-1] -eq '"') -or ($v[0] -eq "'" -and $v[-1] -eq "'"))) {
            $v = $v.Substring(1, $v.Length - 2)
        }
        $map[$k] = $v
    }
    return $map
}

function Get-DbSettings {
    param([Parameter(Mandatory)][string]$AppRoot)
    $envMap = Read-DotEnv -Path (Join-Path $AppRoot '.env')
    $name = if ($envMap['DB_NAME']) { $envMap['DB_NAME'] } else { 'cargem' }
    $user = if ($envMap['DB_USER']) { $envMap['DB_USER'] } else { 'cargem' }
    return @{ Name = $name; User = $user }
}

function Wait-ForHealth {
    <# Polls the app through the frontend (the same path a browser uses) until /api/v1/meta/health answers. #>
    param([string]$Url = 'http://localhost:8089/api/v1/meta/health', [int]$TimeoutSeconds = 300)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
            if ($r.StatusCode -eq 200) { return $true }
        }
        catch { }
        Start-Sleep -Seconds 5
        Write-Host '.' -NoNewline
    }
    Write-Host ''
    return $false
}

function New-RandomSecret {
    <# Letters and digits only, so it is safe in .env and in a Postgres connection string. #>
    param([int]$Length = 32)
    $chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'.ToCharArray()
    $bytes = New-Object byte[] $Length
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $sb = New-Object System.Text.StringBuilder
    foreach ($b in $bytes) { [void]$sb.Append($chars[$b % $chars.Length]) }
    return $sb.ToString()
}
