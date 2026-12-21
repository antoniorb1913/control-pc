# App Android

Estado: base de T08 validada en un móvil real con Android 15 (API 35). El panel principal de T20 está
implementado y validado manualmente en el móvil definitivo con Android 13 (API 33). La monitorización con
perfiles de T21 está implementada y confirmada manualmente en ese móvil. El historial de T11 quedó
confirmado en ese móvil; desde T22 el botón `Historial` abre directamente el informe de historial,
implementado y confirmado manualmente. Las alertas locales de T13 están implementadas y validadas
manualmente en ese móvil. El explorador de archivos de T15 está implementado y validado manualmente en ese
móvil; las mejoras de Transferencias de T23 están implementadas y validadas manualmente. La
tarjeta del panel resume el estado de las transferencias y la pantalla muestra un pop-up centrado, con el
fondo oscurecido y desenfocado, mientras hay actividad. La tarjeta y la pantalla de Limpieza de T17 están
implementadas y validadas manualmente. Las 82 pruebas instrumentadas pasan en un móvil Android 13
(API 33). La ruta del permiso de red local de Android 17 queda pendiente de probar en un dispositivo con esa
versión.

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
  Monitorización muestra las temperaturas de CPU y GPU; Transferencia muestra un resumen dinámico del
  estado y abre el explorador de archivos de T15; Limpieza muestra el tamaño disponible o el estado de la
  limpieza y abre su pantalla de T17.
- **Ajustes** en la esquina superior derecha, con acceso a `Conexión y emparejamiento`, `Alertas locales` y
  los ajustes de Android de la app.
- **Alertas locales T13** con notificaciones de eventos `raised`/`cleared`, respeto de las horas de silencio
  del PC y un `Modo vigilancia` con servicio en primer plano. El detalle está en
  [alertas-android.md](alertas-android.md).
- **Monitorización T21** con perfiles, selector de hardware y sensor, gráficos circulares con el estilo del
  panel, barras y líneas, color con degradado, título personalizado, rangos, unidad automática, historial de
  60 segundos y disposición libre editable y persistente, además de una vista de solo gráficos a pantalla
  completa con la edición dentro.
- **Historial T11/T22**: el botón `Historial` de Monitorización abre directamente el panel de informes de
  T22, con selección manual de sensores, presets de periodo o fechas personalizadas, resumen estadístico sin
  gráficos y PDF guardado en Descargas. La pantalla de gráficos de T11 ya no está accesible.
- **Transferencias de archivos (T15 y T23)**: tarjeta del panel con resumen dinámico, pop-up de progreso
  dentro de Transferencia, pestañas Inicio/Descargar/Subir, navegador compacto, Inicio en dos columnas,
  cola de subidas persistente y reanudable, selección múltiple de archivos, descargas simultáneas con
  `Range`, borrado del historial, conflictos y borrado a la papelera de Windows. El detalle está en
  [archivos-android.md](archivos-android.md).
- **Limpieza T17**: tarjeta del panel con el tamaño que se puede liberar, pantalla con vista previa por
  categorías, selección, confirmación explícita, ejecución bloqueante, resultado y estados de carga, vacío,
  error, permiso y red. Solo limpia el PC. El detalle está en [limpieza-android.md](limpieza-android.md).
- **Pantalla de conexión** en español, accesible desde `Ajustes` → `Conexión y emparejamiento`, con el
  permiso de red local, el permiso de cámara, el nombre del móvil, el QR, el PC vinculado, los permisos del
  PC, la conexión, el recuento de sensores, el descubrimiento y la desvinculación con confirmación.

T13 añade el único servicio en segundo plano de la app: un servicio en primer plano que solo se ejecuta
mientras el usuario activa el `Modo vigilancia`. No hay push; la app consulta la API local de eventos de
alerta del PC. La app no se conecta a Internet: solo usa la dirección IPv4 privada del QR y mDNS. El tráfico
en claro está desactivado.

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
  correspondiente. Al pulsarla se abre la pantalla de Monitorización de T21.
