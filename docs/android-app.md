# App Android

Estado: base de T08 validada en un móvil real con Android 15 (API 35). El panel principal de T20 está
implementado y validado manualmente en el móvil definitivo con Android 13 (API 33); sus 12 pruebas
instrumentadas pasaron en ese móvil. La ruta del permiso de red local de Android 17 queda pendiente de
probar en un dispositivo con esa versión.

La app Android es el cliente Kotlin/Compose que se empareja con el agente de escritorio y recibe su
telemetría por WebSocket. Cuando hay un PC emparejado, el panel principal es la pantalla de inicio; el botón
de Ajustes está en la esquina superior derecha y dentro se conserva la pantalla de conexión de T08. El panel
está pensado para usarse principalmente en horizontal; en vertical las tarjetas se apilan y se puede
desplazar la pantalla.

## Qué incluye

- **Proyecto Android** con `minSdk` 26 (Android 8.0), `targetSdk` 37 y Kotlin/Compose.
- **Descubrimiento mDNS** del servicio `_controlpc._tcp`, con el TXT `v=1` y `api=v1` y la dirección IPv4
  privada del PC. La lista se actualiza al desaparecer el servicio y marca `Tu PC` cuando el prefijo del
  certificado coincide con el emparejamiento guardado.
- **Escáner QR** con CameraX y ZXing. La cámara solo se abre al pedir el escaneo y se libera al cerrar o
  cancelar. No usa Google Play Services.
- **Emparejamiento** contra `POST /api/v1/pairing/complete` con el cuerpo JSON `pairingId`, `pairingCode` y
  `deviceName`.
- **Fijado de certificado** por huella SHA-256 del certificado del PC, tanto en la API de emparejamiento
  como en el WebSocket. La identidad se valida por la huella del QR y no por el nombre de host; el
  certificado debe seguir vigente.
- **Credencial en Android Keystore** con AES-256/GCM. El token se guarda cifrado en las preferencias
  privadas de la app; la clave no sale del Keystore. Desvincular borra las preferencias y la clave.
- **Cliente WebSocket** de `/api/v1/telemetry` con `Authorization: Bearer <token>`, lectura de `Hello`,
  `Snapshot`, `Delta` y `Status`, y comprobación de la versión del protocolo.
- **Reconexión** con espera creciente de 1, 2, 4, 8, 16 y 30 segundos. El estado visible distingue
  `Conectando`, `Conectado`, `Reconectando`, no autorizado, sin permiso de monitorización, fallo de
  certificado y protocolo incompatible.
- **Panel principal T20** con tres tarjetas: Monitorización, Transferencia de archivos y Limpieza.
  Monitorización muestra las temperaturas de CPU y GPU; las otras dos enseñan un estado provisional hasta
  que existan sus funciones.
- **Ajustes** en la esquina superior derecha, con acceso a `Conexión y emparejamiento` y a los ajustes de
  Android de la app.
- **Secciones provisionales** de Monitorización, Transferencia de archivos y Limpieza. Las tres tienen ya
  pantalla con vuelta atrás; la Monitorización detallada con perfiles llegará en T21 y las otras dos cuando
  se implementen sus tareas.
- **Pantalla de conexión** en español, accesible desde `Ajustes` → `Conexión y emparejamiento`, con el
  permiso de red local, el permiso de cámara, el nombre del móvil, el QR, el PC vinculado, los permisos del
  PC, la conexión, el recuento de sensores, el descubrimiento y la desvinculación con confirmación.

No hay servicio en segundo plano ni notificaciones; esos trabajos corresponden a tareas posteriores. La app
no se conecta a Internet: solo usa la dirección IPv4 privada del QR y mDNS. El tráfico en claro está
desactivado.

## Panel principal (T20)

T20 sustituye el dashboard de tarjetas de grupo y disco de T09 y su pantalla `Personalizar` por una pantalla
nueva, sin barra de pestañas. La navegación es jerárquica: panel principal → sección o Ajustes → vuelta atrás.

- La app usa modo inmersivo: las barras de estado y navegación están ocultas y se muestran temporalmente al
  deslizar desde el borde. La ventana ocupa toda la pantalla, incluido el área del recorte de cámara.
- El fondo común es un degradado azul muy oscuro y uniforme, sin los antiguos brillos de fondo.
- Las tarjetas usan degradados diagonales oscuros, con icono a la izquierda, título en mayúsculas y línea
  separadora; toda la superficie de la tarjeta abre la sección. No llevan círculos grandes de fondo y las
  ilustraciones conservan sus halos. En los anillos, la etiqueta es más grande y la unidad tiene el mismo
  tamaño que el valor.
- En horizontal, las tres tarjetas forman una fila centrada, usan todo el ancho disponible (la fila no
  reserva el recorte lateral de la cámara) y tienen una proporción cercana a la cuadrada; en vertical se
  apilan y la pantalla se puede desplazar. La cabecera sí respeta el recorte para no tapar los botones.
- La cabecera muestra `Control PC`, un indicador de conexión abreviado (`En vivo`, `Conectando…`,
  `Reconectando…`, `Sin datos` o `Sin conexión`) y el botón de Ajustes.
- La tarjeta de **Monitorización** muestra dos indicadores circulares con la temperatura de la CPU y de la
  GPU. Se alimentan de la telemetría en vivo; si los datos no están disponibles muestran el estado
  correspondiente. Al pulsarla se abre la pantalla de Monitorización, todavía provisional.
- Las tarjetas de **Transferencia de archivos** y **Limpieza** muestran `Próximamente` y una ilustración.
  Al pulsarlas se abre su pantalla provisional. Las funciones reales llegarán con las tareas T14–T17.
