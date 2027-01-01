# Historial de tareas confirmadas

> Una entrada por tarea confirmada. Los cinco campos obligatorios están definidos en `AGENTS.md`, apartado 6.5.

## T01 — Fundaciones y documentación base · PR #1

1. **Nombre:** Fundaciones y documentación base
2. **¿Qué hace y por qué?:** Crea la documentación base del proyecto (README, listado de tareas T01–T19, historial, requisitos del entorno y ADR de arquitectura y seguridad), la estructura inicial de carpetas y la configuración base de calidad. Deja el proyecto preparado para empezar T02 con el alcance, las decisiones y el flujo de trabajo acordados.
3. **Dónde verlo (archivo y líneas):** `AGENTS.md` (líneas 1–385), `README.md` (líneas 1–59), `docs/tareas.md` (líneas 1–39), `docs/entorno.md` (líneas 1–37), `docs/adr/0000-plantilla.md` (líneas 1–21), `docs/adr/0001-arquitectura-y-stack.md` (líneas 1–35), `docs/adr/0002-seguridad-y-red-local.md` (líneas 1–34), `.gitignore` (líneas 1–70), `.editorconfig` (líneas 1–22), `.gitattributes` (líneas 1–16) y la estructura de carpetas con `.gitkeep` (`protocol/`, `src/pc/`, `src/android/`, `tests/pc/`, `scripts/`, `.github/workflows/`).
4. **Cómo comprobar que funciona:**
   1. Abre la carpeta del proyecto y mira que en la raíz están `README.md`, `AGENTS.md`, `.gitignore`, `.editorconfig`, `.gitattributes` y la carpeta `docs`.
   2. Abre `README.md` y pulsa los enlaces de la sección "Documentación". Deben abrir todos.
   3. Abre `docs/tareas.md`, mira la tabla y comprueba que aparecen T01 a T19. La fila de T01 debe decir `esperando validación` y su rama debe ser `chore/T01-fundaciones`.
   4. Abre `docs/HISTORIAL.md` y comprueba que solo está el aviso de que todavía no hay tareas confirmadas.
   5. Abre `docs/entorno.md` y mira la tabla del estado del PC.
   6. Revisa que existen las carpetas `protocol/`, `src/pc/`, `src/android/`, `tests/pc/`, `scripts/` y `.github/workflows/`, y los tres ADR en `docs/adr/`.

   Deberías ver: 19 tareas ordenadas, T01 esperando validación, el historial sin entradas, los 3 ADR y las carpetas preparadas.
   Si no aparece: si algún enlace falla, falta una carpeta, no ves las 19 tareas o T01 no está en `esperando validación`, dímelo y lo corrijo en la misma rama.

   Nota: T01 se confirmó el 2026-12-15; por eso ahora `docs/tareas.md` la muestra como `✅ confirmada` y esta entrada existe en el historial.
5. **Fecha de creación:** 2026-12-15

## T02 — Entorno, esqueleto y CI base · PR #2

1. **Nombre:** Entorno, esqueleto y CI base
2. **¿Qué hace y por qué?:** Instala y fija la toolchain local (.NET SDK 10.0.405, JDK 21, Android SDK 37.2 y Gradle 9.9.4), crea la solución .NET con Core, SensorService, DesktopAgent y Core.Tests, crea el proyecto Android con Kotlin/Compose y una pantalla mínima, configura formato, análisis estático, pruebas y CI, y actualiza la documentación del entorno. Deja una base reproducible para empezar T03 con compilación y checks en verde.
3. **Dónde verlo (archivo y líneas):**
   - Toolchain: `scripts/use-toolchain.ps1` (líneas 1–46), `global.json` (líneas 1–6), `Directory.Build.props` (líneas 1–11), `Directory.Packages.props` (líneas 1–12), `.editorconfig` (líneas 1–27), `.gitattributes` (líneas 1–16).
   - PC: `src/pc/ControlPc.sln` (líneas 1–87), `src/pc/Core/ProductInfo.cs` (líneas 1–8), `src/pc/SensorService/ControlPc.SensorService.csproj` (líneas 1–15), `src/pc/SensorService/Program.cs` (líneas 1–7), `src/pc/SensorService/Worker.cs` (líneas 1–26), `src/pc/DesktopAgent/ControlPc.DesktopAgent.csproj` (líneas 1–13), `src/pc/DesktopAgent/MainWindow.xaml` (líneas 1–22), `src/pc/DesktopAgent/MainWindow.xaml.cs` (líneas 1–13), `tests/pc/Core.Tests/ControlPc.Core.Tests.csproj` (líneas 1–22), `tests/pc/Core.Tests/ProductInfoTests.cs` (líneas 1–24).
   - Android: `src/android/settings.gradle.kts` (líneas 1–26), `src/android/build.gradle.kts` (líneas 1–6), `src/android/gradle.properties` (líneas 1–3), `src/android/gradle/libs.versions.toml` (líneas 1–29), `src/android/gradle/wrapper/gradle-wrapper.properties` (líneas 1–10), `src/android/config/detekt/detekt.yml` (líneas 1–4), `src/android/app/build.gradle.kts` (líneas 1–74), `src/android/app/src/main/AndroidManifest.xml` (líneas 1–24), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/MainActivity.kt` (líneas 1–18), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcHome.kt` (líneas 1–46), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/theme/Theme.kt` (líneas 1–13), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/AppContract.kt` (líneas 1–5), `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/AppContractTest.kt` (líneas 1–11), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/MainActivityTest.kt` (líneas 1–21), y los recursos XML en `src/android/app/src/main/res/`.
   - CI y documentación: `.github/workflows/ci.yml` (líneas 1–66), `docs/entorno.md` (líneas 1–93), `README.md` (líneas 1–81), `AGENTS.md` (líneas 1–402), `docs/tareas.md` (líneas 1–39).
4. **Cómo comprobar que funciona:**
   1. Abre PowerShell en la carpeta `control-pc` y ejecuta `. .\scripts\use-toolchain.ps1` (el primer punto es necesario). Debes ver `Herramientas locales cargadas en esta sesión.` y las rutas de .NET, JDK y Android SDK.
   2. Ejecuta `dotnet --version`. Debes ver `10.0.405`.
   3. Ejecuta `dotnet test .\src\pc\ControlPc.sln -c Release`. Debes ver `Superado: 3` y `con error: 0`.
   4. Ejecuta `cd .\src\android` y después `.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:assembleDebug`. Debes ver `BUILD SUCCESSFUL`. Puede tardar unos segundos.
   5. Vuelve a la raíz con `cd ..\..` y ejecuta `dotnet run --project .\src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj -c Release`. Debe abrirse una ventana titulada `Control PC — agente de escritorio` con el texto `Control PC` y `Agente de escritorio — esqueleto inicial`. Ciérrala cuando lo compruebes.

   Deberías ver: versiones correctas, las 3 pruebas de .NET superadas, el build de Android como `BUILD SUCCESSFUL` y la ventana WPF abierta.
   Si no aparece: si `dotnet` dice que no encuentra SDK o Gradle se queja de Java/Android, normalmente falta el punto inicial del script o la terminal no se abrió en la carpeta correcta; vuelve a ejecutar `. .\scripts\use-toolchain.ps1`. Si es otro error, pásame el texto exacto.
5. **Fecha de creación:** 2026-12-15

## T03 — Validación de sensores · PR #3

1. **Nombre:** Validación de sensores
2. **¿Qué hace y por qué?:** Añade la sonda de diagnóstico `ControlPc.SensorProbe` con LibreHardwareMonitorLib 0.9.6 y PawnIO, sus pruebas unitarias y el informe de cobertura del PC real. Deja documentados los sensores disponibles, los estados, las limitaciones y las decisiones necesarias para construir el servicio de sensores de T04 sin asumir coberturas que el hardware no ofrece.
3. **Dónde verlo (archivo y líneas):**
   - Sonda: `src/pc/SensorProbe/Program.cs` (líneas 1–163), `src/pc/SensorProbe/SensorInventoryCollector.cs` (líneas 1–147), `src/pc/SensorProbe/ControlPc.SensorProbe.csproj` (líneas 1–20), `Directory.Packages.props` (línea 7) y `src/pc/ControlPc.sln` (líneas 1–118).
   - Pruebas: `tests/pc/SensorProbe.Tests/SensorProbeTests.cs` (líneas 1–55) y `tests/pc/SensorProbe.Tests/ControlPc.SensorProbe.Tests.csproj` (líneas 1–22).
   - Documentación: `docs/validacion-sensores.md` (líneas 1–122), `docs/entorno.md` (líneas 17, 40 y 90–97), `README.md` (líneas 38 y 74–79), `AGENTS.md` (líneas 44, 88, 103–131, 142 y 383) y `docs/tareas.md` (líneas 1–39).
4. **Cómo comprobar que funciona:**
   1. Abre `docs/validacion-sensores.md` y revisa la tabla "Resultado general" y la de "Cobertura por grupo". Debes ver 61 hardware y 388 sensores sin administrador, y 65 hardware, 511 sensores y 499 con valor con administrador.
   2. Opcionalmente, abre PowerShell como administrador en la carpeta `control-pc` y ejecuta `. .\scripts\use-toolchain.ps1` y `dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --json .tmp\sensor-inventory.json`. Debes ver `Administrador: sí`, `PawnIO: instalado (2.2.0.0)` y un resumen con `65 hardware(s)` y `511 sensor(es)`. El número de sensores con valor puede variar ligeramente; en la captura fueron 499.
   3. Si ejecutas la sonda sin administrador, debe aparecer el aviso de cobertura parcial y el resumen de 61 hardware / 388 sensores.
   4. Ejecuta `dotnet test .\src\pc\ControlPc.sln -c Release` con la toolchain cargada. Debes ver dos resúmenes: 3 pruebas superadas de Core y 8 de SensorProbe.

   Deberías ver: el informe con las cifras de cobertura, la sonda funcionando con administrador y las 11 pruebas de .NET superadas.
   Si no aparece: si `dotnet` no reconoce el SDK, falta `. .\scripts\use-toolchain.ps1` en esa terminal; si la sonda muestra cobertura parcial, se ejecutó sin administrador. Si es otro error, pásame el texto exacto.
5. **Fecha de creación:** 2026-12-15

## T04 — Servicio de sensores e IPC · PR #4

1. **Nombre:** Servicio de sensores e IPC
2. **¿Qué hace y por qué?:** Convierte el esqueleto en un Windows Service que lee los sensores con LibreHardwareMonitor y PawnIO, normaliza NaN e infinitos, mantiene catálogo y estados con IDs propios estables y muestrea a 1 Hz configurable. Expone catálogo, instantánea y estado por un named pipe con ACL y añade un cliente reutilizable en Core y comandos de diagnóstico en SensorProbe. Así el agente de escritorio podrá consultar el hardware sin ser elevado, sin abrir puertos y sin aceptar comandos de escritura.
3. **Dónde verlo (archivo y líneas):**
   - Servicio: `src/pc/SensorService/Program.cs` (líneas 1–44), `src/pc/SensorService/SensorServiceOptions.cs` (1–25), `src/pc/SensorService/appsettings.json` (1–11), `src/pc/SensorService/ControlPc.SensorService.csproj` (1–22), `src/pc/SensorService/Sensors/SensorSourceContracts.cs` (1–28), `src/pc/SensorService/Sensors/LibreHardwareMonitorSource.cs` (1–228), `src/pc/SensorService/Sensors/SensorRuntime.cs` (1–228), `src/pc/SensorService/Sensors/SensorMonitoringService.cs` (1–53), `src/pc/SensorService/Sensors/SensorIdentity.cs` (1–51), `src/pc/SensorService/Sensors/SensorCatalogFilters.cs` (1–33), `src/pc/SensorService/Sensors/NetworkInterfaceFilter.cs` (1–82), `src/pc/SensorService/Sensors/DisplayText.cs` (1–60), `src/pc/SensorService/Sensors/SensorNaming.cs` (1–9), `src/pc/SensorService/Ipc/SensorPipeServer.cs` (1–284) y `src/pc/SensorService/Ipc/SensorRequestDispatcher.cs` (1–78).
   - Contrato y cliente local: `src/pc/Core/Ipc/SensorIpcProtocol.cs` (1–39), `SensorPipeMessages.cs` (1–21), `SensorIpcFrameCodec.cs` (1–85), `SensorPipeClient.cs` (1–164), `SensorPipeException.cs` (1–33); y los modelos de `src/pc/Core/Sensors/`: `SensorState.cs` (1–9), `SensorDescriptor.cs` (1–10), `SensorReading.cs` (1–7), `SensorCatalog.cs` (1–3), `SensorSnapshot.cs` (1–5) y `SensorServiceStatus.cs` (1–14).
   - Diagnóstico: `src/pc/SensorProbe/Program.cs` (1–351).
   - Pruebas: `tests/pc/Core.Tests/SensorIpcTests.cs` (1–116), `tests/pc/SensorProbe.Tests/SensorProbeTests.cs` (1–106) y, en `tests/pc/SensorService.Tests/`, el proyecto (1–22), `FakeSensorSource.cs` (1–39), `TestSensors.cs` (1–26), `SensorRuntimeTests.cs` (1–174), `SensorPipeServerTests.cs` (1–186), `SensorRequestDispatcherTests.cs` (1–127), `SensorMonitoringServiceTests.cs` (1–37), `SensorIdentityTests.cs` (1–41), `SensorCatalogFiltersTests.cs` (1–34), `NetworkInterfaceFilterTests.cs` (1–39) y `DisplayTextTests.cs` (1–36).
   - Dependencias y solución: `Directory.Packages.props` (líneas 7, 8 y 10) y `src/pc/ControlPc.sln` (1–132).
   - Documentación: `docs/servicio-sensores.md` (1–177), `docs/entorno.md` (39, 94 y 100), `README.md` (5, 39 y 82–85), `AGENTS.md` (44, 83, 88, 104, 133, 144, 187, 385 y 405) y `docs/tareas.md` (1–39).
4. **Cómo comprobar que funciona:**
   1. Abre `docs/servicio-sensores.md` y revisa el resumen de comprobaciones y la tabla de grupos. Debe aparecer un catálogo de 221 sensores en la lectura elevada.
   2. Con la toolchain cargada, ejecuta `dotnet test .\src\pc\ControlPc.sln -c Release`. Debes ver 73 pruebas superadas: 12 de SensorProbe, 11 de Core y 50 de SensorService.
   3. Para probar el servicio en vivo, abre PowerShell como administrador y ejecuta `. .\scripts\use-toolchain.ps1` y `dotnet run --project .\src\pc\SensorService\ControlPc.SensorService.csproj -c Release`. Debe aparecer `Servicio de sensores escuchando en el named pipe 'ControlPc.SensorService.v1'`. En otra terminal normal, ejecuta `dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --pipe status` y el mismo comando con `--pipe snapshot`. Debes ver `Administrador: sí`, `PawnIO: instalado (2.2.0.0)`, `Muestreo: 1000 ms`, `Sensores: 221` y temperaturas/RPM reales. Los contadores de estado pueden variar entre lecturas. Detén el servicio con `Ctrl+C`.

   Deberías ver: las 73 pruebas superadas, el catálogo de 221 sensores y el pipe respondiendo con estado y lecturas reales. En la validación del usuario el snapshot devolvió 221 lecturas, todas en estado `ok`.
   Si no aparece: si `dotnet` no reconoce el SDK, falta `. .\scripts\use-toolchain.ps1`; si la sonda muestra `Administrador: no` y 112 sensores, el servicio se abrió sin administrador; si el pipe no responde, comprueba que la terminal del servicio sigue abierta. Si es otro error, pásame el texto exacto.
5. **Fecha de creación:** 2026-12-15

## T05 — API segura y emparejamiento · PR #5

1. **Nombre:** API segura y emparejamiento
2. **¿Qué hace y por qué?:** Añade la API HTTPS local del agente en el puerto 54444 con un certificado autofirmado protegido con DPAPI y su huella en el QR, el emparejamiento temporal (2 minutos, un solo uso y cinco intentos), tokens de 256 bits por dispositivo con permisos separados de monitorización, archivos y limpieza, hash en SQLite y revocación, además de la base SQLite WAL para dispositivos y auditoría, mDNS y la comprobación de red privada y firewall. Deja preparado el acceso seguro desde el móvil sin abrir la API a Internet ni exigir administrador al agente; la pantalla WPF de emparejamiento se completa en T06.
3. **Dónde verlo (archivo y líneas):**
   - Agente y arranque: `src/pc/DesktopAgent/AgentRuntime.cs` (1–225), `AgentPaths.cs` (1–24), `AgentDefaults.cs` (1–25), `App.xaml.cs` (1–68), `App.xaml` (1–8) y `ControlPc.DesktopAgent.csproj` (1–24).
   - API y TLS: `src/pc/DesktopAgent/Api/AgentApiServer.cs` (1–285), `AgentApiResponses.cs` (1–68), `AgentAuthenticationMiddleware.cs` (1–40), `AgentSecurityHeadersMiddleware.cs` (1–22), `AgentApiModels.cs` (1–15), `AgentHttpContextKeys.cs` (1–6), `AgentJson.cs` (1–12); `src/pc/DesktopAgent/Security/AgentCertificateStore.cs` (1–200), `AgentCertificate.cs` (1–24), `SecretHash.cs` (1–22), `SecretGenerator.cs` (1–17); `src/pc/DesktopAgent/Pairing/PairingManager.cs` (1–224), `PairingQrPayload.cs` (1–13), `PairingStartResult.cs` (1–6), `PairingResult.cs` (1–14), `PairingCompleteRequest.cs` (1–6) y `AgentEndpoint.cs` (1–8).
   - Dispositivos, SQLite, red y mDNS: `src/pc/DesktopAgent/Devices/DeviceService.cs` (1–142), `DevicePermissions.cs` (1–11), `DevicePermissionNames.cs` (1–26), `DeviceNameValidator.cs` (1–79), `DeviceRecord.cs` (1–9), `DeviceRegistration.cs` (1–6), `AuthenticatedDevice.cs` (1–12); `src/pc/DesktopAgent/Storage/AgentStorage.cs` (1–308), `AuditEntry.cs` (1–8); `src/pc/DesktopAgent/Network/AgentNetworkProbe.cs` (1–267), `AgentNetworkEvaluation.cs` (1–13), `AgentNetworkCategory.cs` (1–9) y `AgentMdnsAdvertiser.cs` (1–107).
   - Pruebas: `tests/pc/DesktopAgent.Tests/ControlPc.DesktopAgent.Tests.csproj` (1–22), `AgentApiFixture.cs` (1–133), `TestSupport.cs` (1–127), `AgentCertificateStoreTests.cs` (1–38), `AgentStorageTests.cs` (1–61), `DeviceServiceTests.cs` (1–133), `PairingManagerTests.cs` (1–237) y `AgentApiIntegrationTests.cs` (1–245).
   - Dependencias y solución: `Directory.Packages.props` (líneas 9, 10 y 14), `src/pc/DesktopAgent/ControlPc.DesktopAgent.csproj` (1–24) y `src/pc/ControlPc.sln` (1–149).
   - Documentación: `docs/api-emparejamiento.md` (1–272), `docs/entorno.md` (39, 96, 105 y 107), `README.md` (5, 39–40 y 88–93), `AGENTS.md` (48, 50, 105, 133, 146, 189 y 387) y `docs/tareas.md` (1–39).
4. **Cómo comprobar que funciona:**
   1. Carga la toolchain con `. .\scripts\use-toolchain.ps1`.
   2. Si el servicio de sensores de T04 sigue abierto, detenlo con `Ctrl+C` para que no bloquee la compilación.
   3. Ejecuta `dotnet test .\src\pc\ControlPc.sln -c Release`. Deben pasar 102 pruebas: 50 de SensorService, 29 de DesktopAgent, 12 de SensorProbe y 11 de Core. Las pruebas de API levantan Kestrel real con TLS y validan emparejamiento, permisos y revocación.
   4. Ejecuta `dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore`: no debe devolver cambios.

   Deberías ver: las 102 pruebas superadas, 0 errores y el formato limpio. En la validación del usuario se obtuvieron 102 pruebas correctas y 0 errores. No hay todavía pantalla de emparejamiento ni botón visible; el QR y la lista de dispositivos se añaden en T06.
   Si no aparece: si `dotnet` no reconoce el SDK, falta `. .\scripts\use-toolchain.ps1`; si falla la compilación porque `ControlPc.Core.dll` está bloqueado, queda un servicio de sensores abierto. Si es otro error, pásame el texto exacto.
5. **Fecha de creación:** 2026-12-15

## T06 — App de escritorio WPF · PR #6

1. **Nombre:** App de escritorio WPF
2. **¿Qué hace y por qué?:** Convierte el runtime de T05 en una aplicación WPF completa con bandeja del sistema, estado de la API y del servicio de sensores, emparejamiento con QR, lista de dispositivos con revocación y pestaña de red. Añade vigilancia de red cada cinco segundos que detiene o reinicia la API y mDNS según el perfil y el firewall, falla cerrado si la sonda no responde y permite regenerar el certificado revocando todos los dispositivos. El QR se genera al pulsar el botón para elegir antes los permisos; la sesión se cancela al salir de la pestaña, minimizar u ocultar la ventana. Cerrar la ventana deja el agente en la bandeja y Salir detiene la API y mDNS. El emparejamiento completo desde el móvil queda para T08.
3. **Dónde verlo (archivo y líneas):**
   - Runtime y arranque: `src/pc/DesktopAgent/AgentRuntime.cs` (1–647), `App.xaml` (1–219), `App.xaml.cs` (1–173), `MainWindow.xaml` (1–119), `MainWindow.xaml.cs` (1–117), `ControlPc.DesktopAgent.csproj` (1–33) y `Security/AgentCertificateStore.cs` (1–208).
   - Interfaz: `src/pc/DesktopAgent/Ui/ViewModels/MainViewModel.cs` (1–238), `StatusViewModel.cs` (1–239), `PairingViewModel.cs` (1–519), `DevicesViewModel.cs` (1–181) y `NetworkViewModel.cs` (1–243); `src/pc/DesktopAgent/Ui/Views/StatusView.xaml` (1–128), `PairingView.xaml` (1–152), `DevicesView.xaml` (1–130), `NetworkView.xaml` (1–175) y sus code-behind (1–11 cada uno); y `src/pc/DesktopAgent/Ui/` con `Services/QrCodeService.cs` (1–18), `Services/SensorStatusService.cs` (1–63), `Services/TrayIconService.cs` (1–92), `Services/DialogService.cs` (1–37), `ViewModels/AsyncCommand.cs` (1–61), `ViewModels/ObservableObject.cs` (1–26), `Formatting/AgentFormatting.cs` (1–58), `Converters/StringToVisibilityConverter.cs` (1–21) y `MainPage.cs` (1–9).
   - Pruebas: `tests/pc/DesktopAgent.Tests/AgentRuntimeTests.cs` (1–242) y `QrCodeServiceTests.cs` (1–18).
   - Dependencias y documentación: `Directory.Packages.props` (14), `docs/app-escritorio.md` (1–96), `docs/api-emparejamiento.md` (1–275), `docs/entorno.md` (1–114), `docs/servicio-sensores.md` (1–177), `README.md` (1–105) y `AGENTS.md` (1–411).
4. **Cómo comprobar que funciona:**
   Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore`, `dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror` y `dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore` deben pasar. En la validación local pasaron 107 pruebas: 50 de SensorService, 12 de SensorProbe, 11 de Core y 34 de DesktopAgent. Los checks Android (`ktlint`, `detekt`, `lintDebug`, `testDebugUnitTest` y ensamblados) también pasaron.

   1. Arranca el agente con `dotnet run --project .\src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj -c Release`. Debe abrirse la ventana `Control PC` con las pestañas Estado, Emparejar, Dispositivos y Red y el indicador `API local Activa` si la red es privada.
   2. En `Estado`, la API debe estar `Activa`. Si `ControlPcSensorService` no está arrancado, aparecerá `No disponible`; para verlo conectado, arranca en una PowerShell de administrador `dotnet run --project .\src\pc\SensorService\ControlPc.SensorService.csproj -c Release` y pulsa `Actualizar`. Debe mostrar `Conectado`, 221 sensores, `Administrador: sí`, `PawnIO: 2.2.0.0` y la última lectura correcta.
   3. En `Emparejar`, deja al menos un permiso marcado y pulsa `Generar código QR`. Debe aparecer el QR con la cuenta atrás de dos minutos; `Generar código QR` se desactiva y `Cancelar` se activa. Pulsa `Cancelar`, genera otra vez y minimiza/restaura: el QR debe cancelarse y `Generar código QR` volver a estar disponible. El emparejamiento completo desde el móvil no se puede probar hasta T08.
   4. En `Dispositivos` debe verse la lista vacía si no hay móviles emparejados. La revocación se completa cuando haya un dispositivo real; el alta y la revocación en el runtime están cubiertas por las pruebas.
   5. En `Red` deben aparecer interfaz, IPv4, perfil, firewall, mDNS, huella y caducidad. Pulsa `Comprobar red`: la API debe seguir activa. Si se pulsa `Regenerar certificado`, hay que confirmar que se revocan todos los dispositivos y cambia la huella.
   6. Cierra la ventana con la X: el icono debe quedar en la bandeja, posiblemente en la flecha de iconos ocultos. Desde el menú, `Abrir Control PC` recupera la ventana y `Salir` termina el proceso. El botón `Salir` del pie también lo termina.

   Deberías ver: la ventana en español con las cuatro pestañas, la API activa en red privada, el QR y su cuenta atrás, la cancelación al minimizar, el estado de sensores y los avisos de red. En la validación se comprobó que, con el servicio de sensores arrancado manualmente, la tarjeta muestra `Conectado` con 221 sensores, `Administrador: sí`, `PawnIO: 2.2.0.0` y lectura correcta.
   Si no aparece: si la API sale `Detenida`, revisa que la red de Windows sea `Privada` y el firewall esté activado, y pulsa `Comprobar red`; si el servicio de sensores sale `No disponible`, arranca `ControlPcSensorService` o comprueba que está instalado; si no se ve el icono de la bandeja, mira en la flecha de iconos ocultos. Si es otro error, pásame el paso y el texto exacto.
