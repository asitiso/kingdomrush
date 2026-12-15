[CmdletBinding()]
param(
    [string]$SdkPath,
    [string]$JdkPath,
    [string]$BuildToolsVersion = '35.0.1'
)

$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
$toolCache = Join-Path $env:USERPROFILE 'AppData/Local/ForgottenKingdomTools'

function Find-ToolHome([string]$Requested, [array]$Candidates, [string]$Marker, [string]$Name) {
    if ($Requested) { $Candidates = @($Requested) }
    foreach ($candidate in $Candidates) {
        if ($candidate -and (Test-Path -LiteralPath (Join-Path $candidate $Marker) -PathType Leaf)) {
            return (Get-Item -LiteralPath $candidate).FullName
        }
    }
    throw "Cannot find $Name ($Marker). Supply -SdkPath and -JdkPath or set ANDROID_SDK_ROOT and JAVA_HOME."
}

function Invoke-BuildTool([string]$Executable, [string[]]$Arguments) {
    & $Executable @Arguments | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "$(Split-Path -Leaf $Executable) exited with $LASTEXITCODE" }
}

$androidJarRelative = 'platforms/android-35/android.jar'
$sdk = Find-ToolHome $SdkPath @($env:ANDROID_SDK_ROOT, $env:ANDROID_HOME,
    (Join-Path $env:USERPROFILE 'AppData/Local/Android/Sdk'), (Join-Path $toolCache 'android-sdk')) $androidJarRelative 'Android SDK Platform 35'
$javaCommand = Get-Command javac.exe -ErrorAction SilentlyContinue | Select-Object -First 1
$pathJdk = if ($javaCommand) { Split-Path (Split-Path $javaCommand.Source) }
$jdk = Find-ToolHome $JdkPath @($env:JAVA_HOME, $pathJdk, (Join-Path $toolCache 'jdk-17.0.21.1+2')) 'bin/javac.exe' 'JDK 17+'
$androidJar = Join-Path $sdk $androidJarRelative
$toolsDir = Join-Path $sdk "build-tools/$BuildToolsVersion"
$aapt2 = Join-Path $toolsDir 'aapt2.exe'
$align = Join-Path $toolsDir 'zipalign.exe'
$d8 = Join-Path $toolsDir 'lib/d8.jar'
$lambdaStubs = Join-Path $toolsDir 'core-lambda-stubs.jar'
$signer = Join-Path $toolsDir 'lib/apksigner.jar'
$java = Join-Path $jdk 'bin/java.exe'
$javac = Join-Path $jdk 'bin/javac.exe'
$jar = Join-Path $jdk 'bin/jar.exe'
$keytool = Join-Path $jdk 'bin/keytool.exe'
foreach ($required in @($aapt2, $align, $d8, $lambdaStubs, $signer, $java, $jar, $keytool)) {
    if (!(Test-Path -LiteralPath $required -PathType Leaf)) { throw "Missing build tool: $required" }
}

$buildRoot = Join-Path $project 'build'
$workspace = Join-Path $buildRoot ('run-' + [Guid]::NewGuid().ToString('N'))
$classes = Join-Path $workspace 'classes'
$dex = Join-Path $workspace 'dex'
$gen = Join-Path $workspace 'gen'
$res = Join-Path $project 'res'
$assets = Join-Path $project 'assets'
$output = Join-Path $project 'out'
$signing = Join-Path $buildRoot 'local-signing'
foreach ($folder in @($classes, $dex, $gen, $output, $signing)) {
    [void][IO.Directory]::CreateDirectory($folder)
}
$compiled = Join-Path $workspace 'res.zip'
$unsigned = Join-Path $workspace 'unsigned.apk'
$aligned = Join-Path $workspace 'aligned.apk'
$signed = Join-Path $workspace 'Sanseong.apk'
$classJar = Join-Path $workspace 'classes.jar'
$keystore = Join-Path $signing 'local-debug.p12'
$pwdFile = Join-Path $signing 'local-debug.pass'
$passwordSet = $false
$previousPassword = $env:SANSEONG_DEV_SIGN

