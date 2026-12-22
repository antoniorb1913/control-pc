# Protocolo de telemetría v1 (T07)

Estado: contrato implementado en T07. La fuente de verdad es
[`protocol/controlpc/v1/telemetry.proto`](../protocol/controlpc/v1/telemetry.proto).
Los mensajes C# se generan en `ControlPc.Core` con `Grpc.Tools` y los de Android con el plugin de Gradle de
Protobuf y `protobuf-javalite`; no se editan a mano y comparten el mismo `.proto`.

## Conexión

- Ruta: `GET wss://<host>:54444/api/v1/telemetry`, sobre TLS 1.2 o superior.
- Certificado: el local del agente, autofirmado; el móvil debe fijar la huella SHA-256 que recibe en el QR.
- Autenticación: `Authorization: Bearer <token>`. Se rechaza el token en la URL, cookies y conexiones sin
  credencial.
- Permiso: el dispositivo necesita `monitor`.
- Transporte: WebSocket con mensajes **binarios**. Cada mensaje contiene un `ClientMessage` o un
  `ServerMessage` serializado en Protobuf. No hay una cabecera de longitud adicional.
- Límite de entrada: 64 KiB por mensaje del cliente. Un mensaje mayor se rechaza con cierre 1009.
- Un mensaje de texto se rechaza con cierre 1003. Un binario que no se puede interpretar como Protobuf se
  rechaza con cierre 1008.
- El servidor no usa compresión. Los mensajes pueden llegar fragmentados y el receptor debe ensamblarlos.
- El servidor configura el keep-alive de WebSocket con 20 segundos. No hay mensajes `Ping`/`Pong` propios.

El agente inicia el sondeo de sensores al arrancar y lo mantiene mientras sigue activo, aunque no haya
clientes WebSocket, para alimentar el historial. Si el servicio de sensores todavía está arrancando, la primera instantánea puede llegar con
estado `starting` y catálogo vacío; cuando haya datos llegará una instantánea completa.

Si se revoca el dispositivo, el agente cierra sus conexiones WebSocket activas. Cualquier intento posterior
de conexión recibe `401`.

## Secuencia de mensajes

1. El servidor envía `Hello`.
2. El servidor envía una `Snapshot`. La suscripción inicial es: todos los sensores y los volúmenes lógicos.
3. Después de cada muestreo correcto, el servidor envía un `Delta` a todos los clientes. Solo lleva lo que ha
   cambiado, salvo `sequence`, `generatedAt` y `status`, que van siempre.
4. Si el servicio de sensores deja de responder, el servidor envía `Status` con disponibilidad `unavailable`
   y conserva los últimos datos. Cuando se recupera, envía una `Snapshot` completa.
5. Un cliente puede enviar `Subscribe` para cambiar la selección y `RequestSnapshot` para pedir el estado
   actual. La suscripción es por conexión y no se guarda en el PC.

Si el servicio de sensores está caído, no se envían `Delta` y la secuencia no avanza. Un `Delta` vacío
(`readings`, cambios de catálogo y cambios de volumen vacíos) es normal: indica un muestreo correcto sin
cambios y sirve como latido de la telemetría.

`sequence` empieza en 0 antes del primer muestreo correcto y aumenta de uno en uno con cada muestreo correcto.
Una instantánea pedida con `RequestSnapshot` usa la secuencia más reciente. Los clientes no deben asumir que
todas las secuencias intermedias siguieron llegando mientras estuvieron desconectados.

Las fechas son UTC en `google.protobuf.Timestamp`. `generatedAt` es el momento en que se generó el mensaje;
`status.lastSuccessAt` es el último muestreo correcto del PC.

El servidor tiene una cola acotada por conexión. Si un cliente no la consume, se cierra su conexión; al
reconectar recibe una `Snapshot` actual, por lo que no se pierden datos de forma silenciosa.

## Mensajes del cliente

### `Subscribe`

Envía una `Subscription`:

