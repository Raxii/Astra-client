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