- Si falta el permiso de red local, el panel muestra la tarjeta para concederlo o abrir los ajustes en lugar
  de las tres tarjetas.
- Los errores de la app se muestran con un aviso temporal en la parte inferior.
- Los fondos y las ilustraciones son degradados y dibujos vectoriales propios hechos con Compose; no se
  añadieron dependencias de iconos ni imágenes externas.
- En T09 la disposición se guardaba en `SharedPreferences` con preferencias `controlpc_dashboard`. T20 retira
  ese editor y esa disposición; los perfiles y su persistencia se diseñarán en T21. El almacén antiguo no se
  usa ni se migra.

## Monitorización (T21)

La pantalla actual de Monitorización es provisional. La tarea T21 añadirá la barra lateral de perfiles, el
alta y baja de perfiles, el selector en árbol de hardware y sensor, gráficos circulares, barras y líneas,
selector de color con degradado, rangos, unidades y una distribución editable y persistente. El último perfil
abierto se recordará y la disposición se respetará hasta que el usuario la cambie. La visualización de
gráficos usará fondo negro; el panel principal conserva el fondo degradado.

## Permisos

- `INTERNET`: necesario para los sockets locales; la app no hace tráfico fuera de la LAN.
- `CAMERA`: se pide al pulsar `Escanear QR` y solo se usa mientras el escáner está abierto.
- `ACCESS_LOCAL_NETWORK`: permiso en tiempo de ejecución en Android 17 (API 37). Si falta, la app muestra
  una tarjeta para concederlo o abrir los ajustes y mantiene deshabilitado el escaneo. La app no lo pide en
  versiones anteriores.
- `android.hardware.camera` y `android.hardware.camera.autofocus` se declaran con `required="false"` para no
  filtrar dispositivos sin cámara.

## Flujo de emparejamiento

1. El usuario abre el agente en el PC, elige los permisos y pulsa `Generar código QR`. El QR caduca en dos
   minutos y es de un solo uso.
2. En el móvil se pulsa `Escanear QR`. La app pide el permiso de cámara si falta y abre el escáner.
3. El parseo valida versión, API, host IPv4 privado, puerto, huella, identificadores, código y nombre del PC.
4. La app abre TLS con la huella fijada, envía el POST de emparejamiento y valida la forma de la respuesta.
5. Guarda el token cifrado y se conecta al WebSocket. El PC sigue mostrando el dispositivo hasta que se
   revoque allí.
6. `Desvincular este móvil` borra la credencial local, previa confirmación.

El código de emparejamiento no se guarda ni se registra. Los `toString` de los objetos con códigos o tokens
están redactados.

## Conexión y reconexión

La dirección y el puerto guardados son los del QR. La reconexión usa esa misma dirección; mDNS es informativo
y no sustituye la identidad del certificado. Si cambia la IP del PC, hay que generar y escanear un QR nuevo
en T08. Tampoco se ofrece de momento entrada manual de host y puerto.

El `Hello` debe declarar protocolo `1` y API `v1`; si no, la conexión se detiene como incompatible. Un 401 se
muestra como credencial no reconocida (el dispositivo pudo revocarse), un 403 como falta del permiso monitor y
un fallo de huella como certificado cambiado. La rotación del certificado exige volver a emparejar.

## Pruebas

Con la toolchain cargada:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug `
    :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
Pop-Location
```

Las pruebas JVM cubren el parseo del QR, nombres de dispositivo, validación de red, huella SHA-256, TLS
fijado, API de emparejamiento, registro y rotación del QR, reconexión del WebSocket, cabecera
`Authorization`, redacción de secretos, acumulación de catálogo, lecturas y volúmenes, selección de las
temperaturas de CPU y GPU y formato de números. En el PC de desarrollo pasan 75 pruebas en 15 suites.

En el repositorio hay 12 pruebas instrumentadas (5 suites):

- `AndroidPairingStoreTest` (4 pruebas): guardado, lectura, cifrado en reposo, borrado y detección de
  corrupción con Android Keystore. Usan preferencias y una clave de prueba propias, no tocan el emparejamiento
  real.
- `ControlPcHomeTest` (2): tarjeta de emparejamiento y tarjeta de conexión con recuento de sensores.
- `MainActivityTest` (1): arranque de la actividad y nombre de la app.
- `DashboardScreenTest` (3): tres secciones, apertura de Ajustes, temperaturas en vivo y estado de
  reconexión.
- `SettingsScreenTest` (2): PC vinculado, apertura de conexión, ajustes de Android y vuelta atrás.

Las 12 pruebas instrumentadas pasaron en el móvil definitivo con Android 13 (API 33) por ADB inalámbrico. El
comando para ejecutarlas de nuevo, con un móvil real conectado, es:

```powershell
. .\scripts\use-toolchain.ps1
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:connectedDebugAndroidTest
Pop-Location
```

Para instalar solo la app:

```powershell
adb install -r .\src\android\app\build\outputs\apk\debug\app-debug.apk
```

La validación manual de T08 y T09 se hizo en el móvil anterior. La de T20 se completó en el móvil definitivo
con Android 13: se abrió la app en horizontal, se comprobaron las tres tarjetas, las temperaturas de CPU y
GPU, el botón de Ajustes, `Conexión y emparejamiento`, la vuelta atrás y los estados de `Próximamente` de
Transferencia y Limpieza.

Los móviles usados hasta ahora tienen Android 15 (API 35) y Android 13 (API 33), así que la tarjeta
`Permiso de red local` de Android 17 no se ha podido probar; esa parte queda pendiente en un dispositivo
Android 17.