5. **Fecha de creación:** 2026-12-15

## T07 — Telemetría en el PC · PR #7

1. **Nombre:** Telemetría en el PC
2. **¿Qué hace y por qué?:** Añade el contrato Protobuf v1 y el WebSocket binario de telemetría en `/api/v1/telemetry`, autenticado con el token del dispositivo y el permiso `monitor`. El hub consulta el catálogo y las lecturas del servicio de sensores, tolera altas y bajas de catálogo, envía instantáneas y deltas, admite suscripciones por grupo o sensor y conserva los últimos datos mientras el servicio está caído; al recuperarse envía una instantánea completa. Además, lee los volúmenes lógicos de Windows, calcula su espacio usado y libre y los enlaza con la temperatura del NVMe asociado. La revocación de un dispositivo cierra sus conexiones WebSocket activas. Las clases C# de Protobuf se generan en Core desde el `.proto`; las pruebas usan orígenes simulados y la comprobación con hardware real se hizo a mano.
3. **Dónde verlo (archivo y líneas):**
   - Contrato: `protocol/controlpc/v1/telemetry.proto` (líneas 1–143), `src/pc/Core/ControlPc.Core.csproj` (líneas 1–16) y `docs/protocol.md` (líneas 1–186).
   - Agente: `src/pc/DesktopAgent/Telemetry/TelemetryHub.cs` (líneas 1–517), `TelemetrySession.cs` (líneas 1–72), `SensorPipeTelemetrySource.cs` (líneas 1–51), `LogicalVolumes.cs` (líneas 1–142), `WindowsLogicalVolumeSource.cs` (líneas 1–146), `TelemetryProtocolMapper.cs` (líneas 1–206) y `TelemetrySubscription.cs` (líneas 1–137).
   - API y runtime: `src/pc/DesktopAgent/Api/TelemetryWebSocketEndpoint.cs` (líneas 1–34), `TelemetryWebSocketConnection.cs` (líneas 1–239), `AgentApiServer.cs` (líneas 1–298), `AgentRuntime.cs` (líneas 1–675) y `Devices/DeviceService.cs` (líneas 1–153).
   - Pruebas: `tests/pc/DesktopAgent.Tests/TelemetryHubTests.cs` (líneas 1–399), `TelemetryMappingTests.cs` (líneas 1–123), `TelemetrySubscriptionTests.cs` (líneas 1–73), `TelemetryWebSocketTests.cs` (líneas 1–243), `TelemetryTestSupport.cs` (líneas 1–415) y `AgentApiFixture.cs` (líneas 1–166).
4. **Cómo comprobar que funciona:** Con la toolchain cargada en PowerShell y el servicio de sensores detenido, ejecuta:

   ```powershell
   dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore
   dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
   dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
   ```

    Deberías ver el formato sin cambios, la compilación con 0 avisos y 0 errores y **143 pruebas correctas** (50 de SensorService, 12 de SensorProbe, 11 de Core y 70 de DesktopAgent). En la validación del usuario salieron 143 pruebas correctas y 0 errores. T07 no tiene pantalla nueva que abrir porque la app Android llega en T08; la parte de hardware real se comprobó a mano y las pruebas automáticas usan datos simulados. Los checks Android (`ktlint`, `detekt`, `lintDebug`, `testDebugUnitTest` y ensamblados) también pasaron.
5. **Fecha de creación:** 2026-12-15

## T08 — Android base y emparejamiento · PR #8

1. **Nombre:** Android base y emparejamiento
2. **¿Qué hace y por qué?:** Crea la base de la app Android en Kotlin/Compose para emparejar el móvil con el agente y recibir su telemetría. Descubre el PC por mDNS con la etiqueta `Tu PC`, lee el QR con CameraX y ZXing, valida y canjea el código de emparejamiento, fija la huella TLS del certificado, guarda el token cifrado con Android Keystore y mantiene el WebSocket de telemetría con reconexión. La pantalla muestra permisos, descubrimiento, emparejamiento, estado de la conexión y recuento de sensores; no incluye dashboard ni servicio en segundo plano, que corresponden a tareas posteriores.
3. **Dónde verlo (archivo y líneas):**
   - Configuración y permisos: `src/android/build.gradle.kts` (líneas 1–8), `src/android/gradle/libs.versions.toml` (líneas 1–56), `src/android/app/build.gradle.kts` (líneas 1–118), `src/android/app/src/main/AndroidManifest.xml` (líneas 1–31), `src/android/app/src/main/res/values/strings.xml` (líneas 1–85), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/AppContract.kt` (líneas 1–19) y `MainActivity.kt` (líneas 1–18).
   - Descubrimiento, seguro y emparejamiento: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/discovery/PcDiscovery.kt` (líneas 1–268), `NsdServiceMapper.kt` (líneas 1–56), `network/AgentTls.kt` (líneas 1–94), `NetworkValidation.kt` (líneas 1–58), `LocalNetworkPermission.kt` (líneas 1–29), `pairing/PairingQr.kt` (líneas 1–118), `PairingApi.kt` (líneas 1–189), `PairingStore.kt` (líneas 1–275), `PairingModels.kt` (líneas 1–30), `DeviceNameValidator.kt` (líneas 1–67), `qr/QrCodeDecoder.kt` (líneas 1–108) y `QrCodeAnalyzer.kt` (líneas 1–62).
   - Telemetría y pantalla: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/telemetry/TelemetryClient.kt` (líneas 1–330), `ui/ControlPcApp.kt` (líneas 1–164), `ui/ControlPcHome.kt` (líneas 1–337), `ui/ControlPcUiState.kt` (líneas 1–37), `ui/MainViewModel.kt` (líneas 1–277), `ui/DiscoveryController.kt` (líneas 1–39), `ui/DiscoveryCard.kt` (líneas 1–75), `ui/TelemetryController.kt` (líneas 1–162), `ui/PairingMessages.kt` (líneas 1–41), `ui/PermissionComponents.kt` (líneas 1–154), `ui/QrScannerScreen.kt` (líneas 1–143) y `ui/QrCameraSession.kt` (líneas 1–88).
   - Pruebas JVM (11 suites y 57 pruebas; `TestTls.kt` es soporte): `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/AppContractTest.kt` (líneas 1–11), `TestTls.kt` (líneas 1–30), `discovery/DiscoveryParsingTest.kt` (líneas 1–41), `network/AgentTlsTest.kt` (líneas 1–167), `network/NetworkValidationTest.kt` (líneas 1–64), `pairing/DeviceNameValidatorTest.kt` (líneas 1–46), `pairing/PairingApiTest.kt` (líneas 1–200), `pairing/PairingQrParserTest.kt` (líneas 1–131), `pairing/PairingRecordTest.kt` (líneas 1–57), `qr/QrCodeDecoderTest.kt` (líneas 1–86), `telemetry/ReconnectDelayTest.kt` (líneas 1–27) y `telemetry/TelemetryClientTest.kt` (líneas 1–237). Pruebas instrumentadas (3 suites, 7 pruebas): `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/MainActivityTest.kt` (líneas 1–21), `pairing/AndroidPairingStoreTest.kt` (líneas 1–105) y `ui/ControlPcHomeTest.kt` (líneas 1–91).
   - Documentación: `docs/android-app.md` (líneas 1–117), `docs/entorno.md` (líneas 1–145), `docs/api-emparejamiento.md` (líneas 1–305), `docs/app-escritorio.md` (líneas 1–98), `docs/tareas.md` (líneas 1–39) y `README.md` (líneas 1–120).
4. **Cómo comprobar que funciona:** Con la toolchain cargada en PowerShell:

   ```powershell
   dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore
   dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
   dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore

   Push-Location .\src\android
   .\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
   Pop-Location
   ```

   Deben pasar 143 pruebas .NET y 57 pruebas JVM de Android. Las 7 pruebas instrumentadas se ejecutan con un móvil real conectado, por USB o por ADB inalámbrico:

   ```powershell
   Push-Location .\src\android
   .\gradlew.bat --no-daemon :app:connectedDebugAndroidTest
   Pop-Location
   ```

   En esta validación se ejecutaron por ADB inalámbrico en un móvil Android 15 (API 35) y pasaron 7/7. Para la comprobación manual, arranca el agente y el servicio de sensores, pulsa `Emparejar` → `Generar código QR` en el PC, escanea el QR desde la app con `Cámara` y comprueba `PC vinculado`, `Conectado`, `221 sensores` y `Tu PC` en el descubrimiento. Después corta y restaura el Wi-Fi para ver la reconexión, revoca el dispositivo en el PC y desvincúlalo desde el móvil. El usuario confirmó que todo el flujo funcionó. El móvil usado es Android 15, así que la tarjeta de permiso de red local de Android 17 no se ha podido probar; esa ruta queda pendiente en un dispositivo Android 17.
5. **Fecha de creación:** 2026-12-16

## T09 — Dashboard Android en vivo · PR #9

1. **Nombre:** Dashboard Android en vivo
2. **¿Qué hace y por qué?:** Convierte el dashboard en la pantalla principal cuando hay un PC emparejado: muestra tarjetas por grupo con indicadores circulares de uso y temperatura máxima, tarjetas de disco por volumen con uso, espacio y temperatura, y estados de conexión, telemetría y sensores. Añade un modo de personalización para añadir, quitar, reordenar y cambiar el tamaño de tarjetas, con la disposición guardada en preferencias privadas; la pantalla de conexión de T08 sigue disponible desde `Conexión`. El panel resume cada grupo con un indicador de uso y otro de temperatura máxima; el resto de sensores sigue viajando en la telemetría, pero no se muestra en las tarjetas. El usuario pidió dejar para una iteración posterior el rediseño de los indicadores en horizontal.
3. **Dónde verlo (archivo y líneas):**
   - Datos y estado: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/telemetry/TelemetryAccumulator.kt` (líneas 1–61), `ui/TelemetryController.kt` (líneas 1–163), `ui/ControlPcUiState.kt` (líneas 1–48) y `ui/MainViewModel.kt` (líneas 1–300).
   - Dominio y persistencia: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/dashboard/DashboardModel.kt` (líneas 1–44), `DashboardMapper.kt` (líneas 1–214), `DashboardFormat.kt` (líneas 1–43), `DashboardLayout.kt` (líneas 1–167), `DashboardLayoutManager.kt` (líneas 1–144) y `DashboardStore.kt` (líneas 1–54).
   - Interfaz y navegación: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardScreen.kt` (líneas 1–398), `DashboardCards.kt` (líneas 1–365), `DashboardEditorScreen.kt` (líneas 1–338), `DashboardGaugeDrawing.kt` (líneas 1–37), `DashboardShared.kt` (líneas 1–46), `ControlPcApp.kt` (líneas 1–269), `ControlPcHome.kt` (líneas 1–343) y `src/android/app/src/main/res/values/strings.xml` (líneas 1–136).
   - Pruebas JVM nuevas (4 suites, 20 pruebas): `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/telemetry/TelemetryAccumulatorTest.kt` (líneas 1–168) y, en `dashboard/`, `DashboardMapperTest.kt` (líneas 1–296), `DashboardLayoutTest.kt` (líneas 1–164) y `DashboardFormatTest.kt` (líneas 1–45). Pruebas instrumentadas nuevas (3 suites, 7 pruebas): `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/dashboard/AndroidDashboardLayoutStoreTest.kt` (líneas 1–76), `ui/DashboardScreenTest.kt` (líneas 1–140) y `ui/DashboardEditorScreenTest.kt` (líneas 1–93).
   - Documentación: `docs/android-app.md` (líneas 1–151), `docs/entorno.md` (líneas 1–147), `docs/protocol.md` (líneas 1–188), `docs/tareas.md` (líneas 1–39), `README.md` (líneas 1–121) y `AGENTS.md` (líneas 1–415).
