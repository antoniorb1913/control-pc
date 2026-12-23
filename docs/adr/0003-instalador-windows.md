# ADR-0003 — Instalador de Windows

- **Estado:** aceptado
- **Fecha:** 2026-12-21
- **Tarea:** T18

## Contexto

Control PC se ejecuta actualmente desde la carpeta de desarrollo. El servicio de sensores y el ayudante de
limpieza necesitan una instalación permanente, el agente debe iniciarse con la sesión del usuario y el
firewall debe limitar el acceso a la red privada local. El runtime .NET 10 solo está instalado en el perfil
del desarrollador y el agente no debe ejecutarse con permisos de administrador.

## Decisión

- **Instalador:** Inno Setup 6.7.3, un único ejecutable con interfaz en español, ejecutado como administrador.
  El script está en `installer/ControlPc.iss` y se compila con `installer/build.ps1`.
- **Archivos y runtime:** se publican el agente, el servicio de sensores y el ayudante como aplicaciones
  self-contained para `win-x64`. No se instala ni se exige el runtime .NET 10 del sistema. Los binarios van a
  `Program Files\Control PC` en subcarpetas `Agent`, `SensorService` y `CleanupHelper`.
- **Servicios:** `ControlPcSensorService` y `ControlPcCleanupHelper` se instalan como servicios de Windows con
  arranque automático y cuenta LocalSystem. El ayudante sigue sin red y solo atiende el named pipe local; el
  agente que atiende la API sigue ejecutándose con permisos normales.
- **Arranque del agente:** un acceso directo en la carpeta de inicio común abre el agente al iniciar sesión.
  El agente crea un mutex `ControlPc.DesktopAgent` para impedir dos instancias y para que Inno Setup impida
  instalar o desinstalar mientras está abierto. También se crea un acceso directo en el menú Inicio.
- **Firewall:** el instalador crea reglas de entrada limitadas al perfil privado y a `LocalSubnet`, ligadas al
  ejecutable del agente: TCP 54444 para la API HTTPS y UDP 5353 para mDNS. Las reglas se eliminan al
  desinstalar.
- **Acciones de instalación:** `installer/scripts/ControlPc.InstallActions.ps1` concentra las operaciones de
  servicios y firewall, con comprobaciones previas (administrador, firewall activo y procesos de Control PC
  cerrados) y reversión de lo creado si falla la configuración. Inno Setup ejecuta la preparación antes de
  copiar archivos, la instalación al terminar de copiar y la retirada al desinstalar.
- **PawnIO:** no se redistribuye. El instalador comprueba si existe el servicio `PawnIO` y, si falta, avisa de
  que la cobertura de sensores será reducida y permite continuar o cancelar. El usuario debe instalar
  PawnIO 2.2.0.0 por su cuenta para la cobertura completa.
- **Desinstalación:** se detienen y eliminan los dos servicios, se borran las reglas de firewall y los accesos
  directos y se eliminan los archivos instalados. Se conservan los datos de usuario de
  `%LOCALAPPDATA%\ControlPc\Agent` (historial, emparejamientos y certificado) para no perderlos; se pueden
  borrar a mano si se quiere una desinstalación completa.
- **Configuración:** el `appsettings.json` del agente se instala junto al ejecutable en `Program Files`;
  editarlo requiere permisos de administrador.
- **Versión inicial:** 0.1.0. La firma de código queda pendiente y no forma parte de T18.

## Alternativas consideradas

- **WiX Toolset/MSI:** ofrece servicios y firewall declarativos y rollback, pero obliga a recolectar tres
  publicaciones self-contained y a mantener un proyecto WiX más complejo para una app de un solo usuario y un
  solo PC. No hay requisitos de directiva de grupo ni de despliegue empresarial. Se descarta para esta fase.
- **Instalar el runtime .NET 10 para todos los usuarios y publicar dependiente del runtime:** reduce el tamaño
  de cada binario, pero exige instalar y actualizar el runtime en el sistema y el servicio LocalSystem debe
  encontrarlo. Se descarta.
- **Arrancar el ayudante con UAC bajo demanda:** evita un servicio elevado permanente, pero rompe la limpieza
  automática y dejaría la categoría de Windows Temp no disponible o pediría UAC al usuario. Se descarta.
- **Incluir PawnIO en el instalador:** implicaría redistribuir un driver de terceros y asumir su firma,
  licencia y actualizaciones. Se descarta; se verifica.
- **Instalar el agente como servicio:** expondría una API de red y operaciones de archivos con privilegios
  elevados. Se descarta por mínimo privilegio.
- **Tarea programada para el ayudante en lugar de servicio:** también sería un proceso elevado permanente y
  añadiría otro mecanismo de arranque; el servicio lo controla el SCM y lo retira el instalador. Se descarta.

## Consecuencias

- Instalar y desinstalar requiere confirmación de UAC y que el agente esté cerrado; el instalador pide cerrarlo
  si detecta su mutex.
- Hay dos servicios elevados permanentes acotados (`ControlPcSensorService` y `ControlPcCleanupHelper`), ambos
  sin red. El agente de red y archivos sigue con permisos del usuario. Esto actualiza la frase original de
  «solo se eleva SensorService» de ADR-0002.
- El instalador es más grande al incluir tres runtimes .NET self-contained; no necesita Internet ni instalar
  .NET.
- El instalador no está firmado; Windows SmartScreen puede mostrar un aviso hasta que se firme en una tarea
  posterior.
- Los datos de usuario sobreviven a la desinstalación; para borrarlos hay que eliminar manualmente
  `%LOCALAPPDATA%\ControlPc\Agent`.
- El código de instalación depende de Inno Setup 6.7.3 y de Windows PowerShell; el build del instalador no
  está integrado en la CI actual.
- Si el usuario edita reglas de alerta o retención, debe hacerlo en el `appsettings.json` instalado o desde
  una futura ubicación de configuración de usuario.

## Actualización T34 (2026-12-23)

El acceso de inicio común que abría el agente con la sesión se retiró. El instalador lo elimina en
actualizaciones y la app permite activar o desactivar Inicio con Windows por usuario en
`HKCU\Software\Microsoft\Windows\CurrentVersion\Run` (desactivado por defecto); el desinstalador borra ese valor.
Los dos servicios elevados siguen siendo automáticos. El instalador añade a su DACL un permiso de solo inicio
para los usuarios interactivos, de modo que el agente normal puede iniciarlos si están parados al abrirse; no se
concede permiso de parada, reconfiguración ni cambio de binario.
