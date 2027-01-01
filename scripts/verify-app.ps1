<#
.SYNOPSIS
  Abre la aplicación empaquetada, la cierra y comprueba que no deja nada fuera de su carpeta.
.DESCRIPTION
  Las pruebas unitarias no usan el sistema de módulos de Java, así que algunos fallos sólo aparecen aquí.
  Los datos van a build\verify-app, nunca al %LOCALAPPDATA% real. Necesita conexión a Internet.
  Antes: .\scripts\build.ps1 :kaldrun-launcher:installDist
#>
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$install = Join-Path $root 'kaldrun-launcher\build\install\kaldrun-launcher'
$out = Join-Path $root 'kaldrun-launcher\build\verify-app'
$jdk = (Get-ChildItem (Join-Path $root '.tools\jdk-21') -Directory)[0].FullName
$problems = @()

Add-Type -AssemblyName System.Drawing
Add-Type @'
using System; using System.Runtime.InteropServices;
public class VerifyWindow {
    [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr window, IntPtr target, uint flags);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr window, out Area area);
    [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
    [DllImport("user32.dll")] public static extern IntPtr SendMessage(IntPtr window, uint message, IntPtr kind, IntPtr unused);
    public struct Area { public int Left, Top, Right, Bottom; }
}
'@
[void][VerifyWindow]::SetProcessDPIAware()

$outside = @((Join-Path $env:LOCALAPPDATA 'AZKERON'), (Join-Path $HOME '.openjfx'))
$existed = @($outside | Where-Object { Test-Path $_ })
$tempBefore = @(Get-ChildItem $env:TEMP -Force | ForEach-Object Name)

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory $out | Out-Null
$previous = $env:LOCALAPPDATA
$env:LOCALAPPDATA = $out
try {
    $watch = [Diagnostics.Stopwatch]::StartNew()
    $app = Start-Process (Join-Path $jdk 'bin\javaw.exe') -PassThru -ArgumentList @(
        '-XX:-UsePerfData', '-Xmx256m', '-XX:+UseSerialGC', "`"-Dkaldrun.client.dir=$install\client`"",
        '--module-path', "`"$install\lib`"", '--module', 'kaldrun.launcher/kaldrun.launcher.Main')
} finally { $env:LOCALAPPDATA = $previous }

while (-not $app.HasExited -and $app.MainWindowTitle -ne 'AZKERON' -and $watch.Elapsed.TotalSeconds -lt 30) {
    Start-Sleep -Milliseconds 50
    $app.Refresh()
}
if ($app.HasExited -or $app.MainWindowTitle -ne 'AZKERON') {
    if (-not $app.HasExited) { $app.Kill() }
    throw 'La ventana no llegó a abrirse'
}
Write-Host "Ventana abierta en $($watch.ElapsedMilliseconds) ms"
Start-Sleep 6
$app.Refresh()
Write-Host "Memoria en uso: $([int]($app.WorkingSet64 / 1MB)) MB"

$icons = 0, 1 | ForEach-Object { [VerifyWindow]::SendMessage($app.MainWindowHandle, 0x7F, [IntPtr]$_, [IntPtr]::Zero) } # WM_GETICON
if (-not ($icons | Where-Object { $_ -ne [IntPtr]::Zero })) { $problems += 'La ventana no tiene icono propio' }

$area = New-Object VerifyWindow+Area
[void][VerifyWindow]::GetWindowRect($app.MainWindowHandle, [ref]$area)
$image = New-Object Drawing.Bitmap ($area.Right - $area.Left), ($area.Bottom - $area.Top)
$graphics = [Drawing.Graphics]::FromImage($image)
$target = $graphics.GetHdc()
[void][VerifyWindow]::PrintWindow($app.MainWindowHandle, $target, 2)
$graphics.ReleaseHdc($target)
$image.Save((Join-Path $out 'window.png'))

[void]$app.CloseMainWindow()
if (-not $app.WaitForExit(10000)) { $problems += 'El proceso sigue abierto 10 s después de cerrar la ventana'; $app.Kill() }

$log = Get-Content (Join-Path $out 'AZKERON\logs\launcher.0.log') -Encoding UTF8 -ErrorAction SilentlyContinue
if ($log) { $problems += 'Hay avisos en el registro: ' + ($log | Select-Object -First 4 | Out-String) }
$catalog = Join-Path $out 'AZKERON\cache\versions.json'
$versions = if (Test-Path $catalog) { (Get-Content $catalog -Raw | ConvertFrom-Json).versions.Count } else { 0 }
Write-Host "Versiones en la lista: $versions"
if ($versions -lt 100) { $problems += 'La lista de versiones no se descargó' }
$problems += @($outside | Where-Object { (Test-Path $_) -and $existed -notcontains $_ } | ForEach-Object { "Residuo: $_" })
# hsperfdata, JNA y JavaFX son los nombres que dejaría este proceso; otros programas también usan %TEMP%.
$problems += @(Get-ChildItem $env:TEMP -Force | Where-Object { $tempBefore -notcontains $_.Name -and
    $_.Name -match '^(hsperfdata|jna|\+JXF|\+~JF|javafx)' } | ForEach-Object { "Residuo: $($_.FullName)" })

if ($problems) { $problems | ForEach-Object { Write-Host "PROBLEMA: $_" }; exit 1 }
Write-Host 'Correcto: se abre, se cierra y no deja archivos fuera de su carpeta'
