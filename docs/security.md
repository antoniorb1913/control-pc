# Seguridad

Documento de seguridad de **Control PC** (PC) y **MonitorPro** (Android). Última revisión: 2026-12-23 (T40).

## 1. Alcance y postura

El sistema se usa en una red local doméstica, pero se trata como si la red fuera hostil. Un dispositivo de
la misma red no debe poder leer archivos del PC, borrarlos, ejecutar comandos ni usar los sensores sin
autorización. La API que atiende la red no corre con permisos de administrador.

Quedan fuera del modelo de amenazas:

- un atacante con control del sistema operativo Windows o de la cuenta del usuario del PC;
- un administrador local que pueda leer el perfil del usuario, el certificado o la base de datos;
- un Android comprometido o con permisos de root mientras el móvil esté emparejado;
- ataques físicos al PC, al móvil o a la red (por ejemplo, acceso físico a la pantalla de emparejamiento);
- disponibilidad del PC cuando está apagado, suspendido o sin sesión iniciada.

## 2. Activos e impactos

| Activo | Impacto si se compromete |
|---|---|
| Archivos del PC bajo raíces autorizadas | Lectura, modificación, borrado o exfiltración en la LAN. |
| Capacidad de limpiar archivos | Eliminación permanente no deseada de Descargas, temporales o papelera. |
| Credenciales de dispositivos emparejados | Suplantación de un móvil mientras el token siga vigente. |
| Emparejamiento y certificado local | Conexión a un agente falso o incorporación de un dispositivo ajeno. |
| Telemetría e historial | Divulgación de datos del equipo y de los sensores. |
| Disponibilidad del agente y de los sensores | Pérdida de monitorización, alertas o gestión de archivos. |

No se recopilan datos de uso, analítica ni telemetría hacia Internet. No hay nube, relay ni VPN.

## 3. Modelo de adversario y supuestos

- **Atacante en la LAN:** puede descubrir servicios mDNS, conocer el puerto y enviar peticiones a la API.
  No conoce los tokens y no debería poder obtenerlos mediante fuerza bruta razonable.
- **Atacante con acceso a la pantalla de emparejamiento:** puede intentar adivinar el código de una sesión
  activa. La sesión caduca a los 120 segundos, admite como máximo 5 intentos y solo puede iniciarse desde la
  interfaz del PC.
- **Móvil emparejado perdido o robado:** conserva los permisos concedidos hasta que se revoque desde el PC.
  La revocación invalida el dispositivo y cierra sus conexiones WebSocket activas.
- **Interceptación pasiva o activa en la red:** no debe revelar el token ni los datos. La app fija la huella
  del certificado mediante el QR y no confía en certificados de una CA pública ni en la identidad de la red.

## 4. Fronteras de confianza

| Frontera | Entrada | Control principal |
|---|---|---|
| LAN → API del agente | HTTPS, REST, WebSocket | Interfaz privada, firewall, TLS y token Bearer. |
| QR → app Android | Dirección, puerto, huella del certificado, sesión y código | Huella fijada y caducidad de la sesión de emparejamiento. |
| App Android → Keystore | Token de dispositivo | Cifrado AES/GCM en Android Keystore; no se guarda en claro. |
| Agente → SensorService | Named pipe local | ACL local, comprobación de sesión activa y protocolo versionado; el agente no gana privilegios. |
| Agente → CleanupHelper | Named pipe local | ACL local, comprobación de sesión activa, operaciones fijas y sin rutas arbitrarias. |
| API → archivos del PC | Operaciones sobre raíces autorizadas | Canonicalización, bloqueo de escapes y límites. |
| PC → Android | Telemetría, historial y errores | Respuestas concretas y sin secretos ni trazas internas. |

## 5. Controles

### 5.1. Red

- El agente solo escucha en una IPv4 privada de una interfaz Ethernet o Wi-Fi con gateway y perfil privado o
  de dominio. No expone la API si la red es pública, si el firewall no está activo o si no puede comprobar el
  perfil.
- El puerto predeterminado es 54444. El instalador de Windows (T18) crea reglas de entrada limitadas al
  perfil privado, a `LocalSubnet` y al ejecutable del agente para TCP 54444 y UDP 5353.
