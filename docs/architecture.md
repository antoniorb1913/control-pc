# Arquitectura

Documento de arquitectura de **Control PC** (PC) y **MonitorPro** (app Android). Última revisión:
2026-12-22 (T19). Los contratos de detalle están en los documentos enlazados al final.

## 1. Propósito y alcance

Control PC permite gestionar un PC Windows 11 desde los móviles Android del usuario en la red local:
monitorización de hardware, historial, alertas locales, exploración y transferencia de archivos y limpieza
segura. El alcance es un único PC, un solo usuario y dos móviles; no hay nube, relay, VPN, acceso por
Internet ni control de ventiladores.

El sistema se separa en piezas con privilegios distintos para que una API expuesta a la red no tenga acceso
directo a los recursos que requieren administrador. La app Android es una pantalla de control y consulta:
las operaciones sobre archivos, limpieza, sensores y auditoría se ejecutan en el PC.

## 2. Restricciones y principios

- **Solo red local.** El agente escucha en una interfaz privada del PC y no realiza peticiones salientes a
  Internet.
- **Mínimo privilegio.** La API corre con el usuario normal del PC; los sensores y el ayudante de limpieza de
  Windows Temp son procesos elevados acotados, sin red y comunicados por *named pipes* locales.
- **Fallar cerrado.** Sin red privada, sin firewall activo o sin un canal local válido, la API y los sensores
  no se exponen.
- **Validación en el límite.** Toda entrada de red se valida en el PC, especialmente las rutas de archivo.
- **Cancelable y en streaming.** Las transferencias, la lectura de sensores y las operaciones de limpieza no
  cargan archivos completos en memoria y se pueden cancelar.
- **Datos locales.** SQLite en el PC, Room y preferencias en Android; secretos con DPAPI y Android Keystore.

## 3. Vista de contexto

```text
  Móviles Android (MonitorPro)                         PC Windows 11
  ┌──────────────────────────┐      HTTPS + WSS      ┌──────────────────────────────────────┐
  │ Descubrimiento mDNS      │◄─────────────────────►│ DesktopAgent (WPF + Kestrel)         │
  │ Emparejamiento QR        │      TLS fijado       │ API, archivos, limpieza, alertas     │
  │ Telemetría, archivos,    │                       │ SQLite, auditoría, historial         │
  │ limpieza e historial     │                       └──────┬───────────────────────┬───────┘
  └──────────────────────────┘                              │ named pipe            │ named pipe
                                                           ▼                       ▼
                                              ┌──────────────────────┐   ┌──────────────────────┐
                                              │ ControlPc.SensorService│ │ ControlPc.CleanupHelper│
                                              │ LHM + PawnIO          │   │ Windows Temp          │
                                              │ sin red               │   │ sin red               │
                                              └──────────────────────┘   └──────────────────────┘
```

El agente es el único componente del PC que escucha en la red. Los dos procesos elevados solo atienden un
*named pipe* local con operaciones cerradas.

## 4. Componentes

| Componente | Ejecución | Responsabilidad | Red |
|---|---|---|---|
| `ControlPc.SensorService` | Servicio de Windows elevado | Lee sensores con LibreHardwareMonitor y PawnIO a 1 Hz y los publica por el pipe `ControlPc.SensorService.v1`. | No |
| `ControlPc.DesktopAgent` | Aplicación WPF con el usuario normal | API HTTPS, WebSocket de telemetría, mDNS, SQLite, historial, alertas, archivos, limpieza y auditoría. | Sí, solo interfaz privada |
| `ControlPc.CleanupHelper` | Ayudante elevado (servicio a partir de T18) | Vista previa y limpieza acotadas de `%SystemRoot%\Temp` por el pipe `ControlPc.CleanupHelper.v1`. | No |
| `MonitorPro` Android | App Kotlin/Compose | Descubrimiento, emparejamiento, panel, monitorización, transferencias, limpieza, avisos y ajustes. | Red local |
| `ControlPc.Core` | Bibliotecas compartidas | Contratos, protocolo, validadores, IPC y lógica reutilizable. | — |

