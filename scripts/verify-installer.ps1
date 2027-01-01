<#
.SYNOPSIS
  Instala, abre, actualiza y desinstala el EXE de dist\, y comprueba que no quedan residuos.
.DESCRIPTION
  Los archivos van a kaldrun-launcher\build\verify-installer. Durante la prueba aparecen el acceso directo del menú
  Inicio y la entrada de Windows, que el propio desinstalador debe quitar. Se niega a funcionar si ya hay un AZKERON
  instalado. Antes: .\scripts\installer.ps1
#>
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$setup = (Get-ChildItem (Join-Path $root 'dist') -Filter '*-instalador.exe' | Sort-Object LastWriteTime)[-1].FullName
$out = Join-Path $root 'kaldrun-launcher\build\verify-installer'
$app = Join-Path $out 'app'
$data = Join-Path $out 'AZKERON'
$key = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\{6E0C2C0B-6E0B-4C6E-9C53-5B0B6E5B7A41}_is1'
$menu = Join-Path ([Environment]::GetFolderPath('Programs')) 'AZKERON.lnk'
$desktop = Join-Path ([Environment]::GetFolderPath('Desktop')) 'AZKERON.lnk'
$script:problems = @()

function Test-That($text, $ok) {
    Write-Host "$(if ($ok) { 'BIEN ' } else { 'FALLO' }) $text"
    if (-not $ok) { $script:problems += $text }
}
function Invoke-Setup($file, $extra) {
    $p = Start-Process $file -PassThru -ArgumentList (@('/VERYSILENT', '/SUPPRESSMSGBOXES', '/NORESTART') + $extra)
    if (-not $p.WaitForExit(90000)) { $p.Kill(); throw "No termina: $file" }
    $p.ExitCode
}
function Install-App { Invoke-Setup $setup @("/DIR=`"$app`"", "/LOG=`"$out\instalar.log`"") }
# El desinstalador se copia a %TEMP% y sigue desde allí: hay que esperar a que desaparezca.
function Uninstall-App($extra) {
    $code = Invoke-Setup "$app\unins000.exe" (@("/LOG=`"$out\desinstalar.log`"") + $extra)
    for ($i = 0; $i -lt 40 -and $code -eq 0; $i++) {
        # Mientras Windows termina de borrarlo, consultarlo da acceso denegado: todavía está.
        $present = try { Test-Path "$app\unins000.exe" } catch { $true }
        if (-not $present) { break }
        Start-Sleep -Milliseconds 250
    }
    $code
}

$oldMenu = Join-Path ([Environment]::GetFolderPath('Programs')) 'ASTRAL.lnk'
if ((Test-Path $key) -or (Test-Path $menu) -or (Test-Path $oldMenu)) { throw 'Ya hay un AZKERON instalado: no se toca' }
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory $out | Out-Null
$tempBefore = @(Get-ChildItem $env:TEMP -Force | ForEach-Object Name)
$previous = $env:LOCALAPPDATA
$env:LOCALAPPDATA = $out
try {
    # Con el instalador 0.7.0 en dist\ se prueba además el cambio de nombre: el programa se llamaba ASTRAL.
    $old = Join-Path $root 'dist\ASTRAL-0.7.0-instalador.exe'
    if (Test-Path $old) {
        $oldWorld = "$out\ASTRAL\Game\profiles\prueba\saves\Mundo"
        New-Item -ItemType Directory $oldWorld -Force | Out-Null
        Set-Content "$oldWorld\level.dat" 'mundo'
        Set-Content "$out\ASTRAL\.kaldrun-owned" ''
        Test-That 'Se instala la versión con el nombre anterior' ((Invoke-Setup $old @("/DIR=`"$app`"")) -eq 0 -and (Test-Path $oldMenu))
    }
    Test-That 'Se instala' ((Install-App) -eq 0)
    Test-That 'Programa, menú Inicio y registro de Windows' ((Test-Path "$app\AZKERON.exe") -and (Test-Path $menu) -and (Test-Path $key))
    Test-That 'Sin acceso directo en el escritorio si no se pide' (-not (Test-Path $desktop))

    $java = "$app\runtime\bin\java.exe"
    if (Test-Path $java) {
        $resolved = & $java '--module-path' "$app\app\lib" '--show-module-resolution' '--dry-run' '--module' 'kaldrun.launcher/kaldrun.launcher.Main' | Out-String
        Test-That 'El lector de imágenes WebP se carga en el paquete' ($resolved -match 'webp')
    }

    $run = Start-Process "$app\AZKERON.exe" -PassThru
    $window = $null
    for ($i = 0; $i -lt 120 -and -not $window; $i++) {
        Start-Sleep -Milliseconds 250
        $window = Get-Process AZKERON -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq "$app\AZKERON.exe" -and $_.MainWindowTitle -eq 'AZKERON' }
    }
    Test-That 'Se abre con su propio Java' ([bool]$window)
    Start-Sleep 5
    if (Test-Path $old) {
        Test-That 'El nombre anterior desaparece' (-not (Test-Path "$app\ASTRAL.exe") -and -not (Test-Path $oldMenu))
        Test-That 'Se conservan los mundos del nombre anterior' ((Test-Path "$data\Game\profiles\prueba\saves\Mundo\level.dat") -and -not (Test-Path "$out\ASTRAL"))
    }
    Test-That 'No se desinstala mientras está abierto' (((Uninstall-App @()) -ne 0) -and (Test-Path "$app\AZKERON.exe"))
    if ($window) { [void]$window.CloseMainWindow(); Test-That 'Se cierra del todo' ($window.WaitForExit(10000) -and $run.WaitForExit(5000)) }
    $log = Get-Content "$data\logs\launcher.0.log" -Encoding UTF8 -ErrorAction SilentlyContinue
    Test-That "Sin avisos en el registro $($log | Select-Object -First 3)" (-not $log)

    $foreign = Join-Path $out 'ajena'
    New-Item -ItemType Directory "$foreign\AZKERON" | Out-Null
    Set-Content "$foreign\AZKERON\foto.txt" 'no es de AZKERON'
    $env:LOCALAPPDATA = $foreign
    $clean = Start-Process "$app\AZKERON.exe" -PassThru -ArgumentList '--clean-data', "`"$out\informe.txt`""
    $ended = $clean.WaitForExit(20000)
    $env:LOCALAPPDATA = $out
    Test-That 'No borra una carpeta ajena con el mismo nombre, y lo explica' ($ended -and (Test-Path "$foreign\AZKERON\foto.txt") -and ((Get-Content "$out\informe.txt" -Raw) -match 'marca de propiedad'))

    Set-Content "$app\app\lib\antigua.jar" 'resto de otra versión'
    Test-That 'Se actualiza encima' ((Install-App) -eq 0)
    Test-That 'No quedan bibliotecas de la versión anterior' (-not (Test-Path "$app\app\lib\antigua.jar"))
    Test-That 'Una sola entrada en Windows' (@(Get-ChildItem (Split-Path $key) | Where-Object { $_.GetValue('DisplayName') -eq 'AZKERON' }).Count -eq 1)

    $world = "$data\Game\profiles\prueba\saves\Mundo"
    New-Item -ItemType Directory $world -Force | Out-Null
    Set-Content "$world\level.dat" 'mundo'
    Test-That 'Se desinstala' ((Uninstall-App @()) -eq 0)
    Test-That 'El programa desaparece y los datos se conservan si no se pide borrarlos' (-not (Test-Path $app) -and (Test-Path "$world\level.dat"))
    Test-That 'Sin accesos directos ni registro' (-not (Test-Path $menu) -and -not (Test-Path $key))

    [void](Install-App)
    $held = [IO.File]::Open("$world\level.dat", 'Open', 'Read', 'None')
    try { [void](Uninstall-App @('/BORRARDATOS')) } finally { $held.Close() }
    Test-That 'Con un archivo bloqueado no dice que ha borrado todo' ((Test-Path "$world\level.dat") -and ((Get-Content "$out\desinstalar.log" -Raw) -match 'level\.dat'))

    [void](Install-App)
    [void](Uninstall-App @('/BORRARDATOS'))
    Test-That 'Al reintentar desaparecen el programa y todos los datos' (-not (Test-Path $app) -and -not (Test-Path $data))
    Test-That 'Sin accesos directos ni registro al final' (-not (Test-Path $menu) -and -not (Test-Path $key))
    $left = @(Get-ChildItem $env:TEMP -Force | Where-Object { $tempBefore -notcontains $_.Name -and $_.Name -match '^(hsperfdata|jna|\+JXF|\+~JF|javafx)' })
    # Inno Setup no puede borrar la copia desde la que se ejecuta: deja una, y la quita la siguiente vez.
    $inno = @(Get-ChildItem $env:TEMP -Directory -Filter 'is-*-uninstall.tmp' | Where-Object { Test-Path "$($_.FullName)\_unins-done.tmp" })
    Write-Host "NOTA  Copias temporales del desinstalador de Inno Setup: $($inno.Count)"
    Test-That "Sin restos en la carpeta temporal $($left.Name)" (-not $left)
} finally { $env:LOCALAPPDATA = $previous }
if ($script:problems) { exit 1 }
