# Plan, riesgos y estado

| Fase | Contenido | Estado |
|---|---|---|
| 1. Fundación | Entorno, arquitectura, Gradle, Fabric, documentación, identidad provisional | Hecha |
| 2. Identidad y launcher | Sistema de diseño, temas, interfaz, perfiles, instalación y ejecución | Hecha |
| 3. Autenticación y versiones | Gestión de versiones e inicio de sesión | Hecha; inicio de sesión probado con una cuenta real |
| 4. Cliente PvP | HUD, CPS, Keystrokes, FPS, ping, Armor HUD, Crosshair Editor | Hecha en 1.21.11, 1.21.1 y 1.20.1 |
| Rendimiento y Hub | Mods de optimización, hardware, panel, Modrinth, perfiles | Hecha; mediciones parciales |
| 5. Skin Studio | Editor, vista 3D, importar y exportar, biblioteca | Hecha |
| 6. Emotes | Motor, menú radial, controles | Hecha; sólo los ve el propio jugador |
| 7. Cosméticos | Motor, armario, estelas | Hecha; sólo los ve el propio jugador |
| 8. Backend opcional | Ver los cosméticos de otros, sincronización | Pendiente: necesita alojamiento |
| 9. Instalador | EXE, actualización, desinstalador y pruebas de limpieza | Hecha; falta la firma digital |
| 10. Distribución | Nombre, firma, versión estable | Pendiente |

El menú del launcher sólo muestra secciones que funcionan. La lista de servidores aún no existe.

## Riesgos

| Riesgo | Efecto | Qué hacer |
|---|---|---|
| El inicio de sesión usa el identificador del launcher oficial | Microsoft puede bloquearlo o reclamar al publicar | Revisarlo antes de publicar ([detalles](AUTENTICACION.md)) |
| Ya existe "Astral Client", otro cliente PvP para Fabric | Confusión o reclamación al publicar | Consulta profesional u otro nombre ([detalles](NOMBRES.md)) |
| Cosméticos o funciones de pago en un mod | Posible incumplimiento de la EULA | Todo gratis; revisión jurídica previa |
| API de renderizado distinta entre versiones | Código específico por versión | Lógica en `common`, dibujo en cada versión |
| Archivos bloqueados al desinstalar | Residuos | Informe exacto y reintento, ya probado |
| EXE sin firma digital | Aviso de SmartScreen | Valorar un certificado antes de publicar |

## Versiones del mod

El launcher cubre todas las versiones, pero el mod se compila y prueba para cada una. Uso en servidores
según [bStats](https://bstats.org/) el 1 de enero de 2027: 26.3 (68.738), 1.21.11 (39.531), 26.2 (23.494),
26.4.1 (14.928), 26.1.2 (8.748), 1.21.4 (5.979), 1.8.8 (4.476), 1.21.1 (4.289) y 1.20.1 (4.059). Mide
servidores, no jugadores.

El responsable del proyecto quiere ASTRAL en todas las versiones que se pueda. Hay dos cosas distintas:

- **Optimización** (Sodium y los demás mods): ya la instala el launcher donde sus autores la publican. Sodium existe para todas las
  versiones consultadas entre 1.16.5 y 26.4.1; para 1.15.2, 1.14.4 y las que no tienen Fabric, no.
- **HUD, menú, cosméticos y emotes**: hechos en 1.21.11, 1.21.1 y 1.20.1. Se añaden versión a versión
  ([cómo](../CONTRIBUTING.md#añadir-una-versión-de-minecraft)).

Orden propuesto para lo segundo:

1. **Rama 26** (26.3, 26.2, 26.4.1 y 26.1.2): las más usadas. Requiere Java 25 y una versión más nueva de Loom.
2. **1.21.4, 1.21.8 y 1.21.10**: entre las dos ramas ya hechas, así que se aprovecha casi todo.
3. **1.16.5 a 1.20.6**: cada una cambia algo del dibujo. Conviene hacer sólo las que alguien use.
4. **1.8.9 y 1.12.2**: la primera es la clásica del PvP. Fabric no las admite oficialmente: necesitan otro cargador, otros mods de
   optimización y una parte propia del código. Son las más costosas.

## Pruebas con versiones reales

El 1 de enero de 2027, en Windows 11, con `gameCheck` (sin cuenta: el juego llega al menú, no a servidores):

| Versión | Llega al menú | ASTRAL cargado | Con todos los mods de rendimiento |
|---|---|---|---|
| 1.21.11 | Sí | Sí | Sí, también con Iris y un shader; ModernFix aún no tiene versión para ella |
| 1.21.1 | Sí | Sí | Sí, también con Iris y un shader |
| 1.20.1 | Sí | Sí | Sí, también con Iris y un shader |
| 26.3 | Sí | No aplica | Sí; ModernFix aún no tiene versión para ella |
| 1.16.5, 1.12.2 y 1.8.9 | Sí | No aplica | No probado |

- De las 105 versiones se obtuvieron los metadatos y una orden de inicio completa. **Las otras 98 no se han abierto.**
- El HUD, los menús, los cosméticos y los emotes se revisaron con capturas en un mundo local de 1.21.11, 1.21.1 y 1.20.1,
  y la respuesta al ratón y al teclado, en 1.21.11 y 1.20.1.
- El Hub se probó con el Modrinth real: búsqueda, instalación, dependencias, incompatibilidades, cancelación,
  actualización, vuelta atrás, uso sin conexión y separación de perfiles.
- El responsable del proyecto entró con su cuenta Premium y abrió el juego con **Jugar** (1.21.1) y se conectó a Hypixel.
  Sin probar: una partida sin Internet con el juego real, y el HUD a fondo en servidores.

## Monetización

No hay pagos, suscripciones ni elementos bloqueados, y todo lo incluido es gratuito. Cualquier
servicio comercial queda fuera hasta contar con revisión jurídica de la EULA y las
[Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines).
