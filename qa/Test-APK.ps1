[CmdletBinding()]
param(
    [string]$SdkPath,
    [string]$ApkPath,
    [int]$AdbPort = 5057,
    [string]$Serial = 'emulator-5620'
)

$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
if (!$ApkPath) { $ApkPath = Join-Path $project 'out/Sanseong.apk' }
if (!(Test-Path -LiteralPath $ApkPath -PathType Leaf)) { throw 'Build the APK with build.ps1 first.' }
$sdkCandidates = @($env:ANDROID_SDK_ROOT, $env:ANDROID_HOME,
    (Join-Path $env:USERPROFILE 'AppData/Local/Android/Sdk'),
    (Join-Path $env:USERPROFILE 'AppData/Local/ForgottenKingdomTools/android-sdk'))
if ($SdkPath) { $sdkCandidates = @($SdkPath) }
$sdk = $sdkCandidates | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'platform-tools/adb.exe')) } | Select-Object -First 1
if (!$sdk) { throw 'Supply -SdkPath to locate platform-tools/adb.exe.' }
$adb = Join-Path $sdk 'platform-tools/adb.exe'
if ($Serial -notmatch '^emulator-[0-9]+$') { throw 'Only the project QA emulator is supported.' }

function Read-Adb([string[]]$Arguments) {
    $result = @(& $adb -P $AdbPort -s $Serial @Arguments)
    if ($LASTEXITCODE -ne 0) { throw "ADB failed: $($Arguments -join ' ')" }
    return ($result -join "`n").Trim()
}

$avdName = Read-Adb @('emu','avd','name')
if ($avdName -notmatch '(?m)^Sanseong(Phone35|Tablet36)\s*$') { throw "Refusing to use a non-project device at $Serial." }
if ((Read-Adb @('shell','getprop','sys.boot_completed')) -ne '1') {
    throw 'Wait until the isolated AVD has finished booting.'
}
$package = 'kr.sanseong.game'
$component = "$package/.GameActivity"
$out = Join-Path $project 'out/qa'
if ($avdName -match 'SanseongTablet36') { $out = Join-Path $out 'tablet36' }
[void][IO.Directory]::CreateDirectory($out)
$utf8 = [Text.UTF8Encoding]::new($false)

function Get-Capture([string]$Name) {
    $remote = '/sdcard/Download/sanseong-qa-frame.png'
    $png = Join-Path $out ($Name + '.png')
    [void](Read-Adb @('shell', 'screencap','-p',$remote))
    [void](Read-Adb @('pull', $remote, $png))
    $bytes = [IO.File]::ReadAllBytes($png)
    if ($bytes.Length -lt 1024 -or $bytes[0] -ne 137 -or $bytes[1] -ne 80) { throw "Invalid screenshot: $png" }
    $width = $bytes[16]*16777216 + $bytes[17]*65536 + $bytes[18]*256 + $bytes[19]
    $height = $bytes[20]*16777216 + $bytes[21]*65536 + $bytes[22]*256 + $bytes[23]
    if ($width -le $height -and $avdName -notmatch 'SanseongTablet36') { throw "Expected a landscape frame; got $width x $height" }
    if ($avdName -match 'SanseongTablet36') {
        $windows = Read-Adb @('shell','dumpsys','activity','activities')
        $matchConfig = $windows -split '\r?\n' | Where-Object { $_ -match 'mGlobalConfig=' } | Select-Object -First 1
        if (!$matchConfig -or !$matchConfig.Contains("mBounds=Rect(0, 0 - $width, $height)")) {
            throw "Tablet activity did not fill the display. $matchConfig"
        }
    }
    Write-Host "Frame $($Name): $width x $height"
}

function Assert-Running {
    $focus = Read-Adb @('shell','dumpsys','activity','activities')
    if ($focus -notmatch '(?m)(topResumedActivity|mResumedActivity|ResumedActivity)\S*[^\r\n]*kr\.sanseong\.game/\.GameActivity') {
        throw 'GameActivity did not remain the foreground activity.'
    }
}

Write-Host (Read-Adb @('install','-r',$ApkPath))
[void](Read-Adb @('shell','input','keyevent','KEYCODE_WAKEUP'))
[void](Read-Adb @('shell','wm','dismiss-keyguard'))
[void](Read-Adb @('shell','am','force-stop',$package))
$start = Read-Adb @('shell','am','start','-W','-n',$component)
if ($start -notmatch 'Status:\s*ok') { throw "Game failed to launch: $start" }
Start-Sleep -Milliseconds 1300
Assert-Running
Get-Capture 'title'
$window = Read-Adb @('shell','dumpsys','window','windows')
[IO.File]::WriteAllText((Join-Path $out 'window-state.txt'), $window, $utf8)

[void](Read-Adb @('shell','input','keyevent','KEYCODE_HOME'))
Start-Sleep -Milliseconds 350
[void](Read-Adb @('shell','am','start','-W','-n',$component))
Start-Sleep -Milliseconds 500
Assert-Running
Get-Capture 'resumed'
$pidText = Read-Adb @('shell','pidof',$package)
if (!$pidText) { throw 'The game process exited after resume.' }
$log = Read-Adb @('logcat','-d','-t','800','--pid',$pidText)
[IO.File]::WriteAllText((Join-Path $out 'application-log.txt'), $log, $utf8)
if ($log -match 'FATAL EXCEPTION|Fatal signal [0-9]+') { throw 'App crash detected. Inspect the QA log.' }
Write-Host "PASS: installed, launched, fullscreen game, resumed, process alive. Screenshots: $out"
