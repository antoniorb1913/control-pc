# Carga en la sesión actual las herramientas locales instaladas para este proyecto.
# Uso recomendado (el primer punto importa):
#   . .\scripts\use-toolchain.ps1

$dotnetDirectory = Join-Path $env:LOCALAPPDATA 'Programs\dotnet'
$jdkRoot = Join-Path $env:LOCALAPPDATA 'Programs\Eclipse Adoptium'
$androidSdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'

$jdkDirectory =
    Get-ChildItem -LiteralPath $jdkRoot -Directory -Filter 'jdk-21*' -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending |
    Select-Object -First 1

if (-not (Test-Path -LiteralPath (Join-Path $dotnetDirectory 'dotnet.exe'))) {
    throw "No se encontró el SDK de .NET en '$dotnetDirectory'. Instálalo antes de continuar."
}

if (-not $jdkDirectory) {
    throw "No se encontró un JDK 21 en '$jdkRoot'. Instálalo antes de continuar."
}

if (-not (Test-Path -LiteralPath (Join-Path $androidSdk 'platforms\android-37.2'))) {
    throw "No se encontró el Android SDK en '$androidSdk'. Instálalo antes de continuar."
}

$env:DOTNET_CLI_TELEMETRY_OPTOUT = '1'
$env:DOTNET_NOLOGO = '1'
$env:JAVA_HOME = $jdkDirectory.FullName
$env:ANDROID_HOME = $androidSdk
$env:ANDROID_SDK_ROOT = $androidSdk

$toolPaths = @(
    $dotnetDirectory
    (Join-Path $jdkDirectory.FullName 'bin')
    (Join-Path $androidSdk 'platform-tools')
    (Join-Path $androidSdk 'cmdline-tools\latest\bin')
)

$separator = [System.IO.Path]::PathSeparator
$env:Path = ($toolPaths -join $separator) + $separator + $env:Path

Write-Host 'Herramientas locales cargadas en esta sesión.'
Write-Host "  .NET:          $(Join-Path $dotnetDirectory 'dotnet.exe')"
Write-Host "  JDK:           $($jdkDirectory.FullName)"
Write-Host "  Android SDK:   $androidSdk"
Write-Host 'Si ejecutas este script sin el punto inicial, los cambios no permanecen en tu terminal.'