4. **Cómo comprobar que funciona:** Con la toolchain cargada:

   ```powershell
   Push-Location .\src\android
   .\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
   Pop-Location
   ```

   Deben pasar 77 pruebas JVM en 15 suites. Las 14 pruebas instrumentadas se ejecutan con un móvil real conectado y pasaron 14/14 en un Android 15 (API 35) por ADB inalámbrico:

   ```powershell
   Push-Location .\src\android
   .\gradlew.bat --no-daemon :app:connectedDebugAndroidTest
   Pop-Location
   ```

   No hay cambios funcionales en el PC: se mantienen las 143 pruebas .NET, `dotnet format` y la compilación sin avisos. Para la comprobación manual, con el agente y el servicio de sensores arrancados, pulsa `Emparejar` → `Generar código QR` en el PC y escanea el QR desde la app. Comprueba el dashboard con las tarjetas de CPU, GPU y memoria, los discos C: y D:, el estado `Conectado` y el recuento de sensores. Después usa `Personalizar` para añadir, quitar, reordenar y cambiar el tamaño de tarjetas, cierra y reabre la app para comprobar la persistencia, entra y sale de `Conexión` y corta el Wi-Fi para ver los estados de reconexión. El usuario confirmó que funcionaba. El móvil es Android 15, así que la tarjeta de permiso de red local de Android 17 no se ha podido probar.
5. **Fecha de creación:** 2026-12-16

## T20 — Rediseño del panel y navegación Android · PR #10

1. **Nombre:** Rediseño del panel y navegación Android
2. **¿Qué hace y por qué?:** Sustituye el dashboard editable de T09 y su pantalla `Personalizar` por un panel principal horizontal, sin pestañas y a pantalla completa, con tres tarjetas: Monitorización con las temperaturas de CPU y GPU, Transferencia de archivos con su estado `Próximamente` y Limpieza con el suyo. Añade un indicador de conexión, Ajustes en la esquina superior derecha, navegación jerárquica con vuelta atrás y la pantalla de conexión y emparejamiento dentro de Ajustes. El modo inmersivo oculta las barras del sistema, la cabecera muestra iconos y títulos en mayúsculas con línea separadora, las tarjetas usan degradados oscuros y los anillos de temperatura muestran valor y unidad al mismo tamaño. Retira los archivos de disposición, editor y almacén de T09 para simplificar el mantenimiento.
3. **Dónde verlo (archivo y líneas):**
   - Actividad y pantalla completa: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/MainActivity.kt` (líneas 14–52).
   - Panel y navegación: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardScreen.kt` (líneas 51–352), `ui/ControlPcApp.kt` (líneas 90–157), `ui/SettingsScreen.kt` (líneas 34–146), `ui/SectionPlaceholderScreen.kt` (líneas 1–89) y `ui/SectionHeader.kt` (líneas 1–39).
   - Tarjetas y datos: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardCards.kt` (líneas 40–261), `ui/DashboardGauge.kt` (líneas 32–163), `ui/DashboardGaugeDrawing.kt` (líneas 11–45), `dashboard/DashboardTemperaturePreview.kt` (líneas 3–25), `ui/theme/Theme.kt` (líneas 1–75) y `ui/theme/ControlPcColors.kt` (líneas 1–26).
   - Arte: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardArtwork.kt` (líneas 16–56) y `ui/DashboardIllustrations.kt` (líneas 22–281).
   - Pruebas instrumentadas: `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DashboardScreenTest.kt` (líneas 1–116) y `ui/SettingsScreenTest.kt` (líneas 1–83).
4. **Cómo comprobar que funciona:** Con el agente y el servicio de sensores del PC arrancados, la app emparejada y el móvil en horizontal se debe ver el panel a pantalla completa con las tres tarjetas, sus iconos, títulos en mayúsculas, líneas separadoras y los anillos de CPU y GPU con sus valores y `°C` en la misma línea. Al pulsar cualquier tarjeta se abre su sección; `Ajustes` abre la configuración, `Conexión y emparejamiento` conserva la pantalla de conexión y la vuelta atrás funciona. En Android pasan 75 pruebas JVM, 12 instrumentadas en un móvil Android 13 (API 33) por ADB inalámbrico, y `ktlint`, `detekt`, `lintDebug` y los APK se generan correctamente; el PC mantiene sus 143 pruebas .NET. El usuario confirmó que todo funcionaba el 2026-12-16.
5. **Fecha de creación:** 2026-12-16

## T21 — Monitorización con perfiles y gráficos Android · PR #11

1. **Nombre:** Monitorización con perfiles y gráficos Android
2. **¿Qué hace y por qué?:** Añade a la app Android una sección de monitorización configurable con perfiles: cada perfil tiene nombre editable y su propia lista de gráficos, y permite crear, renombrar y borrar perfiles, añadir o quitar gráficos y conservar la disposición. El selector de sensores agrupa por hardware e incluye el grupo `Unidades` con los volúmenes lógicos de C: y D: (libre, usado, total y porcentajes); los gráficos pueden ser circulares, de barras o de líneas, con color degradado, título personalizado y rango. Al elegir un sensor para añadir un gráfico se abre su configuración; desde el visor se pueden editar los parámetros, cambiar el sensor (desde `Parámetros`), eliminar un gráfico o reorganizarlo en una disposición libre persistente. Las temperaturas y los porcentajes usan 0–100, los sensores de `Unidades` usan la capacidad como rango, los mínimos de los rangos en GB se muestran en MB y el historial en memoria cubre 60 s. La edición y el visor van sobre fondo negro, con una vista de solo gráficos a pantalla completa.
3. **Dónde verlo (archivo y líneas):**
   - Gestión de perfiles, alta y configuración al añadir: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringScreen.kt` (líneas 94–562).
   - Visor a pantalla completa, parámetros, cambio de sensor y diálogos: `ui/MonitoringPresentation.kt` (líneas 45–380) y `ui/MonitoringFreeChartBoard.kt` (líneas 1–308).
   - Gráficos y configuración: `ui/MonitoringCharts.kt` (líneas 56–452), `ui/MonitoringCircularChart.kt` (líneas 1–277), `ui/MonitoringChartConfigDialog.kt` (líneas 29–255) y `ui/MonitoringChartConfigSections.kt` (líneas 1–261).
   - Datos y reglas: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringReducer.kt` (líneas 93–142), `monitoring/MonitoringVolumeSensors.kt` (líneas 12–80) y `monitoring/MonitoringModel.kt` (líneas 1–63).
   - Integración: `ui/MainViewModel.kt` (líneas 75–80 y 215–217).
   - Pruebas: `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/MonitoringScreenTest.kt` (líneas 1–711), `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringControllerTest.kt` (líneas 1–525), `MonitoringChartMathTest.kt` (líneas 1–118) y `MonitoringVolumeSensorsTest.kt` (líneas 1–64).
4. **Cómo comprobar que funciona:** Con el agente y el servicio de sensores del PC arrancados, abre `Monitorización` en la app y crea o elige un perfil. Con `Añadir gráfico`, elige un sensor o `Unidades` → `C:\ libre`: debe abrirse `Configurar gráfico`; cambia tipo, color o rango y pulsa `Guardar` (con `Cancelar` el gráfico no debe añadirse). La lista muestra el gráfico; toca de nuevo el perfil para abrir el visor, comprueba las gráficas circulares, de barras y de líneas, la pulsación larga con `Parámetros`, `Editar` y `Eliminar gráfico`, y dentro de `Parámetros` cambia el sensor. En `Unidades` el rango de C: debe ser 0 MB–capacidad y en temperaturas/porcentajes 0–100; la disposición y los gráficos deben conservarse al cerrar y reabrir la app. En local pasan 122 pruebas JVM en 23 suites y 32 instrumentadas en Android 13 (API 33), además de `ktlintCheck`, `detekt`, `lintDebug` y la generación de APK; el PC mantiene sus 143 pruebas .NET. El usuario confirmó que funcionaba el 2026-12-17.
5. **Fecha de creación:** 2026-12-17

## T10 — Historial en el PC · PR #12

1. **Nombre:** Historial en el PC
2. **¿Qué hace y por qué?:** Añade al agente de escritorio un historial local en SQLite con agregados por minuto de mínimo, máximo, suma y número de muestras para los sensores y las unidades lógicas, con retención configurable desde `appsettings.json`. El sondeo de sensores arranca al iniciar el agente aunque no haya clientes WebSocket, de modo que el historial se alimenta desde el primer minuto. Expone `GET /api/v1/history` con autenticación Bearer y permiso `monitor`, selección de series, rangos, resolución opcional y reducción en el servidor a un máximo de 1440 puntos por serie. Así T11 podrá dibujar el historial en Android sin consultar muestras en bruto.
3. **Dónde verlo (archivo y líneas):**
   - Datos: `src/pc/DesktopAgent/History/HistoryModels.cs` (líneas 1–33), `HistoryOptions.cs` (líneas 1–31), `HistoryConfiguration.cs` (líneas 1–72), `src/pc/DesktopAgent/appsettings.json` (líneas 1–5), `src/pc/DesktopAgent/Storage/AgentStorage.cs` (líneas 10 y 61–69) y `AgentStorage.History.cs` (líneas 1–201).
   - Captura: `src/pc/DesktopAgent/Telemetry/ITelemetrySampleRecorder.cs` (líneas 1–13), `TelemetryHub.cs` (líneas 68–75 y 293–303) y `src/pc/DesktopAgent/History/HistoryRecorder.cs` (líneas 1–348).
   - Integración: `src/pc/DesktopAgent/AgentRuntime.cs` (líneas 89, 302–309 y 345–353), `App.xaml.cs` (línea 32), `ControlPc.DesktopAgent.csproj` (líneas 19–23) y `src/pc/DesktopAgent/Ui/ViewModels/StatusViewModel.cs` (líneas 138–153).
   - API: `src/pc/DesktopAgent/Api/HistoryEndpoint.cs` (líneas 1–164), `AgentApiServer.cs` (líneas 252–254) y `AgentDefaults.cs` (línea 30).
   - Documentación: `docs/historial-pc.md` (líneas 1–179).
   - Pruebas: `tests/pc/DesktopAgent.Tests/HistoryStorageTests.cs` (líneas 1–122), `HistoryRecorderTests.cs` (líneas 1–239), `HistoryQueryServiceTests.cs` (líneas 1–95), `HistoryConfigurationTests.cs` (líneas 1–53), `HistoryApiTests.cs` (líneas 1–128), `AgentStorageTests.cs` (líneas 1–115), `AgentApiFixture.cs` (líneas 1–174) y `TelemetryHubTests.cs` (líneas 1–432).
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes`, `dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror` y `dotnet test .\src\pc\ControlPc.sln -c Release --no-build` deben pasar; en la validación final pasaron 160 pruebas .NET (50 de SensorService, 12 de SensorProbe, 11 de Core y 87 de DesktopAgent) sin avisos. En la comprobación real, con el agente arrancado y el servicio de sensores ejecutándose sin administrador para generar datos, se guardó un minuto completo; `PRAGMA user_version` devolvió 2 y `history_buckets` contenía 106 series y 106 filas, incluida la serie de volúmenes C: y D:. No hay pantalla nueva en T10; la pantalla de historial de Android corresponde a T11.
5. **Fecha de creación:** 2026-12-17

## T11 — Historial en Android · PR #13

1. **Nombre:** Historial en Android
2. **¿Qué hace y por qué?:** Añade una pantalla de historial en la gestión de Monitorización, disponible cuando el perfil seleccionado tiene gráficos. Consulta `GET /api/v1/history` con el certificado fijado y el token del dispositivo, pide los sensores del perfil en lotes de 16 con ventanas alineadas a la resolución y dibuja la media con una banda de mínimo y máximo en los rangos de 1 h, 6 h, 24 h y 7 días. La última respuesta por rango y sensor se guarda en Room para mostrarla mientras actualiza y como respaldo cuando falla la red; desvincular el PC borra la caché. Incluye estados de carga, vacío, error y reintento. El cierre del cliente HTTPS se ejecuta fuera del hilo principal para evitar el bloqueo de red de Android.
3. **Dónde verlo (archivo y líneas):**
   - API y modelos: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/history/HistoryApi.kt` (líneas 1–317), `HistoryModels.kt` (líneas 1–77), `HistoryRepository.kt` (líneas 1–102) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/AppContract.kt` (línea 10).
   - Caché: `history/HistoryCache.kt` (líneas 1–230); esquema exportado en `src/android/app/schemas/io.github.antoniorb1913.controlpc.history.HistoryDatabase/1.json`.
   - Estado y pantalla: `history/HistoryController.kt` (líneas 1–201), `ui/HistoryScreen.kt` (líneas 1–303), `ui/HistoryChartCard.kt` (líneas 1–333), `ui/HistoryStateViews.kt` (líneas 1–153), `ui/HistoryNotices.kt` (líneas 1–101), `ui/HistoryFormat.kt` (líneas 1–26) y `src/android/app/src/main/res/values/strings_t11.xml` (líneas 1–31).
   - Integración: `ui/MainViewModel.kt` (líneas 71–109, 203–218 y 256–268), `ui/ControlPcApp.kt` (líneas 127–144, 178–207 y 323–339), `ui/MonitoringScreen.kt` (líneas 94–101 y 178–192) y `ui/MonitoringTopBar.kt` (líneas 21–122).
   - Dependencias: `src/android/gradle/libs.versions.toml` (líneas 15–16, 33–35 y 59), `src/android/app/build.gradle.kts` (líneas 7, 81–82, 93 y 125–126) y `src/android/build.gradle.kts` (línea 5).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/history/HttpHistoryApiTest.kt` (líneas 1–221), `CachingHistoryRepositoryTest.kt` (líneas 1–204), `HistoryControllerTest.kt` (líneas 1–222), `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/ui/HistoryFormatTest.kt` (líneas 1–31), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/history/RoomHistoryCacheTest.kt` (líneas 1–118), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/HistoryScreenTest.kt` (líneas 1–234) y `MonitoringScreenTest.kt` (línea 123).