- La tarjeta de **Transferencia de archivos** muestra un resumen de una sola situación por prioridad (aviso,
  transferencia activa, error o carga, última transferencia o estado vacío), con la cabecera limitada al
  título. Toda la tarjeta abre el explorador de archivos de T15. La de **Limpieza** muestra el tamaño total
  disponible o su estado (sin permiso, sin conexión, cargando, vacío o error) y abre la pantalla de T17.
- Si falta el permiso de red local, el panel muestra la tarjeta para concederlo o abrir los ajustes en lugar
  de las tres tarjetas.
- Los errores de la app se muestran con un aviso temporal en la parte inferior.
- Los fondos y las ilustraciones son degradados y dibujos vectoriales propios hechos con Compose; no se
  añadieron dependencias de iconos ni imágenes externas.
- En T09 la disposición se guardaba en `SharedPreferences` con preferencias `controlpc_dashboard`. T20 retira
  ese editor y esa disposición; T21 usa un almacén de perfiles independiente. El almacén antiguo no se usa
  ni se migra.

## Transferencias de archivos (T15 y T23)

La tarjeta **Transferencia** ya no muestra `Próximamente`: abre una pantalla con pestañas **Inicio**,
**Descargar** y **Subir**, además de detalle y navegador de carpetas del PC. Solo hay transferencias entre el
móvil y el PC; no hay móvil a móvil.

- **Inicio** reparte en dos columnas la actividad local (cola de subida y descargas del móvil) y **Recientes**
  con hasta 50 transferencias del PC. Si no hay actividad local, Recientes ocupa todo el ancho. La lista se
  refresca al entrar, al terminar una transferencia y con **Actualizar**.
- El cuerpo de la tarjeta del panel no muestra enlaces ni listas: resume avisos, transferencia activa, error
  o carga, última transferencia o estado vacío, en ese orden de prioridad, y solo muestra la transferencia
  más reciente. El estado activo muestra los bytes transferidos del total y la última transferencia incluye su
  tamaño. El historial se pide al mostrar el panel si aún no estaba cargado; no hay sondeo continuo.
- Mientras hay una subida o una descarga activa, la pantalla de Transferencia muestra un pop-up modal centrado
  con el fondo oscurecido y desenfocado. Se cierra con **Ocultar** o con Atrás sin cancelar la transferencia,
  bloquea la pantalla mientras está visible y desaparece cuando no hay tareas activas. El cuadro incluye el
  tamaño transferido. Si coinciden subida y descarga, muestra la subida; si hay varias descargas, el inicio
  muestra todas. El desenfoque se aplica desde Android 12; en versiones anteriores el fondo queda oscurecido.
- La cabecera superior combina **Volver** con las pestañas **Inicio**, **Descargar** y **Subir**. **Descargar**
  y **Subir** comparten un navegador de filas compactas: ruta, **Actualizar** y la acción del modo en una
  sola fila; **Abrir** entra en una carpeta y **Borrar** pide confirmación antes de enviar a la papelera de
  Windows. En modo descarga, **Seleccionar** permite marcar varios archivos y **Descargar N archivos** los
  inicia a la vez. En modo subida, **Elegir archivos** adjunta la selección a la carpeta actual sin perder la
  ruta y **Subir aquí** la encola.
- En Recientes, **Borrar historial** pide confirmación y elimina las transferencias terminadas de este móvil;
  en el detalle de una entrada terminada aparece **Borrar del historial**. No se borran archivos, no se tocan
  las transferencias en curso y no se afecta al historial del otro móvil.
- La subida usa el selector múltiple de documentos, guarda el permiso de cada URI y mantiene una cola
  persistente por emparejamiento con estados `Queued`, `Hashing`, `Uploading`, `Conflict`, `Paused` y
  `Failed`. Calcula el SHA-256 en streaming, envía bloques con `Content-Range`, reanuda con la sesión del
  PC y ofrece **Sobrescribir** y **Quitar** ante un conflicto. Al reiniciar la app se recuperan las tareas
  pendientes.
