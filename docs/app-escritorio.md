# Agente de escritorio

Estado: interfaz WPF implementada en T06. El cliente Android que escanea el QR se implementó en T08 y se
validó en un móvil real con Android 15.

El agente de escritorio es la aplicación Windows que el usuario abre para ver el estado del PC, emparejar un móvil, gestionar los dispositivos autorizados, comprobar la red, autorizar carpetas para archivos y revisar la limpieza. Corre con permisos normales y la API solo escucha en una interfaz local privada. Desde T12 incluye el motor de alertas del PC; su configuración y su API están en [alertas-pc.md](alertas-pc.md). Desde T14 permite autorizar y retirar carpetas para la API de archivos; el contrato está en [archivos-pc.md](archivos-pc.md). Desde T16 incluye la pestaña Limpieza y el contrato de la limpieza está en [limpieza-pc.md](limpieza-pc.md). Desde T18 se instala con el instalador Windows; desde T34 no se inicia con Windows por defecto, la pestaña Estado permite activar o desactivar Inicio con Windows y solo permite una instancia; el detalle está en [instalador.md](instalador.md).

Desde T35 la interfaz usa un tema oscuro propio centralizado en `src/pc/DesktopAgent/Ui/Theme/ControlPcTheme.xaml`, sin cambios en la lógica de las pestañas.

## Arranque y bandeja

Se inicia con:

```powershell
. .\scripts\use-toolchain.ps1
dotnet run --project .\src\pc\DesktopAgent\ControlPc.DesktopAgent.csproj -c Release
```

- En una instalación de T34 el agente no tiene acceso en la carpeta de inicio y no se abre con Windows por defecto. Se abre desde el menú Inicio o ejecutando `ControlPc.DesktopAgent.exe`.
- En Estado → Inicio con Windows se activa o desactiva que se abra al iniciar sesión. La elección se guarda por usuario en `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`, valor `Control PC`, con la ruta del ejecutable actual entre comillas. El instalador retira el acceso de inicio común de T18 y el desinstalador borra ese valor.
- Al abrir el ejecutable manualmente, la ventana principal se muestra y se activa en primer plano. El agente es una aplicación WinExe (sin consola) y no abre terminales; los servicios de sensores y limpieza se ejecutan sin ventana y siguen iniciándose con Windows. Si están parados, el agente los inicia al abrirse sin elevarse; el instalador le concede solo el permiso de inicio de esos dos servicios, no el de detenerlos ni reconfigurarlos. Tras iniciar los servicios, espera hasta tres segundos a que el sensor responda por su canal antes de terminar la carga, para que la tarjeta de Estado no muestre un error falso por adelantarse al arranque del pipe.
- El agente usa un mutex de instancia única. Si ya está abierto, el segundo proceso muestra un aviso y se cierra.
- Cerrar la ventana con la X la oculta en la bandeja del sistema sin mostrar notificaciones ni sonido; no detiene la API, el anuncio mDNS ni el vigilante de red.
- El menú de la bandeja ofrece abrir la ventana, ir a Estado, ir a Emparejar y Salir.
- La opción Salir de la bandeja detiene el runtime, cierra la API y libera el certificado y la base antes de terminar el proceso. Al salir se cierran primero las conexiones WebSocket activas y el apagado de la API tiene un límite de dos segundos, para no dejar la app esperando a los móviles conectados. La ventana no tiene botón Salir; cerrar con la X solo la oculta.
- Minimizar la ventana también cancela el emparejamiento activo, pero no la oculta ni detiene la API.
- El ejecutable, la ventana y el icono de la bandeja usan el logo del proyecto (la M azul, cian y magenta) desde `src/pc/DesktopAgent/Assets/ControlPc.ico`; la bandeja usa `NotifyIcon` de WinForms, incluido en el runtime de Windows Desktop.
- En Windows 11, si el icono nuevo queda en la zona oculta de la bandeja, se fija desde Configuración → Personalización → Barra de tareas → Otros iconos de la bandeja del sistema. La app no cambia esa preferencia del sistema.

## Pestañas

### Estado