4. **Cómo comprobar que funciona:** Con el servicio de sensores y el agente del PC en marcha y la app emparejada, entra en `Monitorización`, elige un perfil con al menos un gráfico y pulsa `Historial`. Deben aparecer los botones `1 h`, `6 h`, `24 h` y `7 días`, y por cada gráfico su línea con banda de mínimo y máximo, el último valor, el mínimo y máximo del periodo y las horas de inicio y fin. Al cambiar de rango se actualiza la gráfica. Con el agente apagado, un rango ya cargado debe conservar los datos con el aviso de datos guardados y `Reintentar`, y un rango no cargado debe mostrar el error de conexión con `Reintentar`; al volver a arrancar el agente, `Reintentar` recupera los datos. En local pasan 160 pruebas .NET, 138 pruebas JVM en 27 suites y las 40 instrumentadas en Android 13 (API 33) por ADB inalámbrico, además de `ktlintCheck`, `detekt`, `lintDebug` y la generación de APK. En la validación se corrigió el cierre del cliente HTTPS fuera del hilo principal y se actualizó `androidx.core` a 1.20.0 para dejar Lint limpio. El usuario confirmó que funcionaba el 2026-12-17.
5. **Fecha de creación:** 2026-12-17

## T22 — Informe de historial en Android · PR #14

1. **Nombre:** Informe de historial en Android
2. **¿Qué hace y por qué?:** Sustituye la pantalla de gráficos de T11 por un panel de informe PDF accesible directamente al pulsar `Historial`, sin ruta intermedia. Permite elegir a mano hasta 32 sensores del catálogo del PC, un periodo de 1 h, 6 h, 24 h, 7 días o fechas y horas personalizadas, y calcular la resolución automáticamente para no superar 600 puntos por serie. Genera un A4 sin gráficos con mínimo, máximo, media ponderada por muestras, pico, nombre del PC, periodo local, resolución y paginación. El PDF se guarda en Descargas en Android 10 o superior y en la carpeta privada de la app en Android 8 y 9, sin nube. En horizontal el formulario usa dos columnas y el botón de generar queda visible sin desplazarse; en vertical se apila. Se retiran la pantalla, el controlador y las pruebas de la UI de gráficos de T11 para no dejar una ruta muerta.
3. **Dónde verlo (archivo y líneas):**
   - Datos y PDF: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/history/HistoryReportModels.kt` (líneas 1–100), `HistoryReportSummary.kt` (líneas 1–60), `HistoryReportController.kt` (líneas 1–136), `HistoryReportServices.kt` (líneas 1–12) y `AndroidHistoryReportFileStore.kt` (líneas 1–98).
   - Interfaz: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/HistoryReportScreen.kt` (líneas 1–76), `HistoryReportSections.kt` (líneas 1–488), `HistoryReportSensorPickerDialog.kt` (líneas 1–311), `HistoryReportPdfWriter.kt` (líneas 1–308), `HistoryReportPdfFormatting.kt` (líneas 1–42), `HistoryReportFormState.kt` (líneas 1–81), `HistoryReportStatus.kt` (líneas 1–131), `AndroidHistoryReportRenderer.kt` (líneas 1–20) y `src/android/app/src/main/res/values/strings_t22.xml` (líneas 1–47).
   - Integración: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/history/HistoryRepository.kt` (líneas 21–27 y 79–145), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcApp.kt` (líneas 137–143 y 176–190), `MainViewModel.kt` (líneas 84–90, 116 y 263–269) y `MonitoringScreen.kt` (línea 181).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/history/HistoryReportModelsTest.kt` (líneas 1–132), `HistoryReportControllerTest.kt` (líneas 1–262), `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/ui/HistoryReportFormStateTest.kt` (líneas 1–45), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/HistoryReportScreenTest.kt` (líneas 1–176) y `AndroidHistoryReportRendererTest.kt` (líneas 1–81).
4. **Cómo comprobar que funciona:** Con el servicio de sensores y el agente del PC en marcha y la app emparejada, entra en `Monitorización`, elige cualquier perfil y pulsa `Historial`. Debe abrirse directamente el panel del informe, sin gráficos ni botón intermedio. Elige sensores (por ejemplo con la búsqueda `libre`), marca un periodo o cambia `Desde` y `Hasta`, pulsa `Generar PDF` y comprueba el mensaje `Informe guardado en Descargas: Informe-ControlPC-AAAAAMMDD-HHMM.pdf`. Abre el archivo en Descargas y verifica que la tabla tiene Sensor, Mín., Máx., Media y Pico, sin gráficos. En Android 8 y 9 el mensaje indica que se guardó en la carpeta privada de la app. En local pasan 160 pruebas .NET, 144 pruebas JVM en 28 suites y las 39 instrumentadas en Android 13 (API 33) por ADB inalámbrico, además de `ktlintCheck`, `detekt`, `lintDebug` y la generación de APK. El usuario confirmó que funcionaba el 2026-12-17.
5. **Fecha de creación:** 2026-12-17

## T12 — Motor de alertas en el PC · PR #15

1. **Nombre:** Motor de alertas en el PC
2. **¿Qué hace y por qué?:** Añade al agente un motor que evalúa reglas sobre las mismas muestras que alimentan el historial, sin duplicar la lectura de sensores. Las reglas se configuran en `appsettings.json` con umbral, comparación, duración, histéresis, cooldown y horas de silencio; generan eventos `raised` y `cleared` que se guardan en SQLite y se exponen en una API autenticada para que T13 pueda convertirlos en notificaciones locales en Android. El estado de las reglas vive en memoria y los eventos sobreviven a los reinicios; las horas de silencio se marcan en cada evento en lugar de ocultarlo, para que el consumidor decida si notifica.
3. **Dónde verlo (archivo y líneas):**
   - Motor y configuración: `src/pc/DesktopAgent/Alerts/AlertModels.cs` (líneas 1–25), `AlertOptions.cs` (1–126), `AlertConfiguration.cs` (1–283), `AlertEngine.cs` (1–186) y `AlertQueryService.cs` (1–37).
   - Persistencia y API: `src/pc/DesktopAgent/Storage/AgentStorage.Alerts.cs` (1–176), `AgentStorage.cs` (líneas 10 y 71), `src/pc/DesktopAgent/Api/AlertEventsEndpoint.cs` (1–150), `AgentApiModels.cs`, `AgentApiResponses.cs`, `AgentApiServer.cs` (líneas 34, 46, 220 y 263) y `AgentDefaults.cs`.
   - Integración y reutilización: `AgentRuntime.cs` (líneas 24, 35–36, 56, 78, 311–326 y 367–373), `App.xaml.cs` (líneas 34–36), `src/pc/DesktopAgent/Telemetry/TelemetrySeriesValues.cs` (1–59), `CompositeTelemetrySampleRecorder.cs` (1–26) y `HistoryRecorder.cs` (línea 230).
   - Pruebas: `tests/pc/DesktopAgent.Tests/AlertEngineTests.cs` (líneas 1–319), `AlertConfigurationTests.cs` (1–152), `AlertEventsApiTests.cs` (1–138), `AlertStorageTests.cs` (1–94), `CompositeTelemetrySampleRecorderTests.cs` (1–34), `AgentStorageTests.cs` y `AgentApiFixture.cs`.
   - Documentación: `docs/alertas-pc.md` (líneas 1–147), además de los enlaces actualizados en `README.md`, `docs/entorno.md`, `docs/api-emparejamiento.md` y `docs/app-escritorio.md`.
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes`, `dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror` y `dotnet test .\src\pc\ControlPc.sln -c Release --no-build` deben pasar; en local pasan 179 pruebas .NET (50 de SensorService, 12 de SensorProbe, 11 de Core y 106 de DesktopAgent). Los checks Android (`ktlintCheck`, `detekt`, `lintDebug` y `testDebugUnitTest`) también pasaron. En la comprobación real se arrancaron el servicio de sensores elevado y el agente: la base migró de `user_version = 2` a `3`, la API de alertas respondió `401` sin token, una regla temporal sobre `monitoring-volume:C:free_percent` generó un evento `raised` y el historial siguió recibiendo series; después se retiraron la regla y el evento de prueba y se dejó el agente sin reglas. T12 no añade pantalla; la pantalla y las notificaciones de alertas en Android corresponden a T13.
5. **Fecha de creación:** 2026-12-17

## T13 — Alertas locales en Android · PR #16

1. **Nombre:** Alertas locales en Android
2. **¿Qué hace y por qué?:** Añade a la app Android la tarjeta `Alertas locales` y un modo vigilancia opcional, sin push ni salida a Internet. El modo usa un servicio en primer plano `specialUse` porque la vigilancia continua no encaja en los tipos de datos o mensajes existentes y Android 15 limita `dataSync` a seis horas diarias. El servicio consulta `GET /api/v1/alerts/events` con un cursor persistente, inicializa el cursor sin notificar los eventos ya existentes y entrega los nuevos en páginas de 100 cada 15 segundos, con reintento cada 30 ante errores de red. Los eventos `raised` y `cleared` se convierten en notificaciones locales o en su cancelación; `quietHours` se respeta en los avisos nuevos, pero un `cleared` en silencio también cancela. El estado, el cursor y los errores se guardan en preferencias privadas, la UI muestra los errores en español, desactivar el modo o desvincular el móvil detiene el servicio y borra notificaciones, y las reglas se siguen configurando en el `appsettings.json` del PC.
3. **Dónde verlo (archivo y líneas):**
   - Cliente y sincronización: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/alerts/AlertEventsModels.kt` (líneas 1–29), `AlertEventsApi.kt` (líneas 1–265), `AlertEventSynchronizer.kt` (líneas 1–56) y `AlertNotificationAction.kt` (líneas 1–26).
   - Notificaciones, estado y servicio: `AlertNotifications.kt` (líneas 1–185), `AlertWatchStore.kt` (líneas 1–128), `AlertWatchController.kt` (líneas 1–60), `AlertWatchService.kt` (líneas 1–318) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/network/NotificationAccess.kt` (líneas 1–28).
   - Integración y permisos: `ui/SettingsScreen.kt` (líneas 103–217), `ui/ControlPcUiState.kt` (líneas 39–41), `ui/MainViewModel.kt` (líneas 55, 66–67, 128, 172–214 y 265), `ui/ControlPcApp.kt` (líneas 54–61, 169 y 386–405), `AppContract.kt` (línea 11), `src/android/app/src/main/AndroidManifest.xml` (líneas 7–9 y 32–39), `src/android/app/src/main/res/values/strings_t13.xml` (líneas 1–30) y `src/android/app/src/main/res/drawable/ic_alert_notification.xml` (líneas 1–10).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/alerts/HttpAlertEventsApiTest.kt` (líneas 1–230), `AlertEventSynchronizerTest.kt` (líneas 1–174), `AlertNotificationPolicyTest.kt` (líneas 1–58), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/alerts/AndroidAlertWatchStoreTest.kt` (líneas 1–59), `AlertNotificationsTest.kt` (líneas 1–83) y `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/SettingsScreenTest.kt` (líneas 1–177).
   - Documentación: `docs/alertas-android.md` (líneas 1–129), además de los enlaces actualizados en `README.md`, `docs/android-app.md`, `docs/entorno.md` y `AGENTS.md`.
4. **Cómo comprobar que funciona:** Con el servicio de sensores y el agente en marcha y la app emparejada, entra en `Ajustes` → `Alertas locales`, permite las notificaciones y activa `Modo vigilancia`; debe quedar la notificación persistente de vigilancia. Para generar un aviso, añade una regla en el `appsettings.json` del PC y reinicia el agente; el evento `raised` debe mostrar la notificación con el nombre de la regla y el valor, y un `cleared` debe retirarla. Desactivar el modo o desvincular el móvil debe detener el servicio y cancelar las notificaciones. Con la toolchain cargada pasan `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest`; en local pasan 157 pruebas JVM en 31 suites y 45 instrumentadas en 11 suites en Android 13 (API 33) por ADB inalámbrico. Las 179 pruebas .NET de T12 no cambian. En la comprobación real se usó una regla temporal `prueba-t13` sobre `monitoring-volume:C:free_percent`; el usuario confirmó el 2026-12-17 que la notificación de prueba le llegó al móvil, después se insertó un `cleared` de prueba que la retiró y se restauró el agente sin reglas.
5. **Fecha de creación:** 2026-12-17

## T14 — API de archivos en el PC · PR #17

1. **Nombre:** API de archivos en el PC
2. **¿Qué hace y por qué?:** Añade al agente la pestaña Archivos para autorizar carpetas locales y una API autenticada con permiso `files` para consultar raíces, listar y leer metadatos, descargar con `Range`, subir por bloques reanudables con SHA-256, enviar a la papelera de Windows y consultar el historial de transferencias de cada dispositivo. Las raíces se gestionan solo en el PC, las rutas se normalizan y se bloquean recorridos, enlaces y puntos de unión; los temporales de subida viven en el directorio destino con prefijo reservado y no se publican hasta verificar el hash. La base migra a `user_version = 4` y las operaciones relevantes quedan auditadas. El cliente Android que consumirá la API se implementa en T15.
3. **Dónde verlo (archivo y líneas):**
   - Raíces y seguridad de rutas: `src/pc/DesktopAgent/Files/AuthorizedRootService.cs` (líneas 1–98), `AuthorizedPathResolver.cs` (1–414), `FileRelativePath.cs` (1–146), `FileCatalogService.cs` (1–116), `IRecycleBin.cs` (1–95) y `FileDeletionService.cs` (1–66).
   - Transferencias: `FileDownloadService.cs` (1–214), `FileUploadService.cs` (1–692), `FileTransferService.cs` (1–119), `FileServices.cs` (1–39) y `FileDownloadPlan.cs` (1–72).
   - API e integración: `src/pc/DesktopAgent/Api/FilesApi.cs` (1–596), `FileApiModels.cs` (1–53), `AgentApiServer.cs` (líneas 49, 226 y 272), `AgentDefaults.cs` (1–47) y `AgentRuntime.cs` (líneas 271–283 y 387).
   - Persistencia: `src/pc/DesktopAgent/Storage/AgentStorage.Files.cs` (1–426) y `AgentStorage.cs` (líneas 52–80).
   - Interfaz de escritorio: `Ui/ViewModels/FilesViewModel.cs` (1–214), `Ui/Views/FilesView.xaml` (1–113), `Ui/Services/FolderPickerService.cs` (1–24), `MainWindow.xaml` (línea 80) y `App.xaml.cs` (líneas 38–42).
   - Pruebas: `tests/pc/DesktopAgent.Tests/FileRelativePathTests.cs` (1–83), `ByteRangeHeaderTests.cs` (1–63), `FileRootAndCatalogTests.cs` (1–177), `FilesApiTests.cs` (1–527), `FileUploadServiceTests.cs` (1–64), `AgentStorageTests.cs` (1–208) y `AgentApiFixture.cs` (1–193).
   - Documentación: `docs/archivos-pc.md` (1–376), además de los enlaces actualizados en `README.md`, `docs/api-emparejamiento.md`, `docs/app-escritorio.md`, `docs/entorno.md` y `AGENTS.md`.
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore`, `dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror` y `dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore` deben pasar; en local pasan 241 pruebas .NET (50 de SensorService, 12 de SensorProbe, 11 de Core y 168 de DesktopAgent), con 0 avisos. En el PC se reinició el agente sin tocar el servicio de sensores: la base migró de `user_version = 3` a `4`, la API volvió a escuchar y la pestaña Archivos apareció con el estado vacío. Se verificó la papelera real de Windows con un archivo temporal. El usuario confirmó el 2026-12-20 que la pestaña Archivos funcionaba tras añadir y quitar una carpeta. El flujo completo desde Android se comprobará con el cliente de T15.
5. **Fecha de creación:** 2026-12-20

## T15 — Explorador de archivos Android · PR #18

1. **Nombre:** Explorador de archivos Android
2. **¿Qué hace y por qué?:** Añade el cliente Android de la API de archivos de T14: explorador de raíces y carpetas del PC, descargas con `Range`, descarga simultánea de varios archivos, subida por bloques reanudables con SHA-256 y cola persistente por emparejamiento, resolución de conflictos con **Sobrescribir** y **Quitar**, y borrado a la papelera de Windows con confirmación. La tarjeta del panel resume avisos, transferencia activa con tamaño transferido, última transferencia y estado vacío; durante la actividad se muestra un pop-up modal centrado con el fondo oscurecido y desenfocado, que incluye el tamaño y se cierra con **Ocultar** o Atrás sin cancelar la transferencia. Las subidas siguen siendo secuenciales. Las mejoras visuales de la tarjeta quedan para una tarea posterior.
3. **Dónde verlo (archivo y líneas):**
   - Cliente y cola: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/files/FilesApi.kt` (líneas 28–699), `FilesController.kt` (1–1487), `FilesUiState.kt` (1–119), `FileModels.kt` (1–126), `TransferQueue.kt` (1–171) y `TransferFileStore.kt` (1–251).
   - Interfaz: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransfersScreen.kt` (líneas 44–380), `TransfersHomeContent.kt` (29–156), `TransfersBrowserContent.kt` (50–555), `TransfersProgress.kt` (35–205), `TransfersComponents.kt` (1–566), `TransfersDetailContent.kt` (1–288), `TransfersFormatting.kt` (1–250), `TransfersSummary.kt` (1–135), `DashboardTransferContent.kt` (26–229), `MainViewModel.kt` (106–149 y 347), `ControlPcApp.kt` (118–267) y `res/values/strings_t15.xml`.
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/files/HttpFilesApiTest.kt` (líneas 1–461), `FilesControllerBrowserTest.kt` (1–172), `FilesControllerUploadTest.kt` (1–334), `FilesControllerDownloadTest.kt` (1–134), `TransferQueueCodecTest.kt` (1–72), `ui/TransfersSummaryTest.kt` (1–174), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/TransfersScreenTest.kt` (1–644), `DashboardScreenTest.kt` (1–261) y `files/AndroidTransferQueueStoreTest.kt` (1–89).
   - Documentación: `docs/archivos-android.md` (líneas 1–198), además de los enlaces actualizados en `README.md`, `AGENTS.md`, `docs/android-app.md`, `docs/entorno.md`, `docs/archivos-pc.md` y `docs/tareas.md`.
