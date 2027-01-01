# Arquitectura

## Módulos

| Carpeta | Contenido | Depende de | Estado |
|---|---|---|---|
| `kaldrun-launcher` | Aplicación JavaFX para Windows (Java 21), con Hub, rendimiento y Skin Studio | JavaFX | Hecho |
| `kaldrun-client-common` | HUD, módulos, menús, cosméticos y emotes sin Minecraft (Java 17) | — | Hecho |
| `kaldrun-fabric-shared` | Código y recursos Fabric comunes; no es un proyecto Gradle | — | Hecho |
| `kaldrun-fabric-26.3`, `kaldrun-fabric-1.21.11`, `kaldrun-fabric-1.21.1`, `kaldrun-fabric-1.20.1` | Compilan el código compartido contra su versión | common | Hecho |
| `kaldrun-cosmetic-engine` | Modelos y metadatos de los cosméticos | — | Hecho |
| `installer` | Inno Setup, icono y licencias | launcher | Hecho |
| `branding` | Imágenes originales y generadores de las de Inicio y del menú del juego | — | Hecho |
| Servicio y backend | Sincronización opcional | — | Pendiente |

El HUD, los emotes y el Skin Studio no son módulos aparte: cada uno tiene un solo consumidor y separarlos sólo añadiría
configuración. `kaldrun-fabric-shared` se añade a la
estructura pedida para no duplicar clases entre versiones: lo que dependa de una API que cambió va en
el `src/` de cada versión. Lo que comparten las anteriores a la 26 está en `kaldrun-fabric-shared/src/pre26`, y lo de las anteriores
a 1.21.2, en `src/classic`.

El launcher y el mod no comparten código. El launcher recibe el JAR del mod como archivo, en
la carpeta `client`, así que cada uno se actualiza por separado (`launcher_version` y `client_version`).

## Launcher

| Paquete | Responsabilidad |
|---|---|
| `data` | Rutas, borrado seguro, escritura atómica e instancia única |
| `net` | Descargas HTTPS de orígenes oficiales con tamaño y hash verificados |
| `game` | Lista de versiones, instalación, runtimes de Java e inicio del juego |
| `profile` | Perfiles y preferencias |
| `content` | Modrinth, dependencias, biblioteca, modpacks y cola de descargas |
| `performance` | Hardware, mods de optimización y gráficos recomendados |
| `skin` | Imagen, modelo, editor y biblioteca de skins |
| `account` | Inicio de sesión en una ventana propia o con un código en el navegador. Cuenta recordada, cifrada con DPAPI |
| `platform` | Consultas a Windows y navegador integrado (Edge WebView2) |
| `ui` | Pantallas JavaFX; nada bloquea el hilo de interfaz. Diseño en [IDENTIDAD.md](IDENTIDAD.md) |

- Los metadatos oficiales de cada versión indican bibliotecas, argumentos y Java. Por eso funcionan todas sin
  código específico, salvo los formatos antiguos de recursos y DLL.
- El mod y Fabric API se cargan con `fabric.addMods`: no se mezclan con los mods que añada el usuario.
- Cada perfil tiene una versión fija. Elegir otra versión cambia de perfil, porque abrir un mundo con una
  versión anterior puede dañarlo.

- El launcher se cierra cuando aparece la ventana de Minecraft, no antes: así puede avisar si el juego falla al
  arrancar. Después son procesos independientes. Se puede cambiar en Ajustes.

- El motor de inicio exige una `Session`, que sólo da `account.Accounts` tras comprobar la licencia. Sin cuenta, Jugar y
  Reparar quedan desactivados ([detalles](AUTENTICACION.md)).

## Carpeta de datos

Todo vive en `%LOCALAPPDATA%\AZKERON\`; el juego aislado, en `Game\`. `AppPaths` es la única
fuente de rutas: valida el nombre, exige que la carpeta cuelgue directamente de `%LOCALAPPDATA%` y
escribe una marca de propiedad. Si ya existe una carpeta ajena con ese nombre, se niega a usarla.

`DataCleaner` es la única rutina de borrado:

- Sólo actúa sobre la carpeta marcada y nunca acepta rutas arbitrarias.
- Borra junctions y enlaces como enlaces, sin entrar en su destino.
- Si un archivo está bloqueado, informa de cuál es y conserva la marca para poder reintentar.
- Sólo declara la limpieza completa tras comprobar que la carpeta ya no existe.

## Residuos fuera de la carpeta

| Origen | Residuo | Solución |
|---|---|---|
| JavaFX | DLL en `%USERPROFILE%\.openjfx` | `javafx.cachedir`, ya aplicado |
| JavaFX | Tipografías temporales en `%TEMP%` | `java.io.tmpdir` propio, ya aplicado |
| JVM | `%TEMP%\hsperfdata_*` | `-XX:-UsePerfData`, ya aplicado en el launcher |
| Minecraft, LWJGL, JNA | DLL en `%TEMP%` | `TEMP`, `java.io.tmpdir` y `jna.tmpdir` propios, ya aplicado |
| Instalador | Accesos directos y registro | Los quita el desinstalador; comprobado |
| Inno Setup | Una copia del desinstalador en `%TEMP%` (4 MB) | No puede borrarse a sí mismo; la quita la siguiente instalación |

## Instalador

`scripts/installer.ps1` crea un Java reducido con `jlink`, lo empaqueta con `jpackage` y genera el EXE con Inno Setup. Se
instala sólo para el usuario, sin permisos de administrador. Para borrar los datos, el desinstalador ejecuta
`AZKERON.exe --clean-data`, que usa `DataCleaner`: así las reglas de borrado están en un solo sitio.

## Decisiones

- **Dos JDK para compilar.** Minecraft 26 y Loom 1.18 o posterior exigen Java 25, que ejecuta Gradle. El launcher se compila y
  distribuye con el 21. `scripts/build.ps1` descarga los dos en `.tools`, sin instalarlos. JavaFX 25 exige Java 23 o superior, por eso se usa la rama 21.
- **Identidad en un solo sitio.** El nombre y la carpeta se definen en `gradle.properties`. El
  identificador interno `kaldrun` (paquetes, mod y carpetas del proyecto) es independiente de la marca.
