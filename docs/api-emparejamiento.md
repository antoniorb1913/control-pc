# API local y emparejamiento

Estado: base de la API local, TLS, emparejamiento y tokens implementada en T05; la pantalla WPF con el QR, la lista de dispositivos, la revocación desde la interfaz y la configuración de red se añadió en T06; la telemetría WebSocket con Protobuf se añadió en T07 y el historial REST en T10. La base de la app Android con escáner QR, certificado fijado y Keystore está implementada en T08 y validada en un móvil real con Android 15; la ruta del permiso de red local de Android 17 queda pendiente de probar en un dispositivo con esa versión. La API de archivos del PC se añadió en T14 y está validada manualmente. El contrato de telemetría está en [protocol.md](protocol.md), el del historial en [historial-pc.md](historial-pc.md), el de archivos en [archivos-pc.md](archivos-pc.md), el uso de la ventana en [app-escritorio.md](app-escritorio.md) y el cliente Android en [android-app.md](android-app.md).

## Alcance

El agente de escritorio abre una API HTTPS en la red local:

- puerto TCP `54444`;
- TLS 1.2 o superior;
- base `/api/v1`;
- JSON en camelCase;
- una única interfaz IPv4 de una red privada local;
- todas las rutas salvo el emparejamiento exigen un token de dispositivo;
- los tokens se guardan en SQLite solo como hash.

El emparejamiento lo inicia la interfaz local del PC, nunca la red. La API no tiene una ruta para crear una sesión de emparejamiento. La sesión vive solo en memoria mientras existe la pantalla que muestra el QR.

## Frontera de red y firewall

Al arrancar y cada cinco segundos, el agente evalúa la red y busca una interfaz que cumpla todo esto:

1. Está activa y es de tipo Ethernet, Gigabit Ethernet o Wi-Fi.
2. Tiene una dirección IPv4 privada (`10.0.0.0/8`, `172.16.0.0/12` o `192.168.0.0/16`).
3. Tiene una puerta de enlace IPv4 no nula.
4. Windows clasifica su perfil como privado o de dominio; un perfil público no se usa.
5. El servicio de firewall de Windows está en marcha y el firewall está habilitado para ese perfil.

Si se cumple, Kestrel escucha solo en esa dirección, no en `0.0.0.0` ni en IPv6. Si no se cumple, no se abre el puerto, no se publica mDNS y el agente guarda el motivo en el estado para que la interfaz lo muestre. El agente sigue abierto para que la pantalla de escritorio pueda explicar el problema.

La vigilancia en caliente forma parte de T06. Si la red cambia, el agente detiene o reinicia la API y mDNS automáticamente, cancela la sesión de emparejamiento activa y actualiza el aviso visible. Si la sonda de red falla, se falla cerrado: la API y mDNS se detienen hasta que vuelva a responder.

La regla de firewall que limita el acceso al perfil privado y a la subred local la crea el instalador de T18, junto con la de mDNS. T05 comprueba que el firewall esté habilitado, pero no añade reglas. El instalador crea reglas de entrada para TCP 54444 y UDP 5353 limitadas a `LocalSubnet` y al ejecutable del agente, y las retira al desinstalar.

## Certificado TLS

- Se genera en el primer arranque y se guarda en `%LOCALAPPDATA%\ControlPc\Agent\agent-tls.pfx.dpapi`.
- Es un certificado autofirmado RSA de 3072 bits, con SAN para `localhost`, loopback y las direcciones locales del momento de crearlo.
- El PFX está cifrado con DPAPI en el ámbito del usuario de Windows. Kestrel lo carga en el almacén de claves del usuario.
- La identidad del servidor se publica como la huella SHA-256 del certificado en minúsculas, dentro del QR. El móvil debe fijar esa huella; no debe confiar en una CA del sistema.
- Si se borra el archivo del certificado se crea uno nuevo al arrancar y la huella cambia: todos los móviles emparejados tendrán que volver a emparejarse.
- Si el certificado caduca, el arranque de la API falla con un mensaje explícito. La pestaña Red permite regenerarlo; al hacerlo se revocan todos los dispositivos y la huella cambia.
- Kestrel no acepta HTTP, no anuncia su cabecera de servidor y responde con `Cache-Control: no-store`, `X-Content-Type-Options: nosniff` y `Referrer-Policy: no-referrer`.