4. **Cómo comprobar que funciona:** Con la app instalada en el móvil Android 13 y emparejada con permiso `files`, abre Transferencia y comprueba las descargas, la selección de varios archivos y su descarga simultánea, la cola de subidas, la reanudación, el conflicto con **Sobrescribir**/**Quitar**, el borrado a papelera, el tamaño en la tarjeta del panel y el pop-up con **Ocultar** y Atrás. Con la toolchain cargada deben pasar `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest`; en local pasan 184 pruebas JVM en 37 suites y 67 instrumentadas en 13 suites en Android 13 (API 33) por ADB inalámbrico. El usuario confirmó el 2026-12-21 que funcionaba perfectamente.
5. **Fecha de creación:** 2026-12-21

## T23 — Mejoras de transferencias · PR #19

1. **Nombre:** Mejoras de transferencias
2. **¿Qué hace y por qué?:** Reorganiza Transferencias en Android con una cabecera que combina **Volver** y las pestañas **Inicio**, **Descargar** y **Subir**; **Inicio** en dos columnas con la actividad local y Recientes; un navegador de filas compactas, sin las tarjetas y líneas de ayuda que consumían espacio; y un flujo de subida en el que **Elegir archivos** adjunta la selección a la carpeta actual y **Subir aquí** la encola. Añade el borrado del historial de transferencias: una entrada terminada desde su detalle o todas las terminadas desde Recientes, con confirmación. En el agente del PC se añaden `DELETE /api/v1/files/transfers/{id}` y `DELETE /api/v1/files/transfers`, limitados al dispositivo autenticado y a las transferencias terminadas; no se borran archivos, no se toca el historial del otro dispositivo y las transferencias en curso se conservan. El usuario aceptó la tarea el 2026-12-21 y pospuso retoques visuales adicionales para el final del proyecto.
3. **Dónde verlo (archivo y líneas):**
   - Agente del PC: `src/pc/DesktopAgent/AgentDefaults.cs` (líneas 46–48), `src/pc/DesktopAgent/Api/FilesApi.cs` (32–33 y 352–414), `Files/FileTransferService.cs` (62–78), `Storage/AgentStorage.Files.cs` (242–281) y `Files/FileErrors.cs` (29–30 y 192–207).
   - Pruebas del PC: `tests/pc/DesktopAgent.Tests/FilesApiTests.cs` (1–622; pruebas nuevas en 370 y 413).
   - API y control Android: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/files/FilesApi.kt` (48–50, 179–202 y 340–341), `FilesController.kt` (188–322, 518–534 y 1492) y `FilesUiState.kt` (34, 73, 89 y 123–129).
   - Interfaz Android: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransfersScreen.kt` (55–578), `TransfersHomeContent.kt` (1–214), `TransfersBrowserContent.kt` (1–558), `TransfersDetailContent.kt` (1–307), `TransfersUiModels.kt` (1–74), `TransfersComponents.kt` (1–507), `res/values/strings_t15.xml` y `res/values/strings.xml`.
   - Pruebas Android: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/files/FilesControllerHistoryTest.kt` (1–75), `FilesControllerUploadTest.kt` (1–364), `HttpFilesApiTest.kt` (1–480), `FilesTestFakes.kt` (1–347) y `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/TransfersScreenTest.kt` (1–765).
   - Documentación: `docs/archivos-android.md` (1–208), `docs/archivos-pc.md` (1–390), `docs/android-app.md` (1–423), `docs/entorno.md` (1–165), `docs/tareas.md` (línea 29), `README.md` (1–142) y `AGENTS.md`.
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore`, `dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror` y `dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore` pasan; en local pasan 243 pruebas .NET (50 de `SensorService`, 12 de `SensorProbe`, 11 de `Core` y 170 de `DesktopAgent`). En Android deben pasar `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest`; en local pasan 187 pruebas JVM en 38 suites y 70 instrumentadas en 13 suites en Android 13 (API 33). El usuario aceptó la implementación el 2026-12-21 y dejó los retoques visuales para el final. Las pruebas de interfaz usaron datos simulados y no se borró el historial real.
5. **Fecha de creación:** 2026-12-21

## T16 — Motor de limpieza en el PC · PR #20

1. **Nombre:** Motor de limpieza en el PC
2. **¿Qué hace y por qué?:** Añade la pestaña Limpieza al agente y la API con permiso `cleanup` para cuatro categorías fijas: papelera de reciclaje, Descargas, temporales del usuario y temporales de Windows. La vista previa informa de disponibilidad, archivos y bytes; la ejecución exige un token de confirmación aleatorio de 32 bytes, asociado al dispositivo, válido cinco minutos y de un solo uso. La limpieza omite los archivos bloqueados o sin permiso y los informa, conserva las carpetas raíz, no sigue enlaces simbólicos y registra `cleanup_completed` en la auditoría. Los temporales de Windows los limpia un ayudante elevado separado, sin red, que solo acepta vista previa y limpieza de `%SystemRoot%\Temp` por named pipe. La limpieza es manual y permanente tras la confirmación; no hay umbral de antigüedad. El arranque automático del ayudante queda para T18; en T16 se inició a mano para las pruebas. El usuario validó la tarea el 2026-12-21.
3. **Dónde verlo (archivo y líneas):**
   - Núcleo: `src/pc/Core/Cleanup/CleanupDirectory.cs` (1–367), `CleanupHelperProtocol.cs` (1–27), `CleanupHelperMessages.cs` (1–32) y `src/pc/Core/Ipc/IpcFrameCodec.cs` (1–85).
   - Ayudante: `src/pc/CleanupHelper/Program.cs` (1–42) y `CleanupPipeServer.cs` (1–251).
   - Motor del agente: `src/pc/DesktopAgent/Cleanup/CleanupService.cs` (1–349), `CleanupModels.cs` (1–108), `CleanupErrors.cs` (1–66), `CleanupHelperClient.cs` (1–160), `WindowsRecycleBinMaintenance.cs` (1–106), `IRecycleBinMaintenance.cs` (1–20), `IWindowsTempCleanup.cs` (1–23) y `WindowsCleanupPaths.cs` (1–54).
   - API y runtime: `src/pc/DesktopAgent/Api/CleanupApi.cs` (1–195), `Api/CleanupApiModels.cs` (1–32), `AgentRuntime.cs` (288–299 y 403), `Api/AgentApiServer.cs` (38, 52, 232 y 279) y `AgentDefaults.cs` (50 y 52).
   - Interfaz WPF: `src/pc/DesktopAgent/Ui/Views/CleanupView.xaml` (1–117), `Ui/Views/CleanupView.xaml.cs` (1–11), `Ui/ViewModels/CleanupViewModel.cs` (1–241), `MainWindow.xaml` (83–85), `Ui/MainPage.cs` (1–11) y `Ui/ViewModels/MainViewModel.cs` (38, 53 y 218–219).
   - Pruebas: `tests/pc/DesktopAgent.Tests/CleanupDirectoryTests.cs` (1–122), `CleanupServiceTests.cs` (1–365), `CleanupApiTests.cs` (1–193), `CleanupHelperClientTests.cs` (1–127), `AgentApiFixture.cs` (1–228) y `TestSupport.cs` (1–246).
   - Documentación: `docs/limpieza-pc.md` (1–192), `docs/adr/0002-seguridad-y-red-local.md` (36–50), `docs/tareas.md` (línea 22), `docs/api-emparejamiento.md`, `docs/app-escritorio.md`, `docs/entorno.md`, `README.md` y `AGENTS.md`.
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore`, `dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror` y `dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore` pasan; en local pasan 261 pruebas .NET (50 de `SensorService`, 12 de `SensorProbe`, 11 de `Core` y 188 de `DesktopAgent`, 18 nuevas de limpieza). Se arrancó el agente real con el servicio de sensores y el ayudante elevado: la pestaña Limpieza cargó las cuatro categorías con datos reales y Windows Temp se consultó a través del ayudante. El usuario confirmó el 2026-12-21 que estaba todo bien. Las pruebas automáticas de borrado usan carpetas temporales, una papelera simulada y un pipe real, sin tocar la papelera del usuario. El ayudante se inició a mano en T16; T18 deberá instalarlo y arrancarlo.
5. **Fecha de creación:** 2026-12-21

## T17 — Limpieza en Android · PR #21

1. **Nombre:** Limpieza en Android
2. **¿Qué hace y por qué?:** Sustituye la pantalla provisional de Limpieza por una pantalla propia que usa la API de T16 con el permiso `cleanup`. La tarjeta del panel muestra el tamaño total que se puede liberar o su estado (sin permiso, sin conexión, cargando, vacío o error). La pantalla pide una vista previa al PC, resume bytes y archivos, reparte las cuatro categorías en una cuadrícula de dos columnas en horizontal o en una columna desplazable en vertical, permite seleccionar las categorías disponibles y activa Limpiar solo con selección. La ejecución exige una confirmación explícita que avisa de que la eliminación es permanente, conserva las carpetas y omite los archivos en uso; usa el token de un solo uso de cinco minutos, bloquea la pantalla y Atrás mientras dura, muestra eliminados, omitidos y categorías fallidas, y vuelve a consultar la vista previa. Maneja estados de carga, vacío, error, permiso de red local ausente y permiso `cleanup` ausente, con mensajes en español. Las esperas son de 900 s de lectura y 1200 s totales porque limpiar temporales puede superar los 60 s. Solo limpia el PC, no toca archivos del móvil y no añade permisos de almacenamiento. Se elimina `SectionPlaceholderScreen.kt` y los textos provisionales; no se modifica código del PC.
3. **Dónde verlo (archivo y líneas):**
   - Cliente y controlador: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/cleanup/CleanupModels.kt` (1–95), `CleanupApi.kt` (1–389), `CleanupUiState.kt` (1–55) y `CleanupController.kt` (1–297); `AppContract.kt` (líneas 15–16) y `network/AgentTls.kt` (36–41 y 73–74).
   - Interfaz: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/CleanupScreen.kt` (1–840), `CleanupDashboardContent.kt` (14–94), `CleanupFormatting.kt` (1–35), `DashboardCards.kt` (113–133 y 200–219), `DashboardScreen.kt` (56, 97, 280, 313 y 336), `MainViewModel.kt` (124–135, 163–167, 195, 204, 312, 371–372 y 417), `ControlPcApp.kt` (118, 168–175 y 218–286) y `res/values/strings_t17.xml` (1–73).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/cleanup/HttpCleanupApiTest.kt` (1–265), `CleanupControllerTest.kt` (1–292), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/CleanupScreenTest.kt` (1–326) y `DashboardScreenTest.kt` (1–314; pruebas nuevas en 157–179).
   - Documentación: `docs/limpieza-android.md` (1–116), `docs/android-app.md` (1–458), `docs/tareas.md` (línea 23), además de `README.md`, `AGENTS.md`, `docs/entorno.md`, `docs/archivos-android.md`, `docs/alertas-android.md` y `docs/limpieza-pc.md`.
4. **Cómo comprobar que funciona:** Con la toolchain cargada, en Android pasan `:app:ktlintCheck`, `:app:detekt`, `:app:lintDebug`, `:app:testDebugUnitTest`, `:app:assembleDebug` y `:app:assembleDebugAndroidTest`; en local pasan 198 pruebas JVM en 40 suites y 82 instrumentadas en 14 suites en el móvil Android 13 (API 33) por ADB inalámbrico. T17 no modifica el PC. La app se instaló con `install -r` y el emparejamiento existente se conservó; con la vinculación anterior, sin permiso `cleanup`, se comprobó que la tarjeta mostraba `Sin permiso` y la pantalla `Falta el permiso de limpieza`. Las pruebas automáticas usan respuestas simuladas y no borran archivos. El usuario respondió «todo ok» el 2026-12-21 y confirmó la tarea.
5. **Fecha de creación:** 2026-12-21

## T24 — Rediseño visual del panel Android · PR #22

1. **Nombre:** Rediseño visual del panel Android
2. **¿Qué hace y por qué?:** Adopta el diseño visual de referencia en MonitorPro: cabecera de marca con indicador
   de conexión y botón de Ajustes circular, resumen real de salud con CPU, RAM y almacenamiento, tres tarjetas
   estáticas con iconos 3D propios, modo inmersivo y la identidad MonitorPro con icono adaptativo. La tarjeta del
   panel deja de mostrar el resumen dinámico de transferencias y limpieza; esos estados siguen en sus pantallas.
   Extiende después el sistema de cristal líquido a los interiores de Monitorización, Transferencia, Limpieza,
   Ajustes y Conexión, con una barra lateral persistente en Transferencia, iconos de resumen dibujados con Compose
   Canvas y botones de acción con el mismo tratamiento visual. En la revisión final se añaden: la barra de resumen
   más baja con el anillo, los iconos y los textos ajustados, y las tarjetas más altas; el pop-up de transferencia
   con **Ocultar** y **Cancelar**, y las tarjetas locales con **Cancelar** en lugar de **Quitar**; y el arrastre de
   cada gráfico desde cualquier punto de su superficie en modo edición, manteniendo el redimensionado desde el asa
   inferior derecha y sin cambiar el dibujo, los datos ni los colores de los gráficos. El usuario confirmó el
   resultado final el 22 de diciembre de 2026.
3. **Dónde verlo (archivo y líneas):**
   - Panel y sistema visual: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardScreen.kt` (1–250), `DashboardHeader.kt` (1–288), `DashboardCards.kt` (1–929), `DashboardSummaryCard.kt` (1–426), `DashboardSummaryArtwork.kt` (1–363; iconos en 23, 101 y 157), `DashboardHealthBlock.kt` (1–250), `DashboardIllustrations.kt` (1–154), `DashboardArtwork.kt` (1–249) e `InteriorGlass.kt` (1–426).
   - Transferencias: `TransfersScreen.kt` (1–653), `TransfersProgress.kt` (1–224; acciones con **Ocultar** y **Cancelar** en 109–224), `TransfersComponents.kt` (1–542), `TransfersHomeContent.kt` (1–166), `TransfersBrowserContent.kt` (1–590), `TransfersDetailContent.kt` (1–326) y `res/values/strings_t15.xml`.
   - Monitorización: `MonitoringScreen.kt` (1–572), `MonitoringPresentation.kt` (1–380), `MonitoringChartInteraction.kt` (1–422; superficie de arrastre en 279–326), `MonitoringFreeChartBoard.kt` (1–316) y el resto de pantallas y diálogos interiores de `ui/Monitoring*.kt`.
   - Limpieza, Ajustes y conexión: `CleanupScreen.kt` (1–855), `SettingsScreen.kt` (1–277), `ControlPcHome.kt` (1–388) y `res/values/strings_t17.xml`; también los recursos e interiores comunes de `ui/Dashboard*.kt`, `ui/Transfers*.kt` y `ui/Monitoring*.kt`.
   - Identidad y recursos: `docs/iconos/` (originales de 1024 px), `src/android/app/src/main/res/drawable-nodpi/` (iconos e ilustraciones), `res/mipmap-anydpi/ic_launcher.xml`, `res/mipmap-*/` (icono adaptativo), `res/values/strings.xml` y `res/values/strings_t17.xml`.
   - Pruebas: `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DashboardScreenTest.kt` (1–203), `MonitoringScreenTest.kt` (1–770), `TransfersScreenTest.kt` (1–815), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/MainActivityTest.kt` (1–32) y el resto de la suite instrumentada (83 pruebas en 14 suites); en JVM pasan 196 pruebas en 40 suites.
   - Documentación: `docs/android-app.md` (1–569), `docs/archivos-android.md` (1–209), `docs/iconos/README.md` (1–54), `docs/entorno.md` (1–185), `docs/tareas.md` (línea 30) y los enlaces actualizados en `README.md`, `AGENTS.md`, `docs/alertas-android.md` y `docs/limpieza-android.md`.
4. **Cómo comprobar que funciona:** Con la toolchain cargada en Android pasan `:app:ktlintCheck`, `:app:detekt`, `:app:lintDebug`, `:app:testDebugUnitTest`, `:app:assembleDebug` y `:app:assembleDebugAndroidTest`; en local pasan 196 pruebas JVM en 40 suites y 83 instrumentadas en 14 suites en el móvil Android 13 (API 33) por ADB inalámbrico. En la app: el panel muestra los tres iconos del resumen, la barra más estrecha y las tarjetas más altas; el pop-up de una transferencia activa ofrece **Ocultar** y **Cancelar**, y al ocultarlo la tarjeta local usa **Cancelar**; en Monitorización, tras **Editar**, se puede arrastrar un gráfico desde cualquier punto y el asa inferior derecha sigue cambiando el tamaño. Se instaló con `install -r` conservando el emparejamiento. El usuario respondió «ahora mejor perfecto, todo ok» el 2026-12-22 y confirmó la tarea.
5. **Fecha de creación:** 2026-12-22

## T18 — Instalador Windows · PR #23

