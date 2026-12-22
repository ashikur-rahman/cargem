#requires -Version 5.1
#requires -RunAsAdministrator
<#
.SYNOPSIS
    Creates the Hyper-V virtual machine that runs Cargem on Windows Server 2022 (guide step 3).

.DESCRIPTION
    Windows Server 2022 cannot run the Linux containers Cargem uses natively, and Docker Desktop is not
    supported on Windows Server. The supported, production route is a small Ubuntu Server virtual machine on
    the server's own Hyper-V, with Docker Engine inside it. This script prepares that machine:

      1. checks Hyper-V is installed (installs it and asks for a restart if not);
      2. creates (or reuses) an External virtual switch, so the VM gets its own address on the office network;
      3. downloads the Ubuntu Server 24.04 LTS installer and checks its SHA-256 against Ubuntu's published list;
      4. creates a Generation 2 VM with Secure Boot, fixed memory, a dynamic disk, and sets it to start
         automatically with the server and shut down cleanly with it;
      5. starts it on the installer.

    It never deletes or changes an existing VM: if a VM with the same name exists it stops.

.PARAMETER VmRoot
    Folder for the VM's disk and settings. Default D:\Hyper-V if a D: drive exists, otherwise C:\Hyper-V.

.PARAMETER NetAdapterName
    The physical network card for the External switch. Needed only when the server has more than one
    connected card. List them with: Get-NetAdapter -Physical

.EXAMPLE
    .\New-CargemVm.ps1
.EXAMPLE
    .\New-CargemVm.ps1 -NetAdapterName 'Ethernet 2' -MemoryGB 16 -DiskGB 300