El certificado caduca a los cinco años. El código del QR y los tokens no se cifran con este certificado; se protegen con TLS y con sus propios hashes.

## Rutas

Las respuestas de las rutas REST usan `Content-Type: application/json`. La ruta de telemetría usa
WebSocket binario con Protobuf. Las rutas de esta tabla están bajo `/api/v1`.

| Método | Ruta | Autenticación | Permiso |
|---|---|---|---|
| `POST` | `/pairing/complete` | No; exige un código de emparejamiento activo | Ninguno |
| `GET` | `/health` | `Authorization: Bearer <token>` | `monitor` |
| `GET` | `/me` | `Authorization: Bearer <token>` | Ninguno; basta con que el token sea válido |
| `GET` (WebSocket) | `/telemetry` | `Authorization: Bearer <token>` | `monitor` |
| `GET` | `/history` | `Authorization: Bearer <token>` | `monitor` |
| `GET` | `/alerts/events` | `Authorization: Bearer <token>` | `monitor` |
| `GET` | `/files/roots` | `Authorization: Bearer <token>` | `files` |
| `GET` | `/files/roots/{rootId}/entries` | `Authorization: Bearer <token>` | `files` |
| `GET` | `/files/roots/{rootId}/metadata` | `Authorization: Bearer <token>` | `files` |
| `GET` | `/files/roots/{rootId}/content` | `Authorization: Bearer <token>` | `files` |
| `DELETE` | `/files/roots/{rootId}/entries` | `Authorization: Bearer <token>` | `files` |
| `POST` | `/files/uploads` | `Authorization: Bearer <token>` | `files` |
| `GET`, `PUT`, `DELETE` | `/files/uploads/{uploadId}` | `Authorization: Bearer <token>` | `files` |
| `GET` | `/files/transfers` | `Authorization: Bearer <token>` | `files` |

### Emparejamiento

Petición:

```json
{
  "pairingId": "<22 caracteres base64url>",
  "pairingCode": "<22 caracteres base64url>",
  "deviceName": "Móvil de ejemplo"
}
```

Respuesta correcta:

```json
{
  "deviceId": "<22 caracteres base64url>",
  "token": "<43 caracteres base64url>",
  "permissions": ["monitor", "files", "cleanup"]
}
```

El token en claro solo se devuelve en esta respuesta. El PC no lo guarda. El nombre del dispositivo se normaliza —se recortan los espacios y se reducen los espacios repetidos— y debe tener entre 1 y 80 caracteres visibles; se rechazan los caracteres de control, formato y sustitutos inválidos.

Una sesión sin emparejamiento activo, con el código caducado, con un `pairingId` que no coincide o con el código incorrecto devuelve el mismo `401` con código `pairing_failed`. Un nombre de dispositivo inválido devuelve `400` con código `invalid_device_name`. Una petición sin los campos obligatorios devuelve `400` con código `invalid_request`. Un fallo del almacenamiento de la sesión devuelve un error del servidor.

### Estado y dispositivo actual

`GET /api/v1/health` responde:

```json
{
  "status": "ok",
  "apiVersion": "v1"
}
```

`GET /api/v1/me` responde los datos del dispositivo dueño del token:

```json
{
  "deviceId": "<22 caracteres base64url>",
  "deviceName": "Móvil de ejemplo",
  "permissions": ["monitor", "files", "cleanup"]
}
```

La API no expone la lista de dispositivos ni la revocación por la red. La interfaz local de T06 usa `AgentRuntime.ListDevicesAsync` y `AgentRuntime.RevokeDeviceAsync`, que trabajan sobre la misma base SQLite.

### Telemetría

`GET /api/v1/telemetry` abre un WebSocket binario autenticado con el mismo token Bearer. No acepta el token
en la URL. El detalle del protocolo, los mensajes, las suscripciones, los estados y la reconexión está en
[protocol.md](protocol.md).

Resumen:

- el servidor envía `Hello` y una `Snapshot`; después, un `Delta` por cada muestreo correcto;
- la suscripción inicial incluye todos los sensores y los volúmenes lógicos; el cliente puede cambiarla con
  `Subscribe` o pedir una instantánea con `RequestSnapshot`;
