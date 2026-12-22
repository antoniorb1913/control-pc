[CmdletBinding()]
param(
    [string] $Configuration = 'Release',
    [string] $InnoSetupCompiler = ''
)

$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$artifactsRoot = Join-Path $repoRoot 'artifacts'
$publishRoot = Join-Path $artifactsRoot 'publish'
$buildRoot = Join-Path $artifactsRoot 'installer-build'
$installerDir = Join-Path $artifactsRoot 'installer'
$issPath = Join-Path $PSScriptRoot 'ControlPc.iss'

if (-not (Test-Path -LiteralPath (Join-Path $repoRoot 'global.json')) -or
    -not (Test-Path -LiteralPath $issPath)) {
    throw 'No se encontró la raíz del repositorio o el script de Inno Setup.'
}

$fullArtifactsRoot = [System.IO.Path]::GetFullPath($artifactsRoot)
$fullPublishRoot = [System.IO.Path]::GetFullPath($publishRoot)
if (-not $fullPublishRoot.StartsWith(
        $fullArtifactsRoot + [System.IO.Path]::DirectorySeparatorChar,
        [System.StringComparison]::OrdinalIgnoreCase)) {
    throw 'La carpeta de publicación no está dentro de artifacts.'
}

$dotnet = (Get-Command dotnet.exe -ErrorAction SilentlyContinue | Select-Object -First 1).Source
if (-not $dotnet) {
    $localDotnet = Join-Path $env:LOCALAPPDATA 'Programs\dotnet\dotnet.exe'
    if (Test-Path -LiteralPath $localDotnet) {
        $dotnet = $localDotnet
    }
}
if (-not $dotnet) {
    throw 'No se encontró dotnet. Carga la toolchain con . \scripts\use-toolchain.ps1 y vuelve a intentarlo.'
}

$innoCandidates = @()
if ($InnoSetupCompiler) {
    $innoCandidates += $InnoSetupCompiler
}
$innoCandidates += @(
    (Join-Path $env:LOCALAPPDATA 'Programs\Inno Setup 6\ISCC.exe'),
    (Join-Path ${env:ProgramFiles(x86)} 'Inno Setup 6\ISCC.exe'),
    (Join-Path $env:ProgramFiles 'Inno Setup 6\ISCC.exe')
)
$isccCommand = Get-Command iscc.exe -ErrorAction SilentlyContinue
if ($isccCommand) {
    $innoCandidates += $isccCommand.Source
}
$iscc = $innoCandidates | Where-Object { $_ -and (Test-Path -LiteralPath $_) } | Select-Object -First 1
if (-not $iscc) {
    throw 'No se encontró Inno Setup 6 (ISCC.exe). Instálalo o pasa -InnoSetupCompiler <ruta>.'
}

$issSource = Get-Content -LiteralPath $issPath -Raw -Encoding UTF8
$versionMatch = [regex]::Match($issSource, '(?m)^#define\s+MyAppVersion\s+"([^"]+)"\s*$')
if (-not $versionMatch.Success) {
    throw 'No se encontró MyAppVersion en ControlPc.iss.'
}
$version = $versionMatch.Groups[1].Value
$expectedInstaller = Join-Path $installerDir "ControlPc-Setup-$version.exe"

$env:DOTNET_CLI_TELEMETRY_OPTOUT = '1'
$env:DOTNET_NOLOGO = '1'

if (Test-Path -LiteralPath $publishRoot) {
    Remove-Item -LiteralPath $publishRoot -Recurse -Force
}
New-Item -ItemType Directory -Path $publishRoot, $buildRoot, $installerDir -Force | Out-Null

$projects = @(
    @{ Name = 'Agent'; Path = 'src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj'; Executable = 'ControlPc.DesktopAgent.exe' },
    @{ Name = 'SensorService'; Path = 'src\pc\SensorService\ControlPc.SensorService.csproj'; Executable = 'ControlPc.SensorService.exe' },
    @{ Name = 'CleanupHelper'; Path = 'src\pc\CleanupHelper\ControlPc.CleanupHelper.csproj'; Executable = 'ControlPc.CleanupHelper.exe' }
)

foreach ($project in $projects) {
    $destination = Join-Path $publishRoot $project.Name
    Write-Host "Publicando $($project.Name)..."
    & $dotnet publish (Join-Path $repoRoot $project.Path) `
        -c $Configuration `
        -r win-x64 `
        --self-contained true `
        -p:DebugType=None `
        -p:DebugSymbols=false `
        --artifacts-path $buildRoot `
        --nologo `
        -o $destination
    if ($LASTEXITCODE -ne 0) {
        throw "Falló la publicación de $($project.Name)."
    }
    if (-not (Test-Path -LiteralPath (Join-Path $destination $project.Executable) -PathType Leaf)) {
        throw "No se generó $($project.Executable) en $destination."
    }
}

Write-Host 'Compilando el instalador...'
Push-Location $PSScriptRoot
try {
    $isccArguments = @($issPath, "/O$installerDir")
    & $iscc @isccArguments
    if ($LASTEXITCODE -ne 0) {
        throw 'Inno Setup devolvió un error al compilar el instalador.'
    }
} finally {
    Pop-Location
}

if (-not (Test-Path -LiteralPath $expectedInstaller -PathType Leaf)) {
    throw "No se generó el instalador esperado: $expectedInstaller"
}

$installer = Get-Item -LiteralPath $expectedInstaller
$sizeMb = [Math]::Round($installer.Length / 1MB, 1)
Write-Host "Instalador generado: $($installer.FullName) ($sizeMb MB)"
