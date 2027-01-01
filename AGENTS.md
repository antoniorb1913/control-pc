# AGENTS.md — Reglas del proyecto

> **Este documento se lee al principio de cada sesión, antes de tocar una sola línea de código.**
> Si una instrucción puntual del usuario entra en conflicto con lo que hay aquí, gana el usuario,
> pero se avisa y se propone actualizar este archivo en el mismo momento.

---

## 1. Qué es este proyecto

**Control PC**: aplicación personal para monitorizar el hardware de un PC Windows y gestionar sus archivos y limpieza desde dos móviles Android (uno fijo en el escritorio y otro personal), conectados a la misma red local.

| Dato | Valor |
|---|---|
| Nombre | **Control PC** (agente de escritorio e instalador) · **MonitorPro** (app Android) |
| Usuarios reales | El propietario del PC, programador web junior. Un solo usuario y un solo PC. |
| Uso | Privado / personal |
| Plataformas | PC con Windows 11 (servicio de sensores + agente WPF) y dos móviles Android (app Kotlin/Compose). |
| Acceso | Solo red local del hogar. Sin acceso desde Internet. |
| Idioma de la interfaz | **Español**, sin excepciones |
| Idioma del código | Inglés para identificadores; comentarios y textos de UI en español |

El MVP cubre monitorización en tiempo real (temperaturas, cargas, frecuencias, voltajes, RPM, memoria, discos, red y salud), historial y gráficas, informes descargables del historial, alertas locales, explorador de carpetas autorizadas, transferencias reanudables entre cada móvil y el PC, y limpieza segura en el PC de la papelera de reciclaje, Descargas y temporales del usuario y de Windows. La app Android tiene un panel principal con Monitorización, Transferencia de archivos y Limpieza; Monitorización usa perfiles con gráficos configurables. La limpieza de temporales de Windows se hace con un ayudante elevado acotado, sin red. Quedan fuera: Internet, nube, transferencias directas entre móviles, limpieza del móvil, control de ventiladores, shell remoto, iOS, multiusuario, varios PC, limpieza de otras rutas del sistema fuera de las categorías definidas, la descripción de la BIOS y la velocidad instantánea de lectura/escritura NVMe.

### 1.1. La regla que manda sobre todas las demás

> **Si una decisión técnica mejora la elegancia pero empeora la simplicidad para quien lo va a usar,
> se descarta. Primero que funcione y se entienda; después que sea bonito por dentro.**

### 1.2. Regla fija: el repositorio se revisa siempre

> **Cada vez que el usuario dice que ha subido algo, el repositorio se revisa antes de empezar
> nada más.** No se pregunta "¿lo has subido?" ni se da por hecho: se ejecutan las comprobaciones
> del apartado 6.8 y se cuenta el resultado. Esta regla no se olvida ni se salta por prisa.

---

## 2. Stack tecnológico

### 2.1. Decisión