- los volúmenes lógicos C:/D: incluyen espacio usado y libre y el ID del sensor de temperatura de su disco;
- si el servicio de sensores no responde se envía `Status` con disponibilidad `unavailable` y se conservan
  los últimos datos; al recuperarse se envía una `Snapshot`;
- si se revoca el dispositivo, sus conexiones WebSocket activas se cierran y su token deja de servir.

Las pruebas de API usan un origen de telemetría simulado; no necesitan hardware real ni la app Android.

### Historial

`GET /api/v1/history` devuelve agregados por minuto de una o varias series con mínimo, máximo, media y
número de muestras. Los resultados se agrupan por resolución y se limitan en el servidor. El detalle de
parámetros, límites, series de volúmenes y errores está en [historial-pc.md](historial-pc.md).

### Errores

```json
{
  "error": "pairing_failed",
  "message": "Código de emparejamiento no válido o caducado."
}
```

Las rutas de esta versión sin token, o con un token corrupto o revocado, devuelven `401 unauthorized` con `WWW-Authenticate: Bearer`. Un token válido sin el permiso que exige la ruta devuelve `403 forbidden`. La API no usa cookies, CORS ni redirecciones.

El límite de tamaño de petición de esta base es de 1 MiB. La subida de archivos eleva el límite solo en
la petición de cada bloque, hasta `maxChunkBytes` (4 MiB por defecto); el detalle está en
[archivos-pc.md](archivos-pc.md).

## Sesión de emparejamiento y QR

La interfaz local pide una sesión e indica los permisos que recibirá el móvil:

- un solo emparejamiento activo a la vez;
- caducidad de dos minutos;
- un solo uso;
- cinco intentos como máximo;
- el código y el identificador de sesión tienen 128 bits de aleatoriedad y se codifican en base64url;
- el código no se guarda en claro; la sesión en memoria guarda su hash SHA-256;
- los intentos fallidos se cuentan por sesión; tras el quinto la sesión se invalida;
- un `pairingId` incorrecto no consume intentos de la sesión activa;
- un nombre de dispositivo inválido no consume intentos y deja el QR disponible para corregirlo;
- las sesiones no sobreviven a un reinicio del agente.

La pantalla de T06 pide primero los permisos y llama a `AgentRuntime.BeginPairingAsync` al pulsar Generar código QR. Llama a `AgentRuntime.CancelPairingAsync` al cambiar de pestaña, minimizar u ocultar la ventana, al caducar o al cancelar. El resultado incluye `Payload`, `QrPayloadJson` y `ExpiresAtUtc`. El QR que dibuja T06 contiene exactamente el JSON de `QrPayloadJson`.

Contenido del QR:

```json
{
  "v": "1",
  "api": "v1",
  "host": "<IPv4 de la interfaz privada>",
  "port": 54444,
  "fingerprint": "<huella SHA-256 del certificado>",
  "pairingId": "<identificador de la sesión>",
  "code": "<código temporal>",
  "name": "Control PC"
}
```

`host` y `port` son los datos para abrir la conexión. `fingerprint` es la huella del certificado que se fija en el móvil. `pairingId` y `code` son la sesión y su secreto. `name` es el nombre visible, tomado de `ProductInfo.DisplayName`. El QR no incluye permisos: los decide el PC al crear la sesión y se devuelven al completar el emparejamiento.

El QR se muestra en la pantalla de escritorio, no en la API. T06 lo dibuja como vector a partir de `QrPayloadJson`.

## Tokens, permisos y revocación

- Cada dispositivo recibe un token aleatorio de 256 bits (43 caracteres base64url).
- En SQLite se guarda solo el SHA-256 en hexadecimal; nunca el token en claro.
- El token viaja en `Authorization: Bearer <token>`. No se acepta por query string ni por cookie.
- Permisos separados: `monitor`, `files` y `cleanup`. El emparejamiento debe conceder al menos uno.
- `GET /health`, `/telemetry`, `/history` y `/alerts/events` exigen `monitor`. Las rutas `/files/...` exigen `files` y las rutas `/cleanup/...` exigen `cleanup`. El flujo de limpieza está en [limpieza-pc.md](limpieza-pc.md).
- La revocación marca el dispositivo como revocado. Cualquier petición posterior con su token recibe `401` y las conexiones WebSocket activas del dispositivo se cierran.
- La lista de dispositivos y la revocación son operaciones locales del PC; no se exponen por la API.
- Ni los tokens ni los códigos de emparejamiento se escriben en la auditoría ni en logs.

