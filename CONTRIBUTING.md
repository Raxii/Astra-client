# Contribuir

1. Compila con `.\scripts\build.ps1`. Un cambio no se integra si falla la compilación o una prueba.
2. Añade pruebas para la lógica nueva y una línea en `CHANGELOG.md`.
3. Actualiza la documentación si cambia la arquitectura o una dependencia.

## Reglas del proyecto

- **Juego limpio:** no se aceptan autoclickers, macros de combate, aim assist, reach, manipulación de
  paquetes ni evasión de anticheat.
- **Cuentas:** nada que eluda la licencia de Minecraft ni genere identidades o tokens.
- **Código y recursos propios:** no copies código ni recursos de otros clientes ni archivos de Minecraft.
- **Archivos:** el launcher sólo escribe bajo `AppPaths.root()` y sólo borra mediante `DataCleaner`.
- **Separación:** el launcher no depende del cliente, y `kaldrun-client-common` no depende de Minecraft.
- **Dependencias:** justifica cada una y regístrala en `THIRD-PARTY-NOTICES.md`.
- **Secretos:** nunca subas tokens, credenciales ni datos personales.

Identificadores en inglés; comentarios y documentación en español.

## Añadir una versión de Minecraft

El launcher ya instala y abre todas las versiones. Lo que hay que llevar a cada una es el cliente: HUD, menú, cosméticos y emotes.
La mayor parte no cambia:

| Módulo | Contenido | ¿Cambia? |
|---|---|---|
| `kaldrun-client-common` | Lógica del HUD, menús, emotes y configuración, sin Minecraft | No |
| `kaldrun-fabric-shared/src/main` | Unión con Minecraft común a todas las versiones | Sólo si la versión cambió lo que usa |
| `kaldrun-fabric-shared/src/classic` | Dibujo, teclado, modelos y mixins hasta 1.21.1. Se activa con `extra["classic"] = true` | No |
| `kaldrun-fabric-shared/src/pre26` | Dibujo del HUD y acceso al juego hasta 1.21.11. Se activa solo con el plugin `loom-remap` | No |
| `kaldrun-fabric-<versión>` | Lo propio de la versión: unas 100 líneas hasta 1.21.1, 400 en 1.21.11 y 600 en 26.3 | Sí, uno por versión |

1. En `gradle/libs.versions.toml`, añade la versión de Minecraft y la de Fabric API que le corresponde.
2. Copia el módulo de la versión más parecida (`kaldrun-fabric-1.21.11` a partir de 1.21.2, `kaldrun-fabric-26.3` en la rama 26) con el nombre nuevo, cambia su `build.gradle.kts` e inclúyelo en `settings.gradle.kts` y en
   `clientProjects`, de `kaldrun-launcher/build.gradle.kts`.
3. Compila con `.\scripts\build.ps1 :kaldrun-fabric-<versión>:build`. Cada error señala algo que Minecraft cambió. Lo que sea
   distinto entre versiones se mueve de `kaldrun-fabric-shared` a `VersionCompat`; no se copia el módulo entero.
4. Revisa los mixins: si cambió el método que modifican, fallan al abrir el juego y no al compilar.
5. Registra la versión en `ClientMod.VERSIONS` y `ClientMod.COMPILED`, con el SHA-256 de Fabric API que publica su Maven.
6. Pruébala: `.\scripts\build.ps1 :kaldrun-launcher:gameCheck --args="run <versión>"` la abre y `--args="shots <versión>"` hace
   capturas del HUD, los menús, los cosméticos, los emotes y la respuesta al ratón y al teclado.
7. Actualiza el manual, `docs/PLAN.md` y `CHANGELOG.md`.

Cuanto más lejos de una versión ya hecha, más trabajo. Las 26.x no están ofuscadas y usan el plugin `loom`; las
anteriores, `loom-remap`. 1.8.9 no tiene
Fabric oficial: necesita otro cargador y su propia unión con el juego.
