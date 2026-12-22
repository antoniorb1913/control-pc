# Instalador de Windows (T18)

Estado: instalador implementado el 21 de diciembre de 2026 y validado manualmente en el PC real el 22 de
diciembre de 2026.
La decisión de formato y runtime está en [ADR-0003](adr/0003-instalador-windows.md).

## Qué instala

El instalador instala en `Program Files\Control PC` tres aplicaciones self-contained para `win-x64`:

| Carpeta | Aplicación | Ejecución |
|---|---|---|
| `Agent` | `ControlPc.DesktopAgent.exe` | Aplicación WPF con permisos normales, inicio con la sesión |
| `SensorService` | `ControlPc.SensorService.exe` | Servicio de Windows `ControlPcSensorService`, arranque automático |
| `CleanupHelper` | `ControlPc.CleanupHelper.exe` | Servicio de Windows `ControlPcCleanupHelper`, arranque automático |

Incluye un acceso directo `Control PC` en el menú Inicio, otro en la carpeta de inicio común para arrancar el
agente con cada sesión y un acceso `Desinstalar Control PC`. El agente sigue guardando su base SQLite, su
certificado y su historial en `%LOCALAPPDATA%\ControlPc\Agent`, por lo que los datos existentes se conservan
al instalar la versión instalada.

El `appsettings.json` del agente se instala junto al ejecutable. Editarlo requiere permisos de administrador.
El instalador no migra reglas de alertas ni retención personalizadas de una copia de desarrollo: incluye el
`appsettings.json` que se compiló con el proyecto. Si esas reglas se habían modificado en la copia de
desarrollo, hay que volver a aplicarlas en el archivo instalado.

## Servicios y firewall

`ControlPcSensorService` ejecuta el servicio de sensores como LocalSystem para leer el hardware y mantener el
named pipe local. `ControlPcCleanupHelper` ejecuta el ayudante de temporales de Windows como LocalSystem; no
abre puertos, no hace peticiones de red y solo atiende el pipe `ControlPc.CleanupHelper.v1`.

El instalador crea dos reglas de entrada de Windows Firewall:

| Regla | Protocolo | Puerto | Ámbito |
|---|---|---|---|
| `Control PC - API local` | TCP | 54444 | Perfil privado, `LocalSubnet`, ejecutable del agente |
| `Control PC - mDNS` | UDP | 5353 | Perfil privado, `LocalSubnet`, ejecutable del agente |

Las reglas no se abren a perfiles públicos ni a direcciones fuera de la subred local. El agente sigue
comprobando por su cuenta que la red sea privada o de dominio y que el firewall esté activo. Tanto las reglas
como los servicios se retiran al desinstalar.

## Requisitos

- Windows 11 x64.
- Permisos de administrador para instalar y desinstalar.
- PawnIO 2.2.0.0 instalado para la cobertura completa de sensores. El instalador comprueba su presencia y
  avisa si falta, pero no lo distribuye ni lo instala.
- Inno Setup 6.7.3 solo para construir el instalador; no es necesario para ejecutarlo.

## Construcción

Con la toolchain cargada:

```powershell
. .\scripts\use-toolchain.ps1
.\installer\build.ps1
```

El script publica las tres aplicaciones como self-contained en `artifacts\publish` y compila
`artifacts\installer\ControlPc-Setup-0.1.0.exe` con Inno Setup. El build no necesita que el agente esté
cerrado porque publica en `artifacts`, pero la instalación sí.

El instalador puede ser grande porque lleva tres copias del runtime .NET self-contained. No necesita Internet
ni instalar el runtime .NET en el PC de destino.

## Instalación

1. Cierra Control PC desde la bandeja del sistema. Si existe una instalación anterior, el instalador pide
   cerrar las instancias que detecte mediante el mutex del agente.
2. En una terminal de administrador, ejecuta `ControlPc-Setup-0.1.0.exe`.
3. Antes de copiar los archivos, el instalador detiene y elimina los servicios de Control PC que ya existan.
   Si encuentra procesos manuales de Control PC que no pertenecen a un servicio instalado, se detiene y pide
   cerrarlos.
4. Copia los tres directorios en `Program Files\Control PC`.
5. Crea de nuevo los dos servicios, los arranca y configura las reglas de firewall.
6. Si la instalación termina correctamente, el agente puede abrirse desde el menú Inicio o arrancará en el
   siguiente inicio de sesión.

El instalador está en español, pide elevación UAC y no abre conexiones de red propias. No está firmado; hasta
que se firme en una tarea posterior, Windows SmartScreen puede mostrar un aviso.

## Desinstalación

El desinstalador se puede ejecutar desde `Configuración` → `Aplicaciones` o desde el acceso directo del menú
Inicio. Antes de continuar, cierra el agente.

- Detiene y elimina `ControlPcCleanupHelper` y `ControlPcSensorService`.
- Elimina las dos reglas de firewall.
- Elimina los accesos directos, los archivos copiados en `Program Files\Control PC` y el registro de
  desinstalación.
- **Conserva** `%LOCALAPPDATA%\ControlPc\Agent` con el historial, los emparejamientos y el certificado. Si se
  quiere borrar también, debe eliminarse esa carpeta a mano.

El script de acciones está en `installer/scripts/ControlPc.InstallActions.ps1`. Si falla la retirada de
servicios o reglas, el desinstalador muestra el error y detiene la desinstalación para no dejar el equipo a
medias.

## Pruebas y comprobaciones

Con la toolchain cargada deben pasar:

```powershell
dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore
dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
```

La tarea añade pruebas para el nombre del servicio del ayudante y para el mutex de instancia única del agente.
El instalador se construye con `installer\build.ps1`; la instalación y la desinstalación se comprueban a mano
en el PC real con permisos de administrador.

La validación manual debe comprobar:

1. `Control PC - Servicio de sensores` y `Control PC - Ayudante de limpieza` existen, están en ejecución y
   arrancan automáticamente.
2. Las reglas `Control PC - API local` y `Control PC - mDNS` existen con perfil privado, subred local y
   programa del agente.
3. El agente arranca desde el menú Inicio, conserva el certificado y los emparejamientos y la limpieza de
   Windows Temp vuelve a estar disponible.
4. Al cerrar sesión y volver a entrar, el agente arranca solo. Un segundo intento de abrirlo no crea otra
   instancia.
5. Al desinstalar desaparecen ambos servicios, las reglas de firewall, los accesos directos y los archivos;
   los datos de `%LOCALAPPDATA%\ControlPc\Agent` se conservan.

Validación realizada el 22 de diciembre de 2026: pasan 264 pruebas .NET y la compilación sin avisos; el
instalador se construyó y se instaló con ambos servicios en ejecución y arranque automático, las dos reglas
de firewall correctas y los accesos directos; el agente se abrió desde el menú Inicio, MonitorPro siguió
emparejada y en vivo, Windows Temp apareció disponible y una segunda apertura no creó otra instancia. El
usuario confirmó que el agente arranca solo tras cerrar y volver a iniciar sesión. La desinstalación retiró
servicios, reglas, accesos y archivos y conservó el certificado y los datos; se reinstaló después.
