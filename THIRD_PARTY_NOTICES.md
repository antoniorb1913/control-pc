# Avisos de terceros

Control PC y MonitorPro usan componentes de terceros con sus propias licencias. Este archivo recoge los
componentes principales, sus licencias y sus proyectos de origen. La licencia de Control PC (todos los
derechos reservados) no modifica las licencias de estos componentes.

Las versiones directas están fijadas en `Directory.Packages.props` (PC) y
`src/android/gradle/libs.versions.toml` (Android). Las transitivas se fijan en los lockfiles
(`packages.lock.json` y `src/android/app/gradle.lockfile`). Las dependencias que aparecen en las tablas se
incluyen con la versión que resuelve el gestor de paquetes correspondiente.

## PC

### Incluidos en los binarios

| Componente | Versión | Licencia | Origen |
|---|---|---|---|
| LibreHardwareMonitorLib | 0.9.6 | MPL-2.0 | https://github.com/LibreHardwareMonitor/LibreHardwareMonitor |
| DiskInfoToolkit | 1.1.2 | MPL-2.0 | https://github.com/Blacktempel/DiskInfoToolkit |
| HidSharp | 2.6.4 | Apache-2.0 | https://software.seekye.com/hidsharp |
| RAMSPDToolkit-NDD | 1.4.2 | MPL-2.0 | https://github.com/Blacktempel/RAMSPDToolkit |
| BlackSharp.Core | 1.0.7 | MPL-2.0 | https://github.com/Blacktempel/BlackSharp |
| Mono.Posix.NETStandard | 1.0.0 | MIT | https://go.microsoft.com/fwlink/?linkid=869051 |
| Microsoft.Data.Sqlite | 10.0.16 | MIT | https://github.com/dotnet/efcore |
| SQLitePCLRaw (bundle, core, provider y librería nativa) | 2.1.14 | Apache-2.0 | https://github.com/ericsink/SQLitePCL.raw |
| System.Management | 10.0.16 y 10.0.2 | MIT | https://dot.net/ |
| Microsoft.Extensions.Hosting y Microsoft.Extensions.Hosting.WindowsServices | 10.0.16 | MIT | https://dotnet.microsoft.com/ |
| Google.Protobuf | 3.37.0 | BSD-3-Clause | https://github.com/protocolbuffers/protobuf |
| Makaretu.Dns.Multicast.New | 0.38.0 | MIT | https://github.com/jdomnitz/net-mdns |
| Makaretu.Dns.New | 3.1.2 | MIT | https://github.com/jdomnitz/net-dns |
| Common.Logging y Common.Logging.Core | 3.4.1 | Apache-2.0 | https://net-commons.github.io/common-logging/ |
| Net.Codecrete.QrCodeGenerator | 3.2.1 | MIT | https://github.com/manuelbl/QrCodeGenerator |

LibreHardwareMonitorLib incluye a su vez DiskInfoToolkit, HidSharp, RAMSPDToolkit-NDD, BlackSharp.Core y
Mono.Posix.NETStandard. SQLitePCLRaw incluye el motor SQLite nativo. El instalador self-contained de T18
incluye también el runtime de .NET, ASP.NET Core y Windows Desktop, distribuidos por Microsoft bajo licencia
MIT.

Avisos de copyright de los componentes con MPL-2.0:

- LibreHardwareMonitorLib: copyright LibreHardwareMonitor.
- DiskInfoToolkit: copyright Florian K.
- RAMSPDToolkit-NDD: copyright Florian K.
- BlackSharp.Core: copyright Florian K.

### Solo compilación o pruebas

Estos componentes no se publican en la carpeta de la aplicación instalada:

| Componente | Versión | Licencia |
|---|---|---|
| Grpc.Tools y `protoc` | 2.86.0 | Apache-2.0 / BSD-3-Clause |
| Inno Setup | 6.7.3 | Inno Setup License (https://jrsoftware.org/isinfo.php#license) |
| Microsoft.NET.Test.Sdk | 17.14.1 | MIT |
| xUnit | 2.9.3 | Apache-2.0 |
| xunit.runner.visualstudio | 3.1.4 | Apache-2.0 |

## Android

### Incluidos en la app

| Componente | Versión | Licencia |
|---|---|---|
| Kotlin y Kotlin Standard Library | 2.5.0 | Apache-2.0 |
| AndroidX Core | 1.20.0 | Apache-2.0 |
| AndroidX Activity Compose | 1.13.1 | Apache-2.0 |
| AndroidX Lifecycle | 2.11.1 | Apache-2.0 |
| AndroidX Compose BOM y Material 3 | 2026.12.00 | Apache-2.0 |
| AndroidX CameraX | 1.7.0 | Apache-2.0 |
| AndroidX Room | 2.8.5 | Apache-2.0 |
| kotlinx-coroutines | 1.11.0 | Apache-2.0 |
| kotlinx-serialization-json | 1.13.0 | Apache-2.0 |
| OkHttp | 5.5.1 | Apache-2.0 |
| ZXing Core | 3.5.4 | Apache-2.0 |
| protobuf-javalite | 4.37.0 | BSD-3-Clause |

Las bibliotecas AndroidX arrastran otras dependencias de AndroidX y Kotlin con la misma licencia Apache-2.0.

### Solo compilación o pruebas

| Componente | Versión | Licencia |
|---|---|---|
| Android Gradle Plugin | 9.5.3 | Apache-2.0 |
| Gradle | 9.9.4 | Apache-2.0 |
| KSP | 2.3.15 | Apache-2.0 |
| ktlint | 15.0.1 | Apache-2.0 |
| detekt | 2.0.0-alpha.8 | Apache-2.0 |
| plugin de Gradle de Protobuf y `protoc` | 0.10.1 / 4.37.0 | BSD-3-Clause |
| JUnit 4 | 4.13.2 | EPL-1.0 |
| AndroidX Test, Espresso y Compose UI Test | 1.3.0 / 3.7.0 | Apache-2.0 |
| MockWebServer y okhttp-tls | 5.5.1 | Apache-2.0 |

## Textos de las licencias

- **MIT:** https://opensource.org/license/mit
- **Apache-2.0:** https://www.apache.org/licenses/LICENSE-2.0
- **BSD-3-Clause:** https://opensource.org/license/bsd-3-clause
- **MPL-2.0:** https://www.mozilla.org/MPL/2.0/
- **EPL-1.0:** https://www.eclipse.org/legal/epl-v10.html
- **Inno Setup License:** https://jrsoftware.org/isinfo.php#license

Los componentes con MPL-2.0 (LibreHardwareMonitor, DiskInfoToolkit, RAMSPDToolkit-NDD y BlackSharp.Core) se
distribuyen sin modificaciones. Para cada uno se conserva su aviso de copyright y se enlaza su código fuente.
La licencia completa de MPL-2.0 está disponible en el enlace anterior.

Antes de distribuir los binarios fuera de este entorno de desarrollo hay que incluir los textos completos de
las licencias aplicables junto con la aplicación. Este archivo actúa como inventario y aviso de atribución
del repositorio. Las pruebas y herramientas de la sección «Solo compilación o pruebas» no se distribuyen con
la app instalada.

## Licencia del proyecto

Control PC y MonitorPro son proyectos privados con todos los derechos reservados; no tienen una licencia
abierta propia. Si en el futuro se publican binarios, se debe revisar este archivo y la licencia del proyecto
con el estado real de las dependencias.
