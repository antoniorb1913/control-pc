# Archivos en Android (T15, T23, T26 y T33)

Estado: T15 y T23 implementados y validados manualmente en el móvil definitivo el 21 de diciembre de 2026.
T26 está implementado y validado manualmente el 22 de diciembre de 2026.
T33 está implementada y validada manualmente el 23 de diciembre de 2026.

La app consume la API de archivos de T14 con el permiso `files`. Las transferencias son siempre entre el
móvil y el PC: no hay nube, ni móvil a móvil. El contrato del PC está en
[archivos-pc.md](archivos-pc.md).

## Entrada y navegación

- La tarjeta **Transferencia** del panel principal abre la pantalla de archivos. La cabecera superior combina
  **Volver** y el título de la pantalla. En horizontal, el menú lateral de modos con **Inicio**, **Descargar** y
  **Subir** permanece siempre visible y solo cambia el contenido de la derecha: Inicio, navegador o detalle. En
  vertical, T33 lo sustituye por una barra segmentada superior de ancho completo, con los tres modos repartidos
  a partes iguales. El selector permanece visible al abrir el navegador o un detalle. El navegador no añade
  pestañas propias.
- Sin permiso de archivos o de red local, el selector de modos queda visible pero deshabilitado.
- **Inicio** usa una columna de contenido. **En este móvil** (descargas y cola de subidas) aparece antes de
  **Recientes** cuando hay actividad local. La lista se refresca al entrar, al terminar una transferencia y con
  **Actualizar**.
- En horizontal, el navegador de **Descargar** y **Subir** ocupa la zona derecha mientras el menú lateral
  sigue a la vista; en vertical, queda debajo de la barra de modos y ocupa todo el ancho. En vertical, la
  cabecera del navegador apila la ruta y las acciones para no cortar el texto.
- **Descargar** y **Subir** comparten un navegador compacto: la ruta, **Actualizar** y la acción del modo
  están en una sola cabecera; cada archivo o carpeta es una fila con nombre, tamaño o fecha y acciones a la
  derecha. Las carpetas se abren con **Abrir** y los archivos y carpetas se envían a la papelera con
  **Borrar**.
- En **Descargar**, **Seleccionar** marca varios archivos de la carpeta actual y **Descargar N archivos** los
  inicia a la vez. En **Subir**, **Elegir archivos** lanza el selector múltiple y adjunta la selección a la
  carpeta actual sin perder la ruta; **Subir aquí** encola los archivos.
- El detalle de una subida, una descarga o una transferencia del historial muestra estado, progreso, tamaño,
  origen, destino, fechas y error. Las tareas locales ofrecen las mismas acciones que su tarjeta y las
  transferencias terminadas del historial ofrecen **Borrar del historial**.

## Progreso emergente

Desde T24 la tarjeta del panel es estática: ya no muestra el resumen dinámico de T15 ni pide el historial al
abrirse. El resumen de la transferencia activa y la cola se mantienen en la pantalla de Transferencia, que
pide su historial al entrar.

- Mientras hay una subida (`Hashing` o `Uploading`) o una descarga (`Starting` o `Downloading`) activa, la
  pantalla de transferencias muestra un pop-up modal centrado con el fondo oscurecido y desenfocado. El
  cuadro muestra estado, nombre, barra, porcentaje, tamaño y cola; se actualiza en directo y aparece sobre el
  inicio, el detalle o el navegador. El desenfoque se aplica desde Android 12; en versiones anteriores el
  fondo queda oscurecido.
- El pop-up se cierra con **Ocultar** o con Atrás sin cancelar la transferencia, y ofrece **Cancelar** junto a
  **Ocultar** para cancelar la transferencia activa (subida o descarga). Mientras está visible bloquea la
  interacción con la pantalla; al ocultarlo se puede seguir navegando y vuelve a mostrarse cuando empieza otra
  transferencia activa.
- El pop-up no aparece cuando no hay ninguna tarea activa. Las tareas en cola, en pausa, en conflicto o
  fallidas no lo usan: sus avisos aparecen en el inicio y en el detalle.
- La ventana pertenece a la pantalla de Transferencia: no es una ventana del sistema, no se muestra fuera de
  la app y no requiere permiso de superposición.

## Segundo plano (T26)

- Mientras hay una subida en `Hashing` o `Uploading` o una descarga en `Starting` o `Downloading`,
  `TransferForegroundService` se inicia en primer plano con tipo `dataSync`. Mantiene vivo el proceso cuando la
  actividad pasa a segundo plano o se apaga la pantalla; el motor de archivos y la cola siguen en
  `FilesController`.