- Cada descarga escribe un temporal en la caché y usa `Range` si falla la red. Se pueden descargar varios
  archivos a la vez; cada uno tiene su tarjeta y se puede reintentar o quitar por separado. Al terminar se
  guarda en Descargas en Android 10 o superior (`MediaStore`) o en la carpeta privada de la app en versiones
  anteriores. Las tareas de descarga viven en memoria y no se conservan al cerrar la app.
- La app muestra estados de carga, vacío, error y reintento, y explica si faltan el permiso `files` o el
  permiso de red local. El detalle completo está en [archivos-android.md](archivos-android.md).

## Limpieza (T17)

Limpieza ya no es provisional. La tarjeta del panel muestra el tamaño total que se puede liberar en las
categorías disponibles o el estado correspondiente: `Todo limpio`, `Sin permiso`, `Sin conexión`,
`Calculando…` o `No se pudo consultar`. Al abrirla se pide una vista previa nueva al PC para obtener un token
de confirmación fresco.

- La pantalla muestra un resumen con bytes y archivos, y las cuatro categorías que devuelve el PC con su
  tamaño, número de archivos o motivo de no disponibilidad. En horizontal se reparten en dos columnas; en
  vertical pasan a una columna desplazable.
- Cada categoría disponible con archivos se puede marcar o desmarcar. La barra inferior resume la selección
  y activa `Limpiar`; sin selección se queda desactivado. Las categorías sin archivos o no disponibles no se
  pueden seleccionar.
- Limpiar abre una confirmación con las categorías y tamaños elegidos y avisa de que la eliminación es
  permanente, que se conservan las carpetas y que se omiten los archivos en uso. Mientras dura la ejecución,
  un pop-up modal con spinner bloquea la pantalla y Atrás.
- El resultado muestra archivos y bytes eliminados, archivos y bytes omitidos y las categorías que fallaron
  con su mensaje. Después se vuelve a pedir la vista previa. Si la confirmación caducó, una categoría ya no
  está disponible o el PC devolvió un conflicto, el error ofrece `Actualizar`.
- La pantalla cubre los estados de carga, error con Reintentar, vacío con `Todo limpio`, falta del permiso
  `cleanup` y falta del permiso de red local con `Permitir red local`. Los errores se muestran en español.
- La limpieza solo afecta al PC. La app necesita el permiso `cleanup` de la credencial y no pide permisos de
  almacenamiento nuevos. El detalle de la pantalla, el cliente y las pruebas está en
  [limpieza-android.md](limpieza-android.md).

## Monitorización (T21)

Monitorización ya no es provisional. El perfil inicial es `General`, vacío, y se pueden tener hasta 16
perfiles con nombres únicos de 1 a 40 caracteres. Se crean, se renombran y se eliminan desde la pantalla, y no
se puede borrar el último. El último perfil abierto se guarda en `SharedPreferences` (`controlpc_monitoring`,
clave `state`) y se recupera al volver a abrir la app. Cada perfil admite hasta 32 gráficos.

Un perfil con gráficos tiene una vista de solo gráficos a pantalla completa. En reposo esta vista oculta la
cabecera, la barra lateral y los controles, usa un fondo negro de borde a borde y dibuja cada gráfico sin el
fondo ni el borde de la tarjeta. Para volver se usa el botón o gesto Atrás del sistema. Un perfil sin gráficos
no abre esta vista: al tocarlo queda seleccionado en la pantalla de gestión para añadirle gráficos.