- Muestra si la API local está activa, la dirección HTTPS, la red seleccionada y el estado de mDNS. Si falla el guardado del historial, aparece un aviso en esta pestaña.
- Consulta el estado del servicio de sensores a través de su named pipe local con un tiempo máximo de 750 ms. Si el servicio no responde, la pantalla lo indica sin bloquear la ventana.
- Muestra el nombre del servicio, la fuente, el número de sensores, el intervalo de muestreo, la ejecución como administrador, PawnIO, la última lectura correcta y el último error si existe.
- Avisa cuando falta el servicio, cuando no se ejecuta como administrador o cuando PawnIO no está instalado.
- El botón Actualizar repite la consulta cuando el usuario lo decide.
- Desde T34 incluye la tarjeta Inicio con Windows. La casilla se carga del registro del usuario, viene desactivada por defecto y, al cambiarla, escribe o borra el valor; si falla, se revierte y se muestra un aviso en español. Esta opción solo controla la ventana del agente: los servicios de sensores y limpieza siguen siendo automáticos y, si están parados, el agente los inicia al abrirse.

### Emparejar

- El usuario elige los permisos que tendrá el móvil: monitorización, archivos y limpieza. Debe quedar al menos uno.
- La app móvil que escanea el QR se muestra como **MonitorPro**; la pestaña Emparejar usa ese nombre para no confundirla con el agente Control PC.
- El QR se crea al pulsar **Generar código QR**, no automáticamente al abrir la pestaña. Así se pueden elegir los permisos antes de crear la sesión temporal. Esta decisión sustituye la idea inicial de T05 de crear la sesión al abrir la pantalla.
- El QR contiene exactamente el JSON de `PairingStartResult.QrPayloadJson` y se dibuja como vector para que los módulos se mantengan nítidos.
- Se muestra una cuenta atrás de dos minutos. La sesión es de un solo uso y admite cinco intentos.
- Mientras el QR está visible, el agente consulta la lista de dispositivos cada segundo. Cuando aparece un identificador nuevo, confirma el emparejamiento y muestra el nombre del dispositivo.
- Si la API no está activa, o si la red deja de ser válida, el botón se desactiva y se muestra el motivo. Un QR visible se retira.
- La sesión se cancela al pulsar Cancelar, al caducar, al cambiar de pestaña, al minimizar la ventana o al ocultarla en la bandeja.
- Los errores se muestran en español y en la propia pestaña; no se enseña el detalle técnico de la excepción.

### Dispositivos

- Lista los dispositivos activos y revocados con su nombre, permisos, fecha de emparejamiento y fecha de revocación.
- El botón Revocar pide confirmación antes de marcar el dispositivo como inactivo. La API rechazará desde ese momento su token.
- Incluye estados de carga, lista vacía y error.
- El estado vacío incluye un botón Emparejar un móvil que abre la pestaña Emparejar.
- El token y su hash no se muestran en la interfaz.

### Red

- Muestra la interfaz privada elegida, su dirección IPv4, el perfil de Windows, el firewall, la API, la dirección HTTPS y mDNS.
- El perfil de red se elige automáticamente. No hay selector de interfaz ni puerto editable: la API usa el puerto fijo 54444 y la misma comprobación de interfaz privada de T05.
- El botón Comprobar red fuerza una evaluación inmediata.
- Muestra la huella SHA-256 y la caducidad del certificado TLS.
- Regenerar certificado pide confirmación, detiene la API, revoca todos los dispositivos, borra el certificado anterior y crea uno nuevo si la red sigue siendo válida. Todos los móviles tendrán que emparejarse de nuevo.

### Archivos

- Lista las carpetas autorizadas para la API de archivos, con su nombre y su ruta absoluta.
- **Añadir carpeta** abre el selector de carpetas de Windows y pide confirmación antes de autorizarla. La confirmación avisa de que los móviles emparejados con permiso `files` podrán leer, descargar, subir y enviar a la papelera archivos de esa ubicación. Si se elige una unidad completa, el aviso lo indica de forma explícita.
- Solo se pueden autorizar carpetas de discos locales fijos. Los enlaces simbólicos, los puntos de unión, las unidades de red y los archivos se rechazan con un error en español.
- **Quitar** pide confirmación, avisa de que las transferencias en curso pueden fallar y retira la raíz. El móvil no tiene ninguna ruta para añadir o quitar raíces.
- Incluye estados de carga, lista vacía, error y mensaje de confirmación. La API exige el permiso `files` para todas sus rutas.
- El estado vacío incluye un botón Añadir carpeta que abre el selector de carpetas.
- La pestaña no lee ni descarga archivos; solo gestiona las raíces. Las pruebas de listado, descarga, subida, borrado e historial están cubiertas por las pruebas de API con Kestrel real.

### Limpieza

