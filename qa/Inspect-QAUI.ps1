[CmdletBinding()]
param(
    [string]$SdkPath,
    [int]$AdbPort = 5057,
    [string]$Serial = 'emulator-5620',
    [string]$TapLabel,
    [ValidatePattern('^[a-z0-9_-]+$')][string]$CaptureName,
    [int]$TapX = -1,
    [int]$TapY = -1
)
# Inspect real accessibility labels and their measured bounds in the project's own emulator.
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$sdkCandidates = @($env:ANDROID_SDK_ROOT, $env:ANDROID_HOME,
    (Join-Path $env:USERPROFILE 'AppData/Local/Android/Sdk'),
    (Join-Path $env:USERPROFILE 'AppData/Local/ForgottenKingdomTools/android-sdk'))
if ($SdkPath) { $sdkCandidates = @($SdkPath) }
$sdk = $sdkCandidates | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'platform-tools/adb.exe')) } | Select-Object -First 1
if (!$sdk) { throw 'Cannot find Android platform-tools.' }
$adb = Join-Path $sdk 'platform-tools/adb.exe'
function Query-Adb([string[]]$Arguments) {
    $result = @(& $adb -P $AdbPort -s $Serial @Arguments)
    if ($LASTEXITCODE -ne 0) { throw "ADB request failed: $($Arguments -join ' ')" }
    return ($result -join "`n").Trim()
}
if ($Serial -notmatch '^emulator-[0-9]+$' -or (Query-Adb @('emu','avd','name')) -notmatch '(?m)^Sanseong(Phone35|Tablet36)\s*$') {
    throw 'Only the Sanseong QA emulator profiles are supported.'
}
$focus = Query-Adb @('shell','dumpsys','activity','activities')
if ($focus -notmatch '(?m)(topResumedActivity|mResumedActivity|ResumedActivity)\S*[^\r\n]*kr\.sanseong\.game/\.GameActivity') {
    throw 'GameActivity must be the resumed foreground activity.'
}
$out = Join-Path $project 'out/qa'
if ((Query-Adb @('emu','avd','name')) -match 'SanseongTablet36') { $out = Join-Path $out 'tablet36' }
[void][IO.Directory]::CreateDirectory($out)
function Snapshot([string]$Name) {
    $xml = Join-Path $out ($Name + '.xml')
    $dump = Query-Adb @('shell','uiautomator','dump','/sdcard/Download/sanseong-qa-tree.xml')
    if ($dump -notmatch 'dumped to:\s*/sdcard/Download/sanseong-qa-tree\.xml') {
        throw "No current accessibility tree returned by the device. $dump"
    }
    [void](Query-Adb @('pull','/sdcard/Download/sanseong-qa-tree.xml',$xml))
    return [xml][IO.File]::ReadAllText($xml)
}
if ($TapLabel) {
    if ($TapX -ge 0 -or $TapY -ge 0) { throw 'Select either a label or a coordinate.' }
    $previous = Snapshot 'before-input'
    $eligible = @($previous.SelectNodes('//node[@package="kr.sanseong.game" and @enabled="true" and @clickable="true"]') | Where-Object {
        $_.GetAttribute('text') -eq $TapLabel -or $_.GetAttribute('content-desc') -eq $TapLabel
    })
    if ($eligible.Count -ne 1) { throw "Expected exactly one clickable '$TapLabel' (found $($eligible.Count))." }
    if ($eligible[0].GetAttribute('bounds') -notmatch '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') { throw 'Button bounds unavailable.' }
    $TapX = [int](([int]$Matches[1]+[int]$Matches[3])/2)
    $TapY = [int](([int]$Matches[2]+[int]$Matches[4])/2)
}
if ($TapX -ge 0 -and $TapY -ge 0) {
    [void](Query-Adb @('shell','input','tap',"$TapX","$TapY"))
    Start-Sleep -Milliseconds 250
}
$stateName=if($CaptureName){$CaptureName}else{'current'}
$state = Snapshot $stateName
if ($CaptureName) {
    $png = Join-Path $out ($CaptureName + '.png')
    [void](Query-Adb @('shell','screencap','-p','/sdcard/Download/sanseong-qa-frame.png'))
    [void](Query-Adb @('pull','/sdcard/Download/sanseong-qa-frame.png',$png))
}
$state.SelectNodes('//node[@package="kr.sanseong.game" and (string-length(@text)>0 or string-length(@content-desc)>0)]') | ForEach-Object {
    [PSCustomObject]@{Text=$_.GetAttribute('text'); Description=$_.GetAttribute('content-desc'); Bounds=$_.GetAttribute('bounds'); Enabled=$_.GetAttribute('enabled')}
}