#>
[CmdletBinding()]
param(
    [string]$VmName = 'cargem-app',
    [string]$VmRoot,
    [int]$CpuCount = 4,
    [int]$MemoryGB = 12,
    [int]$DiskGB = 200,
    [string]$SwitchName = 'cargem-external',
    [string]$NetAdapterName,
    [string]$UbuntuRelease = '24.04'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

function Write-Step { param([string]$m) Write-Host ''; Write-Host "==> $m" -ForegroundColor Cyan }
function Write-Ok   { param([string]$m) Write-Host "    OK   $m" -ForegroundColor Green }
function Write-Warn { param([string]$m) Write-Host "    WARN $m" -ForegroundColor Yellow }
function Write-Fail { param([string]$m) Write-Host "    FAIL $m" -ForegroundColor Red }

# ---------------------------------------------------------------------------------------------------
Write-Step 'Hyper-V'
$feature = Get-WindowsFeature -Name Hyper-V
if (-not $feature.Installed) {
    Write-Warn 'Hyper-V is not installed. Installing it now; the server restarts when it finishes.'
    Write-Warn 'Run this script again after the restart.'
    Install-WindowsFeature -Name Hyper-V -IncludeManagementTools -Restart
    exit 0
}
Write-Ok 'Hyper-V installed'

if (Get-VM -Name $VmName -ErrorAction SilentlyContinue) {
    Write-Fail "A VM called '$VmName' already exists. Nothing was changed. Use another -VmName or remove it yourself."
    exit 1
}

if (-not $VmRoot) { $VmRoot = if (Test-Path 'D:\') { 'D:\Hyper-V' } else { 'C:\Hyper-V' } }
$vmFolder = Join-Path $VmRoot $VmName
New-Item -ItemType Directory -Path $vmFolder -Force | Out-Null
$drive = Get-PSDrive -Name $VmRoot.Substring(0, 1)
$freeGb = [math]::Round($drive.Free / 1GB)
if ($freeGb -lt ($DiskGB / 2 + 20)) { Write-Warn "Only $freeGb GB free on $($drive.Name): for a $DiskGB GB disk (it grows as data is added)." }
else { Write-Ok "$freeGb GB free on $($drive.Name):" }

# ---------------------------------------------------------------------------------------------------
Write-Step 'Network (External virtual switch)'
$switch = Get-VMSwitch -Name $SwitchName -ErrorAction SilentlyContinue
if (-not $switch) { $switch = Get-VMSwitch -SwitchType External -ErrorAction SilentlyContinue | Select-Object -First 1 }
if ($switch) {
    Write-Ok "Using existing switch '$($switch.Name)'"
}
else {
    if (-not $NetAdapterName) {
        $up = @(Get-NetAdapter -Physical | Where-Object Status -eq 'Up')
        if ($up.Count -ne 1) {
            Write-Fail 'More than one (or no) connected network card. Pick one with -NetAdapterName:'
            Get-NetAdapter -Physical | Format-Table -AutoSize Name, InterfaceDescription, Status, LinkSpeed
            exit 1
        }
        $NetAdapterName = $up[0].Name
    }
    Write-Warn "Creating switch '$SwitchName' on '$NetAdapterName'. The network drops for a few seconds;"
    Write-Warn 'a Remote Desktop session reconnects by itself.'
    $switch = New-VMSwitch -Name $SwitchName -NetAdapterName $NetAdapterName -AllowManagementOS $true
    Write-Ok "Switch '$SwitchName' created"
}

# ---------------------------------------------------------------------------------------------------
Write-Step "Ubuntu Server $UbuntuRelease installer"
$base = "https://releases.ubuntu.com/$UbuntuRelease"
$sums = (Invoke-WebRequest -Uri "$base/SHA256SUMS" -UseBasicParsing).Content
$line = ($sums -split "`n") | Where-Object { $_ -match 'live-server-amd64\.iso' } | Select-Object -First 1
if (-not $line) { Write-Fail "No server installer listed at $base/SHA256SUMS"; exit 1 }
$expected, $isoName = ($line.Trim() -split '\s+\*?', 2)
$isoPath = Join-Path $VmRoot $isoName
if (Test-Path $isoPath) {
    Write-Ok "Already downloaded: $isoPath"
}
else {
    Write-Host "    Downloading $isoName (about 3 GB)..."
    Start-BitsTransfer -Source "$base/$isoName" -Destination $isoPath
}
$actual = (Get-FileHash -Path $isoPath -Algorithm SHA256).Hash.ToLower()
if ($actual -ne $expected.ToLower()) {
    Remove-Item $isoPath -Force
    Write-Fail 'The download does not match Ubuntu''s published checksum and was deleted. Run the script again.'
    exit 1
}
Write-Ok "Checksum verified ($isoName)"

# ---------------------------------------------------------------------------------------------------
Write-Step "Creating VM '$VmName'"
$vhd = Join-Path $vmFolder "$VmName.vhdx"
New-VM -Name $VmName -Generation 2 -MemoryStartupBytes ([int64]$MemoryGB * 1GB) -NewVHDPath $vhd `
    -NewVHDSizeBytes ([int64]$DiskGB * 1GB) -Path $VmRoot -SwitchName $switch.Name | Out-Null
Set-VMMemory -VMName $VmName -DynamicMemoryEnabled $false
Set-VMProcessor -VMName $VmName -Count $CpuCount
# Ubuntu boots with Secure Boot using the Microsoft UEFI CA template.
Set-VMFirmware -VMName $VmName -EnableSecureBoot On -SecureBootTemplate 'MicrosoftUEFICertificateAuthority'
Add-VMDvdDrive -VMName $VmName -Path $isoPath
$dvd = Get-VMDvdDrive -VMName $VmName
$disk = Get-VMHardDiskDrive -VMName $VmName
$nic = Get-VMNetworkAdapter -VMName $VmName
# Disk first: while it is empty the VM falls through to the installer; once Ubuntu is installed it boots from disk.
Set-VMFirmware -VMName $VmName -BootOrder $disk, $dvd, $nic
# Start with the server, shut down cleanly with it (PostgreSQL gets a proper shutdown).
Set-VM -Name $VmName -AutomaticStartAction Start -AutomaticStartDelay 30 -AutomaticStopAction ShutDown `
    -AutomaticCheckpointsEnabled $false -CheckpointType Production
Enable-VMIntegrationService -VMName $VmName -Name 'Guest Service Interface'
Write-Ok "$CpuCount CPUs, $MemoryGB GB memory, $DiskGB GB disk at $vhd"
Write-Ok 'Starts automatically with the server; shuts down cleanly with it'

Start-VM -Name $VmName
Write-Ok 'VM started on the Ubuntu installer'

Write-Host ''
Write-Host 'Next (guide step 4): open the VM console and install Ubuntu:' -ForegroundColor Green
Write-Host "    vmconnect.exe localhost $VmName"
