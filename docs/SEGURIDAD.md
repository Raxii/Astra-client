# Seguridad y privacidad

## Cuentas

- La contraseña se escribe en la página de Microsoft, en una ventana privada de Edge WebView2 o en el navegador. AZKERON no la lee ni la guarda. Nunca se escriben
  tokens en los registros.
- Para recordar la cuenta se guarda un token de renovación cifrado por Windows para el usuario actual. **Cerrar sesión** lo borra.
- El identificador de la aplicación es el del launcher oficial, que no pertenece a AZKERON.
- Sin una licencia comprobada no se puede jugar. Sin Internet se admite la cuenta recordada, cuya licencia ya se comprobó en ese equipo. No hay cuentas ni identificadores inventados.

Detalles en [AUTENTICACION.md](AUTENTICACION.md).

## Descargas

- Sólo HTTPS y sólo desde Mojang, Fabric, Adoptium (que aloja Java en GitHub) y Modrinth.
- Los archivos se comprueban con su tamaño y su hash antes de usarse. Si no coinciden, se rechazan.
- Los nombres que llegan de fuera no pueden salir de la carpeta del perfil, tampoco dentro de un modpack.
- Instalar un mod no lo ejecuta, pero **un mod es un programa**: al abrir el juego puede hacer lo mismo que cualquier
  aplicación. Comprobar el hash confirma que es el archivo de Modrinth, no que sea inofensivo.

## Archivos del equipo

- Todo está en `%LOCALAPPDATA%\AZKERON`. El borrado sólo actúa en una carpeta con la marca del programa, no sigue enlaces y
  comprueba el resultado. Hay más en [ARQUITECTURA.md](ARQUITECTURA.md#carpeta-de-datos).
- No hay servicios, tareas programadas ni procesos en segundo plano, y no se cambia la configuración de Windows.

## Datos personales

No hay estadísticas, publicidad ni servidor propio. Las skins que diseñas no salen del equipo. Con una cuenta conectada, la pantalla
Skins pide a Mojang la skin pública del jugador.
Modrinth recibe las búsquedas del Hub y la dirección IP, como cualquier página web.

## Pendiente antes de publicar

- Firmar el instalador.
- Una revisión de seguridad externa.
- Una dirección para recibir avisos de vulnerabilidades.