- La notificación del canal `controlpc_transfers` tiene importancia baja, no suena y usa visibilidad privada.
  Muestra `Subiendo archivos` o `Descargando archivos`, el nombre, el porcentaje cuando se conoce y las
  subidas en cola. Se actualiza como máximo cada 500 ms. Al pulsarla se abre MonitorPro.
- La acción **Cancelar** de la notificación cancela la transferencia activa principal con las mismas acciones
  que el pop-up. Si queda otra transferencia activa, la notificación sigue con ella; cuando no queda ninguna,
  el servicio se detiene y la notificación desaparece. Si se cancela una subida de una cola, la siguiente
  puede empezar sola y la notificación vuelve a mostrar su progreso.
- La limpieza de notificaciones de alertas y vigilancia cancela solo los canales de alertas y vigilancia;
  activar o detener el Modo vigilancia no retira la notificación de una transferencia en curso.
- Si Android bloquea las notificaciones de la app, la transferencia puede continuar, pero no se verá la
  notificación de progreso ni se podrá cancelar desde ella. En Android 14 o superior el servicio necesita el
  permiso normal `FOREGROUND_SERVICE_DATA_SYNC`.
- Límites: si la app se cierra por completo desde Recientes, se fuerza su detención o Android mata el proceso,
  las descargas activas se pierden y las subidas pendientes quedan en la cola para retomarse al abrirla. En
  Android 15, un servicio `dataSync` tiene un límite de seis horas en 24 horas; superado ese tiempo, el
  sistema puede detenerlo. Si Android impide iniciar el servicio desde segundo plano, la transferencia sigue
  mientras el proceso permanezca vivo, pero sin protección de primer plano.

## Permisos y estados

- El permiso `files` se comprueba al llegar al emparejamiento. Si falta, la pantalla lo explica y pide volver
  a emparejar desde Ajustes; no se muestra el contenido de archivos.
- En Android 17, el permiso de red local se pide desde el propio panel principal. Si desaparece estando en
  transferencias, la pantalla muestra el aviso y el botón para concederlo.
- No se añaden permisos de almacenamiento. El selector de archivos usa el sistema de documentos y las
  descargas usan `MediaStore` en Android 10 o superior. En Android 8 y 9 se guardan en la carpeta externa
  privada de la app. T26 añade el permiso normal `FOREGROUND_SERVICE_DATA_SYNC` para el servicio en primer
  plano de las transferencias.
- Los errores de red se muestran en el móvil y no borran la cola. Al desvincular el móvil se cancela el
  trabajo, se borra la cola guardada y se limpian los temporales de descarga.

## Subidas

### Cola

- La pestaña **Subir** abre el navegador de destino. **Elegir archivos** lanza el selector múltiple del
  sistema y adjunta la selección a la carpeta actual sin perder la ruta. Se guarda el permiso de lectura de
  cada URI para poder reanudar tras reiniciar la app y se leen el nombre y el tamaño del archivo.
- La cola se guarda como JSON en `SharedPreferences` (`controlpc_files`, clave `uploads`) y pertenece al
  `deviceId` del emparejamiento. Al cargar una cola de otro dispositivo se descarta.
- Las tareas se procesan de una en una. El tamaño de bloque es `min(1 MiB, maxChunkBytes)` y el SHA-256 se
  calcula en streaming. El archivo no se carga entero en memoria.
- Antes de crear la sesión se consultan las raíces del PC, el tamaño máximo por archivo y el máximo por
  bloque. El destino es la raíz y la carpeta elegidas en el navegador; no se crean carpetas.

Estados de una subida:

| Estado | Significado |
|---|---|
| `Queued` | Pendiente de turno |
| `Hashing` | Calculando el SHA-256 local |
| `Uploading` | Enviando bloques |
| `Conflict` | El PC devolvió `file_conflict` y falta decidir |
| `Paused` | Fallo recuperable, como red, servidor no disponible o conflicto de sesión |
| `Failed` | Fallo que requiere revisar el archivo o el error |

Las tareas `Hashing`, `Uploading` y `Paused` se recuperan como `Queued` al reiniciar la app. Las que se
encuentran en `Conflict` o `Failed` necesitan una acción del usuario. Una subida pausada por un fallo de red
no se reintenta sola durante la sesión: el usuario pulsa **Reintentar**.

### Sesión y reanudación

1. Se calcula el SHA-256 si no estaba guardado.
2. Si existe un `uploadId`, se consulta `GET /api/v1/files/uploads/{id}`. El PC devuelve el offset real y se
   continúa desde ahí; si la sesión ya no existe, se crea otra.