## SQLite y auditoría

La base está en `%LOCALAPPDATA%\ControlPc\Agent\controlpc-agent.db`, en modo WAL y con `PRAGMA user_version = 4`.

Tabla `devices`:

| Campo | Tipo | Notas |
|---|---|---|
| `id` | `TEXT` | Clave primaria; 22 caracteres base64url |
| `name` | `TEXT` | Nombre normalizado |
| `token_hash` | `TEXT` | SHA-256 hexadecimal, único |
| `permissions` | `INTEGER` | Máscara de permisos |
| `created_at_utc` | `TEXT` | ISO 8601 en UTC |
| `revoked_at_utc` | `TEXT NULL` | Fecha de revocación |

Tabla `audit_log`:

| Campo | Tipo | Notas |
|---|---|---|
| `id` | `INTEGER` | Autoincremental |
| `timestamp_utc` | `TEXT` | UTC |
| `event_type` | `TEXT` | Evento interno |
| `device_id` | `TEXT NULL` | Dispositivo relacionado, si existe |
| `detail` | `TEXT NULL` | Contexto sin secretos |

Eventos actuales: `pairing_started`, `pairing_failed`, `pairing_succeeded`, `pairing_cancelled`, `device_revoked`, `file_root_added`, `file_root_removed`, `file_downloaded`, `file_uploaded`, `file_deleted` y `cleanup_completed`. Un fallo de código solo se audita si la sesión activa se identifica; no se audita cada intento con un `pairingId` desconocido, para no llenar la base desde la red.

La versión 2 añade la tabla `history_buckets` para los agregados por minuto del historial. Su esquema, retención y API se describen en [historial-pc.md](historial-pc.md); la migración desde la versión 1 conserva `devices` y `audit_log`.

La versión 3 añade la tabla `alert_events` para las transiciones del motor de alertas: `raised` y `cleared`, con regla, sensor, comparación, umbral, valor, fecha UTC y marca de horas de silencio. Su esquema, configuración y API se describen en [alertas-pc.md](alertas-pc.md). La migración desde v1 o v2 conserva las tablas anteriores.

La versión 4 añade `file_roots` y `file_transfers` para las raíces autorizadas y el historial de
transferencias. Las rutas de archivos, la configuración de la pestaña Archivos y los límites están en
[archivos-pc.md](archivos-pc.md). La migración desde v1, v2 o v3 conserva las tablas anteriores.

Las sesiones de emparejamiento no se guardan en SQLite porque no deben sobrevivir al cierre de la pantalla ni a un reinicio. El esquema se versiona con `PRAGMA user_version`; una base de una versión más nueva hace que el agente se niegue a usarla.

## mDNS

- Tipo de servicio: `_controlpc._tcp` (dominio `.local`).
- Instancia: `Control PC <8 primeros caracteres de la huella>`.
- Nombre de host mDNS: `controlpc-<8 primeros caracteres de la huella>.local`.
- TXT: `v=1` y `api=v1`.
- Dirección: la IPv4 de la interfaz privada seleccionada.
- La publicación se filtra a esa interfaz y solo existe mientras la API está iniciada.
- El descubrimiento no autentica al PC; la identidad se verifica con la huella del certificado del QR.
- El cliente Android puede usar el anuncio para redescubrir un PC ya emparejado cuando cambia su dirección;
  solo sustituye host y puerto después de verificar la huella fijada y el token contra `GET /api/v1/me`.

El nombre de host no usa el nombre del equipo ni datos personales. El identificador visible deriva del certificado y no es un secreto. El agente de escritorio no consume su propio anuncio; el cliente Android es el primero que lo hace. mDNS no autentica al PC.

## Arranque del agente

`App.xaml.cs` crea el `AgentRuntime`, la ventana principal y el icono de bandeja, y llama a `StartAsync`. El runtime:

