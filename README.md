# AZKERON

Launcher y cliente PvP para Minecraft Java Edition, con cosméticos propios. Gratuito, sin
publicidad y de código abierto.

## Descargar

**[Descargar AZKERON para Windows](https://github.com/Raxii/Azkeron/releases/latest)** (10 u 11 de 64 bits). Abre el archivo
`-instalador.exe`; no hace falta tener Java ni permisos de administrador. Para jugar necesitas una cuenta con licencia de Minecraft: Java
Edition.

El instalador no lleva firma digital, así que Windows puede avisar de un editor desconocido. Cada versión publica su SHA-256 para
comprobarlo.

Ten en cuenta que el inicio de sesión usa el [identificador del launcher oficial](docs/AUTENTICACION.md), que Microsoft no ha autorizado para
AZKERON.

Hasta la versión 0.7.0 se llamaba ASTRAL. Al actualizar se conservan la cuenta, los perfiles y los mundos ([por qué cambió](docs/NOMBRES.md)).

Para usarlo, empieza por el [manual](docs/MANUAL.md).

## Comunidad

¿Una idea, un fallo o una duda con el código? Escribe en **[nuestro Discord](https://discord.gg/beE8ZxupXU)**. Si quieres mandar un cambio,
lee antes [cómo contribuir](CONTRIBUTING.md).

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
También sirve `.\gradlew build` con un JDK 25 en `JAVA_HOME` y un JDK 21 instalado.

## Versiones de Minecraft

El launcher ofrece las 105 versiones publicadas, de la 1.0 a la más reciente, con las más jugadas a la vista:

| Etiqueta | Qué incluye |
|---|---|
| Con AZKERON | Fabric y el mod AZKERON: 26.3, 1.21.11, 1.21.1 y 1.20.1 |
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
