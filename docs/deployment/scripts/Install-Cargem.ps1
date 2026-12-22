#requires -Version 5.1
<#
.SYNOPSIS
    Installs the Cargem platform on a Windows server and starts it.

.DESCRIPTION
    Run it twice:
      1st run  checks the prerequisites, clones the repository and creates .env with a generated database
               password and first-administrator password, then stops so you can edit .env.
      2nd run  builds the images, starts PostgreSQL, backend, app and Mailpit, and waits until the app
               answers. Flyway applies every database migration on the backend's first start.

    It never deletes a Docker volume and never overwrites an existing .env.

.PARAMETER AppRoot
    Where the code lives. Default C:\cargem\cargem-platform.

.PARAMETER RepoUrl
    The Git repository to clone (private: Git asks you to sign in to GitHub once).

.PARAMETER Branch
    The branch to deploy. Only what is pushed to this branch reaches the server.

.PARAMETER OpenFirewall
    Adds an inbound Windows Firewall rule for the app port (office network access). Needs an elevated
    PowerShell. Not needed when everyone uses the Cloudflare tunnel. In public-IP mode (PUBLIC_DOMAIN set
    in .env) it also opens TCP 80 and 443 and UDP 443 for the https address.

.EXAMPLE
    .\Install-Cargem.ps1 -Branch main
#>
[CmdletBinding()]
param(
    [string]$AppRoot = 'C:\cargem\cargem-platform',
    [string]$RepoUrl = 'https://github.com/cargem/cargem.git',
    [Parameter(Mandatory)][string]$Branch,
    [switch]$OpenFirewall,
    [int]$HealthTimeoutSeconds = 600
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
. "$PSScriptRoot\Cargem.Common.ps1"

# ---------------------------------------------------------------------------------------------------
Write-Step 'Checking prerequisites'

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    Write-Fail 'git is not installed. Install it with:  winget install --id Git.Git -e'
    exit 1
}
Write-Ok 'git found'

if ((Get-DockerMode) -eq 'wsl') {
    if (-not (Get-Command wsl.exe -ErrorAction SilentlyContinue)) { Write-Fail 'WSL is not installed.'; exit 1 }
    Write-Ok ("Docker mode: Docker Engine inside WSL distribution '" + (Get-WslDistro) + "'")
}
elseif (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    Write-Fail 'docker is not on PATH. Install Docker Desktop (guide step 2) or set CARGEM_DOCKER_MODE=wsl.'
    exit 1
}

if (-not (Test-DockerReady)) {
    Write-Fail 'Docker is installed but not running. Start Docker Desktop (or the docker service in WSL) and retry.'
    exit 1
}
Write-Ok 'Docker engine is running'

$composeVersion = (Get-DockerOutput -Arguments @('compose', 'version', '--short')) | Select-Object -First 1
if (-not $composeVersion) { Write-Fail 'docker compose is not available.'; exit 1 }
$v = [version](($composeVersion -replace '^v', '') -replace '[^0-9.].*$', '')
if ($v -lt [version]'2.24') {
    Write-Fail "Docker Compose $composeVersion is too old; 2.24 or later is needed. Update Docker."
    exit 1
}
Write-Ok "Docker Compose $composeVersion"

$drive = Get-PSDrive -Name ($AppRoot.Substring(0, 1))
$freeGb = [math]::Round($drive.Free / 1GB, 1)
if ($freeGb -lt 20) { Write-Warn "Only $freeGb GB free on $($drive.Name):. 20 GB or more is recommended." }
else { Write-Ok "$freeGb GB free on $($drive.Name):" }

# ---------------------------------------------------------------------------------------------------
Write-Step "Getting the code into $AppRoot"

if (-not (Test-Path (Join-Path $AppRoot '.git'))) {
    $parent = Split-Path -Parent $AppRoot
    if (-not (Test-Path $parent)) { New-Item -ItemType Directory -Path $parent -Force | Out-Null }
    & git clone --branch $Branch $RepoUrl $AppRoot
    if ($LASTEXITCODE -ne 0) { Write-Fail 'git clone failed (check the URL, the branch name and your GitHub sign-in).'; exit 1 }
    Write-Ok "Cloned branch $Branch"
}
else {
    $current = (& git -C $AppRoot rev-parse --abbrev-ref HEAD).Trim()
    Write-Ok "Repository already present on branch $current (use Update-Cargem.ps1 to pull new code)"
}

foreach ($needed in @('docker\compose.yml', 'docs\deployment\compose.server.yml', 'docs\deployment\server.env.template')) {
    if (-not (Test-Path (Join-Path $AppRoot $needed))) {
        Write-Fail "$needed is missing from branch $Branch. Push docs/deployment to that branch first."
        exit 1
    }
}

# ---------------------------------------------------------------------------------------------------
Write-Step 'Settings file (.env)'

