# Alertas locales en Android (T13)

Estado: T13 y T25 implementados y validados manualmente en Android 13 (API 33).

La app consulta los eventos de alerta del PC, muestra notificaciones locales y puede permanecer vigilando
mediante un servicio en primer plano. No hay push, cuentas ni conexiones a Internet: el sondeo usa el mismo
token, TLS fijado y red local que la telemetría.

## Activación y permisos

El modo vigilancia se activa en `Ajustes` → `Alertas locales`:

1. El móvil debe estar emparejado con el permiso de monitorización.
2. Si las notificaciones de la app no están activas, aparece `Permitir notificaciones`. En Android 13 o
   superior se solicita el permiso de notificaciones; si el permiso ya existe pero las notificaciones están
   bloqueadas en los ajustes del sistema, el botón abre los ajustes de notificaciones de la app.
3. Una vez permitidas las notificaciones, el interruptor `Modo vigilancia` inicia el servicio.
4. Con el modo activado, la tarjeta muestra una guía de ejecución en segundo plano. Si Android está
   optimizando la batería de la app, el botón `Permitir en segundo plano` abre el diálogo del sistema para
   eximirla. Algunos fabricantes añaden su propio control de autoarranque; el texto lo recuerda y
   `Ajustes de Android` abre la ficha de la app. La exención no es obligatoria para activar el modo, pero
   reduce el riesgo de que el sistema lo detenga.

El interruptor permanece desactivado si falta el permiso de monitorización, el permiso de notificaciones o,
en Android 17, el permiso de red local. Al desvincular el móvil se detiene la vigilancia y se borran su
cursor y sus notificaciones.

## Sondeo y cursor

- El servicio consulta `GET /api/v1/alerts/events` con el cursor `afterId` y páginas de hasta 100 eventos.
- Mientras no haya eventos nuevos, vuelve a consultar cada 15 segundos. Si falla la red, mantiene el
  servicio y reintenta cada 30 segundos.
- Al activar el modo por primera vez, se lee `latestEventId` con una consulta de inicialización y se guarda
  como cursor sin notificar los eventos que ya existían. Si el PC todavía no responde, la inicialización se
  hace en la primera conexión correcta.
- Los eventos se procesan en orden y el cursor se guarda después de cada página. Si el PC comunica una base
  de alertas reiniciada con un identificador máximo menor que el cursor, el cursor se reajusta sin notificar
  eventos antiguos.
- Al desactivar el modo o desvincular, se borra el cursor y se eliminan las notificaciones. Al volver a
  activarlo se hace una inicialización nueva.

## Notificaciones

- Un evento `raised` muestra una notificación con el nombre de la regla y el texto
  `Valor 86,5; umbral 80 o más.` o `Valor 18; umbral 20 o menos.`. Se usa el identificador de la regla como
  etiqueta, de modo que una nueva activación de la misma regla actualiza su notificación.
- Un evento `cleared` cancela la notificación de esa regla. No se publica una notificación nueva de resolución.
- Los eventos `raised` con `quietHours: true` no crean notificaciones. Los `cleared` en horas de silencio
  también cancelan la notificación existente.
- Al pulsar una notificación se abre la app. La notificación del modo vigilancia es permanente, muestra si
  el PC está conectado y tiene la acción `Detener`.
- Hay dos canales: `Alertas del PC` (importancia alta) y `Vigilancia de alertas` (importancia baja).

## Servicio en primer plano

`AlertWatchService` se declara con `foregroundServiceType="specialUse"` y los permisos
`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` y `POST_NOTIFICATIONS`. Se usa `specialUse` porque la
vigilancia continua no encaja en los tipos de datos o mensajes existentes y evita el límite de seis horas
diarias que Android 15 aplica a `dataSync`.

El servicio:

- se inicia desde Ajustes con `AlertWatchController.start`, que limpia el cursor, borra notificaciones
  anteriores y guarda el estado activado;
- devuelve `START_STICKY` y, si la app vuelve a primer plano con el modo activado, `ensureRunning` lo
  relanza sin borrar el cursor;
- detiene la vigilancia y guarda un error si falta el emparejamiento, el permiso de monitorización, las
  notificaciones, el permiso de red local, o si el PC responde `401`, `403` o presenta un certificado
  distinto;
- mantiene el modo activo ante errores de red temporales y lo indica en su notificación;
- recibe `BOOT_COMPLETED` y `MY_PACKAGE_REPLACED` mediante `AlertWatchBootReceiver`; si la preferencia
  `enabled` sigue activa, llama a `ensureRunning` y relanza el servicio. Nunca activa la vigilancia si el
  usuario la había desactivado.

El estado y el error se guardan en las preferencias privadas `controlpc_alert_watch`. La UI los observa y
muestra mensajes en español. La app no usa wake lock. Declara `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` para
abrir, solo cuando el usuario pulsa el botón, el diálogo del sistema que exime la app de la optimización de
batería; no lo pide al instalar ni al activar el modo. El receptor de arranque necesita
`RECEIVE_BOOT_COMPLETED` y está exportado para recibir los broadcasts del sistema; solo actúa si la
vigilancia estaba activada.

