<#
.SYNOPSIS
  Compila el proyecto sin instalar nada en Windows.
.DESCRIPTION
  Descarga un JDK 21 (Eclipse Temurin) en .tools\ la primera vez, verifica su SHA-256 y
  ejecuta el wrapper de Gradle con los argumentos indicados (por defecto: build).
.EXAMPLE
  .\scripts\build.ps1
  .\scripts\build.ps1 :kaldrun-launcher:run
#>
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$release = 'jdk-21.0.13.1+2'
$url = 'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip'
$sha256 = 'bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2'

$root = Split-Path -Parent $PSScriptRoot
$jdkParent = Join-Path $root '.tools\jdk-21'
$jdk = Join-Path $jdkParent $release

if (-not (Test-Path (Join-Path $jdk 'bin\javac.exe'))) {
    New-Item -ItemType Directory -Force $jdkParent | Out-Null
    $zip = Join-Path $root '.tools\jdk.zip'
    Write-Host "Descargando $release..."
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $zip
    $actual = (Get-FileHash $zip -Algorithm SHA256).Hash
    if ($actual -ne $sha256) {
        Remove-Item $zip
        throw "SHA-256 inesperado en el JDK descargado: $actual"
    }
    & "$env:SystemRoot\System32\tar.exe" -xf $zip -C $jdkParent
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo extraer el JDK' }
    Remove-Item $zip
}

$env:JAVA_HOME = $jdk
# @(...) evita que PowerShell convierta un único argumento en texto suelto y lo trocee.
$tasks = @(if ($args.Count -gt 0) { $args } else { 'build' })
Push-Location $root
try { & .\gradlew.bat @tasks } finally { Pop-Location }
exit $LASTEXITCODE
