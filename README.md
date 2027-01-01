# Control PC

Aplicación personal para monitorizar el hardware de un PC Windows y gestionar sus archivos y limpieza desde dos móviles Android (uno fijo en el escritorio y otro personal), conectados a la misma red local.

> **Estado:** base técnica con la sonda, el servicio de sensores, la API local de emparejamiento, el agente de escritorio WPF (bandeja, emparejamiento por QR, dispositivos, revocación y red), la telemetría WebSocket con Protobuf y la base de la app Android (descubrimiento, QR, TLS fijado, credencial en Keystore y conexión) validada en un móvil real con Android 15. El panel principal Android se rediseñó en T20 y se ha renovado en T24; la monitorización con perfiles (T21) está implementada y validada manualmente en Android 13. El historial del PC (T10) está validado y la pantalla de historial Android (T11) fue implementada y validada manualmente en Android 13. Desde T22, el botón Historial abre directamente el informe de historial Android (T22), que está implementado y validado manualmente en ese móvil. El motor de alertas del PC (T12) está implementado y validado manualmente en el PC de desarrollo. Las alertas locales Android (T13) están implementadas y validadas manualmente. La API de archivos del PC (T14) está implementada y validada manualmente; el explorador de transferencias Android (T15) está implementado y validado manualmente; las mejoras de transferencias de T23 están implementadas y validadas manualmente; el motor de limpieza del PC (T16) está implementado y validado manualmente; la pantalla Android de limpieza (T17) está implementada y validada manualmente. El instalador Windows (T18) está implementado y validado manualmente. El rediseño visual del panel y de los interiores Android (T24) está implementado y validado manualmente. La ruta del permiso de red local de Android 17 queda pendiente de probar en un dispositivo con esa versión. La app Android se instala como **MonitorPro** y usa el logo del proyecto como icono; el agente de escritorio y su instalador usan el mismo logo y conservan la identidad técnica Control PC.

## Alcance del MVP

- Monitorización en tiempo real: temperaturas, cargas, frecuencias, voltajes, ventiladores (solo lectura de RPM), memoria, discos, red y salud.
- Historial y gráficas.
- Alertas locales por umbrales.
- Explorador de carpetas autorizadas, descarga y subida de archivos.
- Limpieza segura en el PC de papelera de reciclaje, Descargas y temporales del usuario y de Windows.
- Todo por red local, sin cuentas ni nube.

Fuera de alcance: acceso desde Internet, nube, transferencias directas entre móviles, limpieza del móvil, control de ventiladores, shell remoto, cliente iOS, multiusuario, varios PC y limpieza de rutas del sistema fuera de las categorías definidas.

## Arquitectura

```text
Android (Kotlin/Compose)
   │ HTTPS + WSS sobre TLS · red local privada
   ▼
Agente de escritorio (WPF + Kestrel, usuario normal)
   ├── named pipe local (solo lectura) ──► Servicio de sensores (elevado, sin red ni archivos)
   ├── SQLite: historial, alertas y auditoría
   └── archivos y limpieza; Windows Temp con ayudante elevado acotado
```

El servicio de sensores usa LibreHardwareMonitor y PawnIO. Los móviles se emparejan con el PC mediante un QR temporal, fijan el certificado y guardan su credencial en Android Keystore.

## Documentación

- [Reglas del proyecto y flujo de trabajo](AGENTS.md)
- [Tareas](docs/tareas.md)
- [Historial de tareas confirmadas](docs/HISTORIAL.md)
- [Entorno de desarrollo](docs/entorno.md)
- [Arquitectura](docs/architecture.md)
- [Seguridad](docs/security.md)
- [Avisos de terceros](THIRD_PARTY_NOTICES.md)
- [Validación de sensores](docs/validacion-sensores.md)
- [Servicio de sensores e IPC](docs/servicio-sensores.md)
- [API local y emparejamiento](docs/api-emparejamiento.md)
- [Protocolo de telemetría](docs/protocol.md)
- [Historial en el PC](docs/historial-pc.md)
- [Alertas en el PC](docs/alertas-pc.md)
- [Alertas locales en Android](docs/alertas-android.md)
- [API de archivos en el PC](docs/archivos-pc.md)
- [Archivos en Android](docs/archivos-android.md)
- [Limpieza en el PC](docs/limpieza-pc.md)
- [Limpieza en Android](docs/limpieza-android.md)
- [Instalador de Windows](docs/instalador.md)
- [Agente de escritorio](docs/app-escritorio.md)
- [App Android](docs/android-app.md)
- [Iconos 3D de las tarjetas](docs/iconos/README.md)
- [Plantilla de ADR](docs/adr/0000-plantilla.md)
- [ADR-0001: arquitectura y stack](docs/adr/0001-arquitectura-y-stack.md)
- [ADR-0002: seguridad y red local](docs/adr/0002-seguridad-y-red-local.md)
- [ADR-0003: instalador de Windows](docs/adr/0003-instalador-windows.md)