| Campo | Efecto |
|---|---|
| `allSensors` | Si es `true`, incluye todos los sensores y se ignoran las listas de grupos e IDs. |
| `hardwareGroups` | Grupos raíz que se quieren, por ejemplo `cpu`, `memory`, `storage` o `gpu_nvidia`. La comparación no distingue mayúsculas. |
| `sensorIds` | IDs concretos de sensores. La comparación distingue mayúsculas. |
| `includeVolumes` | Incluye la lista de volúmenes lógicos. |

Con `allSensors: false`, las lecturas seleccionadas son la unión de `hardwareGroups` y `sensorIds`.
El catálogo completo de sensores se envía siempre en las instantáneas; los filtros solo afectan a las
lecturas. Las altas y bajas de sensores se notifican siempre en los `Delta`.

El servidor responde con `Subscribed` (con la suscripción normalizada) y a continuación una `Snapshot`.
`Subscribe` sustituye la suscripción anterior. Los límites son 32 grupos, 512 IDs y 128 caracteres por
texto. Los textos se recortan, se eliminan duplicados y la respuesta refleja la selección resultante.
Una suscripción inválida produce `Error` con código `invalid_subscription` y no cambia la suscripción activa.

### `RequestSnapshot`

No tiene campos. El servidor responde con una `Snapshot` para la suscripción activa.

## Mensajes del servidor

| Mensaje | Contenido |
|---|---|
| `Hello` | `protocolVersion` (`1`), `apiVersion` (`v1`), `serverName` y `sampleIntervalMs` (1000 por defecto). |
| `Snapshot` | `sequence`, `generatedAt`, catálogo completo `sensors`, `readings` seleccionadas, `volumes` si la suscripción los incluye y `status`. |
| `Delta` | `sequence`, `generatedAt`, `readings` cambiadas, `updatedSensors` (nuevos o modificados), `removedSensorIds`, `changedVolumes`, `removedVolumeIds` y `status`. |
| `Status` | `availability`, `message`, `volumesAvailable`, `volumesMessage` y `lastSuccessAt`. Se envía cuando la disponibilidad pasa a `unavailable`. |
| `Subscribed` | Suscripción normalizada que ha quedado activa. |
| `Error` | `code` y `message` en español. |

Un sensor se considera cambiado si cambia su valor, su estado o su descriptor. La marca `observedAt` no
provoca por sí sola un `Delta`: el valor y el estado son la referencia. Los `updatedSensors` incluyen los
sensores nuevos o modificados, aunque la suscripción no los haya seleccionado. Un sensor que desaparece del
catálogo aparece en `removedSensorIds`.

La disponibilidad de los volúmenes se refleja en el `status` de cada `Snapshot` y `Delta` cuando el servicio
de sensores sí responde. Si falla la lectura de Windows, `volumesAvailable` pasa a `false` y
`volumesMessage` explica el problema; las lecturas de sensores siguen llegando.

`Error.code` puede ser `invalid_subscription` o `invalid_message`. Los errores de transporte se comunican
cerrando el WebSocket; el cliente debe volver a conectar y pedir una instantánea.

## Sensores, estados y unidades

Los identificadores, nombres, tipos y grupos son los del servicio de sensores descrito en
[servicio-sensores.md](servicio-sensores.md). El agente añade `unit` al descriptor.

| `sensorType` | `unit` |
|---|---|
| `temperature` | `°C` |
| `load`, `control`, `level` | `%` |
| `fan` | `RPM` |
| `voltage` | `V` |
| `power` | `W` |
| `clock` | `MHz` |
| `data` | `GB` |
| `small_data` | `MB` |
| `throughput` | `B/s` |
| `frequency` | `Hz` |
| `current` | `A` |
| `energy` | `mWh` |
| `flow` | `L/h` |
| `time_span` | `s` |
| `factor` y desconocidos | vacío |

Los estados se corresponden con los del servicio de sensores: `ok`, `no_disponible`, `obsoleto` y `error`.
Un valor `obsoleto` o `error` puede conservar el último valor; el cliente debe mirar el estado y no
presentarlo como actual. `value` es opcional; cuando falta, no hay una lectura numérica disponible.

