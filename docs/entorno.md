# Entorno de desarrollo

Estado del PC actualizado tras implementar T18 y T24 el **21 de diciembre de 2026** y validar ambos el
**22 de diciembre de 2026**.

## Herramientas instaladas

| Herramienta | Versión / estado | Ubicación o notas |
|---|---|---|
| Windows 11 Pro | Instalado | PC de desarrollo |
| Git | 2.55.0.windows.5 | Correcto |
| .NET SDK | 10.0.405 | Instalación local en `%LOCALAPPDATA%\Programs\dotnet`; la instalación global solo tiene runtimes 8.0.29 y 9.0.19 |
| JDK | Eclipse Temurin 21.0.13.1+2 | `%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk-21.0.13.1+2`; el JRE 8 global sigue en el PATH, pero no se usa para el proyecto |
| Android SDK | Command-line tools 24.0; platform-tools 37.0.3; plataforma Android 37.2; build-tools 36.0.0 | `%LOCALAPPDATA%\Android\Sdk`; licencias aceptadas; `ANDROID_HOME` y `ANDROID_SDK_ROOT` definidos |
| Android Studio | No instalado | Opcional: el proyecto se compila con Gradle desde PowerShell |
| Gradle | 9.9.4 mediante wrapper | Distribución verificada con SHA-256 en `gradle-wrapper.properties` |
| Móviles Android de pruebas | Android 15 (API 35) y Android 13 (API 33) | Pruebas instrumentadas y validación manual de T08 y T09 en Android 15; 96 pruebas instrumentadas y validación manual de T20, T21, T11, T22, T13, T15, T23, T17, T24, T25, T26, T27, T28, T29, T30 y T31 en Android 13 por ADB inalámbrico; queda la prueba del permiso de Android 17 |
| PawnIO | 2.2.0.0, en ejecución | Ya instalado por Remote System Monitor Server; LHM 0.9.6 lo usa para sensores de bajo nivel |
| Inno Setup | 6.7.3 | Instalado en `%LOCALAPPDATA%\Programs\Inno Setup 6` para construir el instalador; decisión en ADR-0003 |

## Instalación local sin administrador

La sesión de trabajo no tenía privilegios de administrador, así que .NET SDK, JDK y Android SDK se instalaron en el perfil del usuario. No se modificó la instalación global de .NET ni el JRE 8.

En cada terminal nueva de PowerShell hay que cargar las herramientas locales:

```powershell
. .\scripts\use-toolchain.ps1
```

El punto inicial es obligatorio para que la carga afecte a la terminal actual. El script pone delante de `PATH` el SDK de .NET, el JDK 21, `adb` y `sdkmanager`, y define `JAVA_HOME`, `ANDROID_HOME` y `ANDROID_SDK_ROOT`.