- Lista las cuatro categorías fijas: papelera de reciclaje, Descargas, temporales del usuario y temporales de Windows. Cada una muestra su tamaño y número de archivos; si no está disponible aparece desactivada con el motivo.
- **Actualizar** consulta una vista previa nueva. **Limpiar seleccionadas** pide confirmación y avisa de que la eliminación es permanente, de que las carpetas raíz se conservan y de que los archivos en uso se omitirán.
- Al terminar muestra los archivos y bytes eliminados, los omitidos y los errores por categoría. No borra archivos si no hubo confirmación en la ventana.
- Los temporales de Windows necesitan el ayudante elevado de limpieza. Si no está en ejecución, esa categoría aparece no disponible y el resto sigue funcionando.

## Diseño de la interfaz (T35)

- La paleta y los estilos están en `src/pc/DesktopAgent/Ui/Theme/ControlPcTheme.xaml`; `App.xaml` lo carga y añade los convertidores de visibilidad. El tema usa azul noche con acentos cian, violeta y verde, tarjetas de cristal oscuro, Segoe UI, botones redondeados y estilos propios para pestañas, casillas, interruptores, barras de progreso y barras de desplazamiento.
- La cabecera muestra el logo del proyecto sin recuadro, el nombre y el subtítulo del agente y una pastilla con el estado de la API local. La barra de título nativa se oscurece con `DwmSetWindowAttribute` desde `Ui/Services/WindowThemeService.cs`.
- La navegación conserva las seis pestañas y su lógica; ahora usa una barra de cristal con la pestaña activa resaltada. Se mantienen la estructura, los textos y las acciones de las vistas.
- Estado se organiza en cuatro tarjetas: API local, servicio de sensores, Inicio con Windows y qué se comprueba. Los estados de la API y del servicio usan colores semánticos (cian, verde, ámbar, rojo y gris) y la tarjeta de la API usa el render 3D de Monitorización.
- Archivos y Limpieza usan los renders 3D de Transferencia y Limpieza en la cabecera de la página. Esos recortes son los mismos que usa la app Android y se describen en [iconos/README.md](iconos/README.md).
- Las tarjetas de permisos de Emparejar y de categorías de Limpieza usan las nuevas casillas. El QR activo se muestra sobre fondo blanco para que se pueda escanear; mientras no hay código, la placa usa el fondo oscuro del tema y explica cómo generarlo.
- Las barras de desplazamiento son oscuras, estrechas y sin flechas; el pulgar se ilumina al pasar el ratón por encima o al arrastrarlo. Si se reduce la ventana, el contenido sigue desplazándose y no aparece ninguna barra clara del sistema.
- La ventana se limita al área útil del monitor para no abrirse fuera de pantalla en equipos pequeños. Las casillas de Categorías y los botones Revocar y Quitar llevan nombre accesible, y la barra de desplazamiento tiene un tirador más ancho.

## Vigilancia de red y certificado

El runtime evalúa la red y el firewall al arrancar y cada cinco segundos mientras la aplicación está abierta:

- Si la red deja de ser privada o el firewall deja de estar activo, detiene la API y mDNS, cancela la sesión de emparejamiento y explica el motivo en Estado y Red.
- Si vuelve una red válida, reinicia la API y mDNS sin cambiar los dispositivos guardados.
- Si la sonda de red falla de forma inesperada, se falla cerrado: la API y mDNS se detienen y se muestra un error. Cuando la sonda vuelve a responder, el vigilante reanuda la exposición si la red es válida.
- Un fallo al publicar mDNS no impide usar la API por dirección IP; queda como aviso visible.
- La regeneración del certificado está cubierta por una prueba que empareja un dispositivo, rota el certificado y comprueba que el dispositivo queda revocado y que la huella cambia.

## Cómo está organizado

