# Relay TV setup for Windows PowerShell 5.1 and PowerShell 7
# Use Google's Android Platform Tools. No administrator rights needed.
[CmdletBinding()]
param([string]$AdbPath, [switch]$CheckOnly)
$ErrorActionPreference = 'Stop'
function Read-RelayEndpoint([string]$Prompt) {
    while ($true) {
        $endpoint = (Read-Host $Prompt).Trim()
        if ($endpoint -match '^(10\.\d{1,3}|192\.168|172\.(1[6-9]|2[0-9]|3[01]))\.\d{1,3}\.\d{1,3}:([1-9]\d{0,4})$') {
            $port = [int]$Matches[3]
            $address = $null
            if ($port -le 65535 -and [ipaddress]::TryParse($endpoint.Split(':')[0], [ref]$address)) { return $endpoint }
        }
        Write-Host 'Enter the private IPv4 address and port displayed by your TV, e.g. 192.168.1.25:41005.'
    }
}
function Get-RelayDevices {
    $lines = & $AdbPath devices -l
    if ($LASTEXITCODE -ne 0) { throw 'ADB could not list devices.' }
    foreach ($line in $lines) {
        if ($line -match '^(\S+)\s+device\s*(.*)$') {
            [pscustomobject]@{ Serial=$Matches[1]; Info=$Matches[2] }
        }
    }
}
function Invoke-RelayShell {
    $result = & $AdbPath -s $selected shell @args
    if ($LASTEXITCODE -ne 0) { throw "TV command failed. $result" }
    return ($result -join " ")
}
try {
    if (!$AdbPath) {
        $found = Get-Command adb.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($found) { $AdbPath = $found.Source }
        foreach ($candidate in @("$PSScriptRoot/adb.exe", "$PSScriptRoot/platform-tools/adb.exe", "$HOME/Downloads/platform-tools/adb.exe", "$HOME/Android/Sdk/platform-tools/adb.exe")) {
            if (!$AdbPath -and (Test-Path -LiteralPath $candidate -PathType Leaf)) { $AdbPath=$candidate }
        }
    }
    if (!$AdbPath) {
        Write-Host 'Get Platform Tools from https://developer.android.com/tools/releases/platform-tools'
        $AdbPath = (Read-Host 'Paste the path to your Google adb.exe').Trim(' ','"')
    }
    if (!(Test-Path -LiteralPath $AdbPath -PathType Leaf)) { throw 'Could not find adb.exe. Put this script in your extracted platform-tools folder.' }
    Write-Host "Relay TV setup using $AdbPath"
    $selected = $null
    while (!$selected) {
        $devices = @(Get-RelayDevices)
        for ($i=0; $i -lt $devices.Count; $i++) {
            Write-Host ("[{0}] {1} {2}" -f ($i+1),$devices[$i].Serial,$devices[$i].Info)
        }
        $choice = (Read-Host 'Choose TV number, P to pair, C to connect, R to refresh, Q to exit').Trim()
        if ($choice -eq 'q') { return }
        if ($choice -eq 'p') {
            $pairing = Read-RelayEndpoint 'TV > Wireless debugging > Pair device with pairing code > IP:port'
            & $AdbPath pair $pairing
            Write-Host 'Return to the main Wireless debugging screen. Choose C with its connection port if needed.'
        } elseif ($choice -eq 'c') {
            $connection = Read-RelayEndpoint 'Main Wireless debugging screen > IP:port (not the pairing port)'
            & $AdbPath connect $connection
        } elseif ($choice -match '^[1-9]\d{0,2}$' -and [int]$choice -le $devices.Count) {
            $selected=$devices[([int]$choice-1)].Serial
        }
    }
    $package='tv.lan.relay'
    $model=Invoke-RelayShell getprop ro.product.model
    Write-Host "Selected $model ($selected)"
    if ((Invoke-RelayShell pm path $package) -notmatch 'package:') { throw 'Install Relay TV before running setup.' }
    $op=Invoke-RelayShell appops get $package ACCESS_RESTRICTED_SETTINGS
    Write-Host $op
    $enabled=Invoke-RelayShell settings get secure enabled_accessibility_services
    $isEnabled=$enabled -match '(^|:)tv\.lan\.relay/(tv\.lan\.relay)?\.Remote(:|$)'
    if ($isEnabled) { Write-Host 'Relay TV Accessibility is enabled. No changes made.'; return }
    if ($CheckOnly) { Write-Host 'Relay TV Accessibility is off. No changes made.'; return }
    if ($op -match 'ACCESS_RESTRICTED_SETTINGS:\s*(deny|ignore|errored)') {
        Write-Host 'Relay TV can read screen controls, tap and type when you enable Accessibility. Only proceed on your own TV with a trusted installation.'
        if ((Read-Host 'Type ALLOW to allow restricted settings for Relay TV only') -cne 'ALLOW') { Write-Host 'No changes made.'; return }
        $null=Invoke-RelayShell appops set $package ACCESS_RESTRICTED_SETTINGS allow
        $after=Invoke-RelayShell appops get $package ACCESS_RESTRICTED_SETTINGS
        Write-Host $after
        if ($after -notmatch 'ACCESS_RESTRICTED_SETTINGS:\s*allow') { throw 'The TV did not confirm the permission.' }
    }
    Write-Host 'On the TV, select Relay TV in Accessibility and confirm Enable.'
    $null=Invoke-RelayShell am start -a android.settings.ACCESSIBILITY_SETTINGS
} finally {
    Write-Host 'Turn off Wireless debugging when finished.'
}