El PC usa .NET 10, WPF, Kestrel y SQLite. Android usa Kotlin + Jetpack Compose + Material 3, Room,
protobuf-javalite y OkHttp, con `minSdk 26` y `targetSdk 37`. La arquitectura de carpetas y las versiones
fijadas están en [docs/entorno.md](entorno.md) y [AGENTS.md](../AGENTS.md).

## 5. Flujos principales

### 5.1. Emparejamiento y sesión

1. El agente publica `_controlpc._tcp` por mDNS cuando puede exponer la API.
2. El usuario abre `Emparejar` en la app de escritorio y se genera un QR de un solo uso que incluye la
   dirección, el puerto, la huella SHA-256 del certificado, el identificador de sesión y el código temporal.
3. La app Android lee el QR, fija la huella del certificado y llama a `/api/v1/pairing/complete`, que es la
   única ruta que no exige token. La sesión caduca a los 120 segundos y admite cinco intentos.
4. El PC emite un token aleatorio de 256 bits; en SQLite solo guarda su hash. Android guarda el token cifrado
   con Android Keystore. Las claves y secretos no viajan en logs ni URLs.
5. El dispositivo queda con los permisos concedidos (`monitor`, `files`, `cleanup`). El agente exige la
   cabecera `Authorization` en el resto de la API y comprueba el permiso concreto de cada ruta.

El contrato completo está en [docs/api-emparejamiento.md](api-emparejamiento.md).

### 5.2. Telemetría, historial y alertas

1. `SensorService` consulta LHM/PawnIO cada 1000 ms y publica catálogo y lecturas por el pipe local.
2. El agente obtiene la lectura por el pipe, añade información de volúmenes lógicos de Windows y la envía
   por WebSocket (`/api/v1/telemetry`) en Protobuf, con instantánea inicial y deltas.
3. El mismo flujo alimenta el historial SQLite (agregados por minuto, retención configurable) y el motor de
   alertas del PC (reglas con umbral, duración, histéresis, cooldown y horas de silencio).
4. Android consume la telemetría y consulta `/api/v1/history` y `/api/v1/alerts/events` con el permiso
   `monitor`. El historial reciente se puede cachear en Room y el informe PDF se genera localmente.

Contratos: [docs/servicio-sensores.md](servicio-sensores.md), [docs/protocol.md](protocol.md),
[docs/historial-pc.md](historial-pc.md) y [docs/alertas-pc.md](alertas-pc.md).

### 5.3. Archivos

1. Las raíces autorizadas se configuran solo en el PC. El agente normaliza cada ruta y rechaza escapes,
   rutas reparseadas, enlaces y junctions fuera de la raíz.
2. Las descargas usan HTTP `Range`; Android conserva temporales por descarga y publica el archivo en Descargas
   cuando está completo. Varias descargas pueden avanzar a la vez.
3. Las subidas se crean con metadatos y se envían por bloques de hasta 4 MiB. El archivo se escribe en un
   temporal, se verifica su SHA-256 y solo entonces se mueve al destino. La cola se persiste por
   emparejamiento y las subidas se procesan de forma secuencial.
4. El historial se consulta por dispositivo y se puede borrar desde Android sin eliminar archivos del PC.
5. El borrado desde el explorador envía a la papelera de Windows y pide confirmación. El detalle está en
   [docs/archivos-pc.md](archivos-pc.md) y [docs/archivos-android.md](archivos-android.md).

### 5.4. Limpieza

1. Android solicita una vista previa (`/api/v1/cleanup/preview`) con permiso `cleanup`.
2. La vista previa incluye las cuatro categorías fijas y un token de confirmación de un solo uso asociado al
   dispositivo, con cinco minutos de vigencia. El agente mantiene como máximo 64 vistas previas.
3. La ejecución (`/api/v1/cleanup/execute`) valida el token, omite elementos bloqueados o sin permiso y
   conserva las carpetas raíz. Descargas y temporales se eliminan de forma permanente tras la confirmación;
   la papelera se vacía mediante su propia operación.