- mDNS publica `_controlpc._tcp` y el puerto; no se usa para autenticar. La app obtiene la huella del
  certificado del QR, no de mDNS.
- Para actualizar la dirección de un emparejamiento (T30), mDNS solo aporta un candidato: la app exige TLS con
  la huella fijada y que `GET /api/v1/me` acepte el token antes de sustituir host y puerto.
- No se permite tráfico saliente a Internet, UPnP, NAT-PMP, *port forwarding*, relay ni VPN.

### 5.2. Emparejamiento

- El QR se genera desde la interfaz del agente. Solo existe una sesión de emparejamiento activa; cada QR
  contiene un identificador y un código temporales de 16 bytes aleatorios cada uno, con 120 segundos de
  vigencia.
- El código se guarda en el PC como hash y se compara en tiempo constante. La sesión permite cinco intentos;
  al agotarlos se elimina.
- Una petición a `/api/v1/pairing/complete` solo es válida mientras la sesión siga activa. Es la única ruta
  pública de la API.
- Cada dispositivo recibe un identificador y un token de 32 bytes criptográficamente aleatorios. El PC solo
  guarda el hash SHA-256 del token; el token en claro solo existe en el móvil, cifrado con una clave
  AES-256/GCM de Android Keystore. Las peticiones autenticadas usan `Authorization: Bearer <token>`, con
  longitud y alfabeto Base64URL comprobados.
- El nombre del dispositivo se normaliza, se limita a 80 caracteres y se valida. Los permisos independientes
  son `monitor`, `files` y `cleanup`; cada ruta comprueba el permiso que necesita.
- La revocación se audita, invalida el token y cierra las conexiones WebSocket activas.

### 5.3. Transporte y API

- Kestrel usa TLS 1.2 o TLS 1.3 con el certificado local generado por el agente. La app Android comprueba la
  huella SHA-256 del certificado y rechaza conexiones con otra huella. El tráfico en claro está desactivado
  en Android (`usesCleartextTraffic="false"`).
- La clave privada del certificado se guarda cifrada con DPAPI en el perfil del usuario; el certificado en
  claro no se escribe en el repositorio.
- Todas las rutas salvo el emparejamiento exigen token. La API solo maneja rutas relativas a raíces
  autorizadas o identificadores de raíz; nunca rutas arbitrarias del PC. No existe ejecución de comandos,
  scripts ni binarios arbitrarios desde la API.
- Límites de entrada: cuerpo HTTP general de 1 MiB; bloques de subida de 4 MiB; tamaño máximo de subida
  predeterminado de 50 GiB; mensajes de cliente WebSocket de 64 KiB; petición de limpieza de 1 KiB y respuesta
  de 4 KiB en su pipe; petición de sensores de 4 KiB y respuesta de 2 MiB.
- Las consultas de historial limitan la resolución, el número de puntos, el número de series y la longitud
  de sus identificadores. Las respuestas de error son códigos y mensajes controlados, sin trazas internas.
- Las respuestas del agente incluyen `Cache-Control: no-store`, `X-Content-Type-Options: nosniff` y
  `Referrer-Policy: no-referrer`.

### 5.4. Archivos

- Las raíces autorizadas solo se añaden o quitan desde la interfaz del PC y la operación queda auditada.
- Cada petición se resuelve contra una raíz autorizada con normalización de rutas. Se rechazan `..`,
  segmentos vacíos, rutas absolutas, rutas reparseadas, enlaces simbólicos y *junctions* que puedan salir de
  la raíz. Los segmentos pueden tener hasta 255 caracteres y la ruta relativa hasta 1024.
- Las subidas se escriben en un temporal, se envían por bloques con `Content-Range` y se verifica su SHA-256
  antes de publicar el archivo en el destino. Los conflictos de nombre exigen sobrescritura explícita.
- Las descargas usan `Range`, validan el tamaño y no comparten el archivo con otras aplicaciones desde la
  pantalla de Transferencias. Los temporales de descarga se eliminan al fallar o cancelarse.
- El borrado desde el explorador pide confirmación y mueve a la papelera de Windows. El historial por
  dispositivo no guarda el contenido de los archivos ni lo muestra a otros dispositivos.
