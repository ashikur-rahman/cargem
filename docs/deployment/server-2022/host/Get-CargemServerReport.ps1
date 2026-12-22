#requires -Version 5.1
<#
.SYNOPSIS
    Read-only hardware and readiness check of the Windows Server before installing Cargem (guide step 1).

.DESCRIPTION
    Changes nothing. Prints one plain-text report (and copies it to the clipboard) covering: Windows edition and
    build, whether the machine is physical or itself a VM, CPU and virtualisation support, Hyper-V, memory,
    disks (size, free, SSD/HDD), network cards and addresses, clock synchronisation and pending restarts.
    Each line ends in OK, CHECK or NO against what the Cargem VM needs (4 cores, 12 GB, 200 GB SSD).
    The report has no passwords or keys; it does show the server name and its office-network addresses.

.EXAMPLE
    .\Get-CargemServerReport.ps1
#>
[CmdletBinding()]
param()

$ErrorActionPreference = 'SilentlyContinue'
$lines = New-Object System.Collections.Generic.List[string]
function Add-Line { param([string]$Text) $script:lines.Add($Text) }
function Mark { param([bool]$Good, [string]$Warn = 'CHECK') if ($Good) { 'OK' } else { $Warn } }

$os = Get-CimInstance Win32_OperatingSystem
$cs = Get-CimInstance Win32_ComputerSystem
$cpu = @(Get-CimInstance Win32_Processor)
$bios = Get-CimInstance Win32_BIOS

Add-Line '===== CARGEM SERVER REPORT ====='
Add-Line ("Date:            {0}" -f (Get-Date -Format 'dd/MM/yyyy HH:mm'))
Add-Line ("Server name:     {0}  (domain: {1})" -f $env:COMPUTERNAME, $cs.Domain)
$isServer2022 = $os.Caption -match 'Server 2022'
Add-Line ("Windows:         {0}, build {1}  [{2}]" -f $os.Caption, $os.BuildNumber, (Mark $isServer2022))
Add-Line ("Last boot:       {0}" -f $os.LastBootUpTime.ToString('dd/MM/yyyy HH:mm'))

# Physical or virtual?
$model = "$($cs.Manufacturer) $($cs.Model)".Trim()
$isVm = $model -match 'Virtual|VMware|KVM|QEMU|Xen|HVM|Hyper-V|VirtualBox|Amazon EC2|Google Compute'
Add-Line ("Machine:         {0}, BIOS {1}  [{2}]" -f $model, $bios.SMBIOSBIOSVersion,
    $(if ($isVm) { 'CHECK: this server is itself a VM; its host must allow nested virtualisation' } else { 'OK physical' }))

# CPU and virtualisation
$cores = ($cpu | Measure-Object NumberOfCores -Sum).Sum
$threads = ($cpu | Measure-Object NumberOfLogicalProcessors -Sum).Sum
Add-Line ("CPU:             {0} x {1}" -f $cpu.Count, ($cpu[0].Name -replace '\s+', ' ').Trim())
Add-Line ("Cores/threads:   {0} cores, {1} threads  [{2}]" -f $cores, $threads, (Mark ($cores -ge 6) $(if ($cores -ge 4) { 'CHECK: enough for Cargem only if little else runs' } else { 'NO: at least 4 cores' })))
$hypervisorPresent = $cs.HypervisorPresent
$vtFirmware = $cpu[0].VirtualizationFirmwareEnabled
$slat = $cpu[0].SecondLevelAddressTranslationExtensions
if ($hypervisorPresent) {
    Add-Line 'Virtualisation:  a hypervisor is already running (Hyper-V or similar)  [OK]'
}
else {
    Add-Line ("Virtualisation:  enabled in BIOS: {0}, SLAT: {1}  [{2}]" -f $vtFirmware, $slat,
        (Mark ($vtFirmware -and $slat) 'NO: enable Intel VT-x / AMD-V in the BIOS'))
}
$hv = Get-WindowsFeature -Name Hyper-V
Add-Line ("Hyper-V role:    {0}" -f $(if ($hv.Installed) { 'installed' } else { 'not installed (New-CargemVm.ps1 installs it)' }))
$vms = @(Get-VM)
if ($vms.Count -gt 0) {
    Add-Line ("Existing VMs:    {0}" -f (($vms | ForEach-Object { "$($_.Name) ($($_.State), $([math]::Round($_.MemoryAssigned/1GB,1)) GB)" }) -join '; '))
}