$envPath = Join-Path $AppRoot '.env'
if (-not (Test-Path $envPath)) {
    $template = Get-Content -Raw -Path (Join-Path $AppRoot 'docs\deployment\server.env.template')
    $dbPassword = New-RandomSecret -Length 32
    $adminPassword = New-RandomSecret -Length 20
    $content = $template -replace 'DB_PASSWORD=__GENERATED__', "DB_PASSWORD=$dbPassword"
    $content = $content -replace 'BOOTSTRAP_ADMIN_PASSWORD=__GENERATED__', "BOOTSTRAP_ADMIN_PASSWORD=$adminPassword"
    # ASCII, no byte-order mark: Docker Compose reads it as plain text.
    [System.IO.File]::WriteAllText($envPath, $content, (New-Object System.Text.ASCIIEncoding))

    # Only the current user and the administrators may read it.
    & icacls $envPath /inheritance:r /grant:r "$($env:USERNAME):(R,W)" '*S-1-5-32-544:(F)' '*S-1-5-18:(F)' | Out-Null

    Write-Ok ".env created at $envPath"
    Write-Host ''
    Write-Host '    First administrator (shown once, write it down now):' -ForegroundColor Yellow
    Write-Host '      username: admin'
    Write-Host "      password: $adminPassword"
    Write-Host ''
    Write-Host '    Next: open .env in Notepad, set APP_BASE_URL and the Microsoft 365 / EasyPostcodes keys,' -ForegroundColor Yellow
    Write-Host '    then run this script again with the same parameters to build and start.' -ForegroundColor Yellow
    Write-Host "      notepad `"$envPath`""
    exit 0
}

$envMap = Read-DotEnv -Path $envPath
if ($envMap['DB_PASSWORD'] -in @('', 'cargem', '__GENERATED__')) {
    Write-Fail 'DB_PASSWORD in .env is empty or the development default. Set a strong value first.'
    exit 1
}
Write-Ok '.env present (values not shown)'

# ---------------------------------------------------------------------------------------------------
Write-Step 'Building the images (the first build takes 5 to 15 minutes)'

$code = Invoke-Compose -AppRoot $AppRoot -Arguments @('build')
if ($code -ne 0) { Write-Fail 'The build failed. Read the output above.'; exit 1 }
Write-Ok 'Images built'

Write-Step 'Starting the containers'
$code = Invoke-Compose -AppRoot $AppRoot -Arguments @('up', '-d')
if ($code -ne 0) { Write-Fail 'docker compose up failed.'; exit 1 }

$port = if ($envMap['APP_PORT']) { $envMap['APP_PORT'] } else { '8089' }
Write-Host '    Waiting for the backend (the first start also creates every database table)' -NoNewline
if (-not (Wait-ForHealth -Url "http://localhost:$port/api/v1/meta/health" -TimeoutSeconds $HealthTimeoutSeconds)) {
    Write-Fail 'The app did not answer in time. Look at:  docker logs --tail 200 cargem-backend'
    exit 1
}
Write-Ok "The app answers on http://localhost:$port"

# ---------------------------------------------------------------------------------------------------
if ($OpenFirewall) {
    Write-Step "Windows Firewall rule for port $port"
    $isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
        [Security.Principal.WindowsBuiltInRole]::Administrator)
    if (-not $isAdmin) { Write-Warn 'Not elevated: run PowerShell as Administrator to add the rule.' }
    elseif (Get-NetFirewallRule -DisplayName 'Cargem app' -ErrorAction SilentlyContinue) { Write-Ok 'Rule already exists' }
    else {
        New-NetFirewallRule -DisplayName 'Cargem app' -Direction Inbound -Protocol TCP -LocalPort $port `
            -Action Allow -Profile Domain, Private | Out-Null
        Write-Ok "Inbound TCP $port allowed on the Domain and Private networks"
    }
    if ($isAdmin -and (Test-PublicMode -AppRoot $AppRoot)) {
        if (Get-NetFirewallRule -DisplayName 'Cargem https' -ErrorAction SilentlyContinue) { Write-Ok 'https rule already exists' }
        else {
            New-NetFirewallRule -DisplayName 'Cargem https' -Direction Inbound -Protocol TCP -LocalPort 80, 443 `
                -Action Allow -Profile Any | Out-Null
            New-NetFirewallRule -DisplayName 'Cargem https (QUIC)' -Direction Inbound -Protocol UDP -LocalPort 443 `
                -Action Allow -Profile Any | Out-Null
            Write-Ok 'Public-IP mode: inbound TCP 80, 443 and UDP 443 allowed'
        }
    }
}

if (Test-PublicMode -AppRoot $AppRoot) {
    Write-Step 'Public address'
    $domain = (Read-DotEnv -Path $envPath)['PUBLIC_DOMAIN']
    try {
        $r = Invoke-WebRequest -Uri "https://$domain/api/v1/meta/health" -UseBasicParsing -TimeoutSec 20
        Write-Ok "https://$domain answers ($($r.StatusCode)) with a valid certificate"
    }
    catch {
        Write-Warn "https://$domain does not answer from here yet. Check the DNS A record, the router port forward"
        Write-Warn 'for 80 and 443, and  .\Cargem-Control.ps1 -Action Logs -Service frontend  (certificate messages).'
        Write-Warn 'From inside the office this can also fail if the router has no NAT loopback (guide section 8b).'
    }
}

Write-Host ''
Write-Host 'Cargem is running.' -ForegroundColor Green
Write-Host "  Open:      http://localhost:$port   (or APP_BASE_URL once the tunnel is set up)"
Write-Host '  Sign in:   admin and the password shown on the first run; enrol the authenticator app when asked.'
if (Test-PublicMode -AppRoot $AppRoot) {
    Write-Host '  Next:      Register-CargemTasks.ps1 (nightly backups). No tunnel is needed in public-IP mode.'
}
else {
    Write-Host '  Next:      Register-CargemTasks.ps1 (nightly backups), then Install-CloudflareTunnel.ps1.'
}
exit 0
