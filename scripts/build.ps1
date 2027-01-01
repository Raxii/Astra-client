<#
.SYNOPSIS
  Compila el proyecto sin instalar nada en Windows.
.DESCRIPTION
  Descarga JDK 21 y JDK 25 (Eclipse Temurin) en .tools\ la primera vez, verifica su SHA-256 y
  ejecuta el wrapper de Gradle con los argumentos indicados (por defecto: build).
.EXAMPLE
  .\scripts\build.ps1
  .\scripts\build.ps1 :kaldrun-launcher:run
#>
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$root = Split-Path -Parent $PSScriptRoot

function Get-Jdk([string]$folder, [string]$release, [string]$url, [string]$sha256) {
    $parent = Join-Path $root ".tools\$folder"
    $jdk = Join-Path $parent $release
    if (-not (Test-Path (Join-Path $jdk 'bin\javac.exe'))) {
        New-Item -ItemType Directory -Force $parent | Out-Null
        $zip = Join-Path $root ".tools\$folder.zip"
        Write-Host "Descargando $release..."
        Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $zip
        $actual = (Get-FileHash $zip -Algorithm SHA256).Hash
        if ($actual -ne $sha256) {
            Remove-Item $zip
            throw "SHA-256 inesperado en el JDK descargado: $actual"
        }
        & "$env:SystemRoot\System32\tar.exe" -xf $zip -C $parent
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo extraer el JDK' }
        Remove-Item $zip
    }
    return $jdk
}

# El launcher se compila, se prueba y se distribuye con Java 21.
$env:KALDRUN_JDK21 = Get-Jdk 'jdk-21' 'jdk-21.0.13.1+2' `
    'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip' `
    'bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2'
# Gradle y el cliente usan Java 25, que necesitan Loom y Minecraft 26.
$env:JAVA_HOME = Get-Jdk 'jdk-25' 'jdk-25.0.5.1+2' `
    'https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5.1_2.zip' `
    '849d380ab0a64d9098e7d3a2de28beb73841c3b255c8284f019ccd8748c5eb5b'
# @(...) evita que PowerShell convierta un único argumento en texto suelto y lo trocee.
$tasks = @(if ($args.Count -gt 0) { $args } else { 'build' })
Push-Location $root
try { & .\gradlew.bat @tasks } finally { Pop-Location }
exit $LASTEXITCODE