# Memory
$totalGb = [math]::Round($cs.TotalPhysicalMemory / 1GB, 1)
$freeGb = [math]::Round($os.FreePhysicalMemory * 1KB / 1GB, 1)
Add-Line ("Memory:          {0} GB total, {1} GB free now  [{2}]" -f $totalGb, $freeGb,
    (Mark ($freeGb -ge 14) $(if ($freeGb -ge 12) { 'CHECK: just enough for the 12 GB VM' } else { 'NO: the VM needs 12 GB free' })))

# Disks
Add-Line 'Disks:'
foreach ($pd in Get-PhysicalDisk | Sort-Object DeviceId) {
    Add-Line ("  disk {0}: {1}, {2} GB, {3}, {4}, health {5}" -f $pd.DeviceId, $pd.FriendlyName,
        [math]::Round($pd.Size / 1GB), $pd.MediaType, $pd.BusType, $pd.HealthStatus)
}
foreach ($v in Get-Volume | Where-Object { $_.DriveLetter -and $_.DriveType -eq 'Fixed' } | Sort-Object DriveLetter) {
    $free = [math]::Round($v.SizeRemaining / 1GB)
    $media = (Get-Partition -DriveLetter $v.DriveLetter | Get-Disk | Get-PhysicalDisk).MediaType
    Add-Line ("  {0}:  {1} GB of {2} GB free, {3}, {4}  [{5}]" -f $v.DriveLetter, $free, [math]::Round($v.Size / 1GB),
        $v.FileSystem, $media, (Mark ($free -ge 250) $(if ($free -ge 120) { 'CHECK: fits the VM, little room to grow' } else { 'NO for the VM disk' })))
}

# Network
Add-Line 'Network:'
foreach ($na in Get-NetAdapter | Where-Object Status -eq 'Up' | Sort-Object Name) {
    $ip = Get-NetIPConfiguration -InterfaceIndex $na.ifIndex
    $v4 = ($ip.IPv4Address | ForEach-Object { "$($_.IPAddress)/$($_.PrefixLength)" }) -join ', '
    $dhcp = (Get-NetIPInterface -InterfaceIndex $na.ifIndex -AddressFamily IPv4).Dhcp
    $gw = @($ip.IPv4DefaultGateway | ForEach-Object { $_.NextHop }) -join ', '
    $dns = @($ip.DNSServer | Where-Object AddressFamily -eq 2 | ForEach-Object { $_.ServerAddresses }) -join ', '
    Add-Line ("  {0} ({1}), {2}, IPv4 {3}, gateway {4}, DNS {5}, DHCP {6}" -f $na.Name, $na.InterfaceDescription,
        $na.LinkSpeed, $v4, $gw, $dns, $dhcp)
}
$switches = @(Get-VMSwitch)
if ($switches.Count -gt 0) { Add-Line ("Virtual switches: {0}" -f (($switches | ForEach-Object { "$($_.Name) ($($_.SwitchType))" }) -join '; ')) }
$web = $false; try { $web = (Invoke-WebRequest -Uri 'https://api.github.com' -UseBasicParsing -TimeoutSec 10).StatusCode -eq 200 } catch { }
Add-Line ("Internet:        GitHub reachable: {0}  [{1}]" -f $web, (Mark $web 'NO: the server must reach github.com'))

# Time and restarts
$w32 = (& w32tm /query /status 2>$null) -join ' '
$source = if ($w32 -match 'Source:\s*(\S+)') { $Matches[1] } else { 'unknown' }
$lastSync = if ($w32 -match 'Last Successful Sync Time:\s*([^:]+:\d+:\d+)') { $Matches[1].Trim() } else { 'never' }
Add-Line ("Clock:           source {0}, last sync {1}, time zone {2}" -f $source, $lastSync, (Get-TimeZone).Id)
$pending = (Test-Path 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Component Based Servicing\RebootPending') -or
           (Test-Path 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\WindowsUpdate\Auto Update\RebootRequired')
Add-Line ("Restart pending: {0}  [{1}]" -f $pending, (Mark (-not $pending) 'CHECK: restart before installing'))
$hotfix = Get-HotFix | Sort-Object InstalledOn -Descending | Select-Object -First 1
Add-Line ("Last update:     {0} on {1}" -f $hotfix.HotFixID, $(if ($hotfix.InstalledOn) { $hotfix.InstalledOn.ToString('dd/MM/yyyy') }))
Add-Line '===== END ====='

$report = $lines -join [Environment]::NewLine
Write-Host $report
try { $report | Set-Clipboard; Write-Host ''; Write-Host '(Copied to the clipboard: paste it into the thread.)' -ForegroundColor Green } catch { }
