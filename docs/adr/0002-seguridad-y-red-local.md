# ADR-0002 — Seguridad y red local

- **Estado:** aceptado
- **Fecha:** 2026-12-15
- **Tarea:** T01

## Contexto

La app puede leer archivos y borrarlos, aunque solo se use desde un móvil propio en la red de casa. Cualquier dispositivo de la misma red podría intentar conectarse, y un fallo en la API no debe convertirse en acceso total al PC. El proyecto se trata como si fuera público.

## Decisión

- **Red:** el agente escucha solo en una interfaz privada local; el firewall limita el acceso al perfil privado y a la subred local. Se prohíben port forwarding, UPnP, NAT-PMP, VPN, relay y peticiones salientes a Internet.
- **Autenticación:** emparejamiento solo con una pantalla abierta en el PC y un QR de un solo uso con caducidad de 2 minutos y límite de intentos. TLS 1.2 o superior con certificado local fijado por huella. Token aleatorio de 256 bits por dispositivo, guardado como hash en el PC y en Android Keystore en el móvil, con permisos separados y revocación desde el PC.
- **Privilegios:** solo SensorService se eleva. DesktopAgent, la API, los archivos y la limpieza corren con el usuario normal. La API no puede ejecutar comandos ni usar el servicio de sensores para saltarse permisos.
- **Archivos:** raíces autorizadas configuradas en el PC; canonicalización y bloqueo de escapes por `..`, enlaces simbólicos o junctions; subidas a archivo temporal con verificación SHA-256; borrado del explorador a la papelera.
- **Limpieza:** solo módulos y categorías predefinidas, con vista previa, umbral de antigüedad, omisión de archivos bloqueados, confirmación explícita y auditoría. Vaciar la papelera exige confirmación clara. En el MVP no se tocan archivos del sistema que requieran administrador.
- **Secretos:** DPAPI en Windows y Android Keystore en el móvil. Nada de secretos en logs, URLs, errores o Git. Sin telemetría ni servicios de terceros.

## Alternativas consideradas

- **Contraseña compartida:** fácil de implementar, pero no permite revocar por dispositivo, separar permisos ni evitar fuerza bruta. Se descarta.
- **Aceptar cualquier dispositivo de la LAN:** los dispositivos de la red no son de fiar por defecto. Se descarta.
- **Servicio elevado con red y borrado:** un fallo en la API daría privilegios de administrador. Se descarta.
- **Acceso por Internet con VPN o relay:** añade infraestructura y riesgo sin necesidad para este uso. Queda fuera de alcance.
- **Borrado directo en la limpieza de archivos de usuario:** demasiado arriesgado. Los archivos de usuario se envían a la papelera; solo los temporales de módulos definidos se eliminan de forma permanente tras confirmar.

## Consecuencias

- El usuario debe abrir la app de escritorio para emparejar un móvil o añadir una raíz permitida.
- El móvil debe estar en la misma red local que el PC.
- Si cambia el certificado local, hay que volver a emparejar.
- Las funciones de archivos y limpieza no existen con la sesión cerrada; la monitorización tampoco.
- Toda funcionalidad futura que necesite salir de la LAN o elevar el agente deberá pasar por una revisión de seguridad y una actualización de este ADR.
