#requires -Version 5.1
<#
.SYNOPSIS
    Installs cloudflared as a Windows service that runs a named Cloudflare tunnel to the Cargem app.

.DESCRIPTION
    Before running it, create the tunnel in the Cloudflare dashboard (guide section 8):
      Zero Trust -> Networks -> Tunnels -> Create a tunnel -> Cloudflared, name it e.g. cargem-server,
      add a public hostname (e.g. crm.yourdomain.co.uk) with service  HTTP  localhost:8089,
      and copy the token from the install command the dashboard shows (the long string after --token / service install).

    The script asks for the token without echoing it, installs cloudflared with winget if it is missing,
    and registers the 'cloudflared' Windows service, which starts at boot without anyone signed in.
    Run it in PowerShell opened as Administrator.

.EXAMPLE
    .\Install-CloudflareTunnel.ps1
#>
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\Cargem.Common.ps1"

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) { Write-Fail 'Run this in PowerShell opened as Administrator.'; exit 1 }

Write-Step 'cloudflared'
$exe = Get-Command cloudflared -ErrorAction SilentlyContinue
if (-not $exe) {
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        Write-Fail 'winget is not available. Download cloudflared-windows-amd64.msi from github.com/cloudflare/cloudflared/releases and install it, then rerun.'
        exit 1
    }
    & winget install --id Cloudflare.cloudflared -e --accept-source-agreements --accept-package-agreements
    $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
    $exe = Get-Command cloudflared -ErrorAction SilentlyContinue
    if (-not $exe) {
        $guess = 'C:\Program Files (x86)\cloudflared\cloudflared.exe'
        if (Test-Path $guess) { $exe = Get-Item $guess } else { Write-Fail 'cloudflared installed but not found; open a new window and rerun.'; exit 1 }
    }
}
$exePath = if ($exe.Source) { $exe.Source } else { $exe.FullName }
Write-Ok "cloudflared at $exePath"

if (Get-Service -Name cloudflared -ErrorAction SilentlyContinue) {
    Write-Warn "A 'cloudflared' service already exists. To replace its token run:  & '$exePath' service uninstall   then rerun this script."
    Get-Service cloudflared | Format-Table -AutoSize Name, Status, StartType
    exit 0
}

Write-Step 'Tunnel token'
$secure = Read-Host 'Paste the tunnel token (not shown)' -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try { $token = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr).Trim() }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
if ($token.Length -lt 50) { Write-Fail 'That does not look like a tunnel token.'; exit 1 }

& $exePath service install $token
$code = $LASTEXITCODE
$token = $null
if ($code -ne 0) { Write-Fail 'cloudflared service install failed.'; exit 1 }

Start-Sleep -Seconds 5
$svc = Get-Service -Name cloudflared -ErrorAction SilentlyContinue
if ($svc -and $svc.Status -eq 'Running') {
    Write-Ok 'cloudflared service is running and starts automatically at boot'
    Write-Host '    In the Cloudflare dashboard the tunnel should now show HEALTHY.'
    Write-Host '    Then set APP_BASE_URL in .env to the https address and apply it:  .\Cargem-Control.ps1 -Action Apply'
}
else {
    Write-Fail 'The service is not running. Check Event Viewer -> Windows Logs -> Application (source cloudflared).'
    exit 1
}
