<#
.SYNOPSIS
Build a separate Android touch harness or send one real swipe/pinch to the running game.
.EXAMPLE
.\qa\Test-TouchGesture.ps1 -BuildOnly
.EXAMPLE
.\qa\Test-TouchGesture.ps1 -Gesture Pinch -X 650 -Y 300 -StartRadius 72 -EndRadius 154 -ExpectZoom In
.EXAMPLE
.\qa\Test-TouchGesture.ps1 -Gesture Swipe -X 600 -Y 290 -ToX 490 -ToY 330
.NOTES
Coordinates are actual landscape display pixels. Use an interior battlefield point. A pinch may
also move its center by specifying ToX/ToY. -ExpectZoom In or Out checks the Korean zoom HUD.
Use -Tablet for the second emulator profile. Start/open the game separately.
#>
[CmdletBinding(DefaultParameterSetName='Gesture')]
param(
    [Parameter(Mandatory,ParameterSetName='Build')][switch]$BuildOnly,
    [Parameter(Mandatory,ParameterSetName='Gesture')][ValidateSet('Pinch','Swipe')][string]$Gesture,
    [Parameter(Mandatory,ParameterSetName='Gesture')][ValidateRange(0,10000)][int]$X,
    [Parameter(Mandatory,ParameterSetName='Gesture')][ValidateRange(0,10000)][int]$Y,
    [Parameter(ParameterSetName='Gesture')][ValidateRange(0,10000)][int]$ToX,
    [Parameter(ParameterSetName='Gesture')][ValidateRange(0,10000)][int]$ToY,
    [Parameter(ParameterSetName='Gesture')][ValidateRange(1,4000)][int]$StartRadius = 72,
    [Parameter(ParameterSetName='Gesture')][ValidateRange(1,4000)][int]$EndRadius = 154,
    [Parameter(ParameterSetName='Gesture')][ValidateRange(120,3000)][int]$DurationMs = 420,
    [Parameter(ParameterSetName='Gesture')][ValidateSet('None','In','Out')][string]$ExpectZoom = 'None',
    [Parameter(ParameterSetName='Gesture')][switch]$Tablet,
    [string]$SdkPath,
    [string]$JdkPath,
    [string]$BuildToolsVersion = '35.0.1'
)

$ErrorActionPreference = 'Stop'
$project = (Get-Item -LiteralPath (Join-Path $PSScriptRoot '..')).FullName
$toolsHome = Join-Path $env:USERPROFILE 'AppData/Local'
$cache = Join-Path $toolsHome 'ForgottenKingdomTools'

function Find-Root([string]$Requested, [array]$Candidates, [string]$Marker) {
    if ($Requested) { $Candidates = @($Requested) }
    foreach ($item in $Candidates) {
        if ($item -and (Test-Path -LiteralPath (Join-Path $item $Marker) -PathType Leaf)) {
            return (Get-Item -LiteralPath $item).FullName
        }
    }
    throw "Missing $Marker. Supply -SdkPath and -JdkPath."
}

function Run-Tool([string]$Exe, [string[]]$ToolArgs) {
    & $Exe @ToolArgs | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "$(Split-Path -Leaf $Exe) exited $LASTEXITCODE" }
}

$sdk = Find-Root $SdkPath @($env:ANDROID_SDK_ROOT, $env:ANDROID_HOME, (Join-Path $toolsHome 'Android/Sdk'),
    (Join-Path $cache 'android-sdk')) 'platforms/android-35/android.jar'
