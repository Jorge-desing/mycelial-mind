param(
    [switch]$VerifyOnly,
    [switch]$KeepOld,
    [switch]$Json
)

$ErrorActionPreference = "Stop"
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$gradlePropsPath = Join-Path $repoRoot "gradle.properties"
if (-not (Test-Path $gradlePropsPath)) {
    throw "gradle.properties not found at $gradlePropsPath"
}

$props = @{}
foreach ($line in Get-Content -Path $gradlePropsPath -Encoding UTF8) {
    if ($line -match '^\s*([A-Za-z0-9_]+)\s*=\s*(.+?)\s*$') {
        $props[$Matches[1]] = $Matches[2].Trim()
    }
}

$modVersion = $props["mod_version"]
$mcVersion = $props["minecraft_version"]
$neoVersion = $props["neo_version"]
if (-not $modVersion -or -not $mcVersion -or -not $neoVersion) {
    throw "Missing mod_version/minecraft_version/neo_version in gradle.properties"
}

$jarName = "mycelialmind-$modVersion.jar"
$sourceJar = Join-Path (Join-Path (Join-Path $repoRoot "build") "libs") $jarName
$bundleName = "mycelialmind-$modVersion-mc$mcVersion-neoforge"
$distRoot = Join-Path $repoRoot "dist"
$distDir = Join-Path $distRoot $bundleName
$distModsDir = Join-Path $distDir "mods"
$distJar = Join-Path $distModsDir $jarName
$readmePath = Join-Path $distDir "INSTALACION.txt"
$zipPath = Join-Path $distRoot "$bundleName.zip"

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Get-StreamSha256([System.IO.Stream]$stream) {
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        $bytes = $sha.ComputeHash($stream)
        return ([System.BitConverter]::ToString($bytes)).Replace("-", "")
    } finally {
        $sha.Dispose()
    }
}

function Get-FileSha256([string]$path) {
    return (Get-FileHash -Path $path -Algorithm SHA256).Hash.ToUpperInvariant()
}

$removedOld = @()

if (-not $VerifyOnly) {
    if (-not (Test-Path $sourceJar)) {
        throw "Source JAR not found: $sourceJar. Run 'gradlew build' first."
    }
    New-Item -ItemType Directory -Force -Path $distRoot | Out-Null

    if (-not $KeepOld) {
        Get-ChildItem -Path $distRoot -Filter "mycelialmind-*" | ForEach-Object {
            if ($_.FullName -ne $distDir -and $_.FullName -ne $zipPath) {
                Remove-Item -Path $_.FullName -Recurse -Force
                $removedOld += $_.Name
            }
        }
    }

    if (Test-Path $distDir) {
        Remove-Item -Path $distDir -Recurse -Force
    }
    if (Test-Path $zipPath) {
        Remove-Item -Path $zipPath -Force
    }

    New-Item -ItemType Directory -Force -Path $distModsDir | Out-Null
    Copy-Item -Path $sourceJar -Destination $distJar -Force

    $jarItem = Get-Item -Path $distJar
    $jarBytes = [int64]$jarItem.Length
    $jarSha256 = Get-FileSha256 $distJar

    $instalacionText = @"
Mycelial Mind v$modVersion — Paquete de instalacion standalone (Minecraft $mcVersion / NeoForge)
====================================================================================

Requisitos obligatorios para la instancia nueva:
- Minecraft: $mcVersion
- Mod Loader: NeoForge $neoVersion (compatible con >= 21.1.0)
- Java: Java 21
- Dependencias externas requeridas: Ninguna (motor nativo HiveBrain integrado y librerias Java embebidas via Jar-in-Jar)

Contenido de la carpeta mods/:
1. $jarName (paquete unico autocontenido, $jarBytes bytes)
   SHA-256: $jarSha256

Instalacion rapida (Cliente o Servidor):
1. Crea una instancia nueva con Minecraft $mcVersion + NeoForge $neoVersion (usando Java 21).
   - Puedes usar el Launcher oficial de Minecraft (instalando NeoForge $neoVersion),
     Prism Launcher, Modrinth App o un servidor dedicado NeoForge $mcVersion.
2. Copia el archivo "$jarName" de la carpeta "mods/" de este paquete
   a la carpeta "mods/" de tu instancia de Minecraft.
3. Inicia el juego (o servidor). No se requieren dependencias externas.

Compatibilidad opcional (no incluidos ni requeridos):
- Curios API, Create (sierra mecanica incl. en EMI standalone), Farmer's Delight,
  JEI, EMI, Jade, The One Probe, JourneyMap, KubeJS, Epic Fight, Better Combat,
  Silent Gear, Cold Sweat, Immersive Engineering, Integrated Dynamics, PneumaticCraft,
  Actually Additions, Applied Energistics 2, Mekanism, Iris Shaders, Modonomicon.
"@

    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($readmePath, $instalacionText, $utf8NoBom)

    $zipArchive = [System.IO.Compression.ZipFile]::Open($zipPath, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $zipArchive,
            $readmePath,
            "$bundleName/INSTALACION.txt",
            [System.IO.Compression.CompressionLevel]::Optimal
        ) | Out-Null
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $zipArchive,
            $distJar,
            "$bundleName/mods/$jarName",
            [System.IO.Compression.CompressionLevel]::Optimal
        ) | Out-Null
    } finally {
        $zipArchive.Dispose()
    }
}