Toda la edición de los gráficos se hace dentro de esa vista negra. Una pulsación larga sobre un gráfico abre
el menú junto al punto pulsado, con `Parámetros`, `Editar` y `Eliminar gráfico`. `Parámetros` abre el diálogo
de título, tipo, color y rango; la unidad se muestra como automática del sensor y no se edita. La cabecera
resume el sensor en una tarjeta compacta con su nombre, hardware, unidad y el botón `Cambiar sensor`; debajo,
título y tipo quedan a la izquierda y color y rango a la derecha. Los campos de mínimo y máximo se ven siempre
y quedan desactivados cuando el rango es automático, con los valores calculados. `Cambiar sensor` abre el
selector para sustituir el sensor del gráfico; conserva título, tipo, color, posición y tamaño, y la unidad
pasa a ser la del sensor nuevo. El rango se ajusta al sensor nuevo: automático para los sensores normales y
0–capacidad o 0–100 % para los de `Unidades`. `Eliminar gráfico` quita el gráfico directamente. El título
personalizado sustituye al nombre del sensor en la cabecera o dentro del anillo; si se deja vacío se usa el
nombre del sensor. `Editar` entra en el modo de disposición libre, con asas pequeñas en cada gráfico: la
superior izquierda mueve y la inferior derecha cambia el tamaño. Se sale con `Listo` o con Atrás.

La pantalla de gestión mantiene la barra lateral de perfiles. El perfil seleccionado muestra a la derecha
una lista vertical de tarjetas rectangulares, una por gráfico, con su título, el tipo de gráfico, el sensor
cuando el título es personalizado y el valor actual; no muestra la gráfica completa y las tarjetas no usan el
fondo negro de la vista a pantalla completa. Si se toca un perfil distinto, primero se selecciona y muestra su
lista; para abrir la vista a pantalla completa hay que tocar de nuevo el perfil ya seleccionado. Si el perfil
ya estaba seleccionado, su lista se muestra directamente y un toque abre el visor. La pantalla de gestión no
permite configurar los gráficos: crea, renombra y elimina perfiles, permite añadir y quitar gráficos y muestra
la lista. Cada perfil se renombra desde el botón `Renombrar` de su cabecera. Cada fila de gráfico tiene un
botón `Quitar` que lo elimina del perfil, igual que `Eliminar gráfico` del menú de pulsación larga.