## Requisitos

- PC con Windows 11.
- .NET SDK 10.0.405.
- JDK 21 y Android SDK (plataforma 37.2 y build-tools 36.0.0). Android Studio es opcional.
- Inno Setup 6.7.3 solo para construir el instalador de Windows; la app instalada no lo necesita.
- Dos móviles Android reales (Android 8.0 o superior): el móvil fijo y el personal.
- Git.

El entorno ya está instalado en este PC. En cada terminal nueva de PowerShell, carga las herramientas locales con:

```powershell
. .\scripts\use-toolchain.ps1
```

El detalle de rutas, versiones fijadas y cómo se instaló está en [docs/entorno.md](docs/entorno.md).

## Desarrollo y comprobaciones

Con las herramientas cargadas, desde la raíz del repositorio:

```powershell
dotnet format .\src\pc\ControlPc.sln --verify-no-changes
dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build

.\installer\build.ps1

Push-Location .\src\android
.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest `
    :app:assembleDebug :app:assembleDebugAndroidTest
Pop-Location
```

Las versiones transitivas están fijadas en los `packages.lock.json` de cada proyecto .NET y en
`src/android/app/gradle.lockfile`; la CI restaura .NET con `--locked-mode`. Las versiones se actualizan de
forma revisada, por lo que el lint de Android no trata «hay una versión más nueva disponible» como error.

En el PC de desarrollo, la suite del PC suma 279 pruebas .NET (52 de SensorService, 13 de SensorProbe, 12 de Core
y 202 de DesktopAgent; T34 añade 9 pruebas de inicio de la app, arranque de servicios, cierre con WebSocket y espera de disponibilidad del sensor; T35 añade 2 de `RelayCommand`, T37 añade 3 de comprobación de sesión de los pipes y T38 añade 1 de errores controlados de SensorProbe) y la suite de Android suma 236 pruebas JVM; T41 añade 3 pruebas de formato de sensores. Las 96 pruebas
instrumentadas de Android pasaron en un móvil Android 13 (API 33) por ADB inalámbrico; las validaciones
manuales de T20, T21 y T11 se completaron en ese móvil, y las de T22 y T13 también. T15 está implementado y
validado manualmente; T23 está implementado y validado manualmente; T16 está implementado y validado
manualmente; T17 está implementada y validada manualmente; T18 está implementado y validado manualmente;
T24 está implementado y validado manualmente; T25, T26, T27 y T28 están implementados y validados manualmente.
T29 está implementada y validada manualmente.
T30 está implementado y validado manualmente.
T31 está implementado y validado manualmente.
T32 está implementado y validado manualmente.
T33 está implementada y validada manualmente.
T34 está implementada y pendiente de validación manual.
La CI ejecuta las comprobaciones automáticas en cada push a `main` y en cada PR, compila el APK de pruebas,
publica el análisis de CodeQL de C# y bloquea vulnerabilidades altas en las dependencias de las PR. El análisis
CodeQL de Kotlin está en pausa hasta que CodeQL soporte Kotlin 2.5.0; Android sigue cubierto por ktlint,
detekt y Android Lint. Las acciones de GitHub se fijan por SHA de commit; Dependabot vigila Actions, NuGet y
Gradle.

Para consultar el inventario real de sensores con la sonda de diagnóstico, abre una terminal de PowerShell como administrador (cobertura completa), carga la toolchain y ejecuta:

```powershell
. .\scripts\use-toolchain.ps1
dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --json .tmp\sensor-inventory.json
```

El servicio de sensores se puede probar en local: en una terminal elevada, ejecuta
`dotnet run --project .\src\pc\SensorService\ControlPc.SensorService.csproj -c Release`; en otra terminal, consulta
`SensorProbe --pipe status`, `--pipe catalog` o `--pipe snapshot`. El detalle del contrato, los IDs estables y la ACL
está en [docs/servicio-sensores.md](docs/servicio-sensores.md).

El agente de escritorio se inicia con
`dotnet run --project .\src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj -c Release`. Si detecta una red privada
con el firewall activado, abre la API HTTPS solo en la IPv4 de esa interfaz y publica el servicio mDNS
`_controlpc._tcp`. La ventana permite ver el estado, generar el QR de emparejamiento, gestionar los dispositivos y
comprobar la red, además de autorizar carpetas para archivos; al cerrarla queda en la bandeja del sistema. El uso de la ventana está en
[docs/app-escritorio.md](docs/app-escritorio.md) y el contrato de TLS, rutas, QR, tokens y SQLite en
[docs/api-emparejamiento.md](docs/api-emparejamiento.md).

El instalador de Windows se construye con `.\installer\build.ps1` y deja
`artifacts\installer\ControlPc-Setup-0.1.0.exe`. Instala el agente, el servicio de sensores, el ayudante de
limpieza y las reglas de firewall. El instalador concede al agente permiso para iniciar los dos servicios si están
parados, de modo que abrir Control PC los levanta sin pedir administrador. No crea el arranque del agente con la
sesión: desde T34 se activa o desactiva en la pestaña Estado de la app. El detalle está en
[docs/instalador.md](docs/instalador.md).

La app Android está en `src/android`. Se construye con `.\gradlew.bat :app:assembleDebug` y el APK
queda en `src\android\app\build\outputs\apk\debug\app-debug.apk`. El APK de release, con R8 y firma local,
queda en `src\android\app\build\outputs\apk\release\MonitorPC.apk` y se genera con
`.\gradlew.bat :app:assembleRelease`; requiere un `keystore.properties` ignorado por Git y un
keystore fuera del repositorio. En Android 17 hay que conceder el permiso
de red local; la cámara se pide al escanear el QR. El detalle de la pantalla, permisos, seguridad, límites
y pruebas está en [docs/android-app.md](docs/android-app.md).

La telemetría en vivo viaja por `wss://<host>:54444/api/v1/telemetry` con un token de un dispositivo que
tenga permiso `monitor`; el contrato de mensajes, suscripciones, volúmenes lógicos y reconexión está en
[docs/protocol.md](docs/protocol.md).

