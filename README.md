# Control PC

Aplicación personal para monitorizar el hardware de un PC Windows y gestionar sus archivos y limpieza desde un móvil Android fijo en el escritorio, conectado a la misma red local.

> **Estado:** base técnica con la sonda, el servicio de sensores, la API local de emparejamiento, el agente de escritorio WPF (bandeja, emparejamiento por QR, dispositivos, revocación y red) y la telemetría WebSocket con Protobuf. La app Android todavía no existe. "Control PC" es el nombre provisional.

## Alcance del MVP

- Monitorización en tiempo real: temperaturas, cargas, frecuencias, voltajes, ventiladores (solo lectura de RPM), memoria, discos, red y salud.
- Historial y gráficas.
- Alertas locales por umbrales.
- Explorador de carpetas autorizadas, descarga y subida de archivos.
- Limpieza segura de papelera y temporales del usuario.
- Todo por red local, sin cuentas ni nube.

Fuera de alcance: acceso desde Internet, control de ventiladores, shell remoto, cliente iOS, multiusuario y limpieza de archivos del sistema que requiera administrador.

## Arquitectura

```text
Android (Kotlin/Compose)
   │ HTTPS + WSS sobre TLS · red local privada
   ▼
Agente de escritorio (WPF + Kestrel, usuario normal)
   ├── named pipe local (solo lectura) ──► Servicio de sensores (elevado, sin red ni archivos)
   ├── SQLite: historial, alertas y auditoría
   └── archivos y limpieza con el token del usuario
```

El servicio de sensores usa LibreHardwareMonitor y PawnIO. El móvil se empareja con el PC mediante un QR temporal, fija el certificado y guarda su credencial en Android Keystore.

## Documentación

- [Reglas del proyecto y flujo de trabajo](AGENTS.md)
- [Tareas](docs/tareas.md)
- [Historial de tareas confirmadas](docs/HISTORIAL.md)
- [Entorno de desarrollo](docs/entorno.md)
- [Validación de sensores](docs/validacion-sensores.md)
- [Servicio de sensores e IPC](docs/servicio-sensores.md)
- [API local y emparejamiento](docs/api-emparejamiento.md)
- [Protocolo de telemetría](docs/protocol.md)
- [Agente de escritorio](docs/app-escritorio.md)
- [Plantilla de ADR](docs/adr/0000-plantilla.md)
- [ADR-0001: arquitectura y stack](docs/adr/0001-arquitectura-y-stack.md)
- [ADR-0002: seguridad y red local](docs/adr/0002-seguridad-y-red-local.md)

## Requisitos

- PC con Windows 11.
- .NET SDK 10.0.405.
- JDK 21 y Android SDK (plataforma 37.2 y build-tools 36.0.0). Android Studio es opcional.
- Un móvil Android real para las pruebas.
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
dotnet test .\src\pc\ControlPc.sln -c Release

Push-Location .\src\android
.\gradlew.bat :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
Pop-Location
```

El [workflow de CI](.github/workflows/ci.yml) ejecuta estas comprobaciones y la compilación de la prueba instrumentada de Android en cada push a `main` y en cada PR.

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
comprobar la red; al cerrarla queda en la bandeja del sistema. La app Android se añadirá en T08. El uso de la
ventana está en [docs/app-escritorio.md](docs/app-escritorio.md) y el contrato de TLS, rutas, QR, tokens y SQLite
en [docs/api-emparejamiento.md](docs/api-emparejamiento.md).

La telemetría en vivo viaja por `wss://<host>:54444/api/v1/telemetry` con un token de un dispositivo que
tenga permiso `monitor`; el contrato de mensajes, suscripciones, volúmenes lógicos y reconexión está en
[docs/protocol.md](docs/protocol.md).

## Seguridad y privacidad

El proyecto se trata como si fuera público aunque solo se use en la red local. La API no se expone a Internet, usa TLS con certificado fijado y tokens por dispositivo; el agente que atiende la red y los archivos corre con permisos de usuario; las operaciones de borrado tienen papelera, vista previa y auditoría. No hay telemetría ni servicios de terceros.

## Repositorio

Repositorio público y de uso personal. Todos los derechos reservados; no tiene licencia abierta.

Las ramas, commits, push y PRs los hace el usuario. El flujo completo está en [AGENTS.md](AGENTS.md), apartado 6.