3. Si no existe sesión, se crea con `POST /api/v1/files/uploads` y el destino, el tamaño, el hash y
   `overwrite`.
4. Se envían bloques con `PUT` y `Content-Range: bytes inicio-fin/total`. El progreso se muestra en la
   tarjeta y en el detalle.
5. Al completar, la tarea sale de la cola y se refresca **Recientes**.

Si el PC devuelve `file_conflict`, la tarea queda en `Conflict` y la interfaz ofrece **Sobrescribir** y
**Cancelar**. Sobrescribir pide confirmación, marca `overwrite` y vuelve a enviar la tarea. Un
`upload_conflict` se considera recuperable; un `hash_mismatch` borra el hash y el identificador de sesión
para volver a intentarlo. Si el PC pierde la sesión, el siguiente intento crea una nueva.

**Cancelar** cancela la petición en curso, elimina la tarea de la cola local y, si existía una sesión, pide al
PC que la cancele. La cancelación remota es de mejor esfuerzo: un fallo de red no deja la tarea en el móvil.

## Descargas

- El navegador permite descargar un archivo con **Descargar** o activar **Seleccionar** para marcar varios
  archivos de la carpeta actual y usar **Descargar N archivos**. Al iniciar se cierra el navegador y todos
  los archivos seleccionados empiezan a la vez, cada uno con su tarjeta. No hay un límite de descargas
  simultáneas.
- Cada archivo se escribe en su propio temporal de la caché de la app. Si falla la red, **Reintentar**
  continúa con `Range` desde el tamaño ya guardado de esa descarga. Si el PC responde `206`, se comprueba que
  el `Content-Range` empiece en el offset pedido; si responde `200`, el temporal se reescribe desde cero. Un
  `416` reinicia esa descarga desde cero una vez.
- Al completarse cada archivo se comprueba que el tamaño coincida con el total conocido. En Android 10 o
  superior se publica en Descargas con `MediaStore` y `IS_PENDING`; en Android 8 y 9 se copia a la carpeta
  externa privada de la app con un nombre libre. Se muestra el nombre real guardado. El fallo de una
  descarga no cancela las demás.
- Las tareas de descarga viven en memoria. Si se cierra la app, los temporales se limpian y las descargas no
  se reanudan; la subida en cola sí se conserva. Cada descarga se puede reintentar o cancelar por separado.
- La descarga de un archivo no se comparte con otras aplicaciones desde esta pantalla.

## Recientes y detalle

- **Recientes** llama a `GET /api/v1/files/transfers?limit=50`. Muestra dirección, estado, nombre, ruta en
  el PC y fecha de actualización. El detalle añade el tamaño, el progreso, las fechas de creación,
  actualización y finalización, y el error del PC traducido a un mensaje.
- En vertical, la cabecera de **Recientes** apila el título y las acciones, y las tarjetas compactas apilan
  estado y fecha; en horizontal se mantiene la fila única.
- Las tareas locales mantienen sus acciones de reintentar, sobrescribir o cancelar. Una transferencia terminada
  del historial ofrece **Borrar del historial**; las que siguen en curso no muestran borrado.
- **Borrar historial** en Recientes pide confirmación y borra las transferencias terminadas de este móvil
  mediante `DELETE /api/v1/files/transfers`; **Borrar del historial** en el detalle usa
  `DELETE /api/v1/files/transfers/{id}`. No se borran archivos, no se tocan las transferencias en curso y no
  se afecta al historial de otro dispositivo.
- Los errores de la API y los códigos del PC se traducen a español y no se muestra el código crudo.

## Papelera

- **Borrar** abre una confirmación que distingue archivo y carpeta. Al confirmar se llama a
  `DELETE /api/v1/files/roots/{rootId}/entries?path=...` y la carpeta actual se vuelve a listar.
- El PC mueve el elemento a la papelera de Windows; la app no borra de forma permanente. El borrado no
  crea una transferencia en **Recientes**.
- Mientras se está moviendo a la papelera se desactivan las acciones del navegador.

## Seguridad

- Las peticiones usan el cliente TLS con huella fijada de `AgentTls` y el token del emparejamiento en la
  cabecera `Authorization`; el token nunca va en la URL.
- La cola solo se guarda si la tarea continúa en el mismo `deviceId`. Al desvincular se borra.
- Los URI elegidos se conservan con permiso de lectura persistente; los temporales de descarga están en la
  caché privada y se eliminan al publicar, al iniciar la app o al desvincular.
- No hay peticiones fuera de la LAN, ni permisos de almacenamiento, ni logs de tokens o contenido.