if (-not (Test-Path $distJar)) {
    throw "Packaged JAR missing: $distJar"
}
if (-not (Test-Path $readmePath)) {
    throw "INSTALACION.txt missing: $readmePath"
}
if (-not (Test-Path $zipPath)) {
    throw "Packaged zip missing: $zipPath"
}

$distJarSha256 = Get-FileSha256 $distJar
$distJarBytes = [int64](Get-Item -Path $distJar).Length
$zipBytes = [int64](Get-Item -Path $zipPath).Length

if (Test-Path $sourceJar) {
    $srcSha256 = Get-FileSha256 $sourceJar
    if ($srcSha256 -ne $distJarSha256) {
        throw "SHA-256 mismatch between $sourceJar ($srcSha256) and $distJar ($distJarSha256)"
    }
}

$expectedEntryPath = "$bundleName/mods/$jarName"
$zipJarSha256 = $null
$archive = [System.IO.Compression.ZipFile]::OpenRead($zipPath)
try {
    $entry = $archive.Entries | Where-Object { ($_.FullName -replace '\\', '/') -eq $expectedEntryPath } | Select-Object -First 1
    if ($null -eq $entry) {
        throw "Zip entry '$expectedEntryPath' not found inside $zipPath"
    }
    $stream = $entry.Open()
    try {
        $zipJarSha256 = Get-StreamSha256 $stream
    } finally {
        $stream.Dispose()
    }
} finally {
    $archive.Dispose()
}

if ($zipJarSha256 -ne $distJarSha256) {
    throw "SHA-256 mismatch between $distJar ($distJarSha256) and zip entry ($zipJarSha256)"
}

$payload = [ordered]@{
    ok = $true
    verify_only = [bool]$VerifyOnly
    version = $modVersion
    minecraft_version = $mcVersion
    neo_version = $neoVersion
    jar_name = $jarName
    jar_bytes = $distJarBytes
    jar_sha256 = $distJarSha256
    zip_bytes = $zipBytes
    dist_dir = "dist/$bundleName"
    zip_path = "dist/$bundleName.zip"
    removed_old = $removedOld
    verified = $true
}

if ($Json) {
    $payload | ConvertTo-Json -Compress
} else {
    Write-Host "OK: Packaged $bundleName ($distJarBytes B JAR, $zipBytes B ZIP, SHA-256 $distJarSha256)"
}