| Capa | Tecnología | Versión |
|---|---|---|
| Servicio de sensores (PC) | C#/.NET + LibreHardwareMonitor + PawnIO | .NET SDK 10.0.405 (`global.json`); LHM 0.9.6; PawnIO 2.2.0.0; Microsoft.Extensions.Hosting.WindowsServices 10.0.16 |
| Agente de escritorio | C#/.NET + WPF + WinForms (bandeja) + ASP.NET Core/Kestrel | .NET SDK 10.0.405 |
| Herramientas Android | JDK + Android SDK | JDK 21.0.13.1; plataforma Android 37.2; build-tools 36.0.0 |
| Cliente móvil | Kotlin + Jetpack Compose + Material 3 | Kotlin 2.5.0; AGP 9.5.3; Gradle 9.9.4; Compose BOM 2026.12.00; compileSdk 37.2; CameraX 1.7.0; OkHttp 5.5.1; ZXing 3.5.4; kotlinx.serialization 1.13.0; protobuf-javalite 4.37.0; Room 2.8.5; KSP 2.3.15 |
| Datos | SQLite en modo WAL | SQLite 3; Microsoft.Data.Sqlite 10.0.16 (fijado en T05) |
| Contrato y transporte | REST/JSON + WebSocket binario con Protobuf sobre TLS | API `/api/v1`; Proto3; TLS 1.2 o superior |
| Tests PC | **xUnit** + `HttpClient` sobre Kestrel en las pruebas de API | xUnit 2.9.3; Microsoft.NET.Test.Sdk 17.14.1 |
| Tests Android | JUnit + Compose UI Test + MockWebServer | JUnit 4.13.2; androidx.test.ext:junit 1.3.0; Compose BOM 2026.12.00; MockWebServer/okhttp-tls 5.5.1; kotlinx-coroutines-test 1.11.0 |
| Calidad | `dotnet format`, analizadores .NET, `ktlint`, `detekt`, Android Lint | ktlint plugin 15.0.1; detekt 2.0.0-alpha.8; configurados en T02 |
| CI | GitHub Actions (Windows y Ubuntu) + Dependabot + CodeQL (C#) + Dependency Review | Configurada en T02; endurecida en T40 |
| Instalador | Inno Setup 6.7.3 | Decidido en ADR-0003 (T18); instalado en el perfil de usuario para construir el instalador |

### 2.2. Por qué este stack y no otro

- **C#/.NET en el PC y no Python, Node o Rust.** LibreHardwareMonitor está hecho en .NET. Un único ecosistema cubre la lectura de sensores, el servicio de Windows, WPF, Kestrel y xUnit. Rust/Tauri o Python obligarían a puentear o reescribir la parte más delicada.
- **WPF y no WinUI 3 o Electron.** WPF es maduro, ligero y tiene integración sencilla con la bandeja del sistema. La UI de escritorio es principalmente configuración, estado y emparejamiento; el panel principal está en el móvil. WinUI 3 solo se reconsideraría si WPF se queda corto. Electron se descarta por peso.
- **Dos procesos principales y un ayudante acotado.** Los dos procesos elevados permanentes son servicios acotados: el servicio de sensores, sin red ni acceso a archivos del usuario, y el ayudante de temporales de Windows, sin red y con una lista cerrada de operaciones. El agente que atiende la red, los archivos y la interfaz corre con permisos normales. Así se reduce el daño posible de un fallo.
- **Kotlin + Compose y no Flutter en el MVP.** El cliente es Android por ahora. Kotlin/Compose da integración directa con servicio en primer plano, notificaciones locales, Keystore, TLS, widgets y el sistema de archivos. El protocolo y la API son independientes del cliente, así que un futuro cliente iOS no obliga a rehacer el servidor.
- **Kotlin 2.5.0, Gradle 9.9.4 y AGP 9.5.3.** Es la combinación actual compatible con `compileSdk` 37.2 y Compose BOM 2026.12.00. Kotlin se integra con AGP 9 (built-in Kotlin), por lo que no se aplica el antiguo plugin `kotlin-android`.
- **OkHttp, ZXing, CameraX, Room y Protobuf lite en Android.** OkHttp cubre HTTPS y WebSocket con un trust manager que fija la huella del certificado; ZXing lee QR sin Google Play Services; CameraX integra la cámara con el ciclo de vida; Room 2.8.5 guarda la caché local del historial con esquema exportado y KSP 2.3.15 como procesador de anotaciones; Protobuf lite usa el mismo contrato que el PC sin añadir la biblioteca completa. No se añadieron Hilt, Retrofit ni ML Kit para este alcance.
- **ktlint y detekt 2.0.0-alpha.8.** ktlint cubre el formato y detekt el análisis estático. Detekt 2.0 sigue en pre-release, pero es la línea compatible con Kotlin 2.5 y AGP 9; 1.23.8 no soporta este toolchain. La versión queda fijada y cualquier actualización se prueba antes.
- **LibreHardwareMonitor + PawnIO y no un driver propio ni WinRing0.** LHM es la base mantenida para leer hardware y PawnIO sustituye a WinRing0. No se escribe un driver de kernel propio.
- **SQLite y no un servidor de base de datos.** Todo es local, de un solo usuario y un solo PC. No hay que administrar un servicio extra.
- **REST/JSON + WebSocket con Protobuf y no solo JSON para todo.** La telemetría en vivo viaja en binario y por delta; la configuración, el emparejamiento, los archivos y las operaciones administrativas quedan en REST, más fácil de depurar y de versionar.
- **Sin nube, relay ni VPN.** El usuario está delante del PC cuando lo usa y lo apaga cuando se va. Añadir infraestructura remota solo aumentaría el riesgo y el trabajo sin aportar valor.

---

## 3. Arquitectura y estructura de carpetas

```text
Android (Kotlin/Compose)
   │  HTTPS + WSS sobre TLS · red local privada
   ▼
Agente de escritorio (WPF + Kestrel, usuario normal)
   ├── named pipe local (solo lectura) ──► Servicio de sensores (elevado, sin red ni archivos)
   ├── SQLite: historial, alertas y auditoría
   └── archivos y limpieza; Windows Temp con ayudante elevado acotado
```

- **Servicio de sensores.** Se instala como servicio de Windows, arranca con el sistema y, junto con el ayudante de limpieza, es uno de los dos componentes elevados de forma permanente. Lee con LibreHardwareMonitor y PawnIO. Expone catálogo y lecturas por named pipe local con ACL y comprobación de sesión activa. No abre puertos, no accede a archivos del usuario y no acepta comandos de escritura. El contrato del pipe, los IDs estables y los estados están en `docs/servicio-sensores.md`.
- **Agente de escritorio.** Se inicia manualmente; desde T34 la pestaña Estado permite activar Iniciar con Windows (desactivado por defecto), que lo abre al iniciar sesión. Incluye la API local, el emparejamiento, el motor de alertas, SQLite, el explorador de archivos, la limpieza y la interfaz WPF. Es el único componente que escucha en la red. Con el agente abierto y la sesión bloqueada sigue funcionando; con el PC apagado, suspendido o la sesión cerrada no hay servicio. Al abrirse, inicia los servicios de sensores y limpieza si están parados.
- **API y autenticación.** TLS obligatorio. El emparejamiento se hace con un QR generado en el PC: huella del certificado, dirección, puerto y código temporal de un solo uso. Cada móvil recibe una credencial propia, revocable y con permisos separados de monitorización, archivos y limpieza. El móvil fija la huella del certificado y guarda su credencial en Android Keystore.
- **Contrato.** REST/JSON y WebSocket se versionan bajo `/api/v1`. Los mensajes de telemetría usan Protobuf y el contrato de `/protocol` es la fuente de verdad para PC y Android.
- **Datos y operaciones.** La telemetría se lee a 1 Hz por defecto; las alertas se evalúan con valores en bruto y el historial guarda agregados con mínimo, máximo y media. Las operaciones de archivos y borrado usan el token de Windows del usuario. Los detalles de seguridad están en el apartado 4.
- **Telemetría en vivo.** Desde T07 el agente consulta el catálogo y las lecturas del pipe a 1 Hz. Desde T10 el sondeo arranca al iniciar el agente para alimentar el historial aunque no haya clientes WebSocket conectados. Añade los volúmenes lógicos de Windows y publica instantáneas y deltas por WebSocket binario en `/api/v1/telemetry`. El hub y los clientes generados se apoyan en `protocol/controlpc/v1/telemetry.proto`; las clases C# se generan en Core y no se editan a mano. El contrato está en `docs/protocol.md`.
- **Alertas en el PC.** Desde T12 el agente evalúa reglas configuradas en `appsettings.json` sobre las mismas muestras que el historial, con umbral, duración, histéresis, cooldown y horas de silencio. Guarda los eventos `raised` y `cleared` en la tabla `alert_events` de SQLite y los expone en `GET /api/v1/alerts/events` con permiso `monitor` para que T13 los consuma. El detalle está en `docs/alertas-pc.md`.
- **Alertas locales en Android.** Desde T13 la app ofrece `Ajustes` → `Alertas locales` con un `Modo vigilancia` opcional. El servicio en primer plano consulta `/api/v1/alerts/events` con cursor persistente, muestra notificaciones locales para `raised` y las retira con `cleared`, respeta `quietHours` y no usa push ni Internet. En T25, si el usuario dejó el modo activado, la vigilancia se relanza tras reiniciar el móvil o actualizar la app, y Ajustes guía la exención de optimización de batería y el autoarranque del fabricante. El detalle está en `docs/alertas-android.md`.
- **Archivos en el PC.** Desde T14 el agente permite autorizar carpetas locales desde la pestaña Archivos y expone una API con permiso `files` para listar, leer metadatos, descargar con `Range`, subir por bloques reanudables con SHA-256, enviar a la papelera de Windows y consultar el historial de transferencias de cada dispositivo y borrar sus transferencias terminadas. Las raíces solo se gestionan en el PC, se rechazan las rutas reparseadas y los temporales de subida no se publican hasta verificar su hash. El contrato está en `docs/archivos-pc.md`.
- **Limpieza en el PC.** Desde T16 el agente incluye la pestaña Limpieza con vista previa, selección y confirmación de cuatro categorías fijas: papelera de reciclaje, Descargas, temporales del usuario y temporales de Windows. La API con permiso `cleanup` expone `GET /api/v1/cleanup/preview` y `POST /api/v1/cleanup/execute`; la confirmación está ligada al dispositivo, caduca a los cinco minutos y se consume una sola vez. Se omite lo bloqueado y se informa, se conservan las carpetas raíz, no se siguen enlaces y se audita la ejecución. Los temporales de Windows los limpia un ayudante elevado separado, sin red y con operaciones fijas. El detalle está en [docs/limpieza-pc.md](docs/limpieza-pc.md).
- **Archivos en Android.** Desde T15 el panel abre un explorador de archivos de Transferencia con selector de modos Inicio/Descargar/Subir y detalle; en la revisión de T24 la cabecera muestra **Volver** y el título; en horizontal el menú lateral de modos está siempre visible (con etiquetas compactas en pantallas estrechas) y solo cambia el contenido de la derecha: Inicio, navegador o detalle; en vertical, T33 lo sustituye por una barra segmentada superior y el contenido ocupa todo el ancho. El navegador no muestra pestañas propias y, sin permiso de archivos o de red local, el selector de modos queda deshabilitado. El navegador es compacto sobre las raíces autorizadas del PC, permite seleccionar varios archivos para descargarlos a la vez y el historial terminado se puede borrar desde Android sin borrar archivos. Durante una subida o descarga activa, la pantalla muestra un pop-up centrado de progreso con el fondo oscurecido y desenfocado, con botones **Ocultar** y **Cancelar**; las tareas locales usan **Cancelar** en lugar de **Quitar**. Las subidas usan una cola persistente por emparejamiento, se calculan con SHA-256, se envían por bloques reanudables y piden confirmación cuando el PC informa de un conflicto; cada descarga usa su propio temporal y `Range`, y el borrado pide confirmación antes de enviar a la papelera de Windows. No hay transferencias entre móviles ni permisos nuevos de almacenamiento. En T24 la tarjeta del panel pasó a ser estática y ya no muestra el resumen dinámico. Desde T26, mientras hay una transferencia activa, un servicio en primer plano `dataSync` mantiene vivo el proceso con una notificación de progreso y cancelación; si se cierra la app por completo, la transferencia se detiene y solo se conservan las subidas pendientes en la cola. El detalle está en `docs/archivos-android.md`.
- **Limpieza en Android.** Desde T17 la pantalla de limpieza pide una vista previa al PC, resume bytes y archivos, desglosa las cuatro categorías en una cuadrícula, permite seleccionarlas, pide confirmación explícita y ejecuta la limpieza con un pop-up bloqueante; al terminar muestra el resultado y vuelve a consultar la vista previa. La app maneja estados de carga, vacío, error, permiso `cleanup` ausente y permiso de red local ausente, y solo limpia el PC. Usa la API de T16 con el token de confirmación de un solo uso. En T24 la tarjeta del panel pasó a ser estática y ya no muestra el tamaño que se puede liberar. El detalle está en [docs/limpieza-android.md](docs/limpieza-android.md).
- **Instalador Windows.** Desde T18 `installer/ControlPc.iss` y `installer/build.ps1` generan un ejecutable de instalación con Inno Setup 6.7.3. Instala en `Program Files` el agente, el servicio de sensores y el ayudante, publicados como self-contained; registra los dos servicios con arranque automático y crea las reglas de firewall de TCP 54444 y UDP 5353 limitadas a red privada y subred local. Concede a los usuarios interactivos permiso para iniciar solo esos dos servicios, no para detenerlos ni reconfigurarlos, de modo que el agente pueda levantarlos al abrirse. No crea el arranque del agente con la sesión: retira el acceso de inicio común que dejaba T18 y la app ofrece Iniciar con Windows en el registro del usuario. También comprueba PawnIO, evita instalar con el agente abierto y desinstala servicios, reglas, accesos directos, el valor de inicio del usuario y archivos conservando los datos de usuario. El detalle está en [docs/instalador.md](docs/instalador.md) y [ADR-0003](docs/adr/0003-instalador-windows.md).
- **Cliente Android.** La base de T08 descubre el PC por mDNS, empareja por QR, fija la huella del certificado, guarda el token en Android Keystore y mantiene el WebSocket de telemetría con reconexión. En T20 el panel principal pasa a ser una pantalla horizontal con tres tarjetas (Monitorización, Transferencia de archivos y Limpieza), modo inmersivo, un botón de Ajustes en la esquina superior derecha y navegación con vuelta atrás; la pantalla de conexión, accesible desde Ajustes, conserva el emparejamiento, el descubrimiento y la desvinculación. En T21 Monitorización añade perfiles, selector de hardware y sensor con el grupo de Unidades, gráficos circulares, barras y líneas, cambio de sensor de un gráfico existente, color con degradado, título personalizado, fondo negro en la visualización de gráficos, rangos, unidades, una disposición libre editable y persistente con posición y tamaño independientes por gráfico, arrastre desde cualquier punto del gráfico y redimensionado desde el asa inferior derecha, una gestión de perfiles con nombre editable y lista de sus gráficos y una vista de solo gráficos a pantalla completa con la edición de los gráficos dentro. En T11 se añadió la pantalla de historial con los gráficos del perfil seleccionado, rangos de 1 h, 6 h, 24 h y 7 días, caché Room por rango y sensor, y estados de carga, vacío, error y datos guardados; desde T22 esa pantalla de gráficos ya no está accesible. En T22 el botón Historial abre directamente un informe de historial en PDF con selección manual de hasta 32 sensores, presets o fechas personalizadas, resolución automática y sin gráficos; el botón se muestra también con perfiles vacíos y el PDF se guarda en Descargas en Android 10 o superior (carpeta privada de la app en versiones anteriores). En T24 se renueva el panel principal: cabecera de marca MonitorPro con indicador de conexión y botón de Ajustes, resumen real de CPU, RAM y almacenamiento con estado de salud e iconos vectoriales basados en la referencia, tres tarjetas estáticas más altas con iconos 3D PNG y sin barra de actualización; el panel deja de pedir el historial de transferencias y la vista previa de limpieza al mostrarse. Los iconos son recursos propios; los originales están en `docs/iconos` y la app usa recortes. El APK se instala como **MonitorPro** y usa el logo del proyecto como icono; el agente de escritorio, el instalador y el identificador del paquete conservan Control PC. Cada móvil tiene su propia credencial y su propio historial de transferencias; las transferencias son solo entre ese móvil y el PC, sin nube ni móvil a móvil. Los permisos de red local en Android 17 y de cámara se piden en uso. El detalle está en `docs/android-app.md`.
- **Resumen de salud y frescura (T27).** El resumen del panel muestra la edad de la última telemetría y pasa a «Datos atrasados» cuando no llegan muestras nuevas; el indicador de la cabecera deja de mostrar «En vivo» en ese caso. El detalle está en `docs/android-app.md`.
- **Accesibilidad y modo inmersivo (T29).** El modo inmersivo sigue activo por defecto, pero Ajustes permite mostrar siempre las barras del sistema; con TalkBack o exploración táctil activos se muestran automáticamente. El botón de Ajustes amplía su área táctil a 48 dp y los interruptores llevan descripción de accesibilidad. El detalle está en `docs/android-app.md`.
- **Redescubrimiento del PC (T30).** Si el PC cambia de IP o vuelve a aparecer, la app lo localiza por mDNS y actualiza host y puerto del emparejamiento solo después de verificar la huella fijada del certificado y que el PC acepte el token en `GET /api/v1/me`. El descubrimiento se refresca al volver a primer plano y cuando falla la reconexión de telemetría. No cambia la identidad y no añade permisos. El detalle está en `docs/android-app.md`.
- **Transferencia de perfiles (T31).** Monitorización añade `Transferir` para exportar todos los perfiles a un JSON versionado e importarlos mediante el selector de archivos de Android. La importación valida formato, versión y límites, y añade perfiles con identificadores nuevos y nombres únicos sin borrar los locales. El archivo no contiene credenciales ni datos del PC y no se añaden permisos. El detalle está en `docs/android-app.md`.
- **Release firmada (T32).** El build de release activa R8 y la reducción de recursos y se firma con un keystore local fuera del repositorio, referenciado desde un `keystore.properties` ignorado por Git. La CI no tiene la clave y no firma releases. `proguard-rules.pro` conserva los campos oneof de `protobuf-javalite`. La release no se instala encima de la build de depuración: requiere exportar perfiles, desinstalar, reemparejar e importar. El detalle está en `docs/android-app.md`.
- **Disposición vertical (T33).** En vertical, Transferencia sustituye el menú lateral por una barra segmentada superior y el contenido ocupa todo el ancho. Monitorización deja la cabecera solo con **Volver** y el título; la tira de perfiles lleva un botón **+** y el menú **Opciones** con **Historial** y **Transferir**; **Renombrar** y **Eliminar perfil** se muestran debajo. **Añadir gráfico** queda al final de la lista de gráficos en ambas orientaciones. En vertical se añade más espacio bajo la cabecera de las pantallas interiores (Monitorización, Transferencia, Limpieza, Ajustes e Informe) y las tres tarjetas del panel son más bajas; el modo horizontal no cambia. El detalle está en `docs/android-app.md`.
- **Arranque manual, servicios e icono del agente (T34).** El agente de escritorio no se inicia con Windows por defecto. En la pestaña Estado, Inicio con Windows escribe o borra el valor `Control PC` de `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`, con la ruta del ejecutable actual entre comillas, y desactivado por defecto. El instalador elimina el acceso de inicio común de T18 y el desinstalador borra ese valor. Al abrir el ejecutable manualmente, se muestra y se activa la ventana principal en primer plano; el agente es WinExe y no abre terminales. Si los servicios de sensores o limpieza están parados, el agente los inicia al abrirse sin elevarse, usando el permiso de inicio limitado que concede el instalador; los servicios siguen siendo procesos independientes y no se detienen al cerrar la app. Antes de completar la carga espera a que el servicio de sensores responda por su canal, para no consultarlo antes de que su pipe esté listo. Cerrar la ventana con la X la oculta en la bandeja sin mostrar notificación ni sonido; la ventana no tiene pie ni botón Salir. Al salir desde la bandeja, el agente cierra primero las conexiones WebSocket activas y acota el apagado de la API para no agotar el tiempo de espera. El ejecutable, la ventana, la bandeja de notificaciones y el instalador usan el logo del proyecto (`src/pc/DesktopAgent/Assets/ControlPc.ico`). Los servicios siguen siendo automáticos y sin ventana. El detalle está en `docs/app-escritorio.md`, `docs/iconos/README.md`, `docs/instalador.md` y `docs/security.md`.
- **Endurecimiento de canales locales (T37).** Los named pipes de `SensorService` y `CleanupHelper` solo atienden conexiones de la sesión de consola activa. Antes de leer la petición, el servidor obtiene la sesión del cliente con `GetNamedPipeClientSessionId` y la compara con `WTSGetActiveConsoleSessionId`; si no coinciden, cierra la conexión. La ACL local existente se conserva y las pruebas inyectan el validador para no depender de la sesión del entorno. El agente debe ejecutarse en la sesión activa; el detalle está en `docs/security.md`.
- **Errores controlados en SensorProbe (T38).** La sonda captura el acceso denegado al pipe del servicio y cualquier excepción no prevista de `Main`, escribe el error por consola y devuelve un código distinto de cero; no deja que Windows muestre un diálogo de error. No cambia los comandos de la sonda. El detalle está en `docs/validacion-sensores.md`.
- **Seguridad de la CI (T40).** Las acciones de GitHub se fijan a un SHA de commit y cada trabajo usa solo los permisos de token que necesita. La CI ejecuta formato, compilación y pruebas de PC y Android; CodeQL analiza C# en push a `main`, PR y semanalmente. El análisis de Kotlin está desactivado temporalmente porque CodeQL 2.27.7 no soporta Kotlin 2.5.0; Android se cubre con ktlint, detekt y Android Lint. Dependabot vigila Actions, NuGet y Gradle; la revisión de dependencias bloquea vulnerabilidades altas en las PR y requiere Dependency graph activado. La CI no recibe la clave de firma de Android ni firma releases. Las alertas y actualizaciones de seguridad de Dependabot se activan también en los ajustes del repositorio. El detalle está en `docs/security.md`.
- **Modo tablero (T42).** `Ajustes` añade un interruptor opcional, desactivado por defecto, que mantiene la pantalla encendida mientras la app está en primer plano, también sin cargador, mediante `FLAG_KEEP_SCREEN_ON`. Avisa del consumo de batería y del calentamiento; al pasar a segundo plano o pulsar el botón de encendido la pantalla puede apagarse. El detalle está en `docs/android-app.md`.
- **Nombre del APK final (T43).** El build de release genera `MonitorPC.apk`; la app instalada sigue mostrándose como MonitorPro. El build de depuración conserva `app-debug.apk`.
- **Diagnóstico de sensores.** `SensorProbe` es una herramienta de consola para desarrolladores; enumera hardware y sensores reales con LHM y permite consultar el named pipe del servicio (`--pipe status|catalog|snapshot`). No forma parte del servicio en ejecución. Los resultados y limitaciones están en `docs/validacion-sensores.md` y `docs/servicio-sensores.md`.

### Estructura objetivo del repositorio

```text
control-pc/
├── AGENTS.md
├── README.md
├── THIRD_PARTY_NOTICES.md        # avisos y licencias de terceros (T19)
├── global.json
├── Directory.Build.props
├── Directory.Packages.props
├── docs/
│   ├── tareas.md
│   ├── HISTORIAL.md
│   ├── entorno.md
│   ├── validacion-sensores.md
│   ├── servicio-sensores.md
│   ├── api-emparejamiento.md
│   ├── app-escritorio.md
│   ├── android-app.md
│   ├── iconos/                  # PNG 3D de las tarjetas, interiores y logo de la app (T24)
│   ├── architecture.md          # arquitectura general (T19)
│   ├── protocol.md              # contrato de telemetría (T07)
│   ├── historial-pc.md          # contrato de historial y API (T10)
│   ├── alertas-pc.md            # contrato de alertas en el PC (T12)
│   ├── alertas-android.md       # notificaciones locales y modo vigilancia (T13)
│   ├── archivos-pc.md           # contrato de archivos y transferencias del PC (T14)
│   ├── archivos-android.md      # archivos y transferencias en Android (T15)
│   ├── limpieza-pc.md           # limpieza del PC y ayudante de Windows Temp (T16)
│   ├── limpieza-android.md      # tarjeta y pantalla de limpieza en Android (T17)
│   ├── instalador.md            # instalador de Windows, servicios y firewall (T18)
│   ├── security.md              # modelo de amenazas y controles (T19)
│   └── adr/
├── protocol/
│   └── controlpc/v1/
├── src/
│   ├── pc/
│   │   ├── ControlPc.sln
│   │   ├── Core/
│   │   ├── CleanupHelper/
│   │   ├── SensorService/
│   │   ├── DesktopAgent/
│   │   └── SensorProbe/
│   └── android/
│       ├── settings.gradle.kts
│       ├── build.gradle.kts
│       ├── gradle.properties
│       ├── gradlew
│       ├── gradlew.bat
│       ├── gradle/
│       │   ├── libs.versions.toml
│       │   └── wrapper/
│       ├── config/detekt/detekt.yml
│       └── app/
├── tests/
│   └── pc/
│       ├── Core.Tests/
│       ├── DesktopAgent.Tests/
│       ├── SensorProbe.Tests/
│       └── SensorService.Tests/
├── scripts/
│   └── use-toolchain.ps1
├── installer/
│   ├── ControlPc.iss
│   ├── build.ps1
│   └── scripts/
│       └── ControlPc.InstallActions.ps1
├── .github/
│   ├── dependabot.yml
│   └── workflows/
│       ├── ci.yml
│       ├── codeql.yml
│       └── dependency-review.yml
├── .editorconfig
├── .gitattributes
└── .gitignore
```

Las pruebas Android viven en las rutas estándar de Gradle dentro de `src/android/app` (`src/test` y `src/androidTest`). En `tests/pc` están `Core.Tests`, `DesktopAgent.Tests`, `SensorProbe.Tests` y `SensorService.Tests`; las pruebas de API de `DesktopAgent.Tests` usan Kestrel real en loopback. Las pruebas de T34 cubren el registro de inicio con un almacén simulado, sin tocar HKCU, el arranque de los servicios con un control simulado, la espera de disponibilidad del servicio de sensores con un servicio simulado y el cierre de la API con un WebSocket activo; el icono del ejecutable, la ventana, el instalador y la bandeja se comprueban a mano. La interfaz WPF de escritorio se comprueba a mano y sus servicios (runtime, QR y red) se cubren con pruebas unitarias en T06; las pruebas de interfaz, Keystore y panel de Android se han ido añadiendo en T08, T09, T20, T21, T22, T24, T27, T29, T30, T31 y T33, las de historial en T11, las de alertas locales en T13, las de archivos del PC en T14, las de limpieza del PC en T16 y las de archivos Android en T15 y T23, y las de limpieza Android en T17; se ejecutan en un móvil real cuando está disponible. Las pruebas instrumentadas de Android se lanzan con `adb install -r` y `adb shell am instrument`; no se usa `connectedDebugAndroidTest` sobre un móvil con datos que conservar, porque desinstala la app y borra sus preferencias locales, incluido el emparejamiento. El instalador Windows se comprueba manualmente con administrador. El código generado a partir de los `.proto` no se edita a mano. No se crean directorios nuevos fuera de este árbol sin actualizar este archivo.

---

## 4. Seguridad — el proyecto tiene que ser robusto

Aunque sea de uso personal y solo se use en la red local, se trata como si fuese público: cualquier dispositivo de la red podría intentar llegar a él y un fallo no debe permitir leer o borrar archivos, ejecutar comandos ni salir de la LAN. La seguridad es una restricción de diseño, no una tarea del final.

### Superficie de red

- El agente escucha solo en la interfaz de una red privada local. En una red pública no se expone la API y se muestra un aviso claro.
- La regla del firewall de Windows limita el acceso al perfil privado y a la subred local.
- Prohibidos el port forwarding, UPnP, NAT-PMP, VPN, relay, cuentas en la nube y cualquier petición saliente a Internet.
- mDNS publica solo nombre e identificador no sensibles. El descubrimiento sirve para encontrar el PC, nunca para autenticarlo.
- Android declara el permiso `INTERNET` porque los sockets locales lo necesitan, pero la app no debe hacer tráfico fuera de la LAN. El tráfico en claro queda desactivado en Android. En Android 17 declara y pide `ACCESS_LOCAL_NETWORK` en tiempo de ejecución; `CAMERA` solo se usa para leer el QR.

### Emparejamiento y autenticación

- El emparejamiento solo existe mientras el usuario abre esa pantalla en el PC. El QR caduca en 2 minutos, es de un solo uso, tiene límite de intentos y no hay contraseña por defecto.
- TLS 1.2 o superior con un certificado local. La huella se incluye en el QR y el móvil la fija; si el certificado cambia, hay que volver a emparejar.
- Cada dispositivo recibe un token aleatorio de 256 bits. En el PC se guarda solo su hash. El token tiene permisos separados de monitorización, archivos y limpieza, se puede revocar desde el PC y viaja en la cabecera `Authorization`, nunca en la URL ni en logs.
- Todas las rutas salvo el emparejamiento exigen autenticación. Las respuestas de salud no revelan datos sensibles.
- La interfaz de escritorio lista los dispositivos emparejados y permite revocarlos. La revocación cierra también las conexiones WebSocket activas del dispositivo.

### Mínimo privilegio

- El servicio de sensores y el ayudante de limpieza se instalan como servicios de Windows con arranque automático. El primero no tiene red ni acceso a archivos del usuario; el segundo no tiene red y solo acepta una lista cerrada de operaciones sobre `%SystemRoot%\Temp` por un named pipe local. El agente que atiende la red nunca se ejecuta como administrador. Desde T34 el instalador añade a esos dos servicios un permiso de solo inicio para los usuarios interactivos, no de parada ni de configuración, para que el agente pueda iniciarlos si están parados al abrirse. En desarrollo, el ayudante también puede iniciarse a mano con permisos de administrador. Desde T37 ambos named pipes comprueban que el cliente pertenece a la sesión de consola activa antes de leer la petición; una conexión de otra sesión se cierra sin responder.
- El agente de escritorio nunca solicita administrador para leer, mover, subir o borrar archivos del usuario. No puede usar el servicio de sensores ni el ayudante de limpieza para saltarse permisos.
- Prohibido ejecutar comandos del sistema, PowerShell, scripts o binarios arbitrarios desde la API. Los archivos subidos nunca se ejecutan ni se abren automáticamente.
- El instalador pide elevación solo para lo imprescindible: servicio de sensores, ayudante de limpieza, sus registros y la regla de firewall. No instala componentes ocultos.

### Archivos y borrado

- Las raíces permitidas se eligen en el PC. Por defecto no se expone todo el disco; añadir una unidad requiere confirmación local.
- Toda ruta se normaliza y se comprueba que queda dentro de una raíz autorizada antes de leer, escribir o borrar. Se bloquean `..`, enlaces simbólicos, junctions y cualquier ruta reparseada que pueda escapar.
- Las subidas se escriben primero en un archivo temporal, se verifica su SHA-256 y solo entonces se mueven al destino. No se sobrescribe por defecto, se comprueba el espacio libre y se aplican límites de tamaño.
- Borrar desde el explorador envía el archivo a la papelera de Windows. La limpieza permanente puede actuar sobre las categorías definidas en el PC (papelera de reciclaje, Descargas y temporales del usuario y de Windows), con vista previa, confirmación explícita, omisión de archivos bloqueados y registro de auditoría.
- Vaciar la papelera es irreversible y exige confirmación clara. La limpieza de temporales de Windows solo se ejecuta a través del ayudante elevado acotado. En el MVP no se tocan otras rutas del sistema fuera de las categorías definidas.

### Secretos, datos y dependencias

- Los secretos se guardan con DPAPI en Windows y Android Keystore en el móvil. Nunca se escriben en logs, errores, capturas ni repositorios.
- La clave de firma de release de Android se guarda fuera del repositorio y se referencia desde un archivo local ignorado por Git; nunca se versiona. Debe conservarse una copia segura, porque perderla obliga a desinstalar para actualizar.
- Los logs son estructurados y no incluyen tokens, contraseñas, contenido de archivos ni rutas completas innecesarias. La auditoría de operaciones destructivas es local.
- No hay telemetría, analítica ni servicios de terceros. Las dependencias se fijan con lockfile y se revisan por licencia y procedencia. LibreHardwareMonitor y DiskInfoToolkit son MPL 2.0: sus avisos se conservan y se cumple la licencia si se distribuye. Microsoft.Data.Sqlite y System.Management son MIT; Google.Protobuf 3.37.0 es BSD-3-Clause; SQLitePCLRaw 2.1.14 y Common.Logging 3.4.1 son Apache-2.0; Grpc.Tools 2.86.0 es Apache-2.0 y solo se usa en compilación; Makaretu.Dns.Multicast.New 0.38.0 y Makaretu.Dns.New 3.1.2 son MIT; Net.Codecrete.QrCodeGenerator 3.2.1 es MIT. La bandeja usa NotifyIcon de WinForms, incluido en el runtime Windows Desktop. En Android, AndroidX (Core, Activity, Lifecycle, CameraX y Room), Kotlinx Coroutines, Kotlinx Serialization, OkHttp (incluidos MockWebServer y okhttp-tls en pruebas), ZXing, AndroidX Test/Espresso y Compose UI Test son Apache-2.0; Room 2.8.5 y KSP 2.3.15 son Apache-2.0; JUnit 4.13.2, solo en pruebas, es EPL-1.0; protobuf-javalite, protoc y el plugin de Gradle de Protobuf son BSD-3-Clause, y `protoc` y el plugin solo se usan en compilación.
- El repositorio de GitHub es público por decisión del usuario. Ningún secreto, IP privada, nombre de equipo, ruta personal ni captura con datos reales puede entrar en código, documentación, tests o ejemplos.
- Cualquier necesidad que no pueda cumplirse sin romper estas reglas se detiene y se consulta al usuario. El modelo de amenazas se documenta en `docs/security.md`.

---

## 5. Calidad de código

Lo que se espera de cada archivo que se escriba, como lo haría alguien con 20 años de oficio:

- **Claridad antes que ingenio.** Nombres descriptivos, funciones cortas con un solo propósito y sin abstracciones prematuras. Los identificadores van en inglés; los comentarios y los textos de interfaz, en español. Un comentario explica una decisión o un motivo, no repite lo que ya dice el código.
- **Separación de responsabilidades.** Lectura de sensores, protocolo, reglas de negocio, persistencia e interfaz viven en capas distintas. Las composables de Compose y el code-behind de WPF no hacen E/S ni contienen reglas de negocio.
- **Concurrencia correcta.** Toda E/S es asíncrona y cancelable. Nunca se bloquea el hilo de interfaz. Las operaciones sobre archivos grandes se hacen por streaming, sin cargarlos en memoria.
- **Errores explícitos.** No hay `catch` vacíos ni errores silenciosos. Los mensajes que ve el usuario están en español y explican qué falló y qué puede hacer. Los errores internos llevan contexto en el log, sin secretos. En seguridad se falla cerrado.
- **Validación en el límite.** Todo dato que llega de la red, de una ruta o de un archivo se valida en el servidor. La app Android no es de fiar para decidir rutas, permisos ni límites.
- **Recursos y datos.** Se liberan streams, conexiones y handles. Las migraciones de base de datos son versionadas y no pueden perder historial ni configuración. Las fechas se manejan en UTC y las unidades son explícitas.
- **Pruebas de verdad.** La lógica nueva tiene pruebas unitarias. Un arreglo incluye una prueba que reproduce el fallo. La API y el protocolo tienen pruebas de contrato. Las pruebas unitarias no dependen de hardware real; lo que toca hardware o interfaz se comprueba a mano y se documenta.
- **Dependencias justificadas.** Versionadas, con lockfile y licencia revisada. Nada de librerías para lo que ya resuelve la plataforma. Los clientes generados de Protobuf no se editan a mano.
- **Sin restos.** No se deja código muerto, comentado, `TODO` sin tarea asociada, logs de depuración ni datos de ejemplo en producción. No se añaden microservicios, colas, brokers ni bases de datos extra sin necesidad real.
- **Formato y análisis estático.** En el PC, `dotnet format --verify-no-changes`, compilación sin warnings y `dotnet test` deben pasar limpios; los warnings se tratan como errores. En Android, `ktlintCheck`, `detekt`, `lintDebug` y `testDebugUnitTest` deben pasar limpios; Android Lint trata los warnings como errores. Los comandos exactos están configurados en T02 y documentados en el README.
- **Calidad visible.** La interfaz está en español, tiene estados de carga, vacío, error y desconectado, y no muestra códigos de error crudos al usuario.
- **Integración continua.** Cada PR ejecuta compilación, lint y tests de PC y Android en GitHub Actions, además de la revisión de dependencias; CodeQL analiza C# en `main`, en las PR y semanalmente. El análisis CodeQL de Kotlin está en pausa hasta que CodeQL soporte Kotlin 2.5.0; Android sigue cubierto por ktlint, detekt y Android Lint. Una PR no se fusiona con la CI en rojo. Las pruebas de hardware real no van en CI: van documentadas como comprobación manual.

En tareas exclusivamente de documentación, los checks de código se sustituyen por revisar enlaces, comandos y ejemplos.

---

## 6. Flujo de trabajo (obligatorio)

Este es el bucle de trabajo. **No se salta ningún paso.**

### 6.1. Al empezar cada sesión

1. Leer `AGENTS.md` (este documento) — **siempre, antes de nada**.
2. Leer `docs/tareas.md` para saber en qué punto estamos.
3. Leer `docs/HISTORIAL.md` para no repetir ni contradecir decisiones ya tomadas.
4. Proponer la siguiente tarea pendiente y esperar confirmación para empezar.

La propuesta incluye el identificador de la tarea, su objetivo, la rama asociada y las dependencias si las hay. No se toca código hasta que el usuario confirme. Si falta alguno de los documentos obligatorios, se avisa y se propone crearlo como primera tarea.

### 6.2. `docs/tareas.md` — el listado

Se crea al principio del proyecto con **todas las tareas**, ordenadas y con identificador (`T01`, `T02`...). Cada tarea tiene: id, nombre corto, descripción, estado y rama asociada. El formato es una tabla como esta:

```markdown
| ID | Nombre corto | Descripción | Estado | Rama |
|---|---|---|---|---|
| T03 | Pantalla principal | Dashboard inicial con sensores en vivo | pendiente | feat/T03-pantalla-principal |
```

Estados posibles: `pendiente` · `en curso` · `esperando validación` · `✅ confirmada` · `❌ bloqueada`.

El agente solo puede pasar una tarea a `en curso` cuando el usuario confirme que se empieza, a `esperando validación` cuando termine la implementación, a `❌ bloqueada` cuando exista un impedimento y a `✅ confirmada` cuando el usuario lo diga explícitamente según el apartado 6.4. La rama se asigna al crear la tarea y no se cambia.

### 6.3. Terminar una tarea

Cuando una tarea está implementada, **no se marca como terminada por mi cuenta**. Se dice así:

```text
✅ Tarea T03 terminada: <nombre>

Cómo comprobarlo:
1. <paso exacto>
2. <paso exacto>
3. <paso exacto>

Deberías ver: <resultado esperado, con detalle>
Si no aparece: <qué podría fallar y qué mirar>

¿Todo Ok?
```

La comprobación tiene que estar pensada para **alguien que no es técnico**: pasos numerados, qué botón pulsar, qué texto exacto debe aparecer. Se adapta al PC o al móvil según la tarea. Antes de enviar el mensaje, el agente ejecuta los checks locales que correspondan y deja constancia de que pasan. La tarea queda en estado `esperando validación`, nunca en `✅ confirmada`.

### 6.4. La confirmación

- Si el usuario responde **"si"**, **"sí"** o **"todo bien"** → la tarea está confirmada:
  1. Se marca `✅ confirmada` en `docs/tareas.md`.
  2. Se añade la entrada completa en `docs/HISTORIAL.md` (ver 6.5).
  3. Se entrega el bloque de git (ver 6.6).
- Si responde **cualquier otra cosa** → la tarea **no** se confirma. Se corrige sobre la misma rama y se vuelve a pedir la comprobación. No se abre tarea nueva para un arreglo de la misma tarea.
- **Nunca se da una tarea por buena sin que el usuario lo haya dicho explícitamente.**

El agente no crea ramas, no hace commit, no hace push y no abre ni fusiona PRs. El usuario es quien sube todo a GitHub; el agente solo indica los comandos y comprueba el repositorio cuando el usuario avisa (ver 6.8).

### 6.5. `docs/HISTORIAL.md` — el registro detallado

Una entrada por tarea confirmada, con **exactamente estos cinco campos**:

```markdown
## T03 — <Nombre de la tarea> · PR pendiente

1. **Nombre:** <nombre de la tarea>
2. **¿Qué hace y por qué?:** <qué se ha construido y qué problema resuelve>
3. **Dónde verlo (archivo y líneas):** `src/pc/DesktopAgent/Pairing/PairingService.cs` (líneas 42–78), `src/android/app/src/main/java/.../PairingScreen.kt` (líneas 10–35)
4. **Cómo comprobar que funciona:** <los mismos pasos que se dieron al usuario>
5. **Fecha de creación:** 2026-12-09
```

Las líneas de código se indican **de verdad**: se comprueban al escribir la entrada, no se estiman. El número de PR no es un campo adicional: se anota en el encabezado de la entrada. Al crearla se pone `PR pendiente` y, cuando GitHub asigne el número real, se sustituye por `PR #N`. La fecha usa el formato `AAAA-MM-DD`.

### 6.6. Git, ramas y PR (lo hace el usuario; yo solo indico)

**Una tarea = una rama = una PR.** Convención de nombres:

| Tipo | Formato | Ejemplo |
|---|---|---|
| Funcionalidad | `feat/T03-nombre-corto` | `feat/T03-pantalla-principal` |
| Arreglo | `fix/T07-error-mp3` | `fix/T07-error-mp3` |

Para tareas que no sean funcionalidad ni arreglo se usa el prefijo de Conventional Commits que corresponda (`docs/T01-...`, `chore/T02-...`, `refactor/T03-...`), manteniendo siempre el `Txx`.

**Orden recomendado:** crear la rama **antes** de empezar la tarea. Al proponer la tarea, el agente indica el nombre de rama; el usuario decide si la crea en ese momento. Si al terminar todavía no existe, el bloque final incluye el comando para crearla.

Al terminar y confirmar una tarea, se entrega un bloque listo para copiar y pegar:

1. **Nombre de la rama** a crear o usar.
2. **Comandos exactos** para actualizar `main`, crear la rama si todavía no existe, añadir los archivos, hacer commit y push.
3. **Mensaje de commit** en formato Conventional Commits (`feat: ...`, `fix: ...`, `docs: ...`). El tipo va en inglés y la descripción, en español.
4. **Título y descripción de la PR**, con el identificador de la tarea en el título. El número `#N` lo asigna GitHub al crearla; no se elige ni se inventa.

Esos comandos están pensados para que los ejecute el usuario. El agente no ejecuta comandos de escritura de Git.

> **Nota sobre la numeración:** el `#número` de una PR **lo asigna GitHub automáticamente**, no se elige. Por eso se usan dos numeraciones distintas y no se mezclan: **`T03`** es la tarea (nuestra) y **`#12`** es la PR (de GitHub). En `HISTORIAL.md` se anota el número real cuando exista; hasta entonces se pone `PR pendiente`.

### 6.7. Tags y releases

- **Etiquetas ligeras** (`git tag v0.1.0`) en hitos, no en cada tarea.
- **Releases en GitHub:** basta con crear el tag desde la interfaz y GitHub genera la release. También lo hace el usuario.
- No se usan para nada más. No es un producto con versionado semántico estricto.

### 6.8. Cuando el usuario dice que ya está subido

Después de que el usuario avise de que ha subido, mergeado y borrado la rama, **no se da por supuesto: se comprueba**. El agente revisa el repositorio de verdad y reporta el resultado antes de empezar la siguiente tarea. Estas comprobaciones son de solo lectura; el agente no modifica ramas ni hace push.

Primero `git fetch --all --prune`. Después, estas comprobaciones:

| Comprobación | Comando | Debe dar |
|---|---|---|
| `main` al día | `git status -sb` | `## main...origin/main`, sin `ahead` ni `behind` |
| El trabajo está en `main` | `git log --oneline -5` | aparece el commit (o el merge de la PR) |
| La rama se borró | `git branch -a` | no queda ninguna `feat/Txx-...` |
| Sin cambios sin subir | `git diff --stat HEAD origin/main` | vacío |
| Nada que debiera estar ignorado | `git ls-tree -r --name-only origin/main` | sin `bin/`, `obj/`, `.gradle/`, `build/`, `local.properties`, `*.db`, `.tmp`, `data/`, `.env`, certificados privados ni cachés |
| Archivos esperados | ídem | están `README.md`, `AGENTS.md`, `docs/` y los directorios del proyecto |

Después:

1. Se anota el **número real de PR** en `docs/HISTORIAL.md`. Sale del mensaje del merge commit: `Merge pull request #N from usuario/rama`. Se cambia `PR pendiente` por `PR #N` en el encabezado de la entrada. Ese cambio queda en local para que el usuario lo suba como considere; el agente no hace commit.
2. Se reporta al usuario en una tabla corta: comprobación y resultado.
3. Si algo no cuadra, se avisa y **no se empieza la tarea siguiente** hasta resolverlo.

---

## 7. Cómo se comunica el agente con el usuario

- **En español**, siempre, aunque el código esté en inglés.
- **El usuario es programador web junior.** No hace falta explicar qué es una consola, un puerto o una petición HTTP; sí explicar las decisiones de arquitectura y el porqué de cada una.
- **Explicar qué se ha hecho y por qué**, en ese orden.
- **Sin jerga innecesaria.** Si hay que usar un término técnico, se explica entre paréntesis.
- **Nada de muros de texto.** Resumen primero, detalle después.
- **Honestidad por delante.** Si algo no funciona, no está probado o tiene un riesgo, se dice claramente. Nunca se afirma que algo funciona sin haberlo comprobado.
- **No se amplía el alcance sin preguntar.** Si se ve una mejora evidente, se propone como tarea nueva, no se cuela en la actual.
- **Antes de tocar algo que ya funciona**, se avisa.

---

## 8. Definición de "terminado"

Una tarea solo está terminada cuando se cumple **todo** esto:

- [ ] Funciona en los entornos que se usan: PC Windows 11 y móvil Android reales.
- [ ] El usuario lo ha comprobado y ha dicho "sí" o "todo bien".
- [ ] No hay errores en consola, en los logs del servicio/agente ni en la app Android.
- [ ] Los mensajes de error que puede ver el usuario están en español y se entienden.
- [ ] PC: `dotnet format --verify-no-changes`, compilación sin warnings y `dotnet test` pasan limpios. Android: `ktlintCheck`, `detekt`, `lintDebug` y `testDebugUnitTest` pasan limpios.
- [ ] Está marcada en `docs/tareas.md` y registrada en `docs/HISTORIAL.md`.
- [ ] Está en su rama, con commit y PR indicados.

En tareas exclusivamente de documentación, los checks de código se sustituyen por revisar enlaces, comandos y contenido.

---

## 9. Decisiones cerradas

1. **Uso personal y alcance cerrado:** un PC Windows 11, dos móviles Android y un solo usuario. No hay multiusuario ni varios PC en el MVP.
2. **Solo red local:** sin Internet, VPN, relay, port forwarding, cuentas, nube, telemetría ni push externo. El PC se apaga cuando el usuario sale; no hay acceso remoto.
3. **Dos procesos principales y dos servicios elevados en el PC:** el servicio de sensores es un servicio de Windows elevado de forma permanente, sin red ni archivos, y el agente WPF/Kestrel concentra API, archivos, limpieza, SQLite y UI con permisos de usuario. La limpieza de temporales de Windows se ejecuta en un segundo servicio de Windows elevado, sin red y acotado. La monitorización empieza al iniciar sesión con los servicios; el agente se abre manualmente o, si el usuario activa Inicio con Windows, al iniciar sesión. Con la sesión bloqueada, si el agente está abierto, sigue funcionando; con el PC apagado no.
4. **Android nativo con Kotlin + Compose**; iOS queda fuera del MVP y la API debe permitir un cliente futuro.
5. **Sensores con LibreHardwareMonitor + PawnIO**, sin driver propio ni WinRing0. Los ventiladores son solo de lectura; no hay control de curvas.
6. **Funciones del MVP:** monitorización, historial y gráficas, informes descargables del historial, alertas locales, explorador de raíces autorizadas, transferencias reanudables entre cada móvil y el PC, y limpieza segura en el PC. Sin shell remoto ni ejecución de comandos.
7. **Limpieza en el PC:** papelera de reciclaje, Descargas y temporales del usuario y de Windows, con vista previa y confirmación. Los temporales de Windows se delegan en un ayudante elevado acotado. La limpieza del móvil queda fuera del MVP.
8. **Seguridad:** TLS con certificado local fijado por huella, emparejamiento por QR temporal, token propio por dispositivo, revocable y con permisos separados, raíces de archivos autorizadas y control de rutas, secretos con DPAPI/Keystore. Sin contraseña compartida.
9. **Datos locales:** SQLite, historial con agregados de mínimo, máximo y media, retención configurable y nada de servicios externos.
10. **Idioma y estilo:** interfaz y documentación de usuario en español; identificadores de código en inglés; comentarios en español. La regla 1.1 manda sobre la elegancia técnica.
11. **Git y GitHub:** el usuario crea ramas, commits, push, PRs y merges; el agente solo indica y comprueba. Una tarea es una rama y una PR.
12. **Nombres de la app.** El agente de escritorio, el instalador y el repositorio conservan Control PC. El agente de escritorio y su instalador usan el logo del proyecto como icono. La app Android se instala y muestra como MonitorPro, usa el logo del proyecto como icono y mantiene el paquete `io.github.antoniorb1913.controlpc`.
13. **Repositorio público:** por decisión del usuario, el repositorio de GitHub es visible públicamente. Si se detecta exposición de datos sensibles, se revisará la visibilidad antes de continuar.
14. **Toolchain fijado:** .NET SDK 10.0.405, JDK 21, Gradle 9.9.4, AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00, CameraX 1.7.0, OkHttp 5.5.1, ZXing 3.5.4, kotlinx.serialization 1.13.0, kotlinx-coroutines 1.11.0, Room 2.8.5, KSP 2.3.15, protobuf-javalite/protoc/plugin de Gradle 4.37.0/4.37.0/0.10.1, LibreHardwareMonitorLib 0.9.6, DiskInfoToolkit 1.1.2, PawnIO 2.2.0.0, Microsoft.Extensions.Hosting.WindowsServices 10.0.16, Microsoft.Data.Sqlite 10.0.16, System.Management 10.0.16, Makaretu.Dns.Multicast.New 0.38.0, Google.Protobuf 3.37.0, Grpc.Tools 2.86.0 e Inno Setup 6.7.3. El detalle, las rutas locales y los comandos de carga están en `docs/entorno.md`, `docs/validacion-sensores.md`, `docs/servicio-sensores.md`, `docs/api-emparejamiento.md`, `docs/android-app.md` y `docs/instalador.md`.

---

## 10. Riesgos conocidos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Sensores ausentes o incorrectos en este hardware | Validar la cobertura con LHM y PawnIO al principio; mostrar `no_disponible` u `obsoleto`; no inventar valores; añadir fuentes solo si se prueban. |
| Actualización de LHM/PawnIO incompatible o bloqueada por antivirus | Fijar versiones, usar distribución oficial, probar antes de actualizar y documentar instalación y reversión. |
| Acceso no autorizado desde la LAN | Emparejamiento temporal con límite de intentos, TLS con fijado de certificado, token por dispositivo, permisos separados, revocación y firewall local. |
| Escape de una raíz autorizada por `..`, enlace simbólico o junction | Normalizar y canonicalizar rutas, bloquear rutas reparseadas y comprobar la contención antes de leer, escribir o borrar. |
| Borrado accidental o pérdida de archivos | Papelera al borrar desde el explorador; limpieza por categorías (papelera, Descargas y temporales) con vista previa, confirmación, omisión de bloqueados y auditoría. |
| Escalada mediante el ayudante de limpieza | Ayudante local sin red, con operaciones limitadas a categorías definidas, lista cerrada de rutas, validación de rutas y auditoría; el agente que atiende la red nunca se eleva. |
| Fuga de tokens, certificados o secretos | DPAPI/Keystore, hash de tokens, `.gitignore`, revisión antes de cada commit y prohibición de escribir secretos en logs. |
| Restricciones de Android en segundo plano | Modo vigilancia explícito con servicio en primer plano y notificación; desde T25 se relanza tras reiniciar si estaba activado y Ajustes guía la batería; no hay push; documentar los límites del fabricante y no prometer alertas con la app cerrada. |
| Deriva entre la API del PC y la app Android | `.proto` como fuente de verdad, clientes generados, pruebas de contrato y versionado `/api/v1`. |
| Historial que crece y ralentiza la app | Muestreo a 1 Hz, agregados min/max/media, retención configurable y reducción de series en el servidor. |
| Adquisición de sensores que bloquea la interfaz | Lectura en workers separados, E/S asíncrona, envío por delta y control de contrapresión. |
| Aislamiento de clientes Wi-Fi (AP isolation) o cambio de IP | QR con dirección y puerto, mensajes de error claros y redescubrimiento por mDNS desde T30 solo tras verificar el certificado y el token; el descubrimiento se refresca al volver a primer plano y al fallar la reconexión. |
| Scope creep | Regla 1.1, decisiones cerradas y cualquier idea nueva como tarea independiente que el usuario aprueba. |
| Licencias de terceros (LHM y DiskInfoToolkit MPL 2.0) | Mantener avisos de licencia y revisar obligaciones antes de distribuir; el repositorio es público. |
| Detekt 2.0 en versión alpha | Fijar 2.0.0-alpha.8 y no actualizar sin revisar y probar; es la combinación recomendada para Kotlin 2.5/AGP 9.5, mientras 1.23.8 no soporta este toolchain. |
| `dotnet` global sin SDK (instalación local de usuario) | Cargar cada sesión con `. .\scripts\use-toolchain.ps1`; la CI usa `setup-dotnet`. Instalar el SDK globalmente como administrador queda como opción manual. |
| Móvil fijo cargando con pantalla encendida | Modo tablero opcional, no activado por defecto, y aviso de desgaste de batería y pantalla. |
