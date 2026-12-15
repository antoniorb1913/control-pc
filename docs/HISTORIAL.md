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

## T03 — Validación de sensores · PR pendiente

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