El arranque tras reinicio está sujeto a las restricciones de Android y a la política de autoarranque del
fabricante. La app guía para la exención de batería y recuerda el autoarranque, pero no puede concederlo por
sí sola.

## Seguridad

- El servicio usa la credencial cifrada en Android Keystore y el cliente TLS fijado por la huella del QR.
- El token viaja solo en la cabecera `Authorization` y no se escribe en preferencias en claro ni en logs.
- Las notificaciones contienen el nombre de la regla y valores del PC; pueden verse en la pantalla de
  bloqueo según los ajustes de Android para esta app.
- No se usa Internet ni se añaden dependencias de red externas.

## Cómo está organizado

- `src/android/app/src/main/java/io/github/antoniorb1913/controlpc/alerts/AlertEventsApi.kt`: cliente HTTPS,
  paginación y validación de la respuesta.
- `alerts/AlertEventSynchronizer.kt`: cursor, inicialización y entrega de eventos en orden.
- `alerts/AlertNotificationAction.kt`: decisión de notificar o cancelar y formato de números.
- `alerts/AlertNotifications.kt`: canales, notificaciones, acción `Detener` e intents.
- `alerts/AlertWatchService.kt` y `AlertWatchController.kt`: servicio en primer plano y arranque/parada.
- `alerts/AlertWatchStore.kt`: preferencias de estado, cursor y error.
- `alerts/AlertWatchBootReceiver.kt` y `alerts/AlertWatchRestartPolicy.kt`: reactivación tras reiniciar el
  móvil o actualizar la app.
- `alerts/BatteryOptimizationAccess.kt`: consulta del estado de optimización de batería e intent para pedir
  la exención.
- `network/NotificationAccess.kt`: permiso de notificaciones en Android 13 y posteriores.
- `ui/SettingsScreen.kt`, `ui/MainViewModel.kt`, `ui/ControlPcApp.kt`: tarjeta de Ajustes, estado y permisos.

## Pruebas

Con la toolchain cargada:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug `
    :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
Pop-Location
```

En el PC de desarrollo pasan 233 pruebas JVM en 47 suites. Las pruebas de esta tarea cubren el cliente HTTP y
su validación, el cursor, la inicialización, la paginación, la política de notificaciones y, desde T25, la
política de reinicio tras `BOOT_COMPLETED` o `MY_PACKAGE_REPLACED`. Las 96 pruebas instrumentadas en 17
suites pasaron en el móvil de pruebas con Android 13 (API 33), incluidas las de canales y contenido de
notificaciones, el almacén de vigilancia y los ocho casos actuales de Ajustes.

En T25 se añadieron dos pruebas de UI en `SettingsScreenTest` para la guía de batería. La validación manual
del reinicio se hizo en Android 13 (API 33): tras reiniciar el móvil y desbloquearlo, sin abrir MonitorPro, el
servicio y la notificación `Vigilando alertas del PC.` volvieron solos.

En T26 se añadió una prueba de que la limpieza de notificaciones de alertas y vigilancia no cancela los canales
de transferencias.

En T30 la actualización de la dirección del emparejamiento se hace en la app al redescubrir el PC. El servicio
de vigilancia carga el emparejamiento al iniciar su bucle y no hace descubrimiento mDNS propio, así que una
vigilancia que ya estuviera en marcha debe reiniciarse para tomar la dirección nueva.

En la comprobación real se emparejó temporalmente el móvil, se activó el modo vigilancia desde Ajustes y se
verificó que el servicio aparecía en primer plano con su notificación. Después:

- un evento `raised` insertado en la base del PC mostró la notificación con el nombre de la regla y
  `Valor 90; umbral 80 o más.`;
- un evento `cleared` con `quietHours` activo canceló esa notificación;
- un evento `raised` con `quietHours` activo no creó ninguna notificación;
- desactivar el interruptor detuvo el servicio y eliminó las notificaciones.

Después se preparó una regla temporal en el PC sobre `monitoring-volume:C:free_percent`; el usuario confirmó
el 2026-12-17 que la notificación de prueba le llegó al móvil. La regla y los eventos temporales se retiraron
después.

## Límites conocidos

- Las reglas se siguen configurando en el PC; T13 no añade editor de reglas en Android.
- Sin modo vigilancia activado no hay notificaciones.
- El modo vigilancia depende de la política de batería y del autoarranque del fabricante; el móvil puede
  interrumpirlo aunque el servicio sea en primer plano.
- El intervalo de 15 segundos y el reintento de 30 son fijos.
- No hay una pantalla de historial de alertas; la notificación abierta lleva al panel principal.
- El permiso de red local de Android 17 sigue pendiente de probar en un dispositivo con esa versión.
