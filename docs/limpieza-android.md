# Limpieza en Android (T17)

Estado: tarjeta y pantalla de limpieza Android implementadas y validadas manualmente el 21 de diciembre de
2026. La limpieza solo se ejecuta en el PC: la app no borra archivos del móvil
ni pide permisos de almacenamiento nuevos. El contrato del PC, las categorías y el ayudante de temporales de
Windows están en [limpieza-pc.md](limpieza-pc.md).

## Tarjeta del panel

La tarjeta **Limpieza** del panel de T20 ya no muestra `Próximamente`. Si el emparejamiento incluye el permiso
`cleanup`, la app pide la vista previa al abrir el panel si aún no la tiene y muestra:

- el tamaño total que se puede liberar en las categorías disponibles del PC;
- `Todo limpio` cuando no hay archivos que limpiar;
- `Sin permiso` si la vinculación no incluye `cleanup`;
- `Sin conexión` si falta el permiso de red local o el PC no responde;
- `Calculando…` mientras se consulta;
- `No se pudo consultar` si la petición falla.

Toda la tarjeta abre la pantalla de Limpieza, donde se explica el error y se puede reintentar.

## Pantalla y navegación

- La cabecera tiene Volver, el título Limpieza y Actualizar; el gesto Atrás vuelve al panel.
- Al entrar se pide una vista previa nueva para obtener un token de confirmación fresco. Actualizar se
  desactiva mientras hay una carga o una ejecución.
- El resumen superior muestra los bytes disponibles, los archivos detectados y que solo se limpia el PC. La
  barra inferior resume categorías y bytes seleccionados; el botón Limpiar permanece desactivado sin selección.
- Las cuatro categorías se muestran en dos columnas en pantallas de 600 dp o más de ancho y en una columna
  desplazable en las demás. Se respetan el orden y los nombres que devuelve el PC.
- Cada categoría muestra su tamaño y número de archivos. Una categoría no disponible muestra el motivo enviado
  por el PC y no se puede marcar; una categoría sin archivos aparece como `Sin archivos` y tampoco se puede
  marcar.
- La pantalla tiene estados de carga inicial, actualización con barra fina, error con Reintentar, permiso de
  limpieza ausente, permiso de red local ausente con Permitir red local, vacío con `Todo limpio` y estado
  normal con la lista.
- Los fallos de red, TLS, 401, 403, 409 y 5xx se convierten en mensajes en español; la app no muestra códigos
  crudos. Un 403 en la vista previa se trata como falta del permiso de limpieza.

## Permisos y estados

- El permiso `cleanup` forma parte de la credencial del emparejamiento y se elige en el PC. Si la vinculación
  actual no lo incluye, la tarjeta y la pantalla avisan de que hay que volver a emparejar este móvil con el
  permiso Limpieza. La app no modifica los permisos de un token existente.
- Si falta el permiso de red local de Android 17, la pantalla ofrece `Permitir red local`. Sin ese permiso no
  se llama a la API y no se conserva una vista previa antigua como si estuviera actualizada.
- Al desemparejar o cambiar de dispositivo se cancelan las peticiones locales y se descarta el estado de
  limpieza. Las respuestas de una vinculación anterior no se aplican a la nueva.

## Selección, confirmación y ejecución

- La selección se guarda en el controlador del ViewModel y se limpia al refrescar la vista previa, al cambiar
  de dispositivo, tras una ejecución correcta y al desemparejar.
- El diálogo de confirmación enumera las categorías seleccionadas con su tamaño y avisa de que la eliminación
  es permanente, que no se puede deshacer, que se conservan las carpetas y que se omiten los archivos en uso.
- Confirmar envía `POST /api/v1/cleanup/execute` con el `confirmationToken` de la vista previa y los IDs
  seleccionados. El token caduca a los cinco minutos, es de un solo uso y está ligado al dispositivo.