4. Los temporales de Windows Temp los procesa el ayudante elevado a través de su pipe local. La API no le
   envía rutas arbitrarias ni comandos: solo las operaciones fijas del protocolo.

Contratos: [docs/limpieza-pc.md](limpieza-pc.md) y [docs/limpieza-android.md](limpieza-android.md).

### 5.5. Monitorización y avisos en Android

La app guarda localmente los perfiles, gráficos y su disposición libre; no necesita PC para editar esa
configuración. Los datos de sensores llegan por la sesión TLS existente. El modo vigilancia de las alertas
es opcional, usa un servicio en primer plano y consulta `/api/v1/alerts/events` con un cursor persistente,
sin push ni Internet. El detalle está en [docs/android-app.md](android-app.md) y
[docs/alertas-android.md](alertas-android.md).

## 6. Contratos e interfaces

- **REST/JSON** bajo `/api/v1`: emparejamiento, salud, dispositivo actual, historial, alertas, raíces y
  operaciones de archivo, transferencias y limpieza. Todas las rutas salvo el emparejamiento requieren token.
- **WebSocket** en `/api/v1/telemetry`: frames Protobuf de instantánea y delta, con suscripción a sensores.
  Los mensajes del cliente están limitados a 64 KiB.
- **Named pipes:** `ControlPc.SensorService.v1` (lectura de sensores) y `ControlPc.CleanupHelper.v1`
  (vista previa y limpieza de Windows Temp). Tienen protocolos versionados y tamaños máximos de mensaje.
- **mDNS:** servicio `_controlpc._tcp`, que solo descubre la dirección y puerto; no autentica.
- **QR de emparejamiento:** versión 1, puerto válido, huella de certificado de 64 caracteres hexadecimales,
  sesión y código temporales.

Los detalles de transporte, permisos y límites están en [docs/api-emparejamiento.md](api-emparejamiento.md),
[docs/archivos-pc.md](archivos-pc.md), [docs/limpieza-pc.md](limpieza-pc.md) y
[docs/protocol.md](protocol.md).

## 7. Datos y estado

### PC

- `%LOCALAPPDATA%\ControlPc\Agent\controlpc-agent.db`: SQLite en modo WAL. Guarda dispositivos y hashes de
  token, auditoría, historial, alertas, transferencias y estado de archivos.
- Certificado TLS local guardado cifrado con DPAPI en el perfil del usuario.
- Cola de subidas y temporales de transferencia bajo el área de datos del agente. Los archivos subidos no se
  publican en el destino hasta verificar su hash.
- El historial se agrega por minuto; la retención por defecto es de 7 días y se configura en
  `appsettings.json` (1 a 365 días).

### Android

- Room: caché del historial del PC por rango y sensor.
- `SharedPreferences`: estado de interfaz, perfiles de monitorización, cola de subida y ajustes de avisos.
- Token de sesión cifrado con Android KeyStore; las copias de seguridad de la app están excluidas.
- Descargas completas en Descargas del sistema (Android 10+) o en la carpeta externa privada de la app;
  temporales de descarga en la caché.

No hay base de datos de servidor ni almacenamiento en la nube.

## 8. Despliegue y operación

- **Desarrollo:** se ejecutan `SensorService`, `DesktopAgent` y, si se necesita limpieza de temporales de
  Windows, `CleanupHelper`, con la toolchain local de [docs/entorno.md](entorno.md). El agente abre WPF,
  Kestrel y mDNS solo en una red privada con firewall activo; el puerto predeterminado es el 54444.
- **Instalación:** el instalador de Windows de T18 instala el agente y los dos servicios elevados, con
  reglas de firewall limitadas al perfil privado y a la subred local. El agente se abre manualmente o, si se
  activa Inicio con Windows en la app, al iniciar sesión; conserva sus datos al instalar y al desinstalar. El
  instalador concede a los usuarios interactivos permiso de solo inicio sobre los dos servicios, y el agente los
  inicia si están parados al abrirse.
