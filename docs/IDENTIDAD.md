# Identidad y sistema de diseño

AZKERON se ve sobrio: blanco o negro, mucho espacio vacío y un solo color de acento. Lo espacial se limita al
isotipo y a la escena de Inicio; las demás pantallas no llevan fondos.

## Isotipo

Una A de punta afilada y sin travesaño; en su hueco hay una estrella de cuatro puntas. Es la primera de las cuatro
variantes de `branding/ideas/Logo.jpeg`, redibujada como vector. Se dibuja por código en `Logo.java`, sobre una retícula de 32 × 32.

- La letra usa el color del texto y la estrella, el de acento.
- Como icono de ventana va en blanco sobre una placa `#7665D8`.
- Deja alrededor un margen de al menos el ancho de la estrella. No lo gires, deformes ni le pongas sombra.

## Color

Los valores están sólo en [light-theme.css](../kaldrun-launcher/src/main/resources/kaldrun/launcher/ui/light-theme.css)
y [dark-theme.css](../kaldrun-launcher/src/main/resources/kaldrun/launcher/ui/dark-theme.css). `launcher.css`
define las formas y no puede contener colores; una prueba lo comprueba.

| Token | Uso |
|---|---|
| `-k-bg`, `-k-bg-alt`, `-k-surface` | Fondo, zonas laterales y controles |
| `-k-hover`, `-k-track`, `-k-thumb` | Cursor encima; carril y opción elegida de los selectores |
| `-k-text`, `-k-muted` | Texto principal y secundario |
| `-k-border`, `-k-control-border` | Líneas separadoras y borde de controles |
| `-k-accent`, `-k-accent-hover`, `-k-accent-soft`, `-k-on-accent` | Acción principal, selección y texto sobre el acento |
| `-k-danger`, `-k-warning` | Acciones que borran datos y avisos |

Parten de la paleta de la especificación. Se ajustaron los que no llegaban al contraste WCAG AA (4,5 en texto y
3 en bordes de controles), que `ThemeContrastTest` exige en ambos temas.

El acento se reserva para la acción principal, la selección actual y la marca.

## Tipografía

| Familia | Uso |
|---|---|
| Inter | Interfaz, 14 px; 12 px en notas |
| Inter SemiBold | Nombres, secciones y acción principal |
| Inter Display SemiBold | Títulos, 24 px; versión en Inicio, 96 px |
| JetBrains Mono | Rutas, fechas, versiones y registros |

Se incluyen en la aplicación: no se descarga nada.

## Espacio, formas e iconos

- Espaciados de 4, 8, 16, 24 y 40 px. Radio de 6 px en controles.
- Las secciones se separan con líneas finas, no con tarjetas ni sombras.
- Iconos propios en `Icon.java`: retícula de 20 × 20 y trazo redondeado de 1,5. Sin emojis.

## Movimiento

Sólo dos transiciones: 120 ms al cambiar de pantalla y 160 ms al cambiar de tema. Se desactivan si Windows tiene
desactivados los efectos de animación.

## Dentro del juego

El menú de Minecraft usa los mismos colores, letras e iconos, siempre en oscuro. Sus texturas están en
`assets/kaldrun/textures/gui` y las dibuja `branding/game-textures/GenerateGameTextures.java`. Si
cambia el isotipo hay que volver a ejecutarlo, y también `.\scripts\build.ps1 :kaldrun-launcher:appIcon` para el icono de Windows.

## Nombre

Se escribe siempre **AZKERON**, en mayúsculas y sin «Client». `kaldrun` es sólo el nombre interno del código.

## Imágenes de Inicio

Los originales están en `branding/ideas`. El responsable del proyecto los generó con IA. `branding/launcher-images/PrepareImages.java` los recorta, los reduce y
funde sus bordes con el fondo. Argumentos: la carpeta de originales y la de recursos de la interfaz.

La escena es oscura en los dos temas. Las tarjetas BedWars, SkyWars y Practice eligen el HUD del perfil.

`branding/render_planet.py` genera el planeta de Blender que se usó hasta la 0.3.0.