- `src/pc/DesktopAgent/AgentRuntime.cs`: ciclo de vida de la API, certificado, mDNS, dispositivos, red y vigilante.
- `src/pc/DesktopAgent/Files`: raíces autorizadas, resolución segura de rutas, catálogo, descarga con `Range`, subida reanudable, papelera de reciclaje y auditoría de archivos.
- `src/pc/DesktopAgent/Cleanup`: categorías fijas, vista previa, confirmación, limpieza de Descargas y temporales del usuario, papelera y cliente del ayudante de Windows Temp.
- `src/pc/CleanupHelper`: servicio de Windows elevado y sin red que instala T18; solo limpia `%SystemRoot%\Temp` a través de un named pipe local.
- `src/pc/DesktopAgent/App.xaml` y `App.xaml.cs`: recursos visuales, instancia única, arranque, bandeja y cierre ordenado.
- `src/pc/DesktopAgent/Assets`: icono multirresolución `ControlPc.ico` (16–256 px) del ejecutable, la ventana y la bandeja, y los recortes 3D `Monitorizacion3D.png`, `Transferencia3D.png` y `Limpieza3D.png` usados en las pestañas.
- `src/pc/DesktopAgent/Startup`: registro por usuario del inicio con Windows y almacén abstracto para probarlo sin tocar HKCU.
- `src/pc/DesktopAgent/Services`: arranque de los servicios de sensores y limpieza al abrir el agente, con una interfaz de control simulable en las pruebas.
- `src/pc/DesktopAgent/MainWindow.xaml` y `MainWindow.xaml.cs`: ventana principal, cabecera, pestañas y comportamiento de ocultar/minimizar.
- `src/pc/DesktopAgent/Ui/ViewModels`: estado de cada pestaña, comandos y refresco.
- `src/pc/DesktopAgent/Ui/Views`: interfaz XAML de Estado, Emparejar, Dispositivos, Red, Archivos y Limpieza.
- `src/pc/DesktopAgent/Ui/Theme/ControlPcTheme.xaml`: paleta, tipografía, tarjetas, botones, navegación, casillas, barras de progreso y barras de desplazamiento.
- `src/pc/DesktopAgent/Ui/Services`: QR vectorial, estado y espera de disponibilidad del servicio de sensores, selector de carpetas, diálogos, bandeja y barra de título oscura.
- `src/pc/DesktopAgent/Alerts`: configuración, motor y consulta de eventos de alerta.

La interfaz WPF no tiene pruebas automatizadas de clics. Las pruebas unitarias cubren el runtime (incluida la vigilancia de red y el cambio de certificado), la generación de la geometría del QR y la API de archivos; las pestañas se comprueban a mano. El emparejamiento completo con la app Android de T08 se validó en un móvil real. La pestaña Archivos y la papelera real de T14 se validaron manualmente.

## Comprobaciones

Con la toolchain cargada:

```powershell
dotnet format .\src\pc\ControlPc.sln --verify-no-changes
dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
```

Tras T18, las pruebas del PC pasaron a 264: 50 de SensorService, 12 de SensorProbe, 12 de Core y 190 de
DesktopAgent. T34 añade 9 pruebas: 3 en `WindowsStartupRegistrationTests` (activar escribe la ruta entre
comillas, desactivar la borra y una ruta distinta no cuenta como activada; usan un almacén simulado y no tocan
HKCU), 2 en `AgentServiceBootstrapTests` (arranca los dos servicios y sigue con el segundo si falla el primero),
3 en `SensorServiceReadinessTests` (espera a que el servicio de sensores esté disponible tras arrancarlo) y 1 en
`TelemetryWebSocketTests` (detener la API con un WebSocket activo no agota el tiempo de espera). T35 añade 2 pruebas de `RelayCommand`, T37 añade 3 de la comprobación de sesión de los pipes y T38 añade 1 de errores controlados de `SensorProbe`. La suite suma 279
pruebas. La pestaña Limpieza y el ayudante elevado se validaron a mano el 2026-12-21; las pruebas de
T18 cubren el nombre del servicio del ayudante y el mutex de instancia única. La instalación y desinstalación
del agente se comprueban a mano con administrador, y desde T34 la casilla Inicio con Windows, la limpieza del
valor al desinstalar, el arranque de los servicios al abrir la app y el cierre con un móvil conectado también se
validan a mano. El icono del ejecutable, la ventana, el instalador y la bandeja se comprueban a mano.

## Límites conocidos

- La ruta del permiso de red local de Android 17 está pendiente de probar en un dispositivo con esa versión;
  el detalle de la app está en [android-app.md](android-app.md).
- El instalador no está firmado; Windows SmartScreen puede mostrar un aviso.
- El `appsettings.json` de la instalación está en `Program Files`, por lo que editarlo requiere permisos de
  administrador.
- El desinstalador conserva el historial, los emparejamientos y el certificado en
  `%LOCALAPPDATA%\ControlPc\Agent`.
- El instalador está pensado para un único usuario simultáneo en el PC; no se ha validado con varias sesiones
  interactivas a la vez.
- Los servicios de sensores y limpieza solo atienden a la sesión de consola activa. El agente debe ejecutarse
  en esa sesión; desde otra sesión interactiva, esos canales no responden.
- No se exportan diagnósticos ni registros desde la interfaz en esta tarea.
