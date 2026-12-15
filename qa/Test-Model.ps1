[CmdletBinding()]
param([string]$JdkPath,[switch]$VerboseResults)

$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$javacCommand = Get-Command javac.exe -ErrorAction SilentlyContinue | Select-Object -First 1
$pathJdk = if ($javacCommand) { Split-Path (Split-Path $javacCommand.Source) }
$candidates = @($env:JAVA_HOME, $pathJdk, (Join-Path $env:USERPROFILE 'AppData/Local/ForgottenKingdomTools/jdk-17.0.21.1+2'))
if ($JdkPath) { $candidates = @($JdkPath) }
$jdk = $candidates | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin/javac.exe')) } | Select-Object -First 1
if (!$jdk) { throw 'Set JAVA_HOME or use -JdkPath to select JDK 17 or later.' }
$output = Join-Path $project 'build/model-test'
New-Item -ItemType Directory -Path $output -Force | Out-Null
$code = Join-Path $project 'src/kr/sanseong/game'
$tests = Join-Path $project 'tests/kr/sanseong/game'
& (Join-Path $jdk 'bin/javac.exe') -encoding UTF-8 -d $output (Join-Path $code 'Battle.java') (Join-Path $code 'FieldCamera.java') (Join-Path $tests 'BattleTest.java') (Join-Path $tests 'FieldCameraTest.java')
if ($LASTEXITCODE -ne 0) { throw "Cannot compile model tests ($LASTEXITCODE)" }
foreach ($test in @('BattleTest','FieldCameraTest')) {
    $lines = & (Join-Path $jdk 'bin/java.exe') '-Dfile.encoding=UTF-8' -cp $output "kr.sanseong.game.$test"
    if ($VerboseResults -or $LASTEXITCODE -ne 0) { $lines } else { $lines | Select-Object -Last 1 }
    if ($LASTEXITCODE -ne 0) { throw "$test failed ($LASTEXITCODE)" }
}
