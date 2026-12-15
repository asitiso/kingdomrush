<#
.SYNOPSIS
Replays 144 held-order transitions on the project AVD with a separate app ID and private saves.
#>
[CmdletBinding()]
param([string]$SdkPath,[string]$JdkPath,[switch]$BuildOnly,[switch]$RunOnly,[switch]$Tablet)
$ErrorActionPreference = 'Stop'
if ($BuildOnly -and $RunOnly) { throw 'Choose one of -BuildOnly or -RunOnly.' }
$project = Split-Path $PSScriptRoot -Parent
$output = Join-Path $project 'build/qa-flow'
$package = 'kr.sanseong.qa.flow'
$utf8 = [Text.UTF8Encoding]::new($false)
$apk = Join-Path $output 'out/Sanseong.apk'
if (!$RunOnly) {
    [void][IO.Directory]::CreateDirectory($output)
    foreach ($part in @('assets','src','res','build.ps1')) {
        Copy-Item -LiteralPath (Join-Path $project $part) -Destination $output -Recurse -Force
    }
    $manifest = [IO.File]::ReadAllText((Join-Path $project 'AndroidManifest.xml'))
    $manifest = $manifest.Replace('package="kr.sanseong.game"',('package="' + $package + '"')).Replace('android:name=".GameActivity"','android:name="kr.sanseong.game.GameActivity"')
    if (!$manifest.Contains($package)) { throw 'Could not isolate QA application.' }
    [IO.File]::WriteAllText((Join-Path $output 'AndroidManifest.xml'),$manifest,$utf8)
    $src = Join-Path $output 'src/kr/sanseong/game'
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'flow/TransitionProbe.java') -Destination $src -Force
    $activity = Join-Path $src 'GameActivity.java'
    $java = [IO.File]::ReadAllText($activity)
    $anchor = 'setContentView(new LandscapeFrame(game));'
    if (!$java.Contains($anchor)) { throw 'GameActivity startup has changed.' }
    [IO.File]::WriteAllText($activity,$java.Replace($anchor,$anchor+' game.postDelayed(new TransitionProbe(game)::enterMap, 750);'),$utf8)
    & (Join-Path $output 'build.ps1') -SdkPath $SdkPath -JdkPath $JdkPath
    if ($LASTEXITCODE -ne 0) { throw 'Transition probe build failed.' }
}
if ($BuildOnly) { return }
if (!(Test-Path -LiteralPath $apk)) { throw 'Build the transition probe first.' }
$homes = @($env:ANDROID_SDK_ROOT,$env:ANDROID_HOME,(Join-Path $env:USERPROFILE 'AppData/Local/Android/Sdk'),
    (Join-Path $env:USERPROFILE 'AppData/Local/ForgottenKingdomTools/android-sdk'))
if ($SdkPath) { $homes = @($SdkPath) }
$sdk = $homes | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'platform-tools/adb.exe')) } | Select-Object -First 1
if (!$sdk) { throw 'Supply Android SDK with -SdkPath.' }
$adb = Join-Path $sdk 'platform-tools/adb.exe'
$port = if ($Tablet) { 5059 } else { 5057 }
$serial = if ($Tablet) { 'emulator-5622' } else { 'emulator-5620' }
$avd = if ($Tablet) { 'SanseongTablet36' } else { 'SanseongPhone35' }
function Invoke-FlowAdb([string[]]$Arguments) {
    $value = @(& $adb -P $port -s $serial @Arguments)
    if ($LASTEXITCODE -ne 0) { throw "QA ADB failed: $($Arguments -join ' ')" }
    return ($value -join [Environment]::NewLine).Trim()
}
if ((Invoke-FlowAdb @('emu','avd','name')) -notmatch "(?m)^$avd\s*$") { throw "Use $avd only." }
if ((Invoke-FlowAdb @('install','-r',$apk)) -notmatch 'Success') { throw 'Probe not installed.' }
try {
    [void](Invoke-FlowAdb @('shell','am','force-stop',$package))
    [void](Invoke-FlowAdb @('shell','am','start','-W','-n',"$package/kr.sanseong.game.GameActivity"))
    $processId = Invoke-FlowAdb @('shell','pidof',$package)
    if ($processId -notmatch '^\d+$') {throw 'No QA process found.'}
    $limit = (Get-Date).AddMinutes(5)
    $last = ''
    do {
        Start-Sleep -Milliseconds 1200
        $log = Invoke-FlowAdb @('logcat','-d','--pid',$processId,'-s','SanseongFlow:I','AndroidRuntime:E')
        if ($log -match 'FATAL EXCEPTION') { throw $log }
        if ($log -match 'PASS 144 transitions, 24 opening plans and scout returns, recruitment, plot previews, focus and drills') { Write-Output 'PASS 144 wave transitions, 24 opening confirmations and cancellations, 24 scout returns, 24 hero drags, 24 focus and lineup checks, 192 plot previews, 24 purchases, 6 recruits, 8 isolated drills, story finale and 24 mission recommendations'; return }
        $line = $log -split '\r?\n' | Select-Object -Last 1
        if ($line -ne $last) {Write-Host $line; $last = $line}
    } while ((Get-Date) -lt $limit)
    throw 'Timed out waiting for 144 wave transitions.'
} finally {
    [void](Invoke-FlowAdb @('uninstall',$package))
}
