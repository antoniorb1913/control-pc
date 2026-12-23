# Instalador de Windows (T18)

Estado: instalador implementado el 21 de diciembre de 2026 y validado manualmente en el PC real el 22 de
diciembre de 2026.
La decisión de formato y runtime está en [ADR-0003](adr/0003-instalador-windows.md).

T34 actualiza el arranque del agente: el instalador deja de crear el acceso de inicio común, lo retira en
actualizaciones y la app permite activar Inicio con Windows por usuario. Los servicios de sensores y limpieza
siguen siendo automáticos. Además, el instalador concede a los usuarios interactivos solo el permiso de inicio
de esos dos servicios, no el de detenerlos ni reconfigurarlos, para que el agente pueda iniciarlos al abrirse
si están parados.

## Qué instala

El instalador instala en `Program Files\Control PC` tres aplicaciones self-contained para `win-x64`:

| Carpeta | Aplicación | Ejecución |
|---|---|---|
| `Agent` | `ControlPc.DesktopAgent.exe` | Aplicación WPF con permisos normales; inicio manual por defecto, con Inicio con Windows opcional en la app |
| `SensorService` | `ControlPc.SensorService.exe` | Servicio de Windows `ControlPcSensorService`, arranque automático |
| `CleanupHelper` | `ControlPc.CleanupHelper.exe` | Servicio de Windows `ControlPcCleanupHelper`, arranque automático |

Al crear los servicios, el instalador añade a su DACL el permiso de inicio (`RP`) para los usuarios
interactivos. No concede permisos de parada, configuración ni cambio de binario. Así, el agente normal puede
levantarlos si están parados al abrirse sin pedir administrador.

Incluye un acceso directo `Control PC` en el menú Inicio y un acceso `Desinstalar Control PC`. No crea ningún
acceso en la carpeta de inicio: el agente no se inicia con Windows por defecto. El instalador retira el acceso de
inicio común que hubiera dejado T18; desde T34 la app puede activar Inicio con Windows en el registro del
usuario, en la pestaña Estado. El agente sigue guardando su base SQLite, su certificado y su historial en
`%LOCALAPPDATA%\ControlPc\Agent`, por lo que los datos existentes se conservan al instalar la versión instalada.
El instalador usa el mismo logo que el agente en su propio ejecutable; el acceso directo Control PC del menú
Inicio y la entrada de Programas y características toman el icono del ejecutable instalado.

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
4. Copia los tres directorios en `Program Files\Control PC` y retira el antiguo acceso de inicio común de
   Control PC, si existe.
5. Crea de nuevo los dos servicios, los arranca y configura las reglas de firewall.
6. Si la instalación termina correctamente, el agente puede abrirse desde el menú Inicio o el ejecutable. No
   arrancará en el siguiente inicio de sesión salvo que se active Inicio con Windows en la pestaña Estado.

El instalador está en español, pide elevación UAC y no abre conexiones de red propias. No está firmado; hasta
que se firme en una tarea posterior, Windows SmartScreen puede mostrar un aviso.

## Desinstalación

El desinstalador se puede ejecutar desde `Configuración` → `Aplicaciones` o desde el acceso directo del menú
Inicio. Antes de continuar, cierra el agente.

- Detiene y elimina `ControlPcCleanupHelper` y `ControlPcSensorService`.
- Elimina las dos reglas de firewall.
- Elimina los accesos directos, los archivos copiados en `Program Files\Control PC` y el registro de
  desinstalación.
- Elimina el valor `Control PC` de `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`, si el usuario había
  activado Inicio con Windows.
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
T34 añade 9 pruebas: 3 del registro de inicio en
`tests/pc/DesktopAgent.Tests/WindowsStartupRegistrationTests.cs`, con un almacén simulado; 2 del arranque de
servicios en `AgentServiceBootstrapTests`, con un control simulado; 1 del cierre de la API con un WebSocket
activo en `TelemetryWebSocketTests`; y 3 de la espera de disponibilidad del sensor en
`SensorServiceReadinessTests`, con un servicio simulado. La suite del PC suma 279 pruebas; T37 añade 3 de la
comprobación de sesión de los named pipes y T38 añade 1 de errores controlados de `SensorProbe`. El icono es visual y se valida a mano.
El instalador se construye con `installer\build.ps1`; la instalación y la desinstalación se comprueban a mano
en el PC real con permisos de administrador.

La validación manual debe comprobar:

1. `Control PC - Servicio de sensores` y `Control PC - Ayudante de limpieza` existen, están en ejecución y
   arrancan automáticamente.
2. Las reglas `Control PC - API local` y `Control PC - mDNS` existen con perfil privado, subred local y
   programa del agente.
3. El agente se abre desde el menú Inicio o el ejecutable, muestra la ventana principal en primer plano,
   conserva el certificado y los emparejamientos y la limpieza de Windows Temp vuelve a estar disponible. No se
   abre ninguna terminal. El instalador, el ejecutable, el acceso directo Control PC, la ventana y la bandeja
   muestran el logo del proyecto.
4. En una instalación limpia no hay acceso en la carpeta de inicio común y, al cerrar sesión y volver a entrar,
   el agente no arranca solo. En Estado, Inicio con Windows aparece desactivado; activarlo crea el valor
   `Control PC` de `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` con la ruta del ejecutable entre
   comillas y lo abre en el siguiente inicio de sesión; desactivarlo lo elimina. Un segundo intento de abrirlo no
   crea otra instancia.
5. Al desinstalar desaparecen ambos servicios, las reglas de firewall, los accesos directos, el valor
   `Control PC` de `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` y los archivos; los datos de
   `%LOCALAPPDATA%\ControlPc\Agent` se conservan.
6. En `services.msc`, detén los dos servicios de Control PC y abre Control PC. El agente
   debe iniciarlos sin pedir administrador; en Estado los sensores deben aparecer disponibles sin pulsar
   Actualizar y la limpieza de Windows Temp también. Al cerrar Control PC, los dos servicios siguen en ejecución.
7. Con un móvil conectado, pulsa Salir desde la bandeja. La app debe cerrarse sin mostrar el aviso de que no
   terminó de cerrarse a tiempo.
8. Cierra la ventana con la X: debe ocultarse en la bandeja sin notificación ni sonido; la API y las
   conexiones del móvil deben seguir activas.

Validación de T18 realizada el 22 de diciembre de 2026 (antes de T34): pasan 264 pruebas .NET y la compilación
sin avisos; el instalador se construyó y se instaló con ambos servicios en ejecución y arranque automático, las dos reglas
de firewall correctas y los accesos directos; el agente se abrió desde el menú Inicio, MonitorPro siguió
emparejada y en vivo, Windows Temp apareció disponible y una segunda apertura no creó otra instancia. El
usuario confirmó que el agente arranca solo tras cerrar y volver a iniciar sesión. La desinstalación retiró
servicios, reglas, accesos y archivos y conservó el certificado y los datos; se reinstaló después.

La validación manual de T34 está pendiente.