1. **Nombre:** Instalador Windows
2. **¿Qué hace y por qué?:** Publica el agente, el servicio de sensores y el ayudante de limpieza como
   aplicaciones self-contained para `win-x64` y genera con Inno Setup un instalador que los copia en
   `Program Files\Control PC`. Registra dos servicios con arranque automático, crea reglas de firewall para
   TCP 54444 y UDP 5353 limitadas a red privada y subred local, añade accesos directos y el agente evita
   abrir una segunda instancia. La desinstalación retira servicios, reglas, accesos y archivos sin borrar
   `%LOCALAPPDATA%\ControlPc\Agent`; así el proyecto se usa sin la toolchain de desarrollo y los sensores y
   el ayudante quedan instalados de forma permanente.
3. **Dónde verlo (archivo y líneas):**
   - Instalador: `installer/ControlPc.iss` (1–218), `installer/build.ps1` (1–118) y
     `installer/scripts/ControlPc.InstallActions.ps1` (1–330).
   - Agente y servicios: `src/pc/DesktopAgent/SingleInstanceGuard.cs` (1–32), `src/pc/DesktopAgent/App.xaml.cs`
     (34–47), `src/pc/DesktopAgent/AgentDefaults.cs` (19), `src/pc/Core/ProductInfo.cs` (1–9),
     `src/pc/CleanupHelper/Program.cs` (1–35) y `src/pc/CleanupHelper/CleanupHelperWorker.cs` (1–37).
   - Pruebas: `tests/pc/DesktopAgent.Tests/SingleInstanceGuardTests.cs` (1–29) y
     `tests/pc/Core.Tests/ProductInfoTests.cs` (1–30).
   - Documentación: `docs/instalador.md` (1–132) y `docs/adr/0003-instalador-windows.md` (1–78).
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet format .\src\pc\ControlPc.sln --verify-no-changes`,
   `dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror` y
   `dotnet test .\src\pc\ControlPc.sln -c Release` deben pasar; en local pasan 264 pruebas .NET.
   `.\installer\build.ps1` genera `artifacts\installer\ControlPc-Setup-0.1.0.exe`. Iniciar el Setup como
   administrador: deben quedar `Control PC - Servicio de sensores` y `Control PC - Ayudante de limpieza` en
   ejecución y arranque automático, y las reglas `Control PC - API local` y `Control PC - mDNS` con perfil
   privado, `LocalSubnet` y el agente como programa. Al abrir Control PC desde Inicio, la API local queda
   activa, MonitorPro sigue emparejada y en vivo y Windows Temp está disponible en Limpieza; una segunda
   apertura no crea otra instancia. Al cerrar sesión y volver a entrar, el agente arranca solo; el usuario lo
   confirmó el 2026-12-22. Al desinstalar desaparecen servicios, reglas, accesos directos y archivos y se
   conservan el certificado y los datos de `%LOCALAPPDATA%\ControlPc\Agent`. Se probó instalación,
   desinstalación y reinstalación.
5. **Fecha de creación:** 2026-12-22

## T19 — Endurecimiento y release interna · PR #24

1. **Nombre:** Endurecimiento y release interna
2. **¿Qué hace y por qué?:** Reúne la revisión final de seguridad y rendimiento, la documentación de
   arquitectura y seguridad, los avisos de terceros y el bloqueo de dependencias. Añade los lockfiles de
   NuGet y Gradle, adapta la CI para restaurar .NET en modo bloqueado y hace determinista el lint de Android
   para las versiones ya fijadas. Deja el repositorio documentado y con las pruebas finales ejecutadas sobre
   el estado en que T18 ya está fusionada (PR #23).
3. **Dónde verlo (archivo y líneas):**
   - Documentación: `docs/architecture.md` (1–234), `docs/security.md` (1–255),
     `THIRD_PARTY_NOTICES.md` (1–115), `docs/tareas.md` (línea 25) y `README.md` (líneas 38–40 y 95–99).
   - Bloqueo de dependencias: `Directory.Build.props` (línea 10), `.github/workflows/ci.yml` (línea 33),
     `src/android/app/build.gradle.kts` (líneas 13–15 y 69–74), los `packages.lock.json` de los proyectos
     .NET, `src/android/app/gradle.lockfile` y `src/android/settings-gradle.lockfile`.
   - Revisión y estado: `docs/security.md` (secciones 5–9), `docs/HISTORIAL.md` (entrada T18, PR #23) y
     `docs/tareas.md` (estado de T19).
4. **Cómo comprobar que funciona:** Con la toolchain cargada, `dotnet restore .\src\pc\ControlPc.sln --locked-mode`,
   `dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore`,
   `dotnet build .\src\pc\ControlPc.sln -c Release --no-restore --warnaserror` y
   `dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore` deben pasar; el 2026-12-22 pasan
   264 pruebas .NET (12 de Core, 12 de SensorProbe, 50 de SensorService y 190 de DesktopAgent), con formato
   correcto y cero avisos. En Android, `:app:ktlintCheck`, `:app:detekt`, `:app:lintDebug`,
   `:app:testDebugUnitTest`, `:app:assembleDebug` y `:app:assembleDebugAndroidTest` pasan con los lockfiles;
   196 pruebas JVM en 40 suites. Los enlaces relativos de los 27 archivos Markdown son válidos. El README
   enlaza arquitectura, seguridad y avisos de terceros, y `docs/tareas.md` marca T19 como confirmada. El
   usuario confirmó la tarea el 2026-12-22.
5. **Fecha de creación:** 2026-12-22

## T25 — Vigilancia tras reinicio y batería · PR #25

1. **Nombre:** Vigilancia tras reinicio y batería
2. **¿Qué hace y por qué?:** Mantiene el Modo vigilancia al reiniciar el móvil o actualizar la app: un receptor
   de `BOOT_COMPLETED` y `MY_PACKAGE_REPLACED` relanza el servicio solo si la preferencia `enabled` sigue
   activa. Añade en Ajustes una guía con el estado de la exención de batería, un botón que abre el diálogo del
   sistema para pedirla y un recordatorio del autoarranque del fabricante. No cambia el resto de alertas ni
   añade red externa.
3. **Dónde verlo (archivo y líneas):**
   - Receptor y política: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/alerts/AlertWatchBootReceiver.kt`
     (líneas 1–19) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/alerts/AlertWatchRestartPolicy.kt`
     (líneas 1–15).
   - Batería: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/alerts/BatteryOptimizationAccess.kt`
     (líneas 1–22), `ui/MainViewModel.kt` (líneas 79 y 224), `ui/ControlPcApp.kt` (líneas 183 y 484–490) y
     `ui/ControlPcUiState.kt` (línea 42).
   - Ajustes y manifiesto: `ui/SettingsScreen.kt` (líneas 40, 83, 110 y 211–236),
     `src/android/app/src/main/res/values/strings_t13.xml` (líneas 11–14) y
     `src/android/app/src/main/AndroidManifest.xml` (líneas 10–11 y 42–49).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/alerts/AlertWatchRestartPolicyTest.kt`
     (líneas 1–29) y `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/SettingsScreenTest.kt`
     (líneas 171–233).
4. **Cómo comprobar que funciona:** En `Ajustes` → `Alertas locales`, con el modo activado, aparece la guía y
   el botón `Permitir en segundo plano`; el botón abre el diálogo del sistema. Tras conceder la exención, se
   reinició el móvil y se desbloqueó sin abrir MonitorPro: el servicio y la notificación
   `Vigilando alertas del PC.` volvieron solos. Pasan `ktlintCheck`, `detekt`, `lintDebug`,
   `testDebugUnitTest` (200 pruebas JVM en 41 suites), `assembleDebug` y `assembleDebugAndroidTest`; pasan 85
   pruebas instrumentadas en 14 suites en Android 13 (API 33). El usuario confirmó la tarea el 2026-12-22.
5. **Fecha de creación:** 2026-12-22

## T26 — Transferencias en segundo plano · PR #26

1. **Nombre:** Transferencias en segundo plano
2. **¿Qué hace y por qué?:** Mantiene el proceso vivo en primer plano mientras hay una subida o una descarga
   activa mediante `TransferForegroundService` de tipo `dataSync`, sin cambiar el motor ni la cola de
   `FilesController`. Publica una notificación de baja importancia con título, archivo, porcentaje y cola, y
   una acción Cancelar que usa las mismas acciones que el pop-up para la transferencia activa. La limpieza de
   notificaciones de alertas y vigilancia se limita a sus dos canales para no retirar la notificación de una
   transferencia en curso. Si la app se cierra por completo, las descargas activas se pierden y las subidas
   pendientes quedan en la cola; Android 15 limita los servicios `dataSync` a seis horas en 24 horas.
3. **Dónde verlo (archivo y líneas):**
   - Servicio y sesión: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/files/TransferForegroundService.kt`
     (líneas 22–180), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/files/TransferBackgroundSession.kt`
     (líneas 1–24) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/files/TransferForegroundContent.kt`
     (líneas 1–9).
   - Notificación: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/files/TransferNotifications.kt`
     (líneas 13–141), `src/android/app/src/main/res/values/strings_t26.xml` (líneas 1–8) y
     `src/android/app/src/main/res/drawable/ic_transfer_notification.xml` (líneas 1–10).
   - Integración: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransferForegroundNotifier.kt`
     (líneas 6–40), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ActiveTransfer.kt`
     (líneas 59–72), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MainViewModel.kt`
     (líneas 129–133, 180, 388–411 y 424),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/alerts/AlertNotifications.kt`
     (líneas 145–155) y `src/android/app/src/main/AndroidManifest.xml` (líneas 9 y 43–46).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/ui/TransferForegroundNotifierTest.kt`
     (líneas 1–214), `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/files/TransferNotificationsTest.kt`
     (líneas 1–108) y `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/alerts/AlertNotificationPolicyTest.kt`
     (líneas 44–50).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con una transferencia activa se pulsó Inicio: la
   notificación permaneció y la transferencia siguió. La acción Cancelar de la notificación detuvo la
   transferencia. Pasan `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest` (208 pruebas JVM en 42
   suites), `assembleDebug` y `assembleDebugAndroidTest`; pasan 89 pruebas instrumentadas en 15 suites. El
   usuario confirmó la tarea el 2026-12-22.
5. **Fecha de creación:** 2026-12-22

## T27 — Resumen de salud y frescura · PR #27

1. **Nombre:** Resumen de salud y frescura
2. **¿Qué hace y por qué?:** Registra la hora local de recepción de la última instantánea o delta de
   telemetría y la convierte en una edad que se refresca cada segundo. El resumen de salud muestra esa
   frescura y añade el estado `Stale` (`Datos atrasados`) cuando pasan más de cinco segundos sin muestras;
   la cabecera pasa a `Sin datos` en ese caso. No cambia el protocolo ni añade permisos.
3. **Dónde verlo (archivo y líneas):**
   - Cálculo y estado: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/dashboard/DashboardFreshness.kt`
     (líneas 1–23), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/dashboard/DashboardSummary.kt`
     (líneas 11–40) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcUiState.kt`
     (líneas 24–30 y 47–53).
   - Recepción: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TelemetryController.kt`
     (líneas 105 y 118) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MainViewModel.kt`
     (línea 160).
   - Interfaz: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardScreen.kt`
     (líneas 54–60, 131–144, 183–198 y 257–276),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardHeader.kt`
     (líneas 51–58 y 236–252),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardSummaryCard.kt`
     (líneas 46–109, 121 y 163),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardHealthBlock.kt`
     (líneas 39–88, 93–153, 158–226 y 286–303) y
     `src/android/app/src/main/res/values/strings_t27.xml` (líneas 1–14).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/dashboard/DashboardFreshnessTest.kt`
     (líneas 1–53), `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/dashboard/DashboardSummaryTest.kt`
     (líneas 64–69) y `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DashboardScreenTest.kt`
     (líneas 40–52, 111–124 y 146–152).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con el APK final y el panel abierto, se comprobó
   que aparece `Datos de hace 1 s` bajo el resumen de salud y el usuario confirmó el resultado. El paso a
   `Datos atrasados` está cubierto por pruebas automáticas y no se forzó manualmente. Pasan `ktlintCheck`,
   `detekt`, `lintDebug`, `testDebugUnitTest` (213 pruebas JVM en 43 suites), `assembleDebug` y
   `assembleDebugAndroidTest`; pasan 90 pruebas instrumentadas en 15 suites. El usuario confirmó la tarea
   el 2026-12-22.
5. **Fecha de creación:** 2026-12-22

## T28 — Tuerca de Ajustes · PR #28

1. **Nombre:** Tuerca de Ajustes
2. **¿Qué hace y por qué?:** Sustituye la tuerca azul de ocho dientes del botón de Ajustes del panel por una
   blanca de seis dientes, manteniendo el tamaño, la posición y la apertura de Ajustes. Busca una lectura más
   limpia del botón sobre la cabecera.
3. **Dónde verlo (archivo y líneas):**
   - Icono: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardArtwork.kt`
     (líneas 208–249; seis dientes en la línea 249).
   - Botón: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardHeader.kt`
     (líneas 212–233; color blanco en la línea 230).
   - Comportamiento: `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DashboardScreenTest.kt`
     (líneas 55–80).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con el APK final, se comprobó visualmente que la
   tuerca del botón de Ajustes es blanca y de seis dientes, y el botón sigue abriendo Ajustes. Pasan
   `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest` (213 pruebas JVM en 43 suites), `assembleDebug` y
   `assembleDebugAndroidTest`; pasan 90 pruebas instrumentadas en 15 suites. El usuario confirmó la tarea el
   2026-12-22.
5. **Fecha de creación:** 2026-12-22

## T29 — Accesibilidad y modo inmersivo · PR #29

1. **Nombre:** Accesibilidad y modo inmersivo
2. **¿Qué hace y por qué?:** Mantiene el modo inmersivo por defecto y añade en `Ajustes` → `Barras del sistema`
   el interruptor `Mostrar siempre las barras`, persistido en `SharedPreferences`. Con TalkBack, exploración
   táctil o cualquier servicio de accesibilidad activo, la actividad muestra las barras aunque el interruptor
   esté apagado. Amplía a 48 dp el área táctil del botón de Ajustes sin cambiar su engranaje visible de 30 dp y
   añade descripción de accesibilidad a los interruptores de barras y de rango automático. No aborda la revisión
   pendiente de la disposición vertical ni añade permisos.
3. **Dónde verlo (archivo y líneas):**
   - Política y persistencia: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DisplaySettingsStore.kt`
     (líneas 1–32), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/SystemBarsPolicy.kt`
     (líneas 1–7) y
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/MainActivity.kt` (líneas 18–110).
   - Interfaz y estado: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/SettingsScreen.kt`
     (línea 43 y líneas 87–96, 105–161),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcUiState.kt` (línea 44),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MainViewModel.kt` (líneas 70, 84 y
     242–244), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcApp.kt` (línea 186),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardHeader.kt` (líneas 213–240 y
     303–304), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringChartConfigSections.kt`
     (líneas 202–227) y `src/android/app/src/main/res/values/strings_t29.xml` (líneas 1–6).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/ui/SystemBarsPolicyTest.kt`
     (líneas 1–51),
     `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DisplaySettingsStoreTest.kt`
     (líneas 1–43),
     `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DashboardScreenTest.kt`
     (líneas 85–93) y
     `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/SettingsScreenTest.kt`
     (líneas 242–269).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con el APK final, se activó y desactivó
   `Mostrar siempre las barras` desde Ajustes: al activarlo aparecieron las barras de estado y navegación y al
   desactivarlo volvió el modo inmersivo. TalkBack y la exploración táctil no se activaron manualmente en el
   móvil; esa condición se cubre con pruebas automáticas y los listeners de `AccessibilityManager`. Pasan
   `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest` (217 pruebas JVM en 44 suites), `assembleDebug` y
   `assembleDebugAndroidTest`; pasan 93 pruebas instrumentadas en 16 suites. El usuario confirmó la tarea el
   2026-12-22.
5. **Fecha de creación:** 2026-12-22

## T30 — Redescubrimiento del PC por mDNS · PR #30

1. **Nombre:** Redescubrimiento del PC por mDNS
2. **¿Qué hace y por qué?:** Cuando el PC cambia de IP o vuelve a aparecer, la app refresca el descubrimiento
   mDNS y comprueba los servicios cuyo prefijo coincide con el certificado fijado. Antes de sustituir host y
   puerto exige que la conexión TLS use la huella fijada y que `GET /api/v1/me` acepte el token del
   emparejamiento; si falla, no cambia la dirección. Al adoptar un candidato persiste el emparejamiento,
   actualiza los controladores de archivos y limpieza y reinicia la telemetría. El servicio de vigilancia de
   alertas no ejecuta descubrimiento mDNS propio y debe reiniciarse para adoptar una dirección ya actualizada.
   No añade permisos ni cambia la identidad.
3. **Dónde verlo (archivo y líneas):**
   - Candidatos y verificación:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/discovery/PairingRediscovery.kt`
     (líneas 1–57), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/pairing/PairingEndpointVerifier.kt`
     (líneas 1–62) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/AppContract.kt`
     (línea 9).
   - Integración: `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DiscoveryController.kt`
     (líneas 33–36) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MainViewModel.kt`
     (líneas 75, 94–104, 179–184, 235–254 y 549–579).
   - Pruebas: `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/discovery/PairingRediscoveryTest.kt`
     (líneas 1–125) y `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/pairing/HttpPairingEndpointVerifierTest.kt`
     (líneas 1–100).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con el APK final, se guardó temporalmente una IP
   incorrecta en el emparejamiento y se reinició la app: el descubrimiento mDNS encontró el PC real, la app
   verificó el certificado y el token, actualizó host y puerto y volvió a `En vivo` sin pedir QR. Después se
   restauró la copia original. El usuario confirmó la tarea el 2026-12-22. Pasan `ktlintCheck`, `detekt`,
   `lintDebug`, `testDebugUnitTest` (224 pruebas JVM en 46 suites), `assembleDebug` y
   `assembleDebugAndroidTest`; pasan 93 pruebas instrumentadas en 16 suites.
