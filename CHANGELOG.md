# Cambios

El launcher y el cliente Fabric tienen versiones independientes.

## 0.8.0, 1 de enero de 2027

### Launcher 0.8.0 y cliente 0.6.0
- El programa pasa a llamarse **AZKERON**, porque ya existe Astral Client, otro cliente PvP. El isotipo no cambia.
- Al actualizar se conservan la cuenta, los perfiles y los mundos: la carpeta de datos `ASTRAL` pasa a ser `AZKERON`. El instalador quita
  los accesos directos anteriores.

## 0.7.0, 1 de enero de 2027

### Launcher 0.7.0
- Minecraft 26.3 se instala con ASTRAL.

### Cliente 0.5.0
- Minecraft 26.3: HUD, menú, editor, cosméticos y emotes, igual que en 1.21.11.
- Lo que sólo vale hasta 1.21.11 pasa a `kaldrun-fabric-shared/src/pre26`.
- Para compilar se usan dos JDK, 25 y 21, que `scripts/build.ps1` descarga en `.tools`, y Loom 1.19.7.

## 0.6.0, 1 de enero de 2027

### Launcher 0.6.0
- Jugar sin Internet, para un solo jugador, con la cuenta Premium recordada y versiones ya descargadas.
- Guía para llevar el cliente a otras versiones de Minecraft, en `CONTRIBUTING.md`.
- Minecraft 1.21.11 se instala con ASTRAL.

### Cliente 0.4.0
- Minecraft 1.21.11: HUD, menú, editor, cosméticos y emotes, igual que en 1.21.1 y 1.20.1.
- «Hojas y efectos detallados» controla en 1.21.11 las hojas y el viñeteado: esa versión repartió el modo de gráficos en varias
  opciones.
- El código anterior a 1.21.2 pasa a `kaldrun-fabric-shared/src/classic`.

## 0.5.0, 1 de enero de 2027

Primera versión publicada.

### Launcher 0.5.0
- Activado el inicio de sesión: **Conectar cuenta** abre la página de Microsoft en una ventana de ASTRAL, o el navegador con un
  código si falta Edge WebView2. Una cuenta, con licencia comprobada
  y recordada hasta cerrar la sesión, cifrada por Windows. Usa el identificador del launcher oficial, como NorteStudios, y no necesita registro propio.
- Retirado el inicio de sesión anterior, que nunca llegó a activarse: pantalla Cuentas, tokens, identificador, y skin y
  capa oficiales. Skin Studio sigue editando, importando y exportando.
- **Jugar** y **Reparar** se activan al conectar la cuenta.
- Skins muestra la skin que lleva en Minecraft la cuenta conectada y permite editar una copia.
- Si Minecraft se cierra con un error, se explica la causa cuando se reconoce. La idea procede de NorteStudios.

### Launcher 0.4.0
- Inicio: escena ilustrada y tarjetas de BedWars, SkyWars y Practice que eligen el HUD del perfil.
- Isotipo e icono nuevos, a partir de las imágenes del responsable del proyecto.
- Cuentas: un solo botón, **Conectar cuenta**. Sigue sin activarse hasta tener el identificador de Microsoft.
- El identificador de Microsoft se puede poner en `config\microsoft-client-id.txt`, sin compilar.
- Si Microsoft, Xbox o Minecraft rechazan la cuenta o la aplicación, se muestra el código y el motivo que devuelven.

### Cliente 0.3.1
- Isotipo nuevo en el menú.

### Launcher 0.3.0
- Marca ASTRAL: nombre, isotipo e icono nuevos.
- Hub: busca, instala, actualiza y quita mods, texturas, shaders y modpacks de Modrinth, con dependencias,
  incompatibilidades, puntos de restauración y cola de descargas.
- Rendimiento: detecta el equipo, recomienda ajustes y mantiene un conjunto de mods de optimización por perfil.
- Skins: editor de 64 × 64 con vista 3D, biblioteca, colecciones e historial. Con una cuenta conectada se puede
  cambiar la skin y la capa oficiales, siempre con confirmación.
- Cosméticos y emotes: se eligen por perfil desde el launcher.
- Instalador y desinstalador de Windows, con Java incluido.

### Cliente 0.3.0
- HUD: FPS, ping, CPS, teclas, armadura, coordenadas, dirección, pociones, estado, recursos, temporizadores y
  rendimiento. Teclas con luces RGB, mira propia y
  esprint fijo. Configuraciones para BedWars, SkyWars y Practice.
- Menú propio dentro del juego, también desde los menús principal y de pausa, con los gráficos de Minecraft.
- Seis cosméticos, estelas y quince emotes con menú radial. De momento sólo los ve quien los lleva.

### Launcher 0.2.0
- Sistema de diseño propio: temas claro, oscuro y según Windows, isotipo, iconos y tipografías incluidas.
- Pantallas de inicio, versiones, perfiles, cuentas, ajustes y registros. Menú lateral contraíble.
- Al abrirse Minecraft, el launcher se cierra, se minimiza o sigue abierto, según Ajustes.
- Todas las versiones oficiales de Minecraft, con las más jugadas destacadas y un buscador.
- Instalación, reparación e inicio de Minecraft, Fabric y Java en una carpeta aislada.
- Perfiles con mundos, mods, memoria y tamaño de ventana propios.
- Inicio de sesión con Microsoft, varias cuentas y modo sin conexión. Deshabilitado hasta tener un
  identificador de aplicación.
- `scripts/verify-app.ps1`: abre la aplicación empaquetada y comprueba que no deja residuos.
- Corregido: `build.ps1` fallaba al pasarle un solo argumento.
- Una sola instancia abierta a la vez y registros con tamaño limitado.

### Launcher 0.1.0
- Ventana inicial con la información real del entorno.
- Carpeta de datos aislada con marca de propiedad (`AppPaths`).
- Limpieza segura, idempotente y verificada (`DataCleaner`). La usa el desinstalador desde la 0.3.0.

### Cliente 0.1.0
- Mod Fabric para 1.21.1 y 1.20.1 a partir del mismo código, sin módulos HUD todavía.
- Registro de módulos en `kaldrun-client-common`.

### Cosméticos
- Seis modelos 3D originales con vista previa y metadatos.