Motivo: Windows antepone las entradas de `PATH` de todo el sistema a las del usuario. El `dotnet` global de `C:\Program Files\dotnet` no tiene SDK y el `java` global es el JRE 8, así que no basta con añadir las herramientas nuevas al `PATH` de usuario. `JAVA_HOME`, `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `platform-tools` y `cmdline-tools` sí quedaron guardados en el entorno de usuario; `.NET` y el JDK se cargan con el script.

## Versiones fijadas

| Componente | Versión |
|---|---|
| .NET SDK | 10.0.405 en `global.json` (`rollForward: latestPatch`) |
| Paquetes NuGet del PC | Microsoft.Extensions.Hosting 10.0.16; Microsoft.Extensions.Hosting.WindowsServices 10.0.16; Microsoft.Data.Sqlite 10.0.16; System.Management 10.0.16; Makaretu.Dns.Multicast.New 0.38.0; Net.Codecrete.QrCodeGenerator 3.2.1; Google.Protobuf 3.37.0; Grpc.Tools 2.86.0; DiskInfoToolkit 1.1.2; xUnit 2.9.3; Microsoft.NET.Test.Sdk 17.14.1; xunit.runner.visualstudio 3.1.4 |
| Sensores | LibreHardwareMonitorLib 0.9.6; PawnIO 2.2.0.0 ya instalado |
| JDK | 21.0.13.1 |
| Gradle | 9.9.4 (wrapper) |
| Android Gradle Plugin | 9.5.3 |
| Kotlin / Compose Compiler Plugin | 2.5.0 |
| Compose BOM | 2026.12.00 |
| Instalador | Inno Setup 6.7.3 |
| Android compileSdk / targetSdk / minSdk | 37.2 / 37 / 26 |
| AndroidX Activity Compose | 1.13.1 |
| AndroidX Core KTX / Lifecycle | 1.20.0 / 2.11.1 |
| CameraX | 1.7.0 |
| Kotlinx Coroutines / Kotlinx Serialization | 1.11.0 / 1.13.0 |
| OkHttp (incluye `mockwebserver` y `okhttp-tls` en pruebas) | 5.5.1 |
| ZXing core | 3.5.4 |
| Protobuf Java lite / protoc / plugin de Gradle | 4.37.0 / 4.37.0 / 0.10.1 |
| Room / KSP | 2.8.5 / 2.3.15 |
| Pruebas Android | JUnit 4.13.2; androidx.test.ext:junit 1.3.0; Espresso 3.7.0; Compose UI Test de la BOM; MockWebServer/okhttp-tls 5.5.1; kotlinx-coroutines-test 1.11.0 |
| ktlint Gradle Plugin | 15.0.1 |
| detekt | 2.0.0-alpha.8 (pre-release; es la línea compatible con Kotlin 2.5 y AGP 9) |
| Paquetes Android SDK | platform-tools 37.0.3; platforms;android-37.2; build-tools 36.0.0 |

## Verificación

Con la toolchain cargada:

```powershell
. .\scripts\use-toolchain.ps1
dotnet --version
javac -version
adb version
git --version
```

Resultados esperados: `10.0.405`, `javac 21.0.13.1`, una versión de `adb` 1.0.41 y Git 2.55.0 o superior.

Comprobaciones del proyecto desde la raíz:

```powershell
dotnet format .\src\pc\ControlPc.sln --verify-no-changes
dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build
.\installer\build.ps1