- Los eventos `file_root_added`, `file_root_removed`, `file_uploaded`, `file_downloaded` y `file_deleted` se
  registran en la auditoría.

### 5.5. Limpieza

- Las categorías son fijas: papelera de reciclaje, Descargas, temporales del usuario y temporales de Windows.
  El agente no acepta rutas ni comandos arbitrarios.
- La vista previa crea un token de confirmación asociado al dispositivo, de un solo uso y con cinco minutos
  de vigencia. Se mantienen como máximo 64 vistas previas en memoria; las caducadas o antiguas se eliminan.
- La confirmación se exige expresamente en la app; el servidor guarda el token y lo consume al ejecutar. La
  limpieza omite archivos bloqueados o sin permiso, conserva las carpetas raíz, no sigue enlaces simbólicos y
  audita `cleanup_completed`.
- La limpieza de Descargas y temporales es permanente tras la confirmación. La papelera se vacía mediante su
  operación específica.
- Los temporales de Windows se delegan en `ControlPc.CleanupHelper`, que exige ejecutarse como administrador,
  no abre puertos y solo atiende un pipe local con dos operaciones fijas sobre `%SystemRoot%\Temp`. El pipe
  concede acceso a la cuenta que ejecuta el servicio y al grupo interactivo local; además, el servidor
  comprueba que el cliente pertenece a la sesión de consola activa antes de leer la petición y cierra la
  conexión si no es así. No se le envían rutas desde el agente.
- El ayudante se instala como servicio de Windows (T18) con arranque automático; en desarrollo también
  puede arrancarse a mano. Si no está en marcha, la categoría de Windows Temp aparece no disponible.

### 5.6. Servicio de sensores

- `ControlPc.SensorService` es un proceso elevado, sin red y sin acceso a los archivos del usuario. Lee
  LibreHardwareMonitor y PawnIO y publica catálogo y lecturas por el pipe `ControlPc.SensorService.v1`.
- El pipe tiene ACL para la cuenta del servicio y el grupo interactivo, con protocolo y tamaños de trama
  limitados. Además, cada conexión se comprueba contra la sesión de consola activa antes de leer la petición;
  las conexiones de otras sesiones se cierran. El agente normal no obtiene privilegios adicionales al
  consultarlo.
- La ausencia de PawnIO o de permisos de administrador se refleja como una limitación visible; no se
  inventan lecturas.
- Desde T34, el instalador concede a los usuarios interactivos un permiso de solo inicio (`RP`) sobre los dos
  servicios de Control PC. El agente lo usa para iniciarlos si están parados al abrirse; no obtiene permisos
  para detenerlos, reconfigurarlos ni cambiar su binario, y sigue ejecutándose sin elevación.

### 5.7. Secretos y datos en reposo

- **PC:** la clave privada del certificado TLS se cifra con DPAPI en el perfil del usuario. La base SQLite no
  contiene tokens en claro, solo hashes SHA-256, y queda bajo la carpeta de datos del usuario.
- **Android:** el token de sesión se cifra con AES-256/GCM y una clave no exportable de Android Keystore. Las
  copias de seguridad y la transferencia de datos de la app están excluidas
  (`allowBackup="false"` y reglas de extracción). La app no declara almacenamiento externo para sus bases ni
  usa tráfico en claro.
- **Firma de Android:** el keystore de release se guarda fuera del repositorio y se referencia desde un
  `keystore.properties` local ignorado por Git. Las contraseñas no se escriben en el repositorio ni en logs.
  El keystore y sus credenciales deben conservarse en una copia segura; la CI no los recibe.
- **Repositorio:** `.gitignore` excluye certificados, claves, `.env`, bases de datos, logs, APK/AAB y
  configuración local. Los repositorios son públicos; no se incluyen secretos, rutas personales, IP privadas
  ni capturas con datos reales.

### 5.8. Registro, auditoría y privacidad

- El agente registra eventos en `audit_log` con fecha, tipo, dispositivo y detalle acotado. Se auditan
  emparejamientos, revocaciones, raíces, transferencias, borrados y limpieza.
- Los logs no deben incluir tokens, contraseñas, contenido de archivos ni secretos. No hay telemetría,
  analítica ni servicios de terceros; los datos no salen de la red local.