5. **Fecha de creación:** 2026-12-22

## T31 — Exportar e importar perfiles de monitorización · PR #31

1. **Nombre:** Exportar e importar perfiles de monitorización
2. **¿Qué hace y por qué?:** Permite guardar todos los perfiles de Monitorización en un JSON versionado y
   recuperarlos después o en otro móvil sin volver a crearlos. En Monitorización, el botón `Transferir` abre un
   diálogo con `Exportar perfiles` e `Importar perfiles`. La exportación usa el selector de archivos de Android,
   propone `monitorpro-perfiles.json` y guarda solo el formato, la versión y las definiciones de perfiles y
   gráficos, sin credenciales, dirección del PC ni lecturas. La importación valida el archivo (formato, versión,
   reglas de T21, límite de 16 perfiles y 1 MiB), lo rechaza completo si no cabe o no es válido y añade los
   perfiles a los actuales con identificadores nuevos y nombres únicos con sufijo numérico. Nunca borra perfiles
   locales y mantiene el perfil seleccionado. La lectura y la escritura usan el selector de documentos de Android,
   así que no se añaden permisos.
3. **Dónde verlo (archivo y líneas):**
   - Códec, validación y fusión:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringProfileTransfer.kt`
     (líneas 1–155).
   - Acceso a archivos:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringProfileTransferStore.kt`
     (líneas 1–68).
   - Controlador e integración:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringController.kt`
     (líneas 139–160), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MainViewModel.kt`
     (líneas 101–102 y 424–491) y
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcApp.kt` (líneas 297–337).
   - Interfaz y textos:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringProfileSelector.kt`
     (líneas 28–126), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringScreen.kt`
     (líneas 55, 78, 89, 105–106, 159–160, 276, 292 y 335–345),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringTransferProfilesDialog.kt`
     (líneas 1–41) y `src/android/app/src/main/res/values/strings_t31.xml` (líneas 1–15).
   - Pruebas:
     `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringProfileTransferTest.kt`
     (líneas 1–245), `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/monitoring/MonitoringControllerTest.kt`
     (líneas 497–568) y
     `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/MonitoringScreenTest.kt`
     (líneas 579–605).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con el APK final:
   1. Abre `Monitorización` y pulsa `Transferir`.
   2. Pulsa `Exportar perfiles`; en el selector abre `Descargar` y pulsa `GUARDAR`.
   3. Deberías ver `Perfiles exportados.` y `monitorpro-perfiles.json` en Descargas.
   4. Pulsa otra vez `Transferir` → `Importar perfiles` y elige el mismo archivo.
   5. Deberías ver `Perfiles importados: 1.` y un perfil duplicado con sufijo `(2)`; la importación no borra los
      locales.
   6. Si no quieres conservar las copias, elimínalas con `Eliminar perfil`.

   La comprobación manual se hizo con el selector del sistema: se exportó el perfil local, se importó el mismo
   archivo y se restauraron los perfiles originales del móvil. El usuario confirmó la tarea el 2026-12-22. Pasan
   `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest` (233 pruebas JVM en 47 suites), `assembleDebug` y
   `assembleDebugAndroidTest`; pasan 95 pruebas instrumentadas en 16 suites.
5. **Fecha de creación:** 2026-12-22

## T32 — Release firmada con minify · PR #32

1. **Nombre:** Release firmada con minify
2. **¿Qué hace y por qué?:** Activa R8 y la reducción de recursos en la build de release y firma el APK con un
   keystore local fuera del repositorio, referenciado desde un `keystore.properties` ignorado por Git. La CI no
   tiene la clave y no firma releases. Conserva en `proguard-rules.pro` los campos oneof de `protobuf-javalite`,
   que R8 eliminaría por reflexión. Sin esta preparación no se puede distribuir una release minificada con la
   clave definitiva.
3. **Dónde verlo (archivo y líneas):**
   - Firma y build de release:
     `src/android/app/build.gradle.kts` (líneas 18–27 y 54–91).
   - Regla de R8 para Protobuf:
     `src/android/app/proguard-rules.pro` (líneas 1–7).
   - Firma, APK y migración documentados:
     `docs/android-app.md` (líneas 536–568).
4. **Cómo comprobar que funciona:** Desde `src/android`, con la toolchain cargada:
   1. Ejecuta `.\gradlew.bat :app:ktlintCheck :app:detekt :app:lintDebug :app:lintRelease :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease`.
   2. Comprueba que existe `app/build/outputs/apk/release/app-release.apk` y que `apksigner verify --verbose --print-certs` lo da por válido con APK Signature Scheme v2 y RSA 4096.
   3. La release minificada se probó en un móvil Android 13 (API 33) con una copia firmada temporalmente con la clave de depuración para conservar el emparejamiento: arrancó, conectó con el PC, cargó el perfil y su gráfico, exportó e importó perfiles y cargó las raíces de Transferencia y la vista previa de Limpieza.
   4. El APK final firmado con la clave de release no se instaló en el móvil; para instalarlo hay que exportar los perfiles (T31), desinstalar, reemplazar, reemparejar por QR e importar.

   El usuario confirmó la tarea el 2026-12-22. Pasan `ktlintCheck`, `detekt`, `lintDebug`, `lintRelease`,
   `testDebugUnitTest` (233 pruebas JVM en 47 suites), `assembleDebug`, `assembleDebugAndroidTest` y
   `assembleRelease`.
5. **Fecha de creación:** 2026-12-22

## T33 — Disposición vertical de interiores y panel · PR #33

1. **Nombre:** Disposición vertical de interiores y panel
2. **¿Qué hace y por qué?:** Mejora el uso de la app en vertical sin cambiar el modo horizontal. Transferencia
   cambia el menú lateral por una barra segmentada, el contenido ocupa todo el ancho y las cabeceras apilan
   ruta o título y acciones. Monitorización deja la cabecera solo con `Volver` y el título; agrupa los perfiles
   en una tira con el botón **+** y el menú `Opciones` (`Historial` y `Transferir`), con `Renombrar` y
   `Eliminar perfil` debajo; `Añadir gráfico` pasa al final de la lista. Se añade aire bajo la cabecera de las
   pantallas interiores en vertical y se reducen las tarjetas del panel principal en vertical para aprovechar
   mejor el ancho y evitar que los elementos queden apelotonados o desproporcionados.
3. **Dónde verlo (archivo y líneas):**
   - Transferencia:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransfersScreen.kt`
     (líneas 215–340 y 485–570),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransfersHomeContent.kt`
     (líneas 135–189),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransfersComponents.kt`
     (líneas 384–463) y
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/TransfersBrowserContent.kt`
     (líneas 228–324).
   - Monitorización:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringTopBar.kt`
     (líneas 20–60), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringScreen.kt`
     (líneas 189–196, 300–365 y 495–560),
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringProfileSelector.kt`
     (líneas 101–323) y
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringAddChartButton.kt`
     (líneas 1–61).
   - Espaciado y panel:
     `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/PortraitHeaderSpacing.kt`
     (líneas 1–18), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/CleanupScreen.kt`
     (línea 100), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/SettingsScreen.kt`
     (línea 63), `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/HistoryReportSections.kt`
     (línea 81) y `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardCards.kt`
     (líneas 81–100 y 775–777).
   - Pruebas:
     `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/MonitoringScreenTest.kt`
     (líneas 123–134, 587–601 y 698–706).
4. **Cómo comprobar que funciona:** En Android 13 (API 33):
   1. En vertical, abre el panel principal: las tres tarjetas de apartados deben verse más bajas.
   2. Abre Monitorización: la cabecera muestra solo `Volver` y `Monitorización`; la fila `Perfiles` lleva
      `Opciones` y el botón **+**; `Renombrar` (y `Eliminar perfil` si hay más de un perfil) queda debajo;
      `Añadir gráfico` está al final y `Opciones` contiene solo `Historial` y `Transferir`.
   3. Abre Transferencia: barra segmentada `Inicio` / `Descargar` / `Subir` a lo ancho y contenido sin barra
      lateral.
   4. Comprueba que Monitorización, Transferencia, Limpieza, Ajustes e Informe tienen más espacio entre la fila
      `Volver` + título y el contenido.
   5. Gira el móvil a horizontal: se mantiene la barra lateral y el diseño anterior.

   El usuario confirmó la tarea el 2026-12-23. Pasan 95 pruebas instrumentadas (45 de Monitorización y
   Transferencia también en horizontal), 233 pruebas JVM en 47 suites, `ktlintCheck`, `detekt`, `lintDebug`,
   `lintRelease`, `assembleDebug`, `assembleDebugAndroidTest` y `assembleRelease`.
5. **Fecha de creación:** 2026-12-23

## T34 — Arranque manual, servicios e icono de la app de escritorio · PR #34

1. **Nombre:** Arranque manual, servicios e icono de la app de escritorio
2. **¿Qué hace y por qué?:** Sitúa el arranque del agente como manual por defecto y añade en la pestaña
   Estado la opción Iniciar con Windows, que escribe o borra la ruta del ejecutable en
   `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`. El instalador retira el acceso de inicio común y
   concede a los usuarios interactivos permiso para iniciar los servicios de sensores y limpieza, no para
   detenerlos; el agente los arranca si están parados al abrirse. Antes de completar la carga espera a que
   el servicio de sensores responda por su canal para que la primera consulta no se adelante al arranque
   del pipe. Cerrar la ventana la oculta en la bandeja sin notificación ni sonido y sin pie ni botón Salir;
   Salir sigue en el menú de la bandeja. Al salir se cierran antes las conexiones WebSocket y el apagado de
   la API se limita a dos segundos. El ejecutable, la ventana, la bandeja y el instalador usan el logo del
   proyecto.
3. **Dónde verlo (archivo y líneas):**
   - Registro e interfaz de inicio:
     `src/pc/DesktopAgent/Startup/WindowsStartupRegistration.cs` (líneas 14–103) y
     `src/pc/DesktopAgent/App.xaml.cs` (líneas 31–145).
   - Servicios y espera del sensor:
     `src/pc/DesktopAgent/Services/AgentServiceBootstrap.cs` (líneas 12–47),
     `src/pc/DesktopAgent/Ui/Services/SensorServiceReadiness.cs` (líneas 5–40) y
     `src/pc/DesktopAgent/App.xaml.cs` (líneas 80–143).
   - Instalador y permisos:
     `installer/ControlPc.iss` (líneas 31, 52–53 y 222–226) y
     `installer/scripts/ControlPc.InstallActions.ps1` (líneas 200–231 y 320–321).
   - Bandeja, ventana y cierre:
     `src/pc/DesktopAgent/Ui/Services/TrayIconService.cs` (líneas 6–63),
     `src/pc/DesktopAgent/MainWindow.xaml` (líneas 1–108),
     `src/pc/DesktopAgent/Api/AgentApiServer.cs` (líneas 29 y 159–183) y
     `src/pc/DesktopAgent/Telemetry/TelemetryHub.cs` (línea 138).
   - Iconos:
     `src/pc/DesktopAgent/ControlPc.DesktopAgent.csproj` (líneas 26 y 37),
     `src/pc/DesktopAgent/Assets/` y `installer/ControlPc.iss` (línea 31).
   - Pruebas:
     `tests/pc/DesktopAgent.Tests/WindowsStartupRegistrationTests.cs` (líneas 10–56),
     `tests/pc/DesktopAgent.Tests/AgentServiceBootstrapTests.cs` (líneas 8–60),
     `tests/pc/DesktopAgent.Tests/SensorServiceReadinessTests.cs` (líneas 8–82) y
     `tests/pc/DesktopAgent.Tests/TelemetryWebSocketTests.cs` (líneas 206–268).
4. **Cómo comprobar que funciona:** En Windows 11:
   1. Instala el setup actualizado y abre Control PC. La ventana no tiene pie ni botón Salir; cerrar con la
      X la oculta en la bandeja sin notificación ni sonido y la API sigue activa. Para cerrar el proceso
      se usa Salir en el menú de la bandeja.
   2. Detén los dos servicios desde `services.msc` y abre Control PC: ambos deben arrancar solos en torno a
      un segundo y la tarjeta de sensores debe mostrar conectado sin pulsar Actualizar.
   3. Activa Inicio con Windows en la pestaña Estado: debe escribirse
      `"C:\Program Files\Control PC\Agent\ControlPc.DesktopAgent.exe"` en `HKCU\...\Run`; desactívalo y
      comprueba que el valor desaparece.
   4. Con un móvil conectado, pulsa Salir en la bandeja: la app debe cerrarse en menos de tres segundos,
      sin aviso de cierre, y los servicios deben seguir en ejecución.
   5. Abrir una segunda instancia debe mostrar el aviso de instancia única y cerrarse sin afectar a la
      primera.

   El usuario confirmó la tarea el 2026-12-23. `dotnet format --verify-no-changes` y la compilación Release
   con avisos como errores pasan. La suite queda en 228 de 273 pruebas correctas; los 45 fallos son del
   entorno de pruebas al cargar el certificado (Acceso denegado) y afectan a pruebas de DesktopAgent,
   incluida la nueva de cierre con WebSocket. Las 8 pruebas nuevas de T34 que no dependen del certificado
   pasan.
5. **Fecha de creación:** 2026-12-23

## T36 — Barras de color en Monitorización · PR #35

1. **Nombre:** Barras de color en Monitorización
2. **¿Qué hace y por qué?:** Corrige el selector de color de los gráficos. El callback de cada slider
   actualizaba las variables de tono, saturación y brillo, pero no el `SliderState`; por eso el porcentaje y
   la vista previa cambiaban mientras la barra se quedaba en la posición inicial. Ahora `ColorSlider`
   escribe el valor nuevo en `sliderState.value`, además de avisar al estado del diálogo. No cambia la
   conversión HSV ni el resto del editor. Añade etiquetas de prueba a los tres sliders y una prueba
   instrumentada de regresión.