- Mientras dura la ejecución, un pop-up modal con spinner cubre la pantalla y bloquea Atrás y la cabecera. La
  operación no se oculta ni continúa en segundo plano. Las esperas del cliente son de 900 s de lectura y
  1200 s totales, porque vaciar temporales puede tardar más de 60 s.
- Al terminar se muestra el resultado con los archivos y bytes eliminados, los omitidos y las categorías que
  fallaron con su mensaje. En paralelo se pide una vista previa nueva para actualizar la tarjeta y la lista.
- Si la confirmación caducó, una categoría dejó de estar disponible o el PC devolvió un conflicto, el diálogo
  de error ofrece Actualizar para obtener una vista previa nueva.
- Las pruebas de interfaz y las de API usan respuestas simuladas y no borran archivos.

## Cliente

- `cleanup/CleanupModels.kt`: modelos de vista previa, categorías, resultado y errores.
- `cleanup/CleanupApi.kt`: cliente HTTPS con `Authorization: Bearer`, validación de la respuesta y conversión
  de errores HTTP. La respuesta de ejecución debe contener exactamente las categorías solicitadas.
- `cleanup/CleanupUiState.kt` y `cleanup/CleanupController.kt`: estados, selección, cancelación de trabajos y
  protección frente a respuestas de una vinculación anterior.
- `ui/CleanupScreen.kt` y `ui/CleanupFormatting.kt`: pantalla, diálogos y textos. `ui/DashboardCards.kt`,
  `ui/DashboardScreen.kt`, `ui/ControlPcApp.kt` y `ui/MainViewModel.kt` conectan la navegación y el
  controlador. T24 retiró `ui/CleanupDashboardContent.kt` y el tamaño de la limpieza en la tarjeta del panel.
- `res/values/strings_t17.xml`: textos en español de la pantalla.

El cliente no registra tokens ni contenido de archivos. Las rutas de la API y el significado de cada error
están en [limpieza-pc.md](limpieza-pc.md).

## Pruebas

T17 añade 11 pruebas JVM y 12 instrumentadas. En el PC de desarrollo pasan 233 pruebas JVM en 47 suites y
96 pruebas instrumentadas en 17 suites en el móvil Android 13 (API 33) por ADB inalámbrico:

- `HttpCleanupApiTest` (4): vista previa con TLS fijado, ejecución y cuerpo enviado, errores HTTP, permiso
  denegado y respuestas no válidas.
- `CleanupControllerTest` (7): carga, permiso `cleanup` y red local, selección de categorías disponibles,
  ejecución y refresco posterior, error de ejecución, error de vista previa y cambio de emparejamiento.
- `CleanupScreenTest` (10): tarjeta de resumen, categorías y selección, confirmación, estados de carga, vacío,
  permiso, red y error, ejecución bloqueante, resultado y error de confirmación caducada.
- Las 2 pruebas que `DashboardScreenTest` añadió para el tamaño de la tarjeta del panel y el estado sin
  permiso se retiraron en T24; las pruebas de la tarjeta nueva están en [android-app.md](android-app.md).

Con la toolchain cargada se ejecutan las comprobaciones automáticas:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest `
    :app:assembleDebug :app:assembleDebugAndroidTest
Pop-Location
```

Para conservar los datos del emparejamiento en el móvil, T17 se instaló con `install -r` y la suite se lanzó
directamente con la instrumentación, sin usar `connectedDebugAndroidTest`:

```powershell
adb install -r .\src\android\app\build\outputs\apk\debug\app-debug.apk
adb install -r .\src\android\app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w -r io.github.antoniorb1913.controlpc.test/androidx.test.runner.AndroidJUnitRunner
```

Si hay varios dispositivos conectados, hay que añadir `-s <serial>` a cada comando de `adb`.

El usuario confirmó la validación manual de T17 el 21 de diciembre de 2026. Para que Windows Temp esté
disponible, el ayudante de limpieza del PC debe estar iniciado.