$compiler = Get-Command javac.exe -ErrorAction SilentlyContinue | Select-Object -First 1
$pathJdk = if ($compiler) { Split-Path (Split-Path $compiler.Source) }
$jdk = Find-Root $JdkPath @($env:JAVA_HOME, $pathJdk, (Join-Path $cache 'jdk-17.0.21.1+2')) 'bin/javac.exe'
$tools = Join-Path $sdk "build-tools/$BuildToolsVersion"
$platform = Join-Path $sdk 'platforms/android-35/android.jar'
$java = Join-Path $jdk 'bin/java.exe'
$jar = Join-Path $jdk 'bin/jar.exe'
$archiveSigner = Join-Path $tools 'lib/apksigner.jar'
$signing = Join-Path $project 'build/local-signing'
$key = Join-Path $signing 'local-debug.p12'
$pw = Join-Path $signing 'local-debug.pass'
if (!(Test-Path -LiteralPath $key -PathType Leaf) -or !(Test-Path -LiteralPath $pw -PathType Leaf)) {
    throw 'Build the game once with its build.ps1 to create the project-local debug signing identity.'
}
$src = Join-Path $PSScriptRoot 'touch/TouchRunner.java'
$manifest = Join-Path $PSScriptRoot 'touch/AndroidManifest.xml'
$outputDir = Join-Path $project 'build/qa-touch'
[void][IO.Directory]::CreateDirectory($outputDir)
$apk = Join-Path $outputDir 'TouchSmoke.apk'
$inputTime = (@($src, $manifest, $PSCommandPath, $key) | ForEach-Object {
    (Get-Item -LiteralPath $_).LastWriteTimeUtc
} | Sort-Object -Descending | Select-Object -First 1)
$rebuild = $BuildOnly -or !(Test-Path -LiteralPath $apk -PathType Leaf) -or (Get-Item -LiteralPath $apk).LastWriteTimeUtc -lt $inputTime
if ($rebuild) {
    $runName = 'run-' + [Guid]::NewGuid().ToString('N')
    $run = Join-Path $outputDir $runName
    $classes = Join-Path $run 'classes'
    $dex = Join-Path $run 'dex'
    [void][IO.Directory]::CreateDirectory($classes)
    [void][IO.Directory]::CreateDirectory($dex)
    try {
        Run-Tool (Join-Path $jdk 'bin/javac.exe') @('-source','8','-target','8','-Xlint:-options','-encoding','UTF-8',
            '-bootclasspath',$platform,'-d',$classes,$src)
        $bytecode = Join-Path $run 'classes.jar'
        Run-Tool $jar @('cf',$bytecode,'-C',$classes,'.')
        Run-Tool $java @('-cp',(Join-Path $tools 'lib/d8.jar'),'com.android.tools.r8.D8','--min-api','24',
            '--lib',$platform,'--output',$dex,$bytecode)
        $unsigned = Join-Path $run 'unsigned.apk'
        $aligned = Join-Path $run 'aligned.apk'
        Push-Location -LiteralPath $project
        try {
            Run-Tool (Join-Path $tools 'aapt2.exe') @('link','-o',"build/qa-touch/$runName/unsigned.apk",'--manifest',
                'qa/touch/AndroidManifest.xml','-I',$platform.Replace('\','/'))
        } finally { Pop-Location }
        Run-Tool $jar @('uf',$unsigned,'-C',$dex,'classes.dex')
        Run-Tool (Join-Path $tools 'zipalign.exe') @('-P','16','4',$unsigned,$aligned)
        $result = Join-Path $run 'TouchSmoke.apk'
        Run-Tool $java @('-jar',$archiveSigner,'sign','--ks',$key,'--ks-type','PKCS12','--ks-key-alias','sanseong-local',
            '--ks-pass',"file:$pw",'--v4-signing-enabled','false','--out',$result,$aligned)
        Run-Tool $java @('-jar',$archiveSigner,'verify','--min-sdk-version','24',$result)
        Copy-Item -LiteralPath $result -Destination $apk -Force
    } finally {
        $created = Get-Item -LiteralPath $run
        if ($created.Parent.FullName -eq (Get-Item -LiteralPath $outputDir).FullName -and $created.Name -match '^run-[0-9a-f]{32}$') {
            Remove-Item -LiteralPath $created.FullName -Recurse -Force
        }
    }
}
if ($BuildOnly) { Write-Output "Verified QA APK $apk"; return }
if ($Gesture -eq 'Swipe' -and (!$PSBoundParameters.ContainsKey('ToX') -or !$PSBoundParameters.ContainsKey('ToY'))) {
    throw 'A swipe requires -ToX and -ToY.'
}
if (!$PSBoundParameters.ContainsKey('ToX')) { $ToX = $X }
if (!$PSBoundParameters.ContainsKey('ToY')) { $ToY = $Y }
$adb = Join-Path $sdk 'platform-tools/adb.exe'
$serial = if ($Tablet) { 'emulator-5622' } else { 'emulator-5620' }
$port = if ($Tablet) { 5059 } else { 5057 }
$expected = if ($Tablet) { 'SanseongTablet36' } else { 'SanseongPhone35' }
function Invoke-Device([string[]]$AdbArgs) {
    $reply = @(& $adb -P $port -s $serial @AdbArgs)
    if ($LASTEXITCODE -ne 0) { throw "QA device command failed: $($reply -join ' ')" }
    return $reply
}
if ((Invoke-Device @('emu','avd','name')) -notcontains $expected) {
    throw "Expected AVD $expected on $serial / port $port."
}
$install = Invoke-Device @('install','-r',$apk)
if ($install -notcontains 'Success') { throw "QA installation failed: $($install -join ' ')" }
$runOutput = Invoke-Device @('shell','am','instrument','-w','-r','-e','gesture',$Gesture,'-e','x',"$X",'-e','y',"$Y",
    '-e','toX',"$ToX",'-e','toY',"$ToY",'-e','startRadius',"$StartRadius",'-e','endRadius',"$EndRadius",
    '-e','duration',"$DurationMs",'-e','expectZoom',$ExpectZoom,'kr.sanseong.qa.touch/.TouchRunner')
$report = $runOutput -join [Environment]::NewLine
Write-Output $report
if ($report -notmatch '(?m)^INSTRUMENTATION_CODE: -1\s*$' -or $report -notmatch '(?m)^INSTRUMENTATION_RESULT: touchResult=(?:Pinch|Swipe) PASS,') {
    throw 'Android did not confirm successful touch injection; see touchError above.'
}