El historial del PC guarda resúmenes por minuto (mínimo, máximo, media y número de muestras) en SQLite y los
expone en `GET /api/v1/history` con el permiso `monitor`. La retención se configura en `appsettings.json`
junto al ejecutable del agente; el contrato, los límites de resolución y los identificadores de volúmenes
están en [docs/historial-pc.md](docs/historial-pc.md).

La API de archivos permite listar, descargar, subir de forma reanudable y enviar a la papelera archivos
de las carpetas autorizadas desde la pestaña **Archivos** del agente. Todas sus rutas exigen el permiso
`files` y mantienen las transferencias aisladas por dispositivo; el contrato está en
[docs/archivos-pc.md](docs/archivos-pc.md). El cliente Android implementado en T15 permite descargar, subir
en cola, descargar varios archivos a la vez y borrar a la papelera; T23 añade pestañas Inicio/Descargar/Subir,
navegador compacto y borrado del historial de transferencias. En la revisión de T24 la pantalla de
Transferencia pasa a tener cabecera con título y un menú lateral de modos en horizontal o una barra segmentada
superior en vertical: solo cambia el contenido de la derecha (o el área inferior) y desaparece la barra de
pestañas superior. Desde T24 la tarjeta del panel es estática;
la pantalla muestra un pop-up de progreso con el fondo
oscurecido y desenfocado durante las transferencias activas. El detalle está en
[docs/archivos-android.md](docs/archivos-android.md); T15 y T23 están validados manualmente.

El motor de limpieza del PC permite vaciar la papelera de reciclaje y eliminar el contenido de Descargas y de
los temporales del usuario y de Windows. Ofrece vista previa, confirmación explícita, omisión de bloqueados y
auditoría. Los temporales de Windows se limpian con un ayudante elevado separado, sin red, que en T16 se inicia
a mano y desde T18 el instalador crea y arranca como servicio. El contrato, la pestaña **Limpieza** y la API con permiso `cleanup`
están en [docs/limpieza-pc.md](docs/limpieza-pc.md). El cliente Android de T17 está implementado y validado
manualmente; su pantalla permite revisar, seleccionar y ejecutar categorías. Desde T24 su tarjeta del panel es
estática. El detalle está en [docs/limpieza-android.md](docs/limpieza-android.md).

## Seguridad y privacidad

El proyecto se trata como si fuera público aunque solo se use en la red local. La API no se expone a Internet, usa TLS con certificado fijado y tokens por dispositivo; el agente que atiende la red y los archivos corre con permisos de usuario y solo dos servicios acotados, sin red, se ejecutan elevados: el de sensores y el ayudante de temporales de Windows. Las operaciones de borrado tienen papelera, vista previa y auditoría. No hay telemetría ni servicios de terceros.

## Repositorio

Repositorio público y de uso personal. Todos los derechos reservados; no tiene licencia abierta.

Las ramas, commits, push y PRs los hace el usuario. El flujo completo está en [AGENTS.md](AGENTS.md), apartado 6.
