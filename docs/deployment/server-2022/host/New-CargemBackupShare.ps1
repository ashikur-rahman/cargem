#requires -Version 5.1
#requires -RunAsAdministrator
<#
.SYNOPSIS
    Shares C:\cargem-backups from the Windows server to the Cargem VM, so every backup lands on the
    Windows side (guide step 6).

.DESCRIPTION
    * creates the folder C:\cargem-backups (or -Path);
    * creates a local Windows account 'cargembackup' with a long random password, no sign-in rights;
    * shares the folder as 'cargem-backups' with encryption required, full access for that account only;
    * prints the account password ONCE, for the VM's credentials file.

    Backups then sit outside the VM: a broken VM does not take its backups with it, and the server's own
    backup software (Windows Server Backup, Veeam, a NAS copy) picks them up from C:\cargem-backups.

.EXAMPLE
    .\New-CargemBackupShare.ps1
#>
[CmdletBinding()]
param(
    [string]$Path = 'C:\cargem-backups',
    [string]$ShareName = 'cargem-backups',
    [string]$AccountName = 'cargembackup'
)

$ErrorActionPreference = 'Stop'
function Write-Ok   { param([string]$m) Write-Host "    OK   $m" -ForegroundColor Green }
function Write-Warn { param([string]$m) Write-Host "    WARN $m" -ForegroundColor Yellow }

if (-not (Test-Path $Path)) { New-Item -ItemType Directory -Path $Path | Out-Null }
Write-Ok "Folder $Path"

$password = $null
if (-not (Get-LocalUser -Name $AccountName -ErrorAction SilentlyContinue)) {
    $chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'.ToCharArray()
    $bytes = New-Object byte[] 32
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $password = -join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] })
    $secure = ConvertTo-SecureString $password -AsPlainText -Force
    New-LocalUser -Name $AccountName -Password $secure -PasswordNeverExpires -UserMayNotChangePassword `
        -Description 'Cargem VM writes its backups to the cargem-backups share' | Out-Null
    Write-Ok "Account $AccountName created"
}
else {
    Write-Warn "Account $AccountName already exists; its password is unchanged (reset it in Computer Management if lost)."
}

# Folder permissions: the backup account can write, administrators and SYSTEM keep full control.
& icacls $Path /grant "${env:COMPUTERNAME}\${AccountName}:(OI)(CI)M" | Out-Null

if (-not (Get-SmbShare -Name $ShareName -ErrorAction SilentlyContinue)) {
    New-SmbShare -Name $ShareName -Path $Path -FullAccess "${env:COMPUTERNAME}\${AccountName}" -EncryptData $true | Out-Null
    Write-Ok "Share \\$env:COMPUTERNAME\$ShareName (encryption required)"
}
else { Write-Ok "Share $ShareName already exists" }

$ip = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.PrefixOrigin -in 'Manual', 'Dhcp' -and $_.IPAddress -notlike '169.*' } |
    Select-Object -First 1).IPAddress

Write-Host ''
Write-Host 'Give these to the VM in guide step 6 (sudo cargemctl setup-backup-share):' -ForegroundColor Yellow
Write-Host "    Share:     //$ip/$ShareName"
Write-Host "    Username:  $AccountName"
if ($password) { Write-Host "    Password:  $password   (shown once; store it in the password manager)" }