- La app Android pide solo los permisos que usa: `INTERNET`, `CAMERA` (solo para el QR, opcional),
  `ACCESS_LOCAL_NETWORK` en Android 17, `POST_NOTIFICATIONS`, los servicios en primer plano para el modo
  vigilancia (`specialUse`) y las transferencias activas (`dataSync`), `RECEIVE_BOOT_COMPLETED` para relanzar
  la vigilancia tras un reinicio si estaba activada y `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` solo para mostrar
  el diálogo de exención cuando el usuario lo pide. El receptor de arranque está exportado porque el broadcast
  lo envía el sistema y solo actúa con la vigilancia previamente activada; ninguno de los dos servicios está
  exportado.

### 5.9. Cadena de suministro y CI

- Las versiones directas de .NET se fijan en `Directory.Packages.props` y las de Android en
  `gradle/libs.versions.toml`. Las transitivas se fijan en los `packages.lock.json` de cada proyecto .NET y en
  `src/android/app/gradle.lockfile`; la CI restaura .NET con `--locked-mode`. Las dependencias con licencia
  MPL, MIT, Apache, BSD y EPL se relacionan en [docs/api-emparejamiento.md](api-emparejamiento.md) y en
  [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).
- La CI de GitHub Actions usa `permissions: contents: read` y amplía permisos solo en los trabajos que los
  necesitan; no utiliza secretos propios para compilar y ejecuta formato, compilación y pruebas de PC y Android.
  Las acciones de GitHub se fijan a un SHA de commit. Dependabot vigila Actions, NuGet y Gradle; CodeQL
  analiza C# en cada push a `main`, en las PR y semanalmente. El análisis de Kotlin está desactivado
  temporalmente porque CodeQL 2.27.7 no soporta Kotlin 2.5.0; Android se cubre con ktlint, detekt y Android
  Lint. La revisión de dependencias bloquea vulnerabilidades altas en las PR y requiere Dependency graph
  activado; las alertas y actualizaciones de seguridad de Dependabot se habilitan también en los ajustes del
  repositorio, no en un archivo. Las pruebas de hardware y del instalador son manuales.
- El APK de desarrollo se instala con `adb`. El APK de release se firma en local con la clave descrita en
  [android-app.md](android-app.md); la CI no tiene la clave ni firma releases. El instalador de Windows sigue sin
  firma de código y debe resolverse antes de distribuir binarios.

## 6. Límites y valores comprobados

| Control | Valor |
|---|---|
| Vigencia del código de emparejamiento | 120 s |
| Intentos por sesión de emparejamiento | 5 |
| Sesiones de emparejamiento activas | 1 |
| Token de dispositivo | 32 bytes aleatorios; hash SHA-256 en el PC; AES-256/GCM en Android Keystore |
| Certificado TLS | TLS 1.2 o 1.3; huella SHA-256 fijada por la app |
| Cuerpo HTTP general | 1 MiB |
| Bloque de subida | 4 MiB |
| Subida máxima predeterminada | 50 GiB |
| Mensaje de cliente WebSocket | 64 KiB |
| Petición/respuesta del pipe de sensores | 4 KiB / 2 MiB |
| Petición/respuesta del pipe del ayudante | 1 KiB / 4 KiB |
| Confirmación de limpieza | 5 minutos, un solo uso, por dispositivo; máximo 64 vistas previas |
| Historial | retención 1–365 días (7 por defecto); hasta 16 series, 1440 puntos y resolución de 86 400 s |

## 7. Revisión de T19

Estado de la revisión final:

- Se han comprobado los controles de autenticación, permisos por ruta, límites de entrada, almacenamiento de
  tokens, ACL de pipes y validación de rutas de archivo.
- La búsqueda inicial no encontró `TODO`/`FIXME` de seguridad ni secretos evidentes en el repositorio.
- La revisión estática no encontró ejecución de procesos en la API, SQL dinámico con datos externos,
  validación TLS desactivada ni bloqueos síncronos en código de producción.
- Se añadieron los lockfiles de NuGet y Gradle y se verificó que los checks Android de CI pasan usándolos.
- No se añadieron límites de tasa generales a las peticiones autenticadas: el modelo es de dos dispositivos
  propios con tokens de alta entropía y la ruta pública de emparejamiento ya tiene caducidad y cinco intentos.
