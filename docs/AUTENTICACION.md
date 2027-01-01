# Cuentas y botón Jugar

Para jugar hace falta una cuenta con licencia de Minecraft: Java Edition. Todo lo demás funciona sin cuenta: versiones, perfiles, Hub,
optimizaciones, shaders, texturas, Skin Studio y cosméticos.

## Cómo se entra

1. En **Inicio**, pulsa **Conectar cuenta**. Se abre una ventana con la página de Microsoft; su título dice en qué web estás.
2. Entra con la cuenta con la que compraste Minecraft.
3. La ventana se cierra sola, aparece tu nombre y se activan **Jugar** y **Reparar**.

Si el equipo no tiene Edge WebView2, que Windows 11 ya trae, se abre el navegador con un código puesto.

Sólo hace falta la primera vez: **AZKERON recuerda la cuenta** hasta que pulses **Cerrar sesión**. La contraseña se escribe en la página de
Microsoft; AZKERON no la lee ni la guarda.

## Cómo se recuerda

- En `config\account.dat` se guardan el nombre de jugador y un token de renovación, cifrados por Windows (DPAPI) para tu usuario. El archivo
  no sirve en otro equipo ni con otro usuario. Un programa malicioso que se ejecute con tu usuario sí podría descifrarlo.
- Al abrir AZKERON no se conecta a nada. Al pulsar **Jugar** o **Reparar** se renueva la sesión si hace falta y se vuelve a comprobar la licencia.
- Si no hay Internet, **Jugar** abre el juego sin conexión, para un solo jugador. Sólo con la cuenta recordada, que existe porque antes se
  comprobó su licencia, y con versiones ya descargadas. Si Microsoft o Minecraft rechazan la cuenta, no se juega.
- Sin Internet la cuenta no se olvida. Si Microsoft rechaza el token, por ejemplo tras cambiar la contraseña o pasar mucho tiempo sin
  jugar, se olvida y hay que conectarla de nuevo.
- **Cerrar sesión** borra el archivo.

No se permiten cuentas inventadas ni jugar sin licencia.

## El identificador

Se usa `00000000402b5328`, el del Minecraft Launcher oficial, por decisión del responsable del proyecto. Es público, no es una contraseña, y es
el que usa NorteStudios a través de la biblioteca `msmc`. No hace falta registro, Azure ni servidor.

Lo que implica:

- El registro es de Microsoft, no de AZKERON. Microsoft muestra «Minecraft» como programa que pide el acceso.
- Microsoft no lo ha autorizado para AZKERON y puede bloquear esta vía en cualquier momento. Conviene revisarlo antes de publicar.

Está en `account/MicrosoftAuth.java`, en `CLIENT_ID`.

## La ventana y el código

Este identificador rechaza la vuelta por `http://localhost` (comprobado el 2027-01-01). Quedan dos vías, y AZKERON tiene las dos:

- **Ventana propia**, como NorteStudios. `platform/WebView2.java` muestra el navegador de Windows en modo privado: no guarda cookies ni
  historial. AZKERON sólo mira la dirección de cada página, para saber cuándo ha terminado.
- **Código en el navegador**, si la ventana no se puede abrir.

| Paso | Dirección |
|---|---|
| Entrar, o pedir el código y esperar | `login.live.com` |
| Xbox Live y XSTS | `user.auth.xboxlive.com`, `xsts.auth.xboxlive.com` |
| Sesión, licencia y perfil | `api.minecraftservices.com` |

El resto de la cadena es la de `msmc` 5.0.5, portada a Java. A diferencia de `msmc`, no se inventa un perfil si falta el nombre de jugador y no
se escriben códigos ni tokens en los registros.