En horizontal los perfiles están en una barra lateral; en vertical pasan a una tira horizontal. Cuando el
perfil no tiene gráficos, solo se muestra el botón `Añadir gráfico` del estado vacío, en la parte inferior;
en cuanto el perfil tiene al menos un gráfico, ese botón desaparece y el de añadir queda arriba a la derecha.
`Añadir gráfico` abre un selector agrupado por hardware con búsqueda por nombre de sensor o de hardware.
Al elegir un sensor se abre automáticamente el diálogo `Configurar gráfico` del nuevo gráfico, con las
mismas opciones de título, tipo, color y rango que desde el visor; `Guardar` aplica la configuración y
`Cancelar` descarta el alta. El sensor ya está elegido en ese primer paso; `Cambiar sensor` sigue estando
disponible después en `Parámetros` desde el visor. El visor mantiene sin cambios la edición de los gráficos
ya existentes.
Además de los sensores del PC, incluye el grupo `Unidades` con los volúmenes lógicos: `C:\ libre`,
`C:\ usado`, `C:\ total`, `C:\ usado %` y `C:\ libre %`, y lo mismo para las demás unidades como `D:\`.
Los de tamaño van en GB y los de porcentaje en %. Los discos físicos siguen apareciendo como grupos propios,
por ejemplo `CT1000P5PSSD8`. El `Free Space` de un disco físico no usa la capacidad del volumen como rango;
para el espacio libre de C: o D: se usan los sensores de `Unidades` (o se cambia el sensor del gráfico con
`Cambiar sensor` desde `Parámetros`).

La unidad se toma siempre del sensor y no se convierte; los sensores de tamaño del PC llegan en GB o MB y se
respetan. Las temperaturas y los porcentajes usan por defecto un rango de 0–100: `0 °C–100 °C` y
`0 %–100 %`. El resto de rangos automáticos usa el mínimo y el máximo de los datos con un margen. En sensores
de tamaño (B, KB, MB, GB, TB y PB) el margen mínimo es del 5 % del valor (con un mínimo de 1 en su unidad),
para que variaciones mínimas del espacio libre no hagan oscilar el gráfico. Los sensores de `Unidades` se crean
con rango fijo 0–capacidad total, o 0–100 % en los de porcentaje, para que el espacio libre se represente
frente al total y no frente a los últimos 60 segundos. Los números de mínimo y máximo (bajo el arco en los
circulares y en el pie en barras y líneas) son los extremos del rango en temperaturas, porcentajes y gráficos
con rango fijado; en el resto de gráficos con rango automático son los del historial. En los rangos con unidad
GB, el extremo 0 se muestra como `0 MB`; el resto de valores sigue en GB. El historial vive solo en memoria y
cubre los últimos 60 segundos, con hasta 360 muestras por sensor; la pantalla solo recibe el historial de los
sensores usados por el perfil abierto, pero un gráfico añadido después puede usar las muestras ya guardadas.

Los gráficos circulares usan el mismo anillo de 270° del panel principal, con la etiqueta del gráfico (su
título o, si falta, el nombre del sensor) y el valor con su unidad dentro del anillo. El título, el número y
la unidad parten de un tamaño proporcional al anillo, con un mínimo legible para el título. Si el número y la
unidad no caben, se reduce el valor lo justo para que quepan completos en una sola línea. No tienen fila de
mínimo y máximo: el mínimo se muestra solo como número y unidad bajo el inicio del arco, y el máximo bajo el
final, sin `mín.` ni `máx.`; ambos textos crecen con el anillo. La falta de historial se indica en la parte
inferior del anillo. Los de barras y líneas conservan la cabecera con título y valor y el pie con `mín.` y
`máx.`; sin historial se muestra `Sin datos en los últimos 60 s`. Los de barras agrupan los últimos 60 s en
15–30 columnas según el ancho disponible, con barras más anchas, pistas de fondo a altura completa y relleno
degradado desde la base; así se leen como columnas y no como una fila de líneas finas.

La primera vez que se abre un perfil, la app convierte su disposición inicial por rejilla en un lienzo libre
que conserva la colocación actual de los gráficos. Desde ese momento cada gráfico tiene posición y tamaño
propios e independientes del resto. Al arrastrar el asa inferior derecha, el tamaño cambia en directo mientras
se mueve el dedo, y al soltar se guarda. El asa superior izquierda mueve el gráfico con el mismo
comportamiento. Los demás gráficos no se reordenan ni cambian de tamaño. El tamaño mínimo es el necesario
para que el título y el valor sigan siendo legibles; el máximo permite ocupar la pantalla. Los gráficos pueden
superponerse y se colocan a mano. Un gráfico nuevo se coloca en un hueco libre con un tamaño inicial; si no hay
hueco para ese tamaño, se añade encima para que se pueda mover.

En la vista a pantalla completa la disposición ocupa toda la pantalla física, sin rejilla ni barras de
desplazamiento; los gráficos pueden llegar hasta los bordes. Las asas de mover y redimensionar quedan
excluidas de los gestos del sistema para poder agarrarlas también junto a los bordes. La pantalla de gestión
no muestra el lienzo: muestra la lista de tarjetas descrita arriba.

## Historial (T11/T22)

El botón `Historial` de la barra superior de la gestión de Monitorización aparece siempre que haya un perfil
seleccionado, aunque esté vacío. Al pulsarlo se abre directamente el panel del informe descrito en la
sección siguiente, sin pantalla intermedia de gráficos ni botón `Informe`. La pantalla de gráficos de T11 ya
no está accesible; su caché Room se conserva en la app, aunque el informe no la usa.

## Informe de historial (T22)

El botón `Historial` de Monitorización abre directamente este panel, sin gráficos ni pasos intermedios. Está
disponible con cualquier perfil seleccionado porque no usa sus gráficos. La pantalla permite elegir a mano
cualquier sensor del catálogo del PC, organizado por hardware y con búsqueda, sin limitarse a los del perfil.
Se pueden seleccionar hasta 32 sensores; la selección se guarda mientras el formulario siga abierto.
En horizontal el formulario se divide en dos columnas: sensores y botón de generar a la izquierda, y periodo
a la derecha, de modo que el botón queda visible sin desplazarse. En vertical las secciones se apilan y la
pantalla se puede desplazar.

El periodo se elige con los presets `1 h`, `6 h`, `24 h` y `7 días`, o con fechas y horas locales
personalizadas. La duración mínima es de un minuto, la máxima de 7 días y el final no puede estar en el
futuro. Al tocar una fecha se abre el selector nativo de Android para fecha y hora; el cambio a una fecha
personalizada quita la marca del preset activo.

La app calcula la resolución del informe con el primer paso de 60, 300, 900, 1800, 3600, 21600 y 86400
segundos que deja como máximo 600 puntos por sensor. Después consulta `GET /api/v1/history` con la ventana
exacta, la resolución elegida y los sensores seleccionados, en lotes de 16. El informe no usa la caché Room:
necesita el PC encendido y responde con error de red si no está disponible. Si algún sensor no tiene datos
en el periodo, aparece como `Sin datos`.

El PDF es un informe A4 sin gráficos, con una tabla de cinco columnas por sensor: mínimo, máximo, media y
hora del pico. La media se calcula ponderada por `sampleCount` y el pico se asigna al primer bloque que
alcanza el máximo. El documento incluye el nombre del PC, el periodo local, la resolución, el número de
página y los valores con las unidades actuales de la app. El nombre del archivo es
`Informe-ControlPC-aaaaMMdd-HHmm.pdf`, con la hora local de generación.

En Android 10 o superior el PDF se publica directamente en `Descargas` con MediaStore. En Android 8 y 9, que
no permiten publicar en Descargas sin permisos adicionales, se guarda en la carpeta externa privada de la
app y el mensaje lo indica. El archivo no se sube a la nube. No hay pantalla de vista previa ni de apertura
del PDF; el resultado se muestra con el nombre del archivo guardado. Los errores de red, permisos,
emparejamiento, validación o guardado se muestran en español y no borran la selección del formulario.

## Permisos

- `INTERNET`: necesario para los sockets locales; la app no hace tráfico fuera de la LAN.
- `CAMERA`: se pide al pulsar `Escanear QR` y solo se usa mientras el escáner está abierto.
- `POST_NOTIFICATIONS`: se pide desde `Ajustes` → `Alertas locales` para poder mostrar avisos en Android 13
  o superior. El modo vigilancia no se activa sin notificaciones.
- `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_SPECIAL_USE`: habilitan el servicio en primer plano del modo
  vigilancia, declarado como `specialUse` y siempre iniciado desde la interfaz visible.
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

Los permisos del token (`monitor`, `files` y `cleanup`) se fijan en el PC al generar el QR. Si una
vinculación no incluye `cleanup`, la app lo indica en la tarjeta y en la pantalla de Limpieza y hay que
volver a emparejar; no se puede ampliar un token existente desde el móvil.

El código de emparejamiento no se guarda ni se registra. Los `toString` de los objetos con códigos o tokens
están redactados.

## Conexión y reconexión

La dirección y el puerto guardados son los del QR. La reconexión usa esa misma dirección; mDNS es informativo
y no sustituye la identidad del certificado. Si cambia la IP del PC, hay que generar y escanear un QR nuevo
en T08. Tampoco se ofrece de momento entrada manual de host y puerto.

El `Hello` debe declarar protocolo `1` y API `v1`; si no, la conexión se detiene como incompatible. Un 401 se
muestra como credencial no reconocida (el dispositivo pudo revocarse), un 403 como falta del permiso monitor y
un fallo de huella como certificado cambiado. La rotación del certificado exige volver a emparejar.

## Alertas locales (T13)

- `Ajustes` muestra una tarjeta `Alertas locales`, independiente de `Conexión y emparejamiento`.
- El modo se activa con el interruptor `Modo vigilancia`. Antes hay que permitir las notificaciones; con el
  permiso concedido, el interruptor inicia el servicio en primer plano.
- El servicio sondea `GET /api/v1/alerts/events` cada 15 segundos y reintenta cada 30 si falla la red. La
  consulta usa el token y el certificado fijado del emparejamiento.
- En la primera activación se guarda el `latestEventId` como punto de partida sin notificar eventos
  anteriores. Después, cada evento `raised` fuera de horas de silencio crea o actualiza la notificación de
  su regla; cada `cleared` la cancela. Los `raised` en silencio no notifican y los `cleared` en silencio
  también cancelan.
- La notificación de vigilancia indica `Vigilando alertas del PC`, `Sin conexión con el PC` o el arranque, y
  ofrece `Detener`. Desactivar el modo o desvincular el móvil detiene el servicio y cancela las
  notificaciones.
- El permiso de notificaciones, el permiso de monitorización, el permiso de red local y la validez del
  emparejamiento se comprueban antes de mantener la vigilancia. Si fallan, se guarda el error, se apaga el
  interruptor y se muestra el motivo en español.
- La app no crea ni edita reglas; las reglas siguen en el `appsettings.json` del PC. Tampoco hay push ni
  pantalla de historial de alertas.
- El contrato completo, los canales, el servicio y los límites están en
  [alertas-android.md](alertas-android.md).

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
temperaturas de CPU y GPU, formato de números, perfiles y su renombrado, gráficos, historial de 60 segundos,
rangos —incluido el rango 0–100 de temperaturas y porcentajes, el margen mínimo de los sensores de tamaño y
los rangos de capacidad de `Unidades`—, disposición, límites de tamaño, título, disposición libre, conversión
de la rejilla a lienzo libre y posiciones de la vista a pantalla completa, y el historial del PC (API HTTP,
ventana alineada, lotes de 16, caché Room, cierre del cliente fuera del hilo principal, modelos, resumen,
selección de sensores, resolución automática y estados del controlador del informe), además de la API de
eventos de alerta, el cursor, la paginación, la política de notificaciones y el formato de números, y el
explorador de archivos Android (API HTTP con `Range` y errores, cola persistente, reanudación, conflictos,
descargas —incluida la descarga simultánea de varios archivos—, navegación, borrado, borrado del historial y
rediseño de Transferencias), el resumen del panel y la limpieza Android (cliente HTTP, validación de
respuestas, selección, ejecución y estados). En el PC de desarrollo pasan 198 pruebas en 40 suites.

En el repositorio hay 82 pruebas instrumentadas (14 suites):

- `AndroidPairingStoreTest` (4 pruebas): guardado, lectura, cifrado en reposo, borrado y detección de
  corrupción con Android Keystore. Usan preferencias y una clave de prueba propias, no tocan el emparejamiento
  real.
- `ControlPcHomeTest` (2): tarjeta de emparejamiento y tarjeta de conexión con recuento de sensores.
- `MainActivityTest` (1): arranque de la actividad y nombre de la app.
- `DashboardScreenTest` (9): tres secciones, apertura de Ajustes, temperaturas en vivo, estado de
  reconexión, resumen vacío, progreso y cola, aviso antes que actividad, última transferencia, apertura de
  la tarjeta de transferencias, tamaño en la tarjeta de limpieza y estado sin permiso de limpieza.
- `CleanupScreenTest` (10): resumen y categorías, selección, confirmación, estados de carga, vacío, permiso,
  red y error, ejecución bloqueante, resultado y confirmación caducada.
- `SettingsScreenTest` (5): PC vinculado, apertura de conexión, ajustes de Android, vuelta atrás y la
  tarjeta de alertas con el interruptor de vigilancia, el permiso de notificaciones y la falta de permiso de
  monitorización.
- `AndroidAlertWatchStoreTest` (1): persistencia del estado de vigilancia, el cursor y el error.
- `AlertNotificationsTest` (2): creación de los canales de alerta y vigilancia, y título y texto de las
  notificaciones para umbrales `Above` y `Below`.
- `MonitoringScreenTest` (21): estado vacío con el botón inferior de añadir, sin botón superior de añadir
  gráfico y con Historial visible, apertura del
  historial desde la barra superior, fila de
  perfil con título, tipo, sensor y valor, mínimo y máximo compactos de un circular, alta de perfil, renombrado
  del perfil seleccionado, búsqueda y alta de gráfico, alta de un gráfico de `Unidades` con rango de
  capacidad, quitar un gráfico desde la lista, configurar un gráfico nuevo al añadirlo, cancelar ese alta,
  cambiar el sensor desde `Parámetros`, cambio de tipo y título desde el menú de parámetros, eliminar un
  gráfico desde el menú de pulsación larga, etiquetas de rango de capacidad con el mínimo en MB, etiquetas
  0–100 °C en un circular, campos de rango automático desactivados, primera pulsación que selecciona un
  perfil y muestra su lista y segunda que abre el visor, edición de disposición desde el menú de pulsación
  larga, redimensionado libre de un gráfico sin tocar al otro, apertura de la vista de solo gráficos y vuelta
  atrás, salida del modo edición con Atrás y confirmación de borrado de perfil.
- `HistoryReportScreenTest` (3): estado inicial y validación, selección de sensores con búsqueda, cambio de
  periodo y generación de la petición, y estados de guardado, generando, sin datos y error.
- `AndroidHistoryReportRendererTest` (1): renderiza un PDF válido con `PdfDocument` y comprueba con
  `PdfRenderer` que se abre y tiene al menos una página.
- `RoomHistoryCacheTest` (2): guardado, reemplazo y borrado de series, y separación por rango con limpieza
  total.
- `TransfersScreenTest` (19): inicio con pestañas, carga, estado vacío, permisos, cola, conflicto, detalle,
  navegador, descarga, borrado y errores, el pop-up de progreso con opción de ocultarlo, varias descargas
  locales, la selección múltiple de archivos, el cambio de pestañas, la confirmación para borrar el historial
  y el borrado de una entrada desde el detalle.
- `AndroidTransferQueueStoreTest` (2): persistencia real de la cola, filtrado por dispositivo y cola
  corrupta.

Las 82 pruebas instrumentadas pasaron en un móvil Android 13 (API 33) por ADB inalámbrico. Para conservar
los datos del emparejamiento, se instala con `install -r` y se lanza la instrumentación directamente:

```powershell
. .\scripts\use-toolchain.ps1
adb install -r .\src\android\app\build\outputs\apk\debug\app-debug.apk
adb install -r .\src\android\app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w -r io.github.antoniorb1913.controlpc.test/androidx.test.runner.AndroidJUnitRunner
```

Para instalar solo la app:

```powershell
adb install -r .\src\android\app\build\outputs\apk\debug\app-debug.apk
```

La validación manual de T08 y T09 se hizo en el móvil anterior. La de T20 se completó en el móvil definitivo
con Android 13: se abrió la app en horizontal, se comprobaron las tres tarjetas, las temperaturas de CPU y
GPU, el botón de Ajustes, `Conexión y emparejamiento`, la vuelta atrás y los estados provisionales de
Transferencia y Limpieza. La transferencia se sustituyó en T15, que el usuario validó manualmente el 21 de
diciembre de 2026. La limpieza de T17 se validó manualmente en ese móvil el 21 de diciembre de 2026.

Los móviles usados hasta ahora tienen Android 15 (API 35) y Android 13 (API 33), así que la tarjeta
`Permiso de red local` de Android 17 no se ha podido probar; esa parte queda pendiente en un dispositivo
Android 17.
