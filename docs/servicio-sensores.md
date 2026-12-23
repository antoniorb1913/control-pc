# Servicio de sensores e IPC (T04)

## Alcance

`ControlPc.SensorService` es un host de Windows Service que:

- lee los sensores con **LibreHardwareMonitorLib 0.9.6** y **PawnIO 2.2.0.0**;
- mantiene un catálogo con identificadores estables y un estado por sensor;
- muestrea a **1 Hz** por defecto;
- expone catálogo, lecturas y estado por un **named pipe local con ACL y comprobación de sesión activa**.

Queda fuera de T04: instalar el servicio de forma permanente, abrir puertos, TLS, historial, alertas, archivos y la app Android. El instalador de T18 lo registra como servicio de Windows con arranque automático.

## Arranque en desarrollo

Para tener cobertura completa de sensores, la terminal debe ser de administrador:

```powershell
. .\scripts\use-toolchain.ps1
dotnet run --project .\src\pc\SensorService\ControlPc.SensorService.csproj -c Release
```

El proceso se queda ejecutándose hasta pulsar `Ctrl+C`. En otra terminal, sin necesidad de elevarla:

```powershell
. .\scripts\use-toolchain.ps1
dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --pipe status
dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --pipe catalog
dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --pipe snapshot
```

`SensorProbe --pipe snapshot` muestra la última lectura correcta, los estados y las temperaturas y RPM disponibles. Sin administrador el servicio arranca, pero avisa de que faltan sensores.

El host usa `Microsoft.Extensions.Hosting.WindowsServices` con el nombre de servicio `ControlPcSensorService`. En T04 se validó temporalmente con una publicación self-contained; desde T18 el instalador lo registra con arranque automático, lo publica self-contained y lo arranca.

## Named pipe

- **Nombre:** `ControlPc.SensorService.v1`.
- **ACL:** la cuenta que ejecuta el servicio tiene control total; el SID `INTERACTIVE` (sesiones interactivas locales) tiene lectura y escritura. No se concede acceso a `Everyone`. Un servicio LocalSystem no necesita permisos adicionales para que el agente interactivo se conecte.
- **Sesión:** antes de leer cada petición, el servidor comprueba que el cliente pertenece a la sesión de consola activa. Las conexiones de otras sesiones se cierran sin responder.
- **Concurrencia:** hasta 4 clientes conectados a la vez. Cada cliente escribe peticiones y lee respuestas en orden.
- **Tamaño máximo:** 4096 bytes por petición y 2 MiB por respuesta.
- **Solo lectura funcional:** las únicas órdenes disponibles consultan catálogo, instantánea y estado. No hay comandos de escritura, de ventiladores ni de archivos.

El servicio no abre puertos. La ACL permite conexiones de sesiones interactivas locales, pero el servidor solo atiende a la sesión de consola activa; no es un servicio para clientes de red. El agente de escritorio abre una conexión local desde T06 para consultar el estado del servicio y otra desde T07 para el hub de telemetría, que consume catálogo y lecturas.

### Formato

Cada mensaje es un frame binario:

1. 4 bytes con la longitud del payload en little-endian.
2. Payload JSON UTF-8.

Las propiedades JSON usan `camelCase` y los estados usan `snake_case`.

Petición de ejemplo:

```json
{"protocolVersion":"v1","command":"get_status"}
```

Comandos disponibles:

| Comando | Respuesta (`kind`) | Contenido |
|---|---|---|
| `get_catalog` | `catalog` | Lista de descriptores de sensores. |
| `get_snapshot` | `snapshot` | Última lectura correcta y lecturas con estado. |
| `get_status` | `status` | Estado del servicio, fuente, PawnIO, intervalo y errores. |

La respuesta siempre incluye `protocolVersion` y `kind`. Si algo falla devuelve `kind: "error"` con un objeto `error` de dos campos: `code` y `message`. Los códigos propios son `unsupported_protocol`, `invalid_request` y `unknown_command`.

Este es un contrato interno del PC; el contrato con la app Android se define en [protocol.md](protocol.md) (T07).

El cliente tipado está en `ControlPc.Core.Ipc.SensorPipeClient`:

