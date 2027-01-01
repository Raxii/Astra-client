# ASTRAL

Launcher y cliente PvP para Minecraft Java Edition, con cosméticos propios. Gratuito, sin
publicidad y de código abierto.

> **Estado: 0.5.0, sin publicar.** Funcionan el launcher, el HUD PvP, el Hub, el rendimiento, el editor de skins, los
> cosméticos, los emotes y el instalador. También el [inicio de sesión](docs/AUTENTICACION.md) y jugar con una cuenta Premium. El nombre tiene un
> [conflicto](docs/NOMBRES.md) por resolver antes de publicar.

Para usarlo, empieza por el [manual](docs/MANUAL.md).

## Compilar

Requisitos: Windows 10/11 x64 e Internet la primera vez. No hace falta instalar Java ni Gradle.

```powershell
.\scripts\build.ps1                        # compila todo y ejecuta las pruebas
.\scripts\build.ps1 :kaldrun-launcher:run  # abre el launcher con datos de prueba en build\
```

Para probar la aplicación empaquetada, su cierre y la ausencia de residuos:

```powershell
.\scripts\build.ps1 :kaldrun-launcher:installDist
.\scripts\verify-app.ps1
```

Para crear el instalador en `dist\` y probar que instala, actualiza y desinstala sin residuos:

```powershell
.\scripts\installer.ps1
.\scripts\verify-installer.ps1
```

Si PowerShell bloquea el script: `powershell -ExecutionPolicy Bypass -File scripts\build.ps1`.
Con un JDK 21 ya configurado en `JAVA_HOME` también sirve `.\gradlew build`.

## Versiones de Minecraft

El launcher ofrece las 105 versiones publicadas, de la 1.0 a la más reciente, con las más jugadas a la vista:

| Etiqueta | Qué incluye |
|---|---|
| Con ASTRAL | Fabric y el mod ASTRAL: 1.21.1 y 1.20.1 |
| Fabric | Fabric, para añadir tus propios mods: desde la 1.14 |
| Sin mods | Minecraft original: anteriores a la 1.14 |

Resultados de las pruebas en [docs/PLAN.md](docs/PLAN.md#pruebas-con-versiones-reales).

## Documentación

- [Manual de instalación y uso](docs/MANUAL.md)
- [Arquitectura](docs/ARQUITECTURA.md)
- [Seguridad y privacidad](docs/SEGURIDAD.md)
- [Mediciones de rendimiento](docs/RENDIMIENTO.md)
- [Plan, riesgos y estado](docs/PLAN.md)
- [Identidad y sistema de diseño](docs/IDENTIDAD.md)
- [Cuentas y botón Jugar](docs/AUTENTICACION.md)
- [Comprobación del nombre](docs/NOMBRES.md)
- [Cosméticos y cómo regenerarlos](kaldrun-cosmetic-engine/README.md)
- [Contribuir](CONTRIBUTING.md) · [Cambios](CHANGELOG.md) · [Licencias de terceros](THIRD-PARTY-NOTICES.md)

## Licencia e independencia

Código original bajo [licencia MIT](LICENSE). El nombre y la marca no forman parte de ella.

Este es un proyecto independiente. No está afiliado, patrocinado ni aprobado por Mojang Studios o
Microsoft. *NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR
MICROSOFT.*