Push-Location .\src\android
.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
Pop-Location
```

La suite del PC suma 279 pruebas .NET (T34 añade 9: 3 del registro de inicio, 2 del arranque de servicios, 1 del cierre con un WebSocket activo y 3 de la espera de disponibilidad del sensor; T35 añade 2 de `RelayCommand`, T37 añade 3 de comprobación de sesión de los named pipes y T38 añade 1 de errores controlados de `SensorProbe`) y la de Android 236 pruebas JVM (T41 añade 3 pruebas de formato de sensores).
Las 96 pruebas instrumentadas actuales pasaron en un móvil Android 13 (API 33) por ADB inalámbrico; el panel de T20 y la monitorización de
T21, el historial de T11, el informe de T22, las alertas locales de T13 y T15 se validaron manualmente en ese
móvil. T23 está implementado y validado manualmente. T16 está implementado y validado manualmente. T17 está
implementada y validada manualmente. T18 está implementado y validado manualmente el 22 de diciembre de 2026.
T24 está implementado y validado manualmente el 22 de diciembre de 2026. T25 está implementada y validada
manualmente el 22 de diciembre de 2026: tras reiniciar el móvil y desbloquearlo, sin abrir MonitorPro,
volvieron el servicio y la notificación de vigilancia. T29 está implementada y validada manualmente el
22 de diciembre de 2026. T30 está implementado y validado manualmente el 22 de diciembre de 2026. T31 está
  implementado y validado manualmente el 22 de diciembre de 2026. La CI ejecuta comprobaciones
  equivalentes en Windows y Ubuntu, compila el APK de pruebas, analiza C# con CodeQL y revisa las dependencias
  en cada PR. El análisis CodeQL de Kotlin está en pausa hasta que CodeQL soporte Kotlin 2.5.0; Android sigue
  cubierto por ktlint, detekt y Android Lint.

No se debe usar `connectedDebugAndroidTest` de Gradle sobre un móvil con datos que se quieran conservar: al
terminar desinstala la app y borra sus preferencias locales, incluido el emparejamiento. Para ejecutar las
pruebas en el móvil, instala los APK con `adb install -r` y lanza `adb shell am instrument` directamente,
como se indica en [android-app.md](android-app.md).

## Instalación realizada

- **.NET SDK:** descargado con el script oficial `dotnet-install.ps1` (canal 10.0, calidad GA) en `%LOCALAPPDATA%\Programs\dotnet`.
- **JDK:** descargado el ZIP oficial de Eclipse Temurin 21 para Windows y extraído en `%LOCALAPPDATA%\Programs\Eclipse Adoptium`.
- **Android SDK:** descargadas las command-line tools oficiales (compilación 15859902) en `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest`; se aceptaron las licencias y se instalaron `platform-tools`, `platforms;android-37.2` y `build-tools;36.0.0`.
- **Gradle:** se generó el wrapper 9.9.4 y se fijó el SHA-256 de la distribución.
- **Inno Setup:** se instaló Inno Setup 6.7.3 en el perfil de usuario con `winget` para construir el
  instalador Windows.
- **Ayudante de limpieza:** T16 lo dejó como aplicación de consola que se iniciaba a mano. T18 lo convierte en
  servicio `ControlPcCleanupHelper` y el instalador lo crea, arranca y retira.

Los enlaces oficiales de descarga son [descargas de .NET](https://dotnet.microsoft.com/download), [Eclipse Temurin](https://adoptium.net/) y [Android Studio / command-line tools](https://developer.android.com/studio).

## Diagnóstico de sensores

La sonda `SensorProbe` enumera el hardware y los sensores reales. En este PC la ejecución elevada vio 511 sensores (499 con valor); sin administrador solo vio 388 y con lecturas incompletas. El detalle, las limitaciones y el comando de ejecución están en [validacion-sensores.md](validacion-sensores.md).

El servicio de sensores usa LHM + PawnIO, filtra los sensores que no son de medida y expone catálogo y lecturas por un named pipe local con ACL. Su contrato, las pruebas y las limitaciones están en [servicio-sensores.md](servicio-sensores.md). En la validación de T04 el catálogo del servicio quedó en 221 sensores con permisos de administrador y 112 sin ellos.

## Agente de escritorio y API local

El agente de escritorio se arranca con:

```powershell
. .\scripts\use-toolchain.ps1
dotnet run --project .\src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj -c Release
```

Al arrancar crea su base SQLite y su certificado local, y solo abre la API HTTPS si encuentra una red privada con el firewall activado. Kestrel escucha en la IPv4 de esa interfaz, en el puerto `54444`, y se publica el servicio mDNS `_controlpc._tcp`. El certificado se guarda cifrado con DPAPI en `%LOCALAPPDATA%\ControlPc\Agent\agent-tls.pfx.dpapi`; no se debe copiar al repositorio. El contrato, los límites y las tareas pendientes están en [api-emparejamiento.md](api-emparejamiento.md).

En T06 la ventana del agente ya tiene las pestañas de estado, emparejamiento con QR, dispositivos y red. El icono de la bandeja usa `NotifyIcon` de WinForms; cerrar la ventana la oculta sin detener la API y salir desde la bandeja detiene el agente. El runtime vigila la red cada cinco segundos y se falla cerrado si no puede comprobarla. La interfaz se describe en [app-escritorio.md](app-escritorio.md). Desde T34, al abrirse inicia los servicios de sensores y limpieza si están parados, y al salir cierra antes las conexiones WebSocket activas.

En T07 el agente añade el contrato Protobuf y el WebSocket de telemetría en `/api/v1/telemetry`. El hub lee el catálogo y las lecturas del servicio de sensores a 1 Hz; desde T10 el sondeo arranca al iniciar el agente para alimentar el historial aunque no haya clientes WebSocket, añade los volúmenes lógicos de Windows con la temperatura de su disco y envía instantáneas y deltas. Las conexiones exigen el permiso `monitor` y se cierran si se revoca el dispositivo. En T10 el agente guarda agregados por minuto en SQLite, aplica una retención configurable desde `appsettings.json` y expone `GET /api/v1/history`; el detalle está en [historial-pc.md](historial-pc.md). En T12 el agente evalúa reglas de alerta sobre las mismas muestras, guarda los eventos en SQLite y los expone en `GET /api/v1/alerts/events`; reglas, semántica y límites están en [alertas-pc.md](alertas-pc.md). En T14 añade la pestaña Archivos y la API de archivos con raíces autorizadas, listado, descarga con `Range`, subida reanudable con SHA-256, borrado a papelera e historial por dispositivo; el contrato está en [archivos-pc.md](archivos-pc.md). Las pruebas del PC suman 273 (50 de `SensorService`, 12 de `SensorProbe`, 12 de `Core` y 199 de `DesktopAgent`), incluidas las de historial, alertas, archivos, telemetría, vigilancia de red, regeneración de certificado, geometría del QR, inicio con Windows, arranque de servicios, espera de disponibilidad del sensor, cierre con WebSocket activo, el nombre del servicio del ayudante y la instancia única del agente. El `.exe` directo de desarrollo necesita el runtime .NET 10 en una ubicación que Windows encuentre; el instalador de T18 publica el agente y los dos servicios como self-contained y no depende del runtime local.

## App Android

En T08 se añadió la base de la app Android: descubrimiento mDNS con `NsdManager`, escáner QR con CameraX y
ZXing, emparejamiento REST, fijado de la huella del certificado, token cifrado en Android Keystore y cliente
WebSocket de telemetría con reconexión. En T20 el panel principal se rediseña con tres tarjetas
(Monitorización, Transferencia de archivos y Limpieza), un botón de Ajustes arriba a la derecha y navegación
con vuelta atrás; la pantalla de conexión pasa a Ajustes. En T21 Monitorización añade perfiles, selector de
sensores con el grupo de Unidades, gráficos, cambio de sensor de un gráfico existente, color con degradado,
título personalizado, rangos, unidad automática, historial de 60 segundos y una vista de solo gráficos a
pantalla completa sobre fondo negro con disposición libre editable dentro. La gestión permite crear, renombrar
y eliminar perfiles, quitar gráficos desde la lista y muestra la lista de gráficos de cada uno. En T20 la
tarjeta de Monitorización mostraba las temperaturas de CPU y GPU y las otras dos secciones se completaron en
T15 y T17; T24 sustituyó las tres tarjetas por tarjetas estáticas con iconos 3D. En T11 se añadió el
historial del PC en la gestión de Monitorización, con los gráficos del perfil,
rangos de 1 h, 6 h, 24 h y 7 días, caché Room y estados de carga, error y datos guardados. En T22, el botón
Historial abre directamente un informe de historial en PDF con selección manual de sensores, presets o fechas
personalizadas, resolución automática, guardado en Descargas y sin gráficos; la pantalla de gráficos de T11 ya
no está accesible y el botón Historial se muestra también con perfiles vacíos. En T13 la app añade
`Ajustes` → `Alertas locales`, con un `Modo vigilancia` que usa un servicio en primer plano para consultar los
eventos del PC y mostrar notificaciones locales; el detalle está en [alertas-android.md](alertas-android.md).
En T24 se renueva la composición visual del panel con la marca MonitorPro, un resumen real de CPU, RAM y
almacenamiento, tres tarjetas estáticas con iconos 3D y sin barra de actualización; el detalle está en
[android-app.md](android-app.md) y los iconos en [iconos/](iconos/README.md).

La app declara `CAMERA`, `ACCESS_LOCAL_NETWORK`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`,
`FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_DATA_SYNC`, `RECEIVE_BOOT_COMPLETED` y
`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; el
permiso de red local se solicita en tiempo de ejecución en Android 17, el de notificaciones desde Ajustes en
Android 13 o superior y la exención de batería solo cuando el usuario pulsa `Permitir en segundo plano`.
El APK de desarrollo se genera con:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:assembleDebug
Pop-Location
```