```csharp
await using var client = new SensorPipeClient();
await client.ConnectAsync(cancellationToken);
var status = await client.GetStatusAsync(cancellationToken);
var catalog = await client.GetCatalogAsync(cancellationToken);
var snapshot = await client.GetSnapshotAsync(cancellationToken);
```

`SensorPipeClient` no es seguro para llamadas concurrentes. El hub de telemetría lo usa desde un único coordinador y reconecta al recuperarse el servicio. El propio cliente de bajo nivel no reconecta automáticamente.

## Catálogo e identificadores

Cada `SensorDescriptor` contiene:

- `id`: identificador estable del sensor;
- `name` y `sensorType`: nombre visible y tipo de magnitud;
- `hardwareGroup`: grupo raíz (por ejemplo `cpu`, `memory` o `motherboard`);
- `hardwareId`, `hardwareName` y `hardwareType`: dispositivo directo del sensor.

El SuperIO de la placa es un subhardware: sus sensores llevan `hardwareGroup: "motherboard"` y su propio `hardwareId`, `hardwareName` y `hardwareType`.

Los identificadores son opacos. No son el `Identifier` de LibreHardwareMonitor y no deben interpretarse ni construirse en el cliente:

- `h_` + 32 caracteres hexadecimales: identificador de hardware.
- `s_` + 32 caracteres hexadecimales: identificador de sensor.
- Se generan con SHA-256 truncado a 128 bits.
- La identidad de hardware usa el tipo y la ruta de LHM; para discos incluye el número de serie si LHM lo expone, y para adaptadores de red usa el GUID de la interfaz. `DiskInfoToolkit 1.1.2` se declara como dependencia directa (MPL 2.0, ya venía con LHM) para leer ese serial.
- La identidad del sensor usa la identidad del hardware, la ruta relativa del sensor en LHM y su tipo.
- Los nombres visibles de sensores no participan en el cálculo. El nombre del hardware solo se usa como reserva para discos cuyo serial no está disponible. Cambiar el idioma o el nombre visible de un sensor o adaptador no cambia su ID; cambiar el modelo de un disco sin serial sí puede cambiarlo.

Los IDs se mantienen entre reinicios normales y cambios de nombre visible. Cambiar o reordenar hardware cuyo número de serie LHM no expone puede cambiar sus IDs; por eso el serial se usa cuando está disponible. Los IDs no son secretos, pero el serial no aparece en claro.

El catálogo se ordena por grupo, nombre de hardware, ID de hardware, tipo de sensor, nombre de sensor e ID para que la respuesta sea determinista.

## Estados

| Estado | Valor que se devuelve | Significado |
|---|---|---|
| `ok` | Valor de la lectura actual | La fuente devolvió un valor finito en el último muestreo. |
| `no_disponible` | `null` | La fuente no devuelve valor y no existía una lectura anterior. |
| `obsoleto` | Último valor válido | Existía una lectura anterior, pero el último muestreo no devolvió valor. Se conserva `observedAtUtc` del último valor. |
| `error` | Último valor válido, si existía | La fuente informó de un error para ese hardware o la lectura completa falló. |

Las lecturas `obsoleto` y `error` conservan el último valor y su marca de tiempo. El consumidor debe mirar el estado y no tratar ese valor como actual. La instantánea incluye la última lectura correcta y cada lectura incluye su `observedAtUtc`.

Un sensor que desaparece de la muestra de la fuente (por ejemplo, un adaptador de red que ya no está activo) se elimina del catálogo y de la instantánea. El catálogo es dinámico; T07 notifica las altas y bajas de IDs a sus clientes.

Estado del servicio:

- `lastAttemptAtUtc`: último intento de muestreo, aunque fallara.
- `lastSuccessAtUtc`: último muestreo correcto.
- `lastError`: último error global de lectura, sin incluir los errores por hardware, que se reflejan en cada sensor.
- `isInitialized`: verdadero cuando ha habido al menos una lectura correcta.
- `sampleIntervalMilliseconds`: intervalo configurado.

El intervalo se configura en `appsettings.json` con `SensorService:SampleIntervalMilliseconds`. El valor por defecto es 1000 ms; el servicio rechaza valores fuera de 250–60000 ms.

## Filtros aplicados

Antes de publicar sensores se aplican estos filtros:

