<#
.SYNOPSIS
  Crea el instalador de Windows en dist\.
.DESCRIPTION
  Empaqueta el launcher con una versión reducida de Java, así que quien lo instala no necesita tener Java. La primera
  vez descarga Inno Setup en .tools\ en modo portátil (no se instala en Windows) y verifica su SHA-256.
#>
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$root = Split-Path -Parent $PSScriptRoot
$name = 'AZKERON'

$innoUrl = 'https://github.com/jrsoftware/issrc/releases/download/is-7_1_1/innosetup-7.1.1-x64.exe'
$innoSha = '8a5a6711c3766a6e5fb74f280ba0e3551e719ce94538d901fdbd1f8f9920b3f0'
$inno = Join-Path $root '.tools\inno-7.1.1'
if (-not (Test-Path (Join-Path $inno 'ISCC.exe'))) {
    $setup = Join-Path $root '.tools\innosetup.exe'
    Write-Host 'Descargando Inno Setup...'
    Invoke-WebRequest -UseBasicParsing -Uri $innoUrl -OutFile $setup
    $actual = (Get-FileHash $setup -Algorithm SHA256).Hash
    if ($actual -ne $innoSha) { Remove-Item $setup; throw "SHA-256 inesperado en Inno Setup: $actual" }
    $p = Start-Process $setup -Wait -PassThru -ArgumentList '/PORTABLE=1', '/VERYSILENT', '/SUPPRESSMSGBOXES', '/NORESTART', '/CURRENTUSER', "/DIR=`"$inno`""
    Remove-Item $setup
    if ($p.ExitCode -ne 0) { throw "No se pudo preparar Inno Setup (código $($p.ExitCode))" }
}

& (Join-Path $PSScriptRoot 'build.ps1') ':kaldrun-launcher:installDist' '-q'
if ($LASTEXITCODE -ne 0) { throw 'La compilación ha fallado' }

$version = ((Get-Content (Join-Path $root 'gradle.properties')) -match '^launcher_version=') -replace '^.*=', ''
$jdk = (Get-ChildItem (Join-Path $root '.tools\jdk-21') -Directory)[0].FullName
$lib = Join-Path $root 'kaldrun-launcher\build\install\kaldrun-launcher'
$work = Join-Path $root 'kaldrun-launcher\build\package'
if (Test-Path $work) { Remove-Item -Recurse -Force $work }
New-Item -ItemType Directory "$work\input" | Out-Null

# Sólo los módulos de Java que se usan, y los idiomas de la interfaz.
$modules = 'java.base,java.desktop,java.logging,java.management,jdk.management,java.naming,java.net.http,java.xml,jdk.crypto.ec,jdk.localedata,jdk.unsupported,jdk.zipfs'
& "$jdk\bin\jlink.exe" --add-modules $modules --include-locales 'en,es' --strip-debug --no-header-files --no-man-pages --compress zip-6 --output "$work\runtime"
if ($LASTEXITCODE -ne 0) { throw 'jlink ha fallado' }

Copy-Item "$lib\lib" "$work\input\lib" -Recurse
Copy-Item "$lib\client" "$work\input\client" -Recurse
foreach ($f in 'LICENSE', 'THIRD-PARTY-NOTICES.md') { Copy-Item (Join-Path $root $f) "$work\input" }
Copy-Item (Join-Path $root 'installer\licencias') "$work\input\licencias" -Recurse
$jar = (Get-ChildItem "$work\input\lib" -Filter 'kaldrun-launcher-*.jar').Name
& "$jdk\bin\jpackage.exe" --type app-image --name $name --app-version $version --vendor $name --description "$name Launcher" `
    --icon (Join-Path $root 'installer\kaldrun.ico') --runtime-image "$work\runtime" --input "$work\input" `
    --main-jar "lib\$jar" --main-class kaldrun.launcher.Main --dest $work
if ($LASTEXITCODE -ne 0) { throw 'jpackage ha fallado' }

# jpackage no admite a la vez módulos propios y bibliotecas sin módulo, así que se escribe su configuración a mano.
$config = @(
    '[Application]', 'app.mainmodule=kaldrun.launcher/kaldrun.launcher.Main', '', '[JavaOptions]',
    "java-options=-Djpackage.app-version=$version", 'java-options=--module-path', 'java-options=$APPDIR\lib',
    'java-options=-Dkaldrun.client.dir=$APPDIR\client', 'java-options=-XX:-UsePerfData', 'java-options=-Xmx256m', 'java-options=-XX:+UseSerialGC')
[IO.File]::WriteAllLines("$work\$name\app\$name.cfg", $config)

$dist = Join-Path $root 'dist'
& "$inno\ISCC.exe" /Qp "/DAppName=$name" "/DAppDir=$name" "/DAppVersion=$version" "/DSource=$work\$name" "/DOutput=$dist" (Join-Path $root 'installer\kaldrun.iss')
if ($LASTEXITCODE -ne 0) { throw 'Inno Setup ha fallado' }
$exe = Get-Item (Join-Path $dist "$name-$version-instalador.exe")
Write-Host "$($exe.FullName)  $([math]::Round($exe.Length / 1MB, 1)) MB"
Write-Host "SHA-256 $((Get-FileHash $exe -Algorithm SHA256).Hash)"
