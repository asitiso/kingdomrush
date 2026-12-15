[CmdletBinding()]
param(
    [string]$SdkPath,
    [switch]$Tablet,
    [ValidateRange(5554,5680)][int]$EmulatorPort = 5620,
    [ValidateRange(1025,65535)][int]$AdbPort = 5057
)

$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$qaPath = Join-Path $project 'build/qa'
$androidUser = Join-Path $qaPath 'android-user'
$avdDirectory = Join-Path $androidUser 'avd'
if ($Tablet) {
    if (!$PSBoundParameters.ContainsKey('EmulatorPort')) { $EmulatorPort = 5622 }
    if (!$PSBoundParameters.ContainsKey('AdbPort')) { $AdbPort = 5059 }
}
$api = if ($Tablet) { 36 } else { 35 }
$avdName = if ($Tablet) { 'SanseongTablet36' } else { 'SanseongPhone35' }
$size = if ($Tablet) { 1200,1600,240 } else { 720,1600,260 }
$avdImage = Join-Path $avdDirectory ($avdName + '.avd')
$sdkCandidates = @($env:ANDROID_SDK_ROOT, $env:ANDROID_HOME,
    (Join-Path $env:USERPROFILE 'AppData/Local/Android/Sdk'),
    (Join-Path $env:USERPROFILE 'AppData/Local/ForgottenKingdomTools/android-sdk'))
if ($SdkPath) { $sdkCandidates = @($SdkPath) }
$sdk = $sdkCandidates | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'emulator/emulator.exe')) } | Select-Object -First 1
if (!$sdk) { throw 'Supply the Android SDK path with -SdkPath.' }
$sdk = (Get-Item -LiteralPath $sdk).FullName
$imageRoot = Join-Path $sdk "system-images/android-$api"
$image = @('google_apis_ps16k','google_apis','default') | Where-Object {
    Test-Path -LiteralPath (Join-Path $imageRoot "$_/x86_64/system.img")
} | Select-Object -First 1
if (!$image) { throw "Install an API $api x86_64 Google APIs or AOSP system image with Android SDK Manager." }
if ($EmulatorPort % 2 -ne 0) { throw 'Use an even emulator port.' }

$portsInUse = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() |
    ForEach-Object { $_.Port }
foreach ($port in @($EmulatorPort, ($EmulatorPort+1), $AdbPort)) {
    if ($portsInUse -contains $port) { throw "QA port $port is already reserved. Choose another port for this test." }
}

[void][IO.Directory]::CreateDirectory($avdImage)
$avdIndex = Join-Path $avdDirectory ($avdName + '.ini')
$utf8 = [Text.UTF8Encoding]::new($false)
[IO.File]::WriteAllLines($avdIndex, [string[]]@('avd.ini.encoding=UTF-8', "path=$avdImage", "target=android-$api"), $utf8)
[IO.File]::WriteAllLines((Join-Path $avdImage 'config.ini'), [string[]]@(
    "AvdId=$avdName", "avd.ini.displayname=$avdName", 'avd.ini.encoding=UTF-8',
    'PlayStore.enabled=false', 'abi.type=x86_64', 'hw.cpu.arch=x86_64', 'hw.cpu.ncore=2',
    'hw.device.manufacturer=Generic', 'hw.device.name=generic_phone', 'hw.gpu.enabled=yes',
    'hw.gpu.mode=software', 'hw.accelerometer=yes', 'hw.keyboard=yes', 'hw.sdCard=no',
    'hw.camera.back=none', 'hw.camera.front=none', 'hw.gps=no', "hw.lcd.width=$($size[0])",
    "hw.lcd.height=$($size[1])", "hw.lcd.density=$($size[2])", 'hw.ramSize=2048', 'vm.heapSize=256',
    'disk.dataPartition.size=2147483648', 'showDeviceFrame=no', 'fastboot.forceColdBoot=yes',
    "image.sysdir.1=system-images/android-$api/$image/x86_64/", "tag.id=$image"
), $utf8)

$env:ANDROID_SDK_ROOT = $sdk
$env:ANDROID_USER_HOME = $androidUser
$env:ANDROID_EMULATOR_HOME = $androidUser
$env:ANDROID_AVD_HOME = $avdDirectory
$env:ANDROID_ADB_SERVER_PORT = [string]$AdbPort
$adb = Join-Path $sdk 'platform-tools/adb.exe'
$emulator = Join-Path $sdk 'emulator/emulator.exe'
$logOut = Join-Path $qaPath "$avdName.log"
$logErr = Join-Path $qaPath "$avdName.err.log"
& $adb -P $AdbPort start-server
if ($LASTEXITCODE -ne 0) { throw 'The isolated ADB server could not start.' }
$process = Start-Process -FilePath $emulator -WindowStyle Hidden -PassThru -WorkingDirectory $qaPath `
    -ArgumentList @('-avd', $avdName, '-port', [string]$EmulatorPort, '-no-window', '-no-audio', '-no-boot-anim',
        '-no-snapshot', '-gpu', 'software', '-accel', 'on', '-no-metrics') `
    -RedirectStandardOutput $logOut -RedirectStandardError $logErr
Write-Host "QA emulator process $($process.Id), serial emulator-$EmulatorPort, ADB server port $AdbPort"
Write-Host "Logs: $logOut"