- Los avisos de terceros están en [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).
- El instalador de T18 se validó manualmente en el PC real y se fusionó en `main` (PR #23). Los checks
  finales del 2026-12-22 se repitieron sobre el estado fusionado: formato, compilación sin avisos y 264
  pruebas .NET; `ktlint`, `detekt`, `lintDebug`, 224 pruebas JVM y generación de los APK de Android.
- No se identificaron vulnerabilidades críticas ni altas en la revisión estática y de controles. No es una
  auditoría de seguridad externa.

## 8. Riesgos residuales y limitaciones

- La API solo escucha mientras el agente está abierto con la sesión del usuario; el PC apagado o bloqueado
  no ofrece servicio. Es una limitación funcional y de disponibilidad, no un control de acceso.
- Cualquier usuario interactivo local puede iniciar los servicios de Control PC, porque el instalador le concede
  ese permiso para que el agente los levante al abrirse. No puede detenerlos, reconfigurarlos ni obtener
  privilegios adicionales; se acepta porque el PC es de un único usuario y los servicios se iniciarían igualmente
  al arrancar Windows.
- Los pipes de los servicios aceptan solo clientes de la sesión de consola activa. El agente debe ejecutarse en
  esa sesión; si se abre en otra sesión interactiva o remota, el servicio de sensores y la limpieza de Windows
  Temp no estarán disponibles. Los procesos de la propia sesión activa comparten la frontera de confianza del
  usuario.
- Un dispositivo emparejado conserva sus permisos hasta que se revoque. Si el móvil se pierde, hay que
  revocarlo desde el PC.
- La seguridad depende de la integridad del sistema operativo, del navegador de archivos del PC y del
  Android del usuario. Un PC o un móvil comprometido queda fuera del alcance.
- La red doméstica no es de confianza: se usan TLS con fijado, tokens de alta entropía y límites de
  emparejamiento, pero no se puede impedir un ataque de denegación de servicio desde la misma LAN.
- No hay limitación de tasa general por IP o por dispositivo en las peticiones autenticadas. Se acepta como
  riesgo residual del uso previsto (dos móviles propios, red doméstica); toda petición sigue limitada en
  tamaño y permisos.
- La base SQLite del PC y los datos no secretos del móvil no están cifrados con una clave adicional; están
  protegidos por las cuentas y el sandbox de cada sistema. Los secretos sí tienen protección específica
  (DPAPI y Keystore).
- El instalador de Windows no está firmado; SmartScreen puede mostrar un aviso al ejecutarlo. La firma de
  código queda fuera de esta revisión interna.
- El APK de release se firma con una clave local; si se pierde esa clave o sus credenciales, hay que
  desinstalar antes de instalar una build con otra firma. El instalador de Windows sigue sin firma de código.
- La licencia del proyecto es privada; los avisos de las dependencias de terceros deben conservarse y
  publicarse con los binarios que las incluyan.

## 9. Verificación

Las pruebas automáticas y manuales cubren, entre otros:

- emparejamiento con caducidad, intentos agotados, nombre inválido y revocación;
- autenticación, permisos por ruta y cierre de sesiones WebSocket;
- límites de tamaño de cuerpo, bloques, WebSocket, historial y limpieza;
- normalización de rutas, bloqueo de escapes, subida con SHA-256 y borrado a papelera;
- token de limpieza de un solo uso, caducidad y omisión de elementos bloqueados;
- pipes de sensores y del ayudante, incluidas las operaciones permitidas y el rechazo de clientes fuera de la
  sesión de consola activa;
- instalador y desinstalación de Windows (T18), validados manualmente el 22 de diciembre de 2026.

El detalle de comandos, recuentos y validaciones está en [docs/entorno.md](entorno.md) y
[docs/android-app.md](android-app.md). La arquitectura y la separación de procesos están en
[docs/architecture.md](architecture.md) y [docs/adr/0001-arquitectura-y-stack.md](adr/0001-arquitectura-y-stack.md),
[docs/adr/0002-seguridad-y-red-local.md](adr/0002-seguridad-y-red-local.md).
