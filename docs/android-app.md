# App Android

Estado: base implementada y validada en T08 en un móvil real con Android 15 (API 35); las 7 pruebas
instrumentadas pasaron. La ruta del permiso de red local de Android 17 queda pendiente de probar en un
dispositivo con esa versión. El dashboard personalizable llega en T09.

La app Android es el cliente Kotlin/Compose que se empareja con el agente de escritorio y recibe su
telemetría por WebSocket. En T08 no hay dashboard: la pantalla muestra el estado del permiso de red local,
el descubrimiento mDNS, el emparejamiento por QR, el estado de la conexión y el número de sensores.

## Qué incluye

- **Proyecto Android** con `minSdk` 26 (Android 8.0), `targetSdk` 37 y Kotlin/Compose.
- **Descubrimiento mDNS** del servicio `_controlpc._tcp`, con el TXT `v=1` y `api=v1` y la dirección IPv4
  privada del PC. La lista se actualiza al desaparecer el servicio y marca `Tu PC` cuando el prefijo del
  certificado coincide con el emparejamiento guardado.
- **Escáner QR** con CameraX y ZXing. La cámara solo se abre al pedir el escaneo y se libera al cerrar o
  cancelar. No usa Google Play Services.
- **Emparejamiento** contra `POST /api/v1/pairing/complete` con el cuerpo JSON
  `pairingId`, `pairingCode` y `deviceName`.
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
- **Pantalla de estado** en español con el permiso de red local, el permiso de cámara, el nombre del móvil,
  el QR, el PC vinculado, los permisos del PC, la conexión, el recuento de sensores, el descubrimiento y la
  desvinculación con confirmación.

No hay servicio en segundo plano, notificaciones ni dashboard en T08; esos trabajos corresponden a tareas
posteriores. La app no se conecta a Internet: solo usa la dirección IPv4 privada del QR y mDNS. El tráfico
en claro está desactivado.

## Permisos

- `INTERNET`: necesario para los sockets locales; la app no hace tráfico fuera de la LAN.
- `CAMERA`: se pide al pulsar `Escanear QR` y solo se usa mientras el escáner está abierto.
- `ACCESS_LOCAL_NETWORK`: permiso en tiempo de ejecución en Android 17 (API 37). Si falta, la app muestra
  una tarjeta para concederlo o abrir los ajustes y mantiene deshabilitado el escaneo. La app no lo pide en
  versiones anteriores.
- `android.hardware.camera` y `android.hardware.camera.autofocus` se declaran con `required="false"` para
  no filtrar dispositivos sin cámara.

## Flujo de emparejamiento

1. El usuario abre el agente en el PC, elige los permisos y pulsa `Generar código QR`. El QR caduca en dos
   minutos y es de un solo uso.
2. En el móvil se pulsa `Escanear QR`. La app pide el permiso de cámara si falta y abre el escáner.
3. El parseo valida versión, API, host IPv4 privado, puerto, huella, identificadores, código y nombre del PC.
4. La app abre TLS con la huella fijada, envía el POST de emparejamiento y valida la forma de la respuesta.
5. Guarda el token cifrado y se conecta al WebSocket. El PC sigue mostrando el dispositivo hasta que se
   revoque allí.
6. `Desvincular este móvil` borra la credencial local, previa confirmación.

El código de emparejamiento no se guarda ni se registra. Los `toString` de los objetos con códigos o
tokens están redactados.

## Conexión y reconexión

La dirección y el puerto guardados son los del QR. La reconexión usa esa misma dirección; mDNS es
informativo y no sustituye la identidad del certificado. Si cambia la IP del PC, hay que generar y escanear
un QR nuevo en T08. Tampoco se ofrece de momento entrada manual de host y puerto.

El `Hello` debe declarar protocolo `1` y API `v1`; si no, la conexión se detiene como incompatible. Un 401
se muestra como credencial no reconocida (el dispositivo pudo revocarse), un 403 como falta del permiso
monitor y un fallo de huella como certificado cambiado. La rotación del certificado exige volver a
emparejar.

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
`Authorization` y redacción de secretos. En el PC de desarrollo pasan 57 pruebas.

Las 7 pruebas instrumentadas se ejecutaron en un móvil real con Android 15 (API 35) mediante ADB inalámbrico
y pasaron:

- `AndroidPairingStoreTest`: guardado, lectura, cifrado en reposo, borrado y detección de corrupción con
  Android Keystore. Usan preferencias y una clave de prueba propias, no tocan el emparejamiento real.
- `ControlPcHomeTest`: tarjeta de emparejamiento y tarjeta de conexión con recuento de sensores.
- `MainActivityTest`: arranque de la actividad y nombre de la app.

El comando para ejecutarlas de nuevo, con un móvil real conectado por USB o por ADB inalámbrico, es:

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

La comprobación manual completa se hizo en el móvil físico: conceder los permisos, emparejar con el QR del
PC, ver `Conectado` y el recuento de sensores, comprobar el descubrimiento, cortar la conexión y ver la
reconexión, revocar el dispositivo en el PC y desvincular desde el móvil.

El móvil usado tiene Android 15, así que la tarjeta `Permiso de red local` de Android 17 no se ha podido
probar; esa parte queda pendiente en un dispositivo Android 17.
