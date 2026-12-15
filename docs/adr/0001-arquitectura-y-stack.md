# ADR-0001 — Arquitectura y stack

- **Estado:** aceptado
- **Fecha:** 2026-12-15
- **Tarea:** T01

## Contexto

Control PC es una aplicación personal para un único PC Windows 11 y un móvil Android fijo en el escritorio, ambos en la red local. El móvil no se usa fuera de casa y el PC suele estar apagado cuando el usuario se va. Se necesitan monitorización de hardware, historial y alertas, acceso a archivos y limpieza segura, con una base técnica mantenible a largo plazo.

## Decisión

- En el PC hay dos procesos separados:
  - **SensorService**: Windows Service elevado, sin red ni acceso a archivos, que lee sensores con LibreHardwareMonitor y PawnIO y expone catálogo y lecturas por named pipe local.
  - **DesktopAgent**: agente con permisos de usuario que incluye WPF, ASP.NET Core/Kestrel, SQLite, archivos, limpieza y alertas.
- El agente de escritorio se inicia con la sesión del usuario; no hay API de red antes del inicio de sesión.
- El PC usa C# con .NET 10 LTS, WPF y Kestrel. Android usa Kotlin, Jetpack Compose y Material 3.
- El contrato es REST/JSON para configuración y archivos, y WebSocket con Protobuf para telemetría. El contrato vive en `protocol/` y la API se versiona en `/api/v1`.
- La persistencia es SQLite local. No hay servidor de base de datos ni servicios externos.
- Todo el funcionamiento es por red local; no se usa nube, relay, VPN ni acceso por Internet.

## Alternativas consideradas

- **Un único servicio elevado con red y archivos:** más simple de arrancar, pero demasiado privilegiado para una API expuesta a la red. Se descarta.
- **Backend en Python, Node o Rust:** obligaría a puentear o reimplementar LibreHardwareMonitor, que es la parte más delicada. No compensa.
- **Flutter también en Android:** útil si iOS fuera el objetivo inmediato, pero el MVP es solo Android y Kotlin/Compose da mejor integración con servicios en primer plano, Keystore, notificaciones locales y widgets. La API queda preparada para un cliente iOS futuro.
- **WinUI 3 o Electron en el PC:** WinUI 3 añade complejidad para una UI que es principalmente configuración y estado; Electron pesa demasiado. WPF es la opción más directa.
- **Base de datos servidor:** innecesaria para un solo usuario y un solo PC.

## Consecuencias

- El proyecto depende de .NET y de LibreHardwareMonitor; sus versiones se fijan y se prueban antes de actualizarlas.
- La UI de escritorio puede ser sencilla; el panel principal se construye en Android.
- La monitorización no está disponible con la sesión cerrada ni con el PC apagado. Es coherente con el uso previsto.
- Un futuro cliente iOS podrá reutilizar la API y el protocolo, pero será un desarrollo aparte.