El APK de release firmado con R8 se genera con:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:assembleRelease
Pop-Location
```

La firma se lee de `src/android/keystore.properties`, que está ignorado por Git, y del keystore local situado
fuera del repositorio; sin ese archivo el APK de release se genera sin firmar. Los detalles de la configuración
de firma, R8 y la migración desde la build de depuración están en [android-app.md](android-app.md). El APK de
desarrollo queda en `src/android/app/build/outputs/apk/debug/app-debug.apk` y el de release en
`src/android/app/build/outputs/apk/release/app-release.apk`. La dirección y el puerto del PC
se guardan del QR; desde T30 la app los actualiza por mDNS cuando el PC cambia de IP o vuelve a aparecer, solo
tras verificar el certificado fijado y el token con `/api/v1/me`. El descubrimiento se refresca al volver a
primer plano y al fallar la reconexión de telemetría. La validación manual de
T08 y T09 se completó en un móvil real (Android 15); las 96 pruebas instrumentadas pasaron en Android 13, el
panel de T20 y la monitorización de T21, y el historial de T11 se validaron manualmente en ese móvil; el
informe de T22 y las alertas locales de T13 también se validaron manualmente en ese móvil; T15 y T23 están
implementados y validados manualmente. El motor de limpieza del PC (T16) está implementado y validado
manualmente; la limpieza Android (T17) está implementada y validada manualmente, y la prueba del permiso de
red local de Android 17 sigue pendiente. El instalador de Windows (T18) está implementado y validado
manualmente el 22 de diciembre de 2026. El rediseño del panel Android (T24) está implementado y validado
manualmente el 22 de diciembre de 2026. La recuperación de la vigilancia de T25 y las transferencias en
segundo plano de T26 se validaron manualmente el 22 de diciembre de 2026.
El resumen de salud y frescura de T27 está implementado y validado manualmente el 22 de diciembre de 2026.
La tuerca de Ajustes de T28 se validó manualmente el 22 de diciembre de 2026.
La accesibilidad y el modo inmersivo de T29 están implementados y validados manualmente el 22 de diciembre de 2026.
El redescubrimiento del PC por mDNS de T30 está implementado y validado manualmente el 22 de diciembre de 2026.
La transferencia de perfiles de monitorización de T31 está implementada y validada manualmente el 22 de diciembre de 2026.
La configuración de release firmada con R8 de T32 está implementada y validada manualmente el 22 de diciembre de 2026.
La disposición vertical de T33 está implementada y validada manualmente el 23 de diciembre de 2026.

## Notas

- No se instaló Android Studio; el proyecto compila con Gradle desde PowerShell. Android Studio puede instalarse más adelante si se necesita depurar o usar el emulador.
- PawnIO 2.2.0.0 ya estaba instalado por Remote System Monitor Server; la sonda de T03 lo usó sin instalar ni modificar drivers. El instalador de T18 comprueba que existe el servicio `PawnIO` y avisa si falta; no incluye el driver.
- El runtime .NET 10 está instalado solo en el perfil del usuario. T18 publica el agente y los dos servicios como self-contained para win-x64, de modo que el equipo instalado no depende del runtime del perfil de desarrollo.
- Para el MVP no es obligatorio usar un emulador de Android; las pruebas se harán en el móvil físico.