try {
    # A project-provided square illustration can also supply the launcher foreground.
    $icon = Join-Path $assets 'icon.png'
    if (Test-Path -LiteralPath $icon -PathType Leaf) {
        $resCopy = Join-Path $workspace 'res'
        Copy-Item -LiteralPath $res -Destination $resCopy -Recurse
        $densityDir = Join-Path $resCopy 'drawable-nodpi'
        [void][IO.Directory]::CreateDirectory($densityDir)
        Copy-Item -LiteralPath $icon -Destination (Join-Path $densityDir 'illustrated_emblem.png')
        foreach ($name in @('drawable/app_icon.xml','drawable-v26/app_icon.xml','values-v31/styles.xml')) {
            $file = Join-Path $resCopy $name
            $xml = [IO.File]::ReadAllText($file).Replace('@drawable/sanseong_emblem', '@drawable/illustrated_emblem')
            [IO.File]::WriteAllText($file, $xml, [Text.UTF8Encoding]::new($false))
        }
        $res = $resCopy
    }

    # Some Windows SDK releases reject non-ASCII absolute resource directory names.
    # The process can open a Unicode working directory and resolve ASCII-relative project paths.
    Push-Location -LiteralPath $project
    try {
        $localRun = 'build/' + (Split-Path $workspace -Leaf)
        $localRes = if ($res -eq (Join-Path $project 'res')) { 'res' } else { "$localRun/res" }
        Invoke-BuildTool $aapt2 @('compile', '--dir', $localRes, '-o', "$localRun/res.zip")
        $platformInput = $androidJar.Replace('\','/')
        if ($platformInput -cmatch '[^\x00-\x7F]') {
            $platformInput = "$localRun/android.jar"
            Copy-Item -LiteralPath $androidJar -Destination $platformInput
        }
        $linkArgs = @('link', '-o', "$localRun/unsigned.apk", '--manifest', 'AndroidManifest.xml',
            '-I', $platformInput, '--java', "$localRun/gen")
        $linkArgs += "$localRun/res.zip"
        Invoke-BuildTool $aapt2 $linkArgs
    } finally { Pop-Location }

    $sources = @(Get-ChildItem -LiteralPath (Join-Path $project 'src'), $gen -Recurse -Filter '*.java' -File |
        Sort-Object FullName | ForEach-Object { $_.FullName })
    $entry = Join-Path $project 'src/kr/sanseong/game/GameActivity.java'
    if (!(Test-Path -LiteralPath $entry -PathType Leaf)) { throw "Missing Android activity: $entry" }
    Invoke-BuildTool $javac (@('-source', '8', '-target', '8', '-encoding', 'UTF-8', '-Xlint:-options',
        '-bootclasspath', ($androidJar + [IO.Path]::PathSeparator + $lambdaStubs), '-d', $classes) + $sources)
    Invoke-BuildTool $jar @('cf', $classJar, '-C', $classes, '.')
    Invoke-BuildTool $java @('-cp', $d8, 'com.android.tools.r8.D8', '--min-api', '24',
        '--lib', $androidJar, '--output', $dex, $classJar)
    $dexFiles = @(Get-ChildItem -LiteralPath $dex -Filter '*.dex' -File)
    if ($dexFiles.Length -eq 0) { throw 'D8 produced no code' }
    # AAPT2 on Windows can emit backslashes in nested asset entries. The JDK's jar tool
    # serializes normal ZIP separators. Android AssetManager and SoundPool.openFd require
    # slash paths and uncompressed WAV entries respectively.
    $packageArgs = @('--update', '--file', $unsigned, '--no-compress')
    foreach ($dexFile in $dexFiles) { $packageArgs += @('-C', $dex, $dexFile.Name) }
    if (Test-Path -LiteralPath $assets -PathType Container) { $packageArgs += @('-C', $project, 'assets') }
    Invoke-BuildTool $jar $packageArgs
    $entries = @(& $jar tf $unsigned)
    if ($LASTEXITCODE -ne 0 -or $entries -notcontains 'classes.dex') { throw 'APK code inventory invalid.' }
    if (Test-Path -LiteralPath $assets -PathType Container) {
        foreach ($file in Get-ChildItem -LiteralPath $assets -Recurse -File) {
            $entryName = $file.FullName.Substring($project.Length + 1).Replace('\', '/')
            if ($entries -cnotcontains $entryName) { throw "Missing asset entry: $entryName" }
        }
    }
    Invoke-BuildTool $align @('-P', '16', '4', $unsigned, $aligned)

    if (!(Test-Path -LiteralPath $pwdFile)) {
        if (Test-Path -LiteralPath $keystore) { throw "Existing local keystore has no password file in $signing" }
        $keyBytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($keyBytes) } finally { $rng.Dispose() }
        [IO.File]::WriteAllText($pwdFile, [Convert]::ToBase64String($keyBytes))
    }
    $env:SANSEONG_DEV_SIGN = [IO.File]::ReadAllText($pwdFile).Trim()
    $passwordSet = $true
    if (!(Test-Path -LiteralPath $keystore)) {
        Invoke-BuildTool $keytool @('-genkeypair', '-noprompt', '-keystore', $keystore,
            '-storetype', 'PKCS12', '-storepass:env', 'SANSEONG_DEV_SIGN', '-alias', 'sanseong-local',
            '-keyalg', 'RSA', '-keysize', '2048', '-validity', '3650', '-dname', 'CN=Sanseong Local Development')
    }
    Invoke-BuildTool $java @('-jar', $signer, 'sign', '--ks', $keystore, '--ks-key-alias', 'sanseong-local',
        '--ks-pass', 'env:SANSEONG_DEV_SIGN', '--v4-signing-enabled', 'false', '--out', $signed, $aligned)
    Invoke-BuildTool $java @('-jar', $signer, 'verify', '--verbose', '--min-sdk-version', '24', $signed)
    Invoke-BuildTool $align @('-c', '-P', '16', '4', $signed)
    $final = Join-Path $output 'Sanseong.apk'
    Copy-Item -LiteralPath $signed -Destination $final -Force
    Write-Host "APK: $final"
    Write-Host "SHA-256: $((Get-FileHash -LiteralPath $final -Algorithm SHA256).Hash)"
} finally {
    if ($passwordSet) { $env:SANSEONG_DEV_SIGN = $previousPassword }
    # Every invocation creates one unique, project-local directory; preserve the local signing identity.
    $runDir = (Get-Item -LiteralPath $workspace).FullName
    if ((Split-Path -Parent $runDir) -eq (Get-Item -LiteralPath $buildRoot).FullName -and
        (Split-Path -Leaf $runDir) -match '^run-[0-9a-f]{32}$') {
        Remove-Item -LiteralPath $runDir -Recurse -Force
    }
}