1. Crea o actualiza la base SQLite.
2. Crea los servicios de dispositivos y emparejamiento, el historial, el hub de telemetría y los servicios de archivos. El hub empieza a sondear el pipe al arrancar para alimentar el historial, aunque no haya clientes WebSocket.
3. Evalúa la red y el firewall.
4. Si la red no es válida, guarda el motivo y no inicia la API.
5. Si es válida, carga o crea el certificado, inicia Kestrel y publica mDNS en la interfaz elegida.
6. Inicia un vigilante que vuelve a evaluar la red cada cinco segundos y arranca o detiene la API y mDNS cuando cambia.
7. Expone `Network`, `ErrorMessage`, `MdnsWarning`, `Endpoint`, `IsApiRunning` y el evento de cambio de estado para la interfaz. Antes de detener la API se cierran las conexiones WebSocket activas y su apagado tiene un límite de dos segundos. Al detener el agente se libera el hub de telemetría y se vuelca el historial pendiente.

Cerrar la ventana la oculta en la bandeja; la API y mDNS siguen activos. Salir desde la bandeja detiene la API y mDNS, libera el runtime y termina el proceso. Minimizar la ventana cancela el emparejamiento activo. Desde T34 el agente no se inicia con Windows por defecto; la pestaña Estado permite activar Inicio con Windows en el registro del usuario y el instalador retira el antiguo acceso de inicio común. Al abrir Control PC, el agente inicia los servicios de sensores y limpieza si están parados, con el permiso de solo inicio que concede el instalador. El agente no se instala como servicio y mantiene permisos normales.

En el entorno de desarrollo, el agente se arranca con `dotnet run` usando la toolchain local. El instalador de T18 publica el agente como self-contained para `win-x64`, de modo que la instalación no depende del runtime .NET 10 del perfil de desarrollo.

## Dependencias añadidas

| Paquete | Versión | Uso | Licencia |
|---|---|---|---|
| `Microsoft.Data.Sqlite` | 10.0.16 | Persistencia local | MIT |
| `SQLitePCLRaw.*` | 2.1.14 | Nativo de SQLite, transitivo | Apache-2.0 |
| `System.Management` | 10.0.16 | Consulta del perfil de red, del servicio de firewall y asociación de volúmenes con discos | MIT |
| `Google.Protobuf` | 3.37.0 | Mensajes Protobuf de telemetría en Core | BSD-3-Clause |
| `Grpc.Tools` | 2.86.0 | Generación de las clases C# desde `telemetry.proto`; solo compilación | Apache-2.0 |
| `Makaretu.Dns.Multicast.New` | 0.38.0 | Anuncio mDNS | MIT |
| `Makaretu.Dns.New` | 3.1.2 | Protocolo DNS, transitivo | MIT |
| `Common.Logging` y `Common.Logging.Core` | 3.4.1 | Logging del anuncio mDNS, transitivo | Apache-2.0 |
| `Net.Codecrete.QrCodeGenerator` | 3.2.1 | Geometría vectorial del QR de emparejamiento | MIT |

ASP.NET Core y Kestrel se usan desde el framework compartido `Microsoft.AspNetCore.App` del SDK, sin paquete NuGet explícito. La bandeja usa `NotifyIcon` de WinForms, incluido en el runtime Windows Desktop. Las versiones directas están fijadas en `Directory.Packages.props`. Los avisos de licencias de estos paquetes deben conservarse si se distribuyen binarios.

## Pruebas y comprobaciones

El proyecto `tests/pc/DesktopAgent.Tests` reúne 170 pruebas:

