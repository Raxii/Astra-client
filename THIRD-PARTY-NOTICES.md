# Licencias de terceros

Las versiones exactas están en [gradle/libs.versions.toml](gradle/libs.versions.toml).

| Componente | Licencia | Uso | ¿Se distribuye? |
|---|---|---|---|
| OpenJFX 21 | GPL-2.0 con Classpath Exception | Interfaz del launcher | Sí, con el launcher |
| Gson | Apache-2.0 | JSON de configuración y metadatos | Sí, con el launcher |
| JNA | Apache-2.0 o LGPL-2.1 (se usa Apache-2.0) | Consultas a Windows: tema, ventanas y hardware | Sí, con el launcher |
| MSMC 5.0.5 | MIT, © 2021 Hanro | Inicio de sesión, portado a Java en `kaldrun.launcher.account` | Sí, como código adaptado |
| WebView2Loader 1.0.4443.33 | BSD-3-Clause, © Microsoft | Ventana de inicio de sesión. Del paquete `Microsoft.Web.WebView2` de NuGet, sin cambios; SHA-256 `dd047a017443d2464760e48a135908e95a87d4b2a08e12e2b60ce54d94596044` | Sí, con el launcher |
| TwelveMonkeys ImageIO WebP 3.15 | BSD-3-Clause | Ver las imágenes de Modrinth | Sí, con el launcher |
| Inter 4.1 | SIL OFL 1.1 | Tipografía de la interfaz | Sí, con su licencia |
| JetBrains Mono 2.304 | SIL OFL 1.1 | Tipografía de datos técnicos | Sí, con su licencia |
| Eclipse Temurin | GPL-2.0 con Classpath Exception | Compilar, e iniciar Minecraft con Java 8, 17, 21 o 25 | No: lo descarga el launcher |
| Fabric Loader | Apache-2.0 | Carga del mod | No: lo descarga el launcher |
| Fabric API | Apache-2.0 | API para mods | No: la descarga el launcher |
| Fabric Loom | MIT | Compilar el mod | No |
| MixinExtras | MIT | Enganches del cliente con el juego | No: viene dentro de Fabric Loader |
| Inno Setup 7 | Licencia propia de Inno Setup | Crear el instalador | Sólo su módulo de instalación, dentro del EXE |
| Gradle | Apache-2.0 | Construcción | Sólo el wrapper, en el repositorio |
| JUnit | EPL-2.0 | Pruebas | No |
| Mappings oficiales de Mojang | Licencia propia de Microsoft | Compilar el mod | No: prohíbe redistribuirlos completos |
| Minecraft | EULA de Minecraft | Compilar el mod | **No.** Nunca se incluye en el repositorio ni en las descargas |

El instalador incluye los textos completos: los de Java en `runtime/legal`, y los demás en `app/licencias`. Inno
Setup pide una licencia comercial si el uso es comercial; AZKERON es gratuito, pero conviene revisarlo si eso cambia.

## MSMC

<https://github.com/Hanro50/MSMC>

```text
MIT License

Copyright (c) 2021 Hanro

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Contenido del Hub y mods de rendimiento

Sodium, Lithium, FerriteCore, ImmediatelyFast, Entity Culling, More Culling, ModernFix, Dynamic FPS, BadOptimizations,
Krypton, Sodium Extra, Iris y cualquier otro mod, textura o shader **no se distribuyen con AZKERON**. El launcher los
descarga de Modrinth al equipo de cada jugador, sin modificarlos, y muestra su autor, su licencia y el enlace al
proyecto original. Cada uno conserva su propia licencia.

Los cosméticos de `kaldrun-cosmetic-engine` son originales: se generan con el script incluido y no
usan modelos ni texturas de terceros. Blender (GPL) es sólo la herramienta; su licencia no afecta a
los modelos creados con ella.