- **Red:** solo se incluyen interfaces activas (`Up`), de tipo Ethernet, GigabitEthernet o Wi-Fi, con una pasarela IPv4. Se emparejan con `NetworkInterface` por el GUID del identificador de LHM. Esto elimina adaptadores virtuales, filtros de Windows y duplicados. Si la red no tiene pasarela IPv4, no aparecerán sensores de red.
- **Metadatos de temperatura:** se excluyen resoluciones, límites térmicos y sensores `Warning Temperature`/`Critical Temperature`. No son lecturas y no deben usarse en alertas.
- **Texto visible:** si el nombre contiene caracteres de control, de formato o surrogados sueltos, se usa un nombre de reserva; en los textos válidos se colapsa el espacio en blanco. En DIMMs el nombre de reserva es `DIMM #N`. Algunas lecturas SPD de memoria pueden devolver texto corrupto; el nombre visible no afecta al ID estable.

El resto de tipos de LHM (cargas, relojes, voltajes, potencias, ventiladores, niveles, datos, tiempos, etc.) se conserva. Los sensores `Control` de ventiladores son de solo lectura y no se escriben.

Con los filtros aplicados, la lectura elevada de este PC quedó en **221 sensores**:

| Grupo | Sensores |
|---|---:|
| CPU | 64 |
| GPU | 39 |
| Memoria | 38 |
| Placa base/SuperIO | 38 |
| Red | 5 |
| Almacenamiento | 37 |
| **Total** | **221** |

La sonda de T03 veía 511 sensores sin filtrar; la diferencia principal son los adaptadores de red virtuales y los metadatos de temperatura. El número de sensores puede variar ligeramente según el estado del hardware.

## Comprobaciones realizadas

- `dotnet format --verify-no-changes`: correcto.
- Compilación Release sin warnings.
- Pruebas .NET: 73 superadas (11 de Core, 12 de SensorProbe y 50 de SensorService).
- Las pruebas de SensorService usan una fuente simulada y no necesitan hardware ni administrador.
- Se probó el pipe real con dos clientes concurrentes y el cierre con un cliente inactivo.
- T37 añade dos pruebas a `SensorPipeServerTests`: lectura de la sesión del cliente y rechazo de una conexión
  cuando el validador de sesión la deniega. El validador se inyecta en pruebas para no depender de la sesión del
  entorno.
- En consola elevada el servicio vio 221 sensores y PawnIO 2.2.0.0; sin administrador vio 112 y avisó de cobertura parcial.
- Se comprobó que las marcas `lastSuccessAtUtc` avanzan con el intervalo de muestreo en consola.
- Se registró temporalmente como Windows Service con `sc.exe`, se arrancó como LocalSystem, se consultó por el pipe y se eliminó. No queda ningún servicio instalado.
- Para esa prueba se publicó self-contained porque el runtime .NET 10 está instalado solo en el perfil del usuario. El instalador de T18 también publica el servicio self-contained, de modo que no depende del runtime del perfil de desarrollo.
- La app Android no se ha modificado en T04.

## Limitaciones y tareas siguientes

- El instalador de T18 crea `ControlPcSensorService` con arranque automático y la tarea de servicios queda resuelta; se validó manualmente el 22 de diciembre de 2026. Desde T34, el agente lo inicia al abrirse si está parado, con el permiso de solo inicio que concede el instalador.
- No hay historial ni suscripciones en el servicio; las suscripciones de telemetría y el historial viven en el agente (T07 y T10).
- El agente de escritorio consulta el estado del pipe desde T06 y consume catálogo y lecturas desde T07; desde T10 su hub arranca al iniciar el agente y guarda agregados sin necesitar clientes WebSocket. El contrato del historial está en [historial-pc.md](historial-pc.md).
- La fuente es solo LibreHardwareMonitor; no hay proveedores adicionales.
- Sin pasarela IPv4 no se publican sensores de red.
- La ACL permite a cualquier usuario de una sesión interactiva local, pero el servidor rechaza las conexiones que no proceden de la sesión de consola activa. Los procesos de esa misma sesión comparten la confianza del usuario; el PC es de un solo usuario. La frontera real frente a la red es el agente y el firewall configurado por T05/T18.
- La disponibilidad de algunos sensores depende del hardware, los permisos y PawnIO; el servicio no inventa valores y usa los estados anteriores.