3. **Dónde verlo (archivo y líneas):**
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringColorPickerDialog.kt`
     (líneas 90–113 y 145–169).
   - `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/MonitoringColorPickerDialogTest.kt`
     (líneas 23–67).
4. **Cómo comprobar que funciona:** En Android 13 (API 33), con el APK de depuración:
   1. Entra en Monitorización y abre el color de un gráfico: con un gráfico existente, mantén pulsado →
      `Parámetros` → color; o al añadir un gráfico → `Configurar gráfico` → color.
   2. Mueve las barras de `Tono`, `Saturación` y `Brillo`. La barra, el porcentaje y la vista previa deben
      moverse juntos.

   El usuario confirmó la tarea el 2026-12-23. `ktlintCheck`, `detekt`, `lintDebug`, `assembleDebug`,
   `assembleDebugAndroidTest` y `testDebugUnitTest` (233 pruebas JVM en 47 suites) pasan. La suite
   instrumentada completa se ejecutó en un móvil CPH2197 con Android 13 (API 33): 96 pruebas, OK, incluida
   `MonitoringColorPickerDialogTest`.
5. **Fecha de creación:** 2026-12-23

## T35 — Diseño del agente de escritorio · PR #36

1. **Nombre:** Diseño del agente de escritorio
2. **¿Qué hace y por qué?:** Renueva la interfaz del agente WPF con la identidad visual de la app móvil en una versión más sobria: tema oscuro centralizado, cabecera con logo y estado de la API local, barra de navegación y seis pestañas conservadas. Reorganiza Estado en tarjetas, incorpora los renders 3D de Monitorización, Transferencia y Limpieza, corrige el nombre de la app móvil a MonitorPro, mejora el estado vacío del QR, añade estados vacíos accionables en Dispositivos y Archivos, mejora la accesibilidad de controles y desplazamiento y adapta la ventana al área útil del monitor. Mantiene la estructura, las acciones y los textos técnicos; añade un comando interno para ir de Dispositivos a Emparejar.
3. **Dónde verlo (archivo y líneas):**
   - Tema y estilos: `src/pc/DesktopAgent/Ui/Theme/ControlPcTheme.xaml` (paleta en la línea 4, tipografía en la 61, tarjetas en la 108 y desplazamiento desde la 289).
   - Ventana y cabecera: `src/pc/DesktopAgent/MainWindow.xaml` (líneas 20, 52 y 84) y `src/pc/DesktopAgent/MainWindow.xaml.cs` (líneas 19, 21, 51, 103 y 108).
   - Título oscuro: `src/pc/DesktopAgent/Ui/Services/WindowThemeService.cs` (líneas 1–31).
   - Estado y Emparejar: `src/pc/DesktopAgent/Ui/Views/StatusView.xaml` (línea 184) y `src/pc/DesktopAgent/Ui/Views/PairingView.xaml` (línea 28 y líneas 51–62).
   - Estados vacíos y accesibilidad: `src/pc/DesktopAgent/Ui/Views/DevicesView.xaml` (líneas 69–74 y 146), `src/pc/DesktopAgent/Ui/Views/FilesView.xaml` (líneas 83–88 y 131) y `src/pc/DesktopAgent/Ui/Views/CleanupView.xaml` (línea 100).
   - Navegación y pruebas: `src/pc/DesktopAgent/Ui/ViewModels/MainViewModel.cs` (líneas 43, 86 y 88), `src/pc/DesktopAgent/Ui/ViewModels/RelayCommand.cs` (líneas 1–31) y `tests/pc/DesktopAgent.Tests/RelayCommandTests.cs` (líneas 1–30).
   - Documentación: `docs/app-escritorio.md` (líneas 86–95).
4. **Cómo comprobar que funciona:**
   1. Cierra la app instalada desde la bandeja y ejecuta el agente de esta rama con:
      ```powershell
      . .\scripts\use-toolchain.ps1
      dotnet run --project .\src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj -c Release
      ```
   2. Recorre las seis pestañas. Deben mantener el tema oscuro, el logo sin recuadro, la cabecera con la píldora de la API y la barra de título oscura.
   3. En Estado, el detalle técnico del servicio de sensores debe estar visible con servicio, fuente, sensores, muestreo, administrador, PawnIO y última lectura.
   4. En Emparejar, el texto debe nombrar la app MonitorPro y la placa sin QR debe explicar cómo generar el código. Al generarlo, el QR debe verse sobre fondo blanco.
   5. Con la lista vacía, Dispositivos debe ofrecer Emparejar un móvil y Archivos Añadir carpeta. En ventanas pequeñas, el contenido debe desplazarse con la barra oscura.
   6. Ejecutar:
      ```powershell
      dotnet format .\src\pc\ControlPc.sln --verify-no-changes
      dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
      ```

   El usuario confirmó la tarea el 2026-12-23. El formato y la compilación Release con avisos como errores pasan. La suite queda en 230 de 275 pruebas correctas: las 2 pruebas nuevas de `RelayCommand` pasan y los 45 fallos son los del entorno de pruebas al cargar el certificado (Acceso denegado), ya conocidos desde T34. La validación visual se realizó con las vistas y los estilos reales y datos de ejemplo; las pruebas de clics de WPF se validan a mano.
5. **Fecha de creación:** 2026-12-23

## T37 — Endurecimiento de los canales locales · PR #37

1. **Nombre:** Endurecimiento de los canales locales
2. **¿Qué hace y por qué?:** Los named pipes del servicio de sensores y del ayudante de limpieza aceptaban conexiones de cualquier sesión interactiva local. Ahora, antes de leer la petición, cada servidor obtiene la sesión del cliente con `GetNamedPipeClientSessionId` y la compara con la sesión de consola activa (`WTSGetActiveConsoleSessionId`). Si no coinciden, cierra la conexión; el servicio de sensores registra además un aviso. La ACL local se mantiene. No cambia la API, ni la interfaz, ni el protocolo; el agente debe ejecutarse en la sesión de consola activa.
3. **Dónde verlo (archivo y líneas):**
   - `src/pc/Core/Ipc/PipeClientSessionGuard.cs` (líneas 8–39).
   - `src/pc/SensorService/Ipc/SensorPipeServer.cs` (líneas 18–39 y 173).
   - `src/pc/CleanupHelper/CleanupPipeServer.cs` (líneas 19–38 y 99).
   - `tests/pc/SensorService.Tests/SensorPipeServerTests.cs` (líneas 189 y 218).
   - `tests/pc/DesktopAgent.Tests/CleanupHelperClientTests.cs` (líneas 57 y 94).
   - `docs/security.md` (líneas 51–52, 135 y 145).
4. **Cómo comprobar que funciona:**
   1. Carga la toolchain y ejecuta:
      ```powershell
      dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore
      dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
      dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
      ```
      Deberías ver la compilación correcta y 278 pruebas .NET, con 233 correctas y los 45 fallos conocidos del entorno al cargar el certificado. Las tres pruebas nuevas pasan: 6/6 en `SensorPipeServerTests` y 3/3 en `CleanupHelperClientTests`.
   2. Para comprobar el despliegue real, compila el instalador con `.\installer\build.ps1`, cierra Control PC, ejecútalo como administrador y comprueba en Estado que el servicio de sensores carga y en Limpieza que Temporales de Windows ofrece vista previa.

   El usuario confirmó la tarea el 2026-12-23 con la validación automática. El entorno del agente no tenía permisos de administrador, así que la reinstalación real no se pudo ejecutar en esa validación. `dotnet format --verify-no-changes` y la compilación Release con avisos como errores pasan.
5. **Fecha de creación:** 2026-12-23

## T38 — Errores controlados en SensorProbe · PR #38

1. **Nombre:** Errores controlados en SensorProbe
2. **¿Qué hace y por qué?:** Evita que SensorProbe termine con una excepción no controlada y que Windows muestre un diálogo de error. Captura el acceso denegado al named pipe con un mensaje en español y añade una red de seguridad en `Main`: cualquier fallo inesperado se informa por consola y devuelve el código 6. No cambia los comandos `--json` ni `--pipe` ni el comportamiento normal de la sonda.
3. **Dónde verlo (archivo y líneas):** `src/pc/SensorProbe/Program.cs` (líneas 20–43 y 92–97), `tests/pc/SensorProbe.Tests/SensorProbeTests.cs` (línea 108) y `docs/validacion-sensores.md` (líneas 124–130).
4. **Cómo comprobar que funciona:**
   1. Carga la toolchain y ejecuta:
      ```powershell
      dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore
      dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
      dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
      ```
      Deberías ver 279 pruebas .NET, con 234 correctas y los 45 fallos conocidos de certificado del entorno. `SensorProbeTests` pasa 13/13.
   2. Reproduce el fallo original con una sesión sin permiso al named pipe ejecutando `dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release --no-build -- --pipe status`. Debe escribir «No se pudo acceder al canal local del servicio de sensores…», devolver 4 y no abrir un diálogo de error.

   El usuario confirmó la tarea el 2026-12-23. `dotnet format --verify-no-changes` y la compilación Release con avisos como errores pasan. La reparación se comprobó reproduciendo el fallo original con el binario nuevo: salida por consola, código 4 y ninguna excepción sin controlar.
5. **Fecha de creación:** 2026-12-23

## T39 — Legibilidad del resumen del panel Android · PR #39

1. **Nombre:** Legibilidad del resumen del panel Android
2. **¿Qué hace y por qué?:** Aumenta ligeramente los textos del bloque de salud y de las métricas del panel para mejorar la lectura en el móvil. En horizontal el título pasa de 15 a 17 sp, el subtítulo de 8 a 10 sp y la frescura de 8 a 9 sp; en vertical, el título pasa de 19 a 20 sp, el subtítulo de 12 a 13 sp y la frescura de 11 a 12 sp. Las etiquetas CPU/RAM/Almacenamiento pasan de 9 a 10 sp. En vertical, CPU y RAM ceden ancho (peso 0,9) para que Almacenamiento lo gane (peso 1,2) y se lea completo. No cambia la lógica, los colores ni las cadenas.
3. **Dónde verlo (archivo y líneas):**
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardHealthBlock.kt` (líneas 59–61, 71–72 y 82–83).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DashboardSummaryCard.kt` (líneas 178–190, 290–292 y 429–431).
   - `docs/android-app.md` (líneas 742–748).
4. **Cómo comprobar que funciona:**
   1. Instala la app de depuración en el móvil con `adb install -r .\src\android\app\build\outputs\apk\debug\app-debug.apk`, conservando los datos de emparejamiento.
   2. Abre el panel en vertical y en horizontal. En el resumen, «Todo en perfecto estado», el subtítulo, la línea de frescura y las etiquetas CPU/RAM/Almacenamiento deben verse más grandes; en vertical, «Almacenamiento» debe leerse completo.
   3. Ejecuta `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest` en Android.

   El 23 de diciembre de 2026 se instaló el APK de depuración en el CPH2197 (Android 13) sin borrar datos y se comprobó visualmente en vertical y horizontal. Los checks Android pasan; la tarea no añade pruebas unitarias porque el cambio es visual. El usuario confirmó la tarea el 2026-12-23.
5. **Fecha de creación:** 2026-12-23

## T40 — Seguridad de la CI y dependencias · PR #40 y #50

1. **Nombre:** Seguridad de la CI y dependencias
2. **¿Qué hace y por qué?:** Fija las acciones de GitHub a commits SHA, con la versión anotada, y elimina las credenciales persistentes del checkout. Añade Dependabot semanal para Actions, NuGet (`src/pc` y `tests/pc`) y Gradle, CodeQL para C# y la revisión de dependencias en las PR con bloqueo de severidad alta. La revisión de dependencias necesita Dependency graph activado; las alertas y actualizaciones de seguridad de Dependabot se habilitan en los ajustes del repositorio. El trabajo CodeQL de Kotlin se retiró temporalmente porque CodeQL 2.27.7 no soporta Kotlin 2.5.0; Android queda cubierto por ktlint, detekt y Android Lint. La PR #40 añade la configuración; la PR #50 deja CodeQL solo en C# y actualiza la documentación.
3. **Dónde verlo (archivo y líneas):**
   - `.github/workflows/ci.yml` (líneas 25–62).
   - `.github/workflows/codeql.yml` (líneas 1–55).
   - `.github/workflows/dependency-review.yml` (líneas 1–26).
   - `.github/dependabot.yml` (líneas 1–22).
   - `docs/security.md` (líneas 183–198).
4. **Cómo comprobar que funciona:**
   1. En los ajustes del repositorio activa Dependency graph, Dependabot alerts y Dependabot security updates.
   2. Abre una PR y comprueba que pasan CI (PC y Android), CodeQL (C#) y Revisión de dependencias; en `main` deben quedar verdes CI y CodeQL. Sin Dependency graph, la revisión de dependencias devuelve 403.
   3. Comprueba que Dependabot ejecuta las actualizaciones de Actions, NuGet y Gradle y abre sus PRs.

   Tras activar Dependency graph, la revisión de dependencias de la PR #50 pasó en verde. La PR #50 también pasó CI PC, CI Android y CodeQL C#, y en `main` pasaron CI y CodeQL; Dependabot completó sus ejecuciones y abrió actualizaciones. La PR #40 tuvo un fallo en las pruebas .NET y el trabajo CodeQL de Android falló por la falta de soporte a Kotlin 2.5.0; la PR #50 retiró ese trabajo y su CI volvió a pasar en PC y Android. El usuario confirmó la tarea el 2026-12-27.
5. **Fecha de creación:** 2026-12-23

## T41 — Precisión y decimales de sensores · PR #51

1. **Nombre:** Precisión y decimales de sensores
2. **¿Qué hace y por qué?:** El PC ya transmite los valores de LHM sin redondear; el problema estaba en la presentación de la app, que limitaba todo a un decimal. T41 introduce un formateo por unidad: temperaturas y porcentajes hasta 1 decimal; tensión, corriente, potencia y energía hasta 3; GB y MB hasta 2; el resto hasta 1. No rellena ceros ni inventa precisión, y el valor original se mantiene para el trazado y el historial. Documenta que algunos sensores de LHM, como `GPU Core` de temperatura, llegan enteros y que HWiNFO puede usar otra fuente o resolución. Añade 3 pruebas de formato.
3. **Dónde verlo (archivo y líneas):**
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/dashboard/DashboardFormat.kt` (líneas 17–33 y 59–61).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringCharts.kt` (líneas 421–436).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MonitoringCircularChart.kt` (línea 254).
   - `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/dashboard/DashboardFormatTest.kt` (líneas 17–28).
   - `src/android/app/src/test/java/io/github/antoniorb1913/controlpc/ui/MonitoringValueFormatTest.kt` (líneas 7–22).
   - `docs/android-app.md` (líneas 423–434).
4. **Cómo comprobar que funciona:**
   1. Instala el APK de depuración con `adb install -r .\src\android\app\build\outputs\apk\debug\app-debug.apk`, conservando el emparejamiento y el perfil.
   2. Abre Monitorización → General y comprueba que los gráficos se conservan y que los valores usan los decimales de su unidad. En la prueba se vieron `TEMP CPU 43,5 °C`, `TEMP GPU 45 °C`, `USO GPU 24 %`, `TEMP C: 51,9 °C`, `TEMP D: 39,9 °C`, `LIBRE C: 384,49 GB` y `LIBRE D: 113,59 GB`.
   3. Si comparas con HWiNFO, usa el mismo sensor; `GPU Core` de LHM puede venir entero (`45 °C`). `GPU Hot Spot` sí trae decimales.

   El 2026-12-27 se ejecutaron `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest` (236 pruebas JVM en 48 suites), `assembleDebug` y `assembleDebugAndroidTest`, todos en verde. El APK se instaló en el CPH2197 (Android 13) por ADB inalámbrico con `adb install -r`; la huella de `controlpc_monitoring.xml` y del emparejamiento fue idéntica antes y después, y el perfil General se conservó. La app conectó en vivo y mostró los valores. El perfil no tenía gráficos de tensión o potencia; esos decimales están cubiertos por las pruebas de formato. El usuario confirmó la tarea el 2026-12-27.
5. **Fecha de creación:** 2026-12-27

## T42 — Modo tablero · PR #52

1. **Nombre:** Modo tablero
2. **¿Qué hace y por qué?:** Permite mantener la pantalla encendida sin cargador mientras MonitorPro está abierto, sin root ni apps externas, para evitar el límite de 30 minutos del OPPO CPH2197. Ajustes añade un interruptor opcional, desactivado por defecto y guardado en las preferencias de la app, que aplica `FLAG_KEEP_SCREEN_ON` a la ventana de `MainActivity` cuando la app está en primer plano. La tarjeta avisa del consumo de batería y del calentamiento. Al salir de la app o pulsar el botón de encendido, la pantalla se comporta como siempre; no mantiene el proceso despierto en segundo plano.
3. **Dónde verlo (archivo y líneas):**
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/DisplaySettingsStore.kt` (líneas 20–24 y 37).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/MainActivity.kt` (líneas 21–27 y 95–105).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/MainViewModel.kt` (líneas 99 y 283–286).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcUiState.kt` (línea 45).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/ControlPcApp.kt` (línea 189).
   - `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/ui/SettingsScreen.kt` (líneas 86–134 y 137–193).
   - `src/android/app/src/main/res/values/strings_t42.xml` (líneas 3–5).
   - `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/DisplaySettingsStoreTest.kt` (líneas 30–44).
   - `src/android/app/src/androidTest/java/io/github/antoniorb1913/controlpc/ui/SettingsScreenTest.kt` (líneas 250–286).
   - `docs/android-app.md` (líneas 83–86 y 770–776).
4. **Cómo comprobar que funciona:**
   1. Abre MonitorPro → Ajustes → Modo tablero y activa «Mantener la pantalla encendida».
   2. Desenchufa el móvil, deja MonitorPro abierto y sin tocarlo: la pantalla no debe apagarse aunque el tiempo de apagado siga en 30 minutos.
   3. Al salir de la app o pulsar el botón de encendido, la pantalla puede apagarse con el comportamiento normal. La tarjeta avisa del consumo de batería y del calentamiento.

   El 2027-01-01 se ejecutaron `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest`, todos en verde. `DisplaySettingsStoreTest` (1/1) y `SettingsScreenTest` (8/8) pasaron en el CPH2197 con Android 13. La prueba manual se hizo sin cargador, bajando temporalmente el tiempo de pantalla a 15 segundos; a los 25 segundos sin tocar el móvil, la pantalla seguía encendida (`mScreenState=ON`). Después se restauró el tiempo a 30 minutos y el interruptor quedó activado. El usuario confirmó la tarea el 2027-01-01.
5. **Fecha de creación:** 2027-01-01

## T43 — Nombre del APK final · PR pendiente

1. **Nombre:** Nombre del APK final
2. **¿Qué hace y por qué?:** Hace que el build de release genere `MonitorPC.apk` en vez de `app-release.apk`, para que el archivo que se copia a otro móvil para instalar tenga el nombre acordado. No cambia la etiqueta visible de la app (sigue siendo MonitorPro), el paquete, la versión, la firma ni el APK de depuración (`app-debug.apk`). Actualiza la documentación de compilación e instalación y la nota de arquitectura.
3. **Dónde verlo (archivo y líneas):**
   - `src/android/app/build.gradle.kts` (líneas 118–124).
   - `README.md` (líneas 146–149).
   - `docs/android-app.md` (líneas 605–609 y 779–784).
   - `docs/entorno.md` (línea 191).
   - `AGENTS.md` (línea 109).
4. **Cómo comprobar que funciona:**
   1. Ejecuta `.\gradlew.bat :app:assembleRelease` desde `src\android`.
   2. Comprueba que en `src\android\app\build\outputs\apk\release` solo está `MonitorPC.apk` y ya no `app-release.apk`.
   3. Verifica la firma con `apksigner verify` o instala el archivo en otro móvil y comprueba que la app se muestra como MonitorPro.

   El 2027-01-01 se ejecutaron `ktlintCheck`, `detekt`, `lintDebug`, `lintRelease`, `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` y `assembleRelease`, todos en verde. El APK resultante es `MonitorPC.apk`; `apksigner verify` lo da por válido con APK Signature Scheme v2 y RSA 4096, y el paquete y la etiqueta visible (`MonitorPro`) no cambian. No se instaló en el CPH2197 porque la app instalada es de depuración y la release requiere desinstalarla. El usuario confirmó la tarea el 2027-01-01.
5. **Fecha de creación:** 2027-01-01