## Límites conocidos

- No se crean carpetas, no se renombran archivos y no se mueven entre carpetas desde el móvil.
- No hay transferencias entre móviles ni destino local elegible para las descargas.
- Las subidas pausadas por un fallo de red no se reintentan solas en la misma sesión; sí se recuperan al
  reiniciar la app. Las descargas no se recuperan entre procesos.
- El pop-up de progreso muestra una sola transferencia activa. Si coinciden una subida y una descarga, muestra
  la subida; si hay varias descargas activas, el pop-up muestra una y el inicio las muestra todas. Las
  subidas siguen procesándose de una en una.
- Al desvincular no se cancelan las sesiones de subida que el PC conserve en estado `in_progress`; T14
  tampoco las limpia automáticamente.
- Si el emparejamiento actual no tiene permiso `files`, hay que revocarlo o desvincularlo y volver a
  emparejar.

## Pruebas

T15 añadió 27 pruebas JVM y 22 instrumentadas. T23 añadió 3 JVM y 3 instrumentadas. T17 añade 11 JVM y
12 instrumentadas. T24 retiró pruebas del resumen dinámico del panel. T26 añadió 7 JVM y 4 instrumentadas.
En total pasan 233 pruebas JVM (47 suites) y 95 pruebas instrumentadas (16 suites). Las pruebas propias de
T17 están en
[limpieza-android.md](limpieza-android.md).

Pruebas JVM:

- `HttpFilesApiTest` (11): raíces, listados, transferencias, errores HTTP, creación, bloques, cancelación,
  descargas con `Range` y borrado del historial.
- `FilesControllerBrowserTest` (3): raíces, navegación, borrado, error de raíz y permisos.
- `FilesControllerUploadTest` (6): cola, SHA-256, bloques, error local, reanudación tras reiniciar, pausa,
  reintento, conflicto con sobrescritura y selección de archivos sobre un navegador de subida abierto.
- `FilesControllerDownloadTest` (2): descarga parcial con `Range`, publicación y dos descargas simultáneas.
- `FilesControllerHistoryTest` (1): borrado individual, limpieza total, conservación de las transferencias en
  curso y error de la limpieza.
- `TransferQueueCodecTest` (3): ida y vuelta de la cola, validación y nombres libres de descarga.
- `TransfersSummaryTest` (2): selección de la transferencia activa con prioridad de subida, progreso y
  descarga cuando no hay subida, y contador de subidas en cola.
- `TransferForegroundNotifierTest` (7): contenido de la notificación de la transferencia activa, prioridad
  de subida, cola, arranque único, parada y reintento.

Pruebas instrumentadas:

- `TransfersScreenTest` (21): inicio con el selector de modos —lateral en horizontal y superior en vertical—,
  carga, estado vacío, permisos, cola,
  conflicto, detalle, navegador compacto, borrado, error y reintento, el pop-up de progreso con opción de
  ocultarlo y cancelar una subida o descarga activa, la etiqueta **Cancelar** en las tarjetas locales, varias
  descargas locales, la selección múltiple de archivos, el cambio de modos, la confirmación para borrar el
  historial y el borrado de una entrada desde el detalle.
- `AndroidTransferQueueStoreTest` (2): persistencia real en `SharedPreferences`, filtrado por dispositivo y
  cola corrupta.
- `TransferNotificationsTest` (4): canal de transferencias, notificación de subida con progreso y cola,
  descarga con progreso indeterminado y estado de cancelación.
- `DashboardScreenTest` (9 en total): las pruebas de la tarjeta dinámica de T15 se retiraron en T24; las 9
  actuales cubren el panel de T24, la frescura de T27 y el área táctil de Ajustes de T29, y se detallan en
  [android-app.md](android-app.md).

La validación manual de T15 se completó el 21 de diciembre de 2026 en el móvil Android 13 (API 33): el
usuario comprobó el explorador, las transferencias, la selección y descarga simultánea de varios archivos, la
tarjeta del panel y el pop-up, y confirmó que funcionaba correctamente. T23 está implementado y validado
manualmente. T24 retiró de la tarjeta el resumen dinámico que se validó en T15.

T26 se validó manualmente el 22 de diciembre de 2026 en el móvil Android 13: con una transferencia activa se
pulsó Inicio, la notificación siguió visible y la transferencia no se detuvo; la acción Cancelar de la
notificación detuvo la transferencia.

T33 incorpora la barra segmentada vertical prevista en la agenda y la pantalla de Transferencia queda
validada manualmente. El usuario confirmó la tarea el 2026-12-23.