- almacenamiento SQLite WAL, versión de esquema, migración desde la versión 1 y rechazo de una base más nueva;
- certificado persistido con DPAPI, reutilización de la huella y ausencia de texto de clave privada;
- creación de dispositivos, hash de tokens, permisos, autenticación Bearer y revocación;
- QR, caducidad de dos minutos, límite de cinco intentos, un solo uso, nombres inválidos, cancelación y emparejamientos concurrentes;
- API real con Kestrel y TLS en loopback: emparejamiento, `/health`, `/me`, errores, permisos, revocación y rechazo del certificado autofirmado sin fijado.
- runtime con sonda de red simulada: arranque y parada de la API, vigilancia automática, fallo cerrado, recuperación y rotación de certificado con revocación de dispositivos;
- historial: agregados por minuto, volúmenes, retención configurable, resolución automática, consultas reducidas, migración SQLite y API autenticada con permiso `monitor`;
- alertas: configuración y límites, motor con duración, histéresis, cooldown, horas de silencio y datos ausentes, reglas sobre volúmenes sintéticos, persistencia y API de eventos autenticada con permiso `monitor`;
- archivos: normalización de rutas y nombres reservados, raíces autorizadas, bloqueo de reparse points, migración a v4, listado y metadatos, descargas con `Range`, subidas por bloques con reanudación, SHA-256, conflictos, cancelación, límites, transferencias aisladas por dispositivo, borrado individual y total del historial terminado, papelera simulada, auditoría y API autenticada con permiso `files`;
- limpieza: categorías fijas, recuento y borrado sin seguir enlaces, omisión de bloqueados, papelera simulada, aislamiento y caducidad de la confirmación, aislamiento por dispositivo, ayudante simulado, errores de la API y auditoría con `cleanup_completed`;
- generación de la geometría vectorial del QR con el generador de `Net.Codecrete.QrCodeGenerator`;
- telemetría: saludo, instantáneas, deltas, filtros de suscripción, altas y bajas de catálogo, fallo y recuperación del servicio de sensores, fallo de volúmenes, unidades, asociación de C:/D: con la temperatura de su disco y cierre de conexiones WebSocket al revocar el dispositivo;
- WebSocket real sobre Kestrel y TLS: autenticación, permiso `monitor`, rechazo del token en la URL, transporte binario, suscripción, petición de instantánea y errores de suscripción.

Comandos de comprobación:

```powershell
. .\scripts\use-toolchain.ps1
dotnet format .\src\pc\ControlPc.sln --verify-no-changes
dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
```

Tras T16, el total es de 261 pruebas superadas: 50 de SensorService, 12 de SensorProbe, 11 de Core y
188 de DesktopAgent. Las pruebas de API usan loopback, certificados temporales y puertos efímeros; no
necesitan móvil ni la red real.

Comprobación manual realizada durante T07 en el PC de desarrollo:

- el hub leyó el catálogo y las lecturas reales del servicio de sensores: 221 sensores;
- Windows devolvió los volúmenes C: y D: y ambos quedaron asociados a la temperatura de su NVMe;
- las pruebas de WebSocket y las de contrato usaron orígenes simulados; la comprobación con el hardware real no se dejó como prueba automática para no depender del servicio ni de las unidades del PC.

Comprobación manual realizada durante T05 en el PC de desarrollo:

- el runtime real seleccionó una interfaz privada con firewall activo;
- Kestrel escuchó solo en la IPv4 de esa interfaz;
- el anuncio mDNS se descubrió desde la misma red;
- un cliente HTTPS con la huella fijada completó un emparejamiento y accedió a `/health`;
- el agente se cerró limpiamente y liberó el puerto.

También se comprobó en el entorno local que el `.exe` directo no encuentra el runtime .NET 10 si solo está instalado en el perfil del usuario; con `dotnet run` y la toolchain cargada sí arranca. T18 resuelve la instalación publicando el agente y los dos servicios como self-contained.

## Tareas relacionadas

- T08: escáner QR, fijado de certificado, Keystore y cliente Android. El detalle está en
  [android-app.md](android-app.md).
- T15: explorador de archivos Android, descarga simultánea, subida con cola y reanudación. El contrato que
  consume está en [archivos-pc.md](archivos-pc.md) y el detalle del cliente, en
  [archivos-android.md](archivos-android.md).
- T23: pestañas y navegador compacto en Transferencias Android, y borrado del historial terminado. El
  detalle está en [archivos-android.md](archivos-android.md) y el contrato en
  [archivos-pc.md](archivos-pc.md).
- T16: motor de limpieza del PC con vista previa, confirmación, categorías fijas y ayudante elevado para
  Windows Temp. El contrato está en [limpieza-pc.md](limpieza-pc.md).
- T18: instalador, regla de firewall limitada a perfil privado y subred local y publicación self-contained; está en [instalador.md](instalador.md) y se validó manualmente el 22 de diciembre de 2026.
- T19: avisos de terceros, endurecimiento de límites y revisión final de seguridad.