- **Android:** el APK se compila con Gradle y se instala con el identificador
  `io.github.antoniorb1913.controlpc`; el nombre visible es MonitorPro.
- **Autenticación de red:** la API solo se expone si la interfaz es privada, el firewall está habilitado y el
  puerto está libre. Un cambio de red puede detener la exposición y Kestrel se vuelve a abrir en la interfaz
  privada que corresponda.
- **Cierre:** la ventana del agente se oculta en la bandeja; salir desde la bandeja detiene la
  API, mDNS y el runtime; antes cierra las conexiones WebSocket activas. Los sensores y el ayudante son procesos
  independientes.

## 9. Seguridad y calidad

La frontera de confianza, el modelo de amenazas, los controles y las limitaciones están en
[docs/security.md](security.md). La decisión original de separar procesos y aislar la API de los privilegios
está en [ADR-0001](adr/0001-arquitectura-y-stack.md) y [ADR-0002](adr/0002-seguridad-y-red-local.md).

La calidad se mantiene con:

- pruebas JVM de contrato, controladores y validadores en Android y pruebas xUnit en .NET;
- pruebas instrumentadas de Compose para los flujos principales de la app;
- `dotnet format --verify-no-changes`, compilación sin avisos y pruebas en .NET;
- `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest` y compilación de la app y del APK de pruebas;
- lockfiles de NuGet y Gradle para que las versiones transitivas no cambien entre máquinas;
- CI en Windows y Ubuntu según [.github/workflows/ci.yml](../.github/workflows/ci.yml).

Los resultados concretos y el estado de la validación manual se actualizan en [docs/entorno.md](entorno.md).

### Rendimiento revisado en T19

- El sondeo de sensores es fijo a 1 Hz y el historial guarda agregados por minuto con retención y límites de
  consulta; la app no descarga muestras en bruto de forma ilimitada.
- Las descargas y subidas de archivos son en streaming, por bloques y con cancelación; una subida completa no
  se carga en memoria. La cola de subidas es secuencial por diseño y cada descarga tiene su propio temporal.
- SQLite usa WAL y migraciones versionadas; las consultas de historial y alertas están acotadas y las
  operaciones repetitivas de UI no bloquean el hilo principal.
- La revisión estática de T19 no encontró bloqueos síncronos en código de producción ni trabajo pesado en
  los hilos de interfaz; la única espera síncrona está en la herramienta de diagnóstico `SensorProbe`.
- No se añadieron cachés ni optimizaciones especulativas: para un PC y dos móviles, las medidas de diseño
  existentes se consideran suficientes. No se hicieron pruebas de carga formales.

## 11. Decisiones y limitaciones conocidas

- La telemetría solo está disponible con la sesión de Windows abierta y el agente en ejecución; el PC
  apagado, suspendido o sin sesión no tiene servicio.
- No hay acceso por Internet, nube, relay ni VPN. Las funciones dependen de estar en la misma red local.
- No se admite iOS, multiusuario, varios PC, creación de carpetas ni renombrado de archivos desde la app.
- La subida es secuencial; las descargas pueden ser simultáneas.
- La limpieza de temporales de Windows depende del ayudante elevado; si no está en marcha, esa categoría se
  muestra no disponible y el resto sigue funcionando.
- Los informes de historial son PDF sin gráficos; los gráficos de monitorización en vivo son independientes.
## 12. Documentación relacionada

- [Panel principal Android](android-app.md)
- [Archivos y transferencias Android](archivos-android.md)
- [Limpieza Android](limpieza-android.md)
- [Alertas Android](alertas-android.md)
- [Archivos en el PC](archivos-pc.md)
- [Limpieza en el PC](limpieza-pc.md)
- [Servicio de sensores](servicio-sensores.md)
- [Emparejamiento y API local](api-emparejamiento.md)
- [Protocolo de telemetría](protocol.md)
- [Seguridad](security.md)
- [Entorno y comprobaciones](entorno.md)