## Volúmenes lógicos

Los volúmenes lógicos no los produce el servicio de sensores. El agente los lee de Windows (unidades fijas
con letra, espacio libre/disponible y sistema de archivos) y los asocia al disco físico mediante WMI.

| Campo | Significado |
|---|---|
| `id` | `volume:<letra>`, por ejemplo `volume:C:` |
| `driveLetter` | Letra con dos puntos, por ejemplo `C:` |
| `label` | Etiqueta del volumen. |
| `fileSystem` | Sistema de archivos, por ejemplo `NTFS`. |
| `usedBytes`, `freeBytes`, `totalBytes` | Espacio usado, libre disponible y total, en bytes. |
| `usedPercent` | Porcentaje usado calculado a partir de los bytes. |
| `diskModel` | Modelo del disco físico asociado, si Windows lo permite. |
| `temperatureSensorId` | ID del sensor de temperatura del disco físico asociado, si se puede determinar. |

Para asociar la temperatura se compara el modelo del disco con el `hardwareName` de los sensores de
almacenamiento y se prefiere `Composite Temperature`; si no existe, se usa el primer sensor de temperatura
de ese hardware. Si hay varios discos físicos con el mismo modelo, la asociación es ambigua y
`temperatureSensorId` queda vacío. El cliente debe localizar ese ID en `readings` del mismo `Snapshot` o en
los `Delta`; no se inventa una lectura.

Los sensores físicos de espacio de LibreHardwareMonitor siguen existiendo en el catálogo, pero no son los
volúmenes de Windows. Para C: y D: se usan los volúmenes lógicos. Los volúmenes no parten de la temperatura
almacenada en caché: cada instantánea y cada delta reflejan el muestreo actual.

## Reconexión y ciclo de vida

- Al conectar, el cliente recibe `Hello` y una `Snapshot`; no hay reanudación de sesión. El cliente debe
  reemplazar su estado local con esa instantánea.
- Si la red del PC deja de ser privada o el certificado se rota, la API puede cerrarse. El cliente debe
  reintentar con la misma huella fijada; tras rotar el certificado hay que emparejar de nuevo.
- Si el dispositivo se revoca, su token deja de ser válido y es necesario emparejarlo de nuevo. El cierre
  por contrapresión o por apagado del agente no modifica la base ni invalida el token.
- La autenticación se comprueba de nuevo en cada reconexión.

## Relación con otras tareas

- T08 añade el cliente Android y la generación de clases desde este `.proto`; su contrato y sus pruebas se
  describen en [android-app.md](android-app.md).
- El panel Android consume este contrato: T20 usaba un acumulador de catálogo, lecturas y volúmenes para
  mostrar las temperaturas de CPU y GPU en su tarjeta de Monitorización. T24 usa `Usage` de los grupos `cpu`
  y `memory` y el porcentaje usado de los volúmenes para el resumen; sus tres tarjetas son estáticas y no
  añaden mensajes al protocolo.
- T10 añade el historial en el PC: este protocolo solo transporta la telemetría en vivo y las consultas
  históricas se hacen por la API REST descrita en [historial-pc.md](historial-pc.md).

## Comprobaciones

Las pruebas del contrato están en `tests/pc/DesktopAgent.Tests`:

- `TelemetryHubTests`: saludo, instantánea inicial, deltas, filtros, altas y bajas de catálogo,
  indisponibilidad y recuperación, volúmenes y revocación de sesiones.
- `TelemetryMappingTests`: unidades y asociación de volúmenes con temperaturas.
- `TelemetrySubscriptionTests`: normalización y límites de suscripción.
- `TelemetryWebSocketTests`: autenticación, permiso `monitor`, rechazo del token en la URL, WebSocket real
  sobre Kestrel/TLS, mensajes de error y cierre al revocar el dispositivo.

La comprobación manual con el PC real se hizo con el servicio de sensores y las unidades C: y D:, sin
guardar datos del equipo en el repositorio. El resultado fue 221 sensores y los dos volúmenes con su
temperatura asociada; no se usó hardware simulado para esa comprobación.
