# App Android

Estado: base de T08 validada en un móvil real con Android 15 (API 35). El panel principal de T20 está
implementado y validado manualmente en el móvil definitivo con Android 13 (API 33). La FASE 1 del rediseño visual
del panel de T24 está implementada y validada manualmente el 22 de diciembre de 2026; sustituye la cabecera, el resumen y las
tarjetas de T20 por la composición de referencia, con marca MonitorPro e iconos 3D. La monitorización con
perfiles de T21 está implementada y confirmada manualmente en ese móvil. El historial de T11 quedó
confirmado en ese móvil; desde T22 el botón `Historial` abre directamente el informe de historial,
implementado y confirmado manualmente. Las alertas locales de T13 están implementadas y validadas
manualmente en ese móvil. La recuperación de la vigilancia tras reinicio y la guía de batería de T25 están
implementadas y validadas manualmente el 22 de diciembre de 2026. Las transferencias en segundo plano de
T26 están implementadas y validadas manualmente el 22 de diciembre de 2026. El resumen de salud y frescura
de T27 está implementado y validado manualmente el 22 de diciembre de 2026. La tuerca de Ajustes de T28 está
implementada y validada manualmente el 22 de diciembre de 2026. La accesibilidad y el modo inmersivo de T29
están implementados y validados manualmente el 22 de diciembre de 2026. El redescubrimiento del PC por mDNS de
T30 está implementado y validado manualmente el 22 de diciembre de 2026. La transferencia de perfiles de
monitorización de T31 está implementada y validada manualmente el 22 de diciembre de 2026. La release firmada
con R8 de T32 está implementada y validada manualmente el 22 de diciembre de 2026. El explorador de archivos de T15 está implementado y validado manualmente en ese
móvil; las mejoras de Transferencias de T23 están implementadas y validadas manualmente. La pantalla de
Transferencia muestra un pop-up centrado, con el fondo oscurecido y desenfocado, mientras hay actividad. La
pantalla de Limpieza de T17 está implementada y validada manualmente. Las 96 pruebas instrumentadas pasan en
un móvil Android 13 (API 33). La ruta del permiso de red local de Android 17 queda pendiente de probar en un
dispositivo con esa versión. La FASE 2 de T24, que adapta visualmente los menús y submenús interiores, está
implementada y validada manualmente el 22 de diciembre de 2026; el dibujo de los gráficos no cambia y su
edición permite arrastrarlos desde cualquier punto.
La disposición vertical de T33 está implementada y validada manualmente el 23 de diciembre de 2026.
El modo tablero de T42 está implementado y confirmado por el usuario el 1 de enero de 2027.

La app Android es el cliente Kotlin/Compose que se empareja con el agente de escritorio y recibe su
telemetría por WebSocket. Cuando hay un PC emparejado, el panel principal es la pantalla de inicio; el botón
de Ajustes está en la esquina superior derecha y dentro se conserva la pantalla de conexión de T08. El panel
vigente es el de T24 y muestra la marca MonitorPro en la cabecera. La app se instala y se muestra como
**MonitorPro**; el agente de escritorio y el instalador conservan el nombre Control PC. El panel está pensado
para usarse principalmente en horizontal; en vertical las tarjetas se apilan y se puede desplazar la pantalla.

## Qué incluye

- **Proyecto Android** con `minSdk` 26 (Android 8.0), `targetSdk` 37 y Kotlin/Compose.
- **Descubrimiento mDNS** del servicio `_controlpc._tcp`, con el TXT `v=1` y `api=v1` y la dirección IPv4
  privada del PC. La lista se actualiza al desaparecer el servicio y marca `Tu PC` cuando el prefijo del
  certificado coincide con el emparejamiento guardado. También se usa para actualizar la dirección del
  emparejamiento cuando el PC cambia de IP o vuelve a aparecer, solo después de verificar la huella fijada y el
  token (T30).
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
- **Panel principal T24** con cabecera de marca MonitorPro, indicador de conexión y botón de Ajustes, resumen
  real de CPU, RAM y almacenamiento, y tres tarjetas con iconos 3D: Monitorización, Transferencia y Limpieza.
  Las tarjetas son estáticas y abren las pantallas de T21, T15/T23 y T17. Los iconos son PNG propios con
  fondo transparente; los originales de 1024 × 1024 están en [iconos/](iconos/README.md).
- **Identidad del APK**: etiqueta visible **MonitorPro** e icono adaptativo generado a partir del
  [logo del proyecto](iconos/logo-monitorpro-1254.png), con fondo azul oscuro. El identificador
  `io.github.antoniorb1913.controlpc` se conserva para no perder actualizaciones ni emparejamientos.
- **Interiores T24 (FASE 2)**: las pantallas de Monitorización, Transferencia, Limpieza, Ajustes, Conexión e
  Informe, con sus menús y diálogos, comparten el lenguaje de cristal oscuro del panel. Se adaptan cabeceras,
  paneles, tarjetas, botones, pestañas, campos y controles, manteniendo la estructura y la funcionalidad,
  salvo la nueva distribución interior de Transferencia (siempre con las mismas acciones). El estado vacío de
  Monitorización y la papelera de Limpieza usan nuevas ilustraciones 3D con
  la misma perspectiva e iluminación que los iconos del panel. La distribución interior de Transferencia se
  reorganizó a partir de la revisión de esta fase: cabecera con título fijo y, en horizontal, un menú lateral de
  modos siempre visible que cambia solo el contenido de la derecha. En vertical, T33 sustituye ese menú por una
  barra segmentada superior y el contenido ocupa todo el ancho. El navegador ya no muestra pestañas superiores. La
  visualización de gráficos conserva exactamente su diseño, sus colores, escalas, ejes, leyendas, distribución
  e interacción.
- **Ajustes** en la esquina superior derecha, con acceso a `Conexión y emparejamiento`, `Alertas locales`,
  `Barras del sistema`, `Modo tablero` y los ajustes de Android de la app.
- **Barras del sistema y accesibilidad (T29)**: el modo inmersivo sigue activo por defecto y desde
  `Ajustes` → `Barras del sistema` se puede activar `Mostrar siempre las barras`. Con TalkBack o exploración
  táctil activos, las barras se muestran aunque la opción esté desactivada. El botón de Ajustes amplía su
  área táctil a 48 dp sin cambiar el engranaje visible de 30 dp; los interruptores llevan descripción de
  accesibilidad.
- **Modo tablero (T42)**: `Ajustes` → `Modo tablero` permite mantener la pantalla encendida mientras MonitorPro está
  en primer plano, también sin cargador. El interruptor está desactivado por defecto, se guarda en las
  preferencias de la app y avisa del consumo de batería y del calentamiento. Al salir de la app o apagar la
  pantalla con el botón de encendido, el comportamiento vuelve a ser el normal.
- **Alertas locales T13** con notificaciones de eventos `raised`/`cleared`, respeto de las horas de silencio
  del PC y un `Modo vigilancia` con servicio en primer plano. El detalle está en
  [alertas-android.md](alertas-android.md).
- **Monitorización T21** con perfiles, selector de hardware y sensor, gráficos circulares con el estilo del
  panel, barras y líneas, color con degradado, título personalizado, rangos, unidad automática, historial de
  60 segundos y disposición libre editable y persistente, además de una vista de solo gráficos a pantalla
  completa con la edición dentro.
- **Transferencia de perfiles (T31)**: Monitorización añade el botón `Transferir` para exportar todos los
  perfiles a un JSON versionado o importarlos desde el selector de archivos de Android. La importación valida
  formato, versión y límites, y añade perfiles con identificadores nuevos y nombres únicos sin borrar los
  locales; no incluye credenciales ni datos del PC y no añade permisos.
- **Release firmada (T32)**: build de release con R8, reducción de recursos y firma mediante un keystore local
  fuera del repositorio, referenciado por un `keystore.properties` ignorado por Git. La release no se instala
  encima de la build de depuración porque usa otra firma.
- **Disposición vertical (T33)**: en Transferencia, el menú lateral se sustituye en vertical por una barra
  segmentada con **Inicio**, **Descargar** y **Subir**; las cabeceras apilan título y acciones y las tarjetas
  compactas apilan estado y fecha. En Monitorización vertical, la cabecera queda solo con **Volver** y el título;
  los perfiles se muestran en una tira horizontal con un botón **+** y el menú **Opciones** contiene
  **Historial** y **Transferir**; **Renombrar** y **Eliminar perfil** están debajo de la tira. **Añadir
  gráfico** queda al final de la lista en ambas orientaciones. En vertical se añade más espacio bajo la
  cabecera de Monitorización, Transferencia, Limpieza, Ajustes e Informe, y las tres tarjetas del panel
  principal son más bajas; el modo horizontal no cambia.
- **Historial T11/T22**: el botón `Historial` de Monitorización abre directamente el panel de informes de
  T22, con selección manual de sensores, presets de periodo o fechas personalizadas, resumen estadístico sin
  gráficos y PDF guardado en Descargas. La pantalla de gráficos de T11 ya no está accesible.
- **Transferencias de archivos (T15 y T23)**: tarjeta estática en el panel, pop-up de progreso dentro de
  Transferencia, cabecera con Volver y título, menú lateral de modos en horizontal o barra segmentada superior
  en vertical, navegador compacto, cola de subidas persistente y reanudable, selección múltiple de archivos,
  descargas simultáneas con `Range`, borrado del historial, conflictos y borrado a la papelera de Windows. El
  detalle está en
  [archivos-android.md](archivos-android.md).
- **Limpieza T17**: tarjeta estática en el panel; su pantalla conserva la vista previa por categorías,
  selección, confirmación explícita, ejecución bloqueante, resultado y estados de carga, vacío, error,
  permiso y red. Solo limpia el PC. El detalle está en [limpieza-android.md](limpieza-android.md).
- **Pantalla de conexión** en español, accesible desde `Ajustes` → `Conexión y emparejamiento`, con el
  permiso de red local, el permiso de cámara, el nombre del móvil, el QR, el PC vinculado, los permisos del
  PC, la conexión, el recuento de sensores, el descubrimiento y la desvinculación con confirmación.

T13 añade el único servicio en segundo plano de la app: un servicio en primer plano que solo se ejecuta
mientras el usuario activa el `Modo vigilancia`. No hay push; la app consulta la API local de eventos de
alerta del PC. La app no se conecta a Internet: solo usa la dirección IPv4 privada del QR y mDNS. El tráfico
en claro está desactivado.

## Panel principal (T20, T24 y T27)

T20 sustituyó el dashboard de tarjetas de grupo y disco de T09 y su pantalla `Personalizar` por una pantalla
nueva, sin barra de pestañas. La navegación sigue siendo jerárquica: panel principal → sección o Ajustes →
vuelta atrás. T24 renueva la composición visual del panel con la referencia elegida por el usuario: cabecera
de marca, resumen superior real y tres tarjetas más altas con iconos 3D. No cambia la lógica de navegación ni
las pantallas de destino.

- Por defecto la app usa modo inmersivo: las barras de estado y navegación están ocultas y se muestran
  temporalmente al deslizar desde el borde. `Ajustes` → `Barras del sistema` permite mostrarlas siempre, y con
  TalkBack o exploración táctil activos se muestran aunque la opción esté desactivada. La ventana ocupa toda la
  pantalla, incluido el área del recorte de cámara.
- El fondo del panel combina una base azul casi negra con una gran ola azul iluminada, cintas azul oscuro en
  la zona superior y resplandores azul, violeta y verde. Las tarjetas usan fondos oscuros con brillos en las
  esquinas, ondas de su color con transparencia moderada en la parte inferior, esquinas de 20 dp y un borde fino de cristal translúcido con reflejos
  especulares blancos, tintes del color de cada tarjeta, una segunda línea de refracción y sombra ambiental
  moderada, sin contornos de neón gruesos. El resto de pantallas conserva el fondo de T20 y sus
  paletas propias; el panel usa un fondo específico de T24. Los centros y las zonas de texto de las tarjetas
  son más oscuros y los brillos de color se concentran en las esquinas, para que títulos y subtítulos se lean
  con claridad. Las flechas circulares son algo más grandes, llevan borde de cristal y están separadas del
  borde de la tarjeta. Los iconos de Transferencia y Limpieza están desplazados ligeramente hacia la izquierda
  para dejar más aire respecto a esas flechas. La tarjeta de resumen reutiliza el mismo borde de cristal con
  reflejos azulados y turquesas, pero con una altura más contenida: el anillo de salud, los iconos y los textos
  de las métricas se mantuvieron contenidos. T39 aumentó después ligeramente el bloque de salud y las etiquetas
  de las métricas para mejorar la lectura. Las tres tarjetas inferiores ganan la altura liberada y quedan
  más altas, conservando su margen inferior.
- La cabecera muestra la marca **MonitorPro** con su logotipo de la referencia en PNG transparente
  (`dashboard_logo_monitorpro.png`), el subtítulo `Rendimiento en tus manos`, un
  indicador de conexión abreviado (`En vivo`, `Conectando…`, `Reconectando…`, `Sin datos` o `Sin conexión`) y,
  a la derecha, el botón de Ajustes. No muestra batería ni hora. La pastilla y el botón de Ajustes tienen
  bordes redondeados y acabado de cristal; el botón de Ajustes usa un engranaje blanco de seis dientes (T28) sobre
  el mismo cristal líquido oscuro. Desde T29 su área táctil mide 48 dp, aunque el botón visible sigue midiendo
  30 dp. La fila de la cabecera reserva el recorte horizontal de cámara para que ambos queden fuera
  de él. La app se instala como **MonitorPro** y su icono usa el logo del proyecto.
- Debajo hay una tarjeta de resumen con el estado de salud y tres métricas reales: CPU (métrica `Usage` del
  grupo `cpu`), RAM (`Usage` del grupo `memory`) y almacenamiento (porcentaje usado del volumen `C:`; si no
  existe, el volumen más lleno).
- Los iconos de CPU, RAM y almacenamiento siguen la geometría de la referencia: chip con patillas y núcleo,
  un módulo de memoria con dos ranuras, dos ventanas centrales y patillas, y tres discos verdes apilados, con los colores de acento
  de cada métrica.
- La salud del resumen tiene cinco estados: `Healthy` (`Todo en perfecto estado`), `HighLoad`
  (`Carga elevada`) si alguna de las tres métricas llega al 90 %, `Partial` (`Datos parciales`) si falta
  alguna, `Stale` (`Datos atrasados`) si no llegan muestras nuevas y `NoData` (`Sin datos en vivo`) sin
  conexión.
- T27 añade la frescura: la hora de la última instantánea o delta de telemetría se registra al recibirla y
  cada segundo se recalcula la edad. El resumen muestra `Datos de hace …` o `Última lectura hace …`; hasta
  cinco segundos se considera fresca y por encima de cinco, atrasada. Con la telemetría atrasada, el
  indicador de la cabecera pasa de `En vivo` a `Sin datos`. No cambia el protocolo ni añade permisos.
- Las tarjetas de **Monitorización**, **Transferencia** y **Limpieza** son estáticas y más altas. Cada una
  muestra un icono 3D, título, subtítulo y flecha, y toda su superficie abre la sección correspondiente. No
  muestran temperaturas, estado de transferencias ni tamaño de limpieza en portada; esa información sigue en
  las pantallas de T21, T15/T23 y T17.
- Los iconos son PNG propios con fondo transparente. Los originales de 1024 × 1024 están en
  [docs/iconos/](iconos/README.md) y la app usa versiones recortadas en
  `src/android/app/src/main/res/drawable-nodpi/dashboard_icon_*.png`. No se añadieron dependencias de iconos
  ni imágenes externas. Son renders 3D propios hechos con Three.js, no recortes de la captura de referencia:
  las ilustraciones originales no estaban disponibles, así que se mantienen como recursos independientes
  sustituibles. La versión actual mantiene una plataforma de cristal azul oscuro con reflejos cian en
  Monitorización y una carpeta morada más ancha y cuadrada en Transferencia, con flechas blancas mayores, una
  perspectiva algo más frontal y mayor sensación de profundidad. En Limpieza, la
  brocha se rediseñó con tres grupos de cerdas anchas, mango grueso y una unión más natural, manteniendo los
  tonos azul y cian. Las plataformas de Monitorización y Limpieza conservan su forma, tamaño y posición, y
  tienen un acabado de cristal oscuro con reflejos cian y turquesa. Monitorización y Transferencia están
  espejadas horizontalmente; Limpieza conserva la orientación de su referencia.
- No hay barra inferior de `Última comprobación` ni botón `Actualizar`. T24 retiró también la precarga del
  historial de transferencias y de la vista previa de limpieza desde el panel. La telemetría en vivo sigue
  entrando por WebSocket.
- En horizontal, las tres tarjetas forman una fila y ocupan todo el alto disponible sin desplazamiento; en
  vertical se apilan y la pantalla se puede desplazar. La fila no reserva el recorte lateral de la cámara; la
  cabecera sí lo respeta para no tapar los botones.
- Si falta el permiso de red local, el panel muestra la tarjeta para concederlo o abrir los ajustes en lugar
  del resumen y las tres tarjetas.
- Los errores de la app se muestran con un aviso temporal en la parte inferior.
- En T09 la disposición se guardaba en `SharedPreferences` con preferencias `controlpc_dashboard`. T20 retiró
  ese editor y esa disposición; T21 usa un almacén de perfiles independiente. El almacén antiguo no se usa
  ni se migra.

## FASE 2 de T24: identidad visual de los menús y submenús interiores

La FASE 2 extiende la identidad del panel a todas las pantallas interiores sin convertirlas en copias del
dashboard. Cada apartado conserva su estructura, su organización y sus funciones, con la reorganización
interior de Transferencia solicitada durante la revisión, pero comparte el mismo lenguaje visual:

- Fondo oscuro con degradado y halos de color propios de cada sección.
- Cabeceras con botones de cristal; los botones pequeños usan un óvalo compacto ajustado al texto y quedan
  separados de los títulos y demás textos.
- Tarjetas, paneles, filas y diálogos con acabado de cristal oscuro, borde fino luminoso, reflejos y
  profundidad.
- Campos de texto, pestañas, selecciones, interruptores y casillas con tintes azul y cian en Monitorización,
  Ajustes e Informe, violeta en Transferencia y verde en Limpieza. Los colores semánticos de error, aviso y
  conexión se mantienen.
- Todos los botones de acción, pequeños y grandes, usan el mismo cristal líquido oscuro con borde luminoso y
  texto del color del acento. Los pequeños conservan el óvalo compacto; los grandes mantienen su tamaño. Los
  botones de confirmación, reintento y permisos de los diálogos siguen el mismo estilo.
- Diálogos de cristal para las confirmaciones y avisos, con las mismas acciones y etiquetas.

La renovación es principalmente visual. No se han cambiado cálculos, peticiones, permisos ni el
comportamiento de los controles. La reorganización de la distribución interior de Transferencia es la única
excepción de organización, solicitada durante la revisión. La visualización de gráficos de Monitorización
(barras, líneas, circulares, ejes, leyendas, colores de series, distribución y controles de interacción) se ha
dejado intacta, tal como se pidió.

### Ajustes de la FASE 2 tras la revisión

- Se revisaron todos los botones de acción de la app Android. Se retiró el relleno sólido de los botones que
  aún lo usaban y todos pasaron al mismo cristal líquido oscuro con borde luminoso y texto del color del
  acento: cabeceras, navegador y filas de Transferencia, diálogos, confirmaciones, reintentos y permisos,
  acciones grandes como **Escanear QR** o **Generar PDF** y el botón de Ajustes del panel. Los botones
  pequeños conservan el óvalo compacto y los grandes mantienen su tamaño. El botón **Hecho** que aparece
  dentro del editor de disposición de gráficos no se ha tocado, porque los archivos de visualización de
  gráficos siguen protegidos por la excepción de la FASE 2. Los campos, casillas, interruptores, chips de
  selección y selectores nativos de fecha y hora no se tratan como botones de acción.
- El botón **Añadir gráfico** del estado vacío de Monitorización usa el mismo estilo compacto de cristal que
  el resto de botones pequeños.
- El estado **Sin gráficos** presenta una moneda 3D de cristal azul oscuro con arco de medición cian y turquesa
  y latido blanco, en lugar del indicador plano anterior.
- La papelera del resumen de Limpieza se sustituyó por una papelera 3D verde y turquesa, con tapa, asa,
  ranuras, plataforma y destellos, coherente con los iconos del panel. El detalle del recurso está en
  [iconos/README.md](iconos/README.md).
- Transferencia cambió su distribución interior: la cabecera fija **Volver** y el título; Inicio muestra un
  menú lateral con **Inicio**, **Descargar** y **Subir** y sus descripciones. El menú lateral permanece visible
  en Inicio, en el navegador y en el detalle, y solo cambia el contenido de la derecha; la barra de pestañas
  superior desaparece. En pantallas estrechas el mismo menú se estrecha y oculta las descripciones. Sin permiso
  de archivos o de red local el menú queda deshabilitado. Los tags y el comportamiento de navegación de las
  pruebas se mantienen.

## Transferencias de archivos (T15, T23, T26 y T33)

La tarjeta **Transferencia** ya no muestra `Próximamente`: abre una pantalla con selector de modos **Inicio**,
**Descargar** y **Subir**, además de detalle y navegador de carpetas del PC. Solo hay transferencias entre el
móvil y el PC; no hay móvil a móvil.

- **Inicio** usa una columna de contenido. En horizontal hay un menú lateral con **Inicio**, **Descargar** y
  **Subir** y una descripción de cada modo; en vertical, T33 lo sustituye por una barra segmentada superior de
  ancho completo, sin descripciones y con los tres modos repartidos a partes iguales. En ambas orientaciones el
  selector permanece visible al abrir el navegador o un detalle. La actividad local
  (cola de subida y descargas del móvil) aparece
  antes de **Recientes** cuando existe. Recientes muestra hasta 50 transferencias del PC y se refresca al
  entrar, al terminar una transferencia y con **Actualizar**.
- Desde T24 la tarjeta del panel es estática. El resumen dinámico de avisos, transferencia activa, última
  transferencia y estados de la tarjeta se retiró del panel, junto con la precarga del historial al mostrarlo.
  La cola, el estado, el detalle y el pop-up de progreso se mantienen en la pantalla de Transferencia.
- Mientras hay una subida o una descarga activa, la pantalla de Transferencia muestra un pop-up modal centrado
  con el fondo oscurecido y desenfocado. Se cierra con **Ocultar** o con Atrás sin cancelar la transferencia,
  pero junto a **Ocultar** ofrece **Cancelar** para cancelar la transferencia activa. Mientras está visible
  bloquea la pantalla y desaparece cuando no hay tareas activas. El cuadro incluye el tamaño transferido. Si
  coinciden subida y descarga, muestra la subida; si hay varias descargas, el inicio muestra todas. El
  desenfoque se aplica desde Android 12; en versiones anteriores el fondo queda oscurecido.
- Desde T26, mientras hay una transferencia activa, un servicio en primer plano `dataSync` mantiene vivo el
  proceso con una notificación de progreso y cancelación. El motor y la cola siguen en la actividad; si la app
  se cierra por completo, las descargas activas se pierden y las subidas pendientes se conservan en la cola.
- La cabecera superior combina **Volver** y el título de la pantalla. El menú lateral de modos sigue visible a
  la izquierda en horizontal y solo cambia el contenido de la derecha; en vertical, la barra de modos está
  arriba y el contenido debajo, a ancho completo. **Descargar** y **Subir** comparten un
  navegador de filas compactas: ruta, **Actualizar** y la acción del modo en una sola fila; **Abrir** entra en
  una carpeta y **Borrar** pide confirmación antes de enviar a la papelera de Windows. En modo descarga,
  **Seleccionar** permite marcar varios archivos y **Descargar N archivos** los inicia a la vez. En modo
  subida, **Elegir archivos** adjunta la selección a la carpeta actual sin perder la ruta y **Subir aquí** la
  encola.
- En Recientes, **Borrar historial** pide confirmación y elimina las transferencias terminadas de este móvil;
  en el detalle de una entrada terminada aparece **Borrar del historial**. No se borran archivos, no se tocan
  las transferencias en curso y no se afecta al historial del otro móvil.
- En vertical, la cabecera de **Recientes** apila el título y sus acciones, las tarjetas compactas apilan
  estado y fecha, y las cabeceras del navegador apilan la ruta y las acciones para no cortar el texto. El resto
  de acciones no cambia.
- La subida usa el selector múltiple de documentos, guarda el permiso de cada URI y mantiene una cola
  persistente por emparejamiento con estados `Queued`, `Hashing`, `Uploading`, `Conflict`, `Paused` y
  `Failed`. Calcula el SHA-256 en streaming, envía bloques con `Content-Range`, reanuda con la sesión del
  PC y ofrece **Sobrescribir** y **Cancelar** ante un conflicto. Al reiniciar la app se recuperan las tareas
  pendientes.
- Cada descarga escribe un temporal en la caché y usa `Range` si falla la red. Se pueden descargar varios
  archivos a la vez; cada uno tiene su tarjeta y se puede reintentar o cancelar por separado. Al terminar se
  guarda en Descargas en Android 10 o superior (`MediaStore`) o en la carpeta privada de la app en versiones
  anteriores. Las tareas de descarga viven en memoria y no se conservan al cerrar la app.
- La app muestra estados de carga, vacío, error y reintento, y explica si faltan el permiso `files` o el
  permiso de red local. El detalle completo está en [archivos-android.md](archivos-android.md).

## Limpieza (T17)

Limpieza ya no es provisional. Desde T24 la tarjeta del panel es estática y ya no muestra el tamaño que se
puede liberar. La pantalla conserva los estados `Todo limpio`, `Sin permiso`, `Sin conexión`,
`Calculando…` y `No se pudo consultar`. Al abrirla se pide una vista previa nueva al PC para obtener un token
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

## Monitorización (T21 y T33)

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

La pantalla de gestión muestra el perfil seleccionado con una lista vertical de tarjetas rectangulares, una por
gráfico, con su título, el tipo de gráfico, el sensor cuando el título es personalizado y el valor actual; no
muestra la gráfica completa y las tarjetas no usan el
fondo negro de la vista a pantalla completa. Si se toca un perfil distinto, primero se selecciona y muestra su
lista; para abrir la vista a pantalla completa hay que tocar de nuevo el perfil ya seleccionado. Si el perfil
ya estaba seleccionado, su lista se muestra directamente y un toque abre el visor. La pantalla de gestión no
permite configurar los gráficos: crea, renombra y elimina perfiles, permite añadir y quitar gráficos y muestra
la lista. Cada fila de gráfico tiene un botón `Quitar` que lo elimina del perfil, igual que `Eliminar gráfico`
del menú de pulsación larga.

En horizontal los perfiles están en una barra lateral y cada uno se renombra o elimina desde su cabecera con
`Renombrar` y `Eliminar perfil`. En vertical pasan a una tira horizontal debajo de la cabecera, con el botón
**+** de **Nuevo perfil** al final y el menú `Opciones` a la derecha del título `Perfiles`; no se muestra la
cabecera del perfil, y `Renombrar` y `Eliminar perfil` están debajo de la tira. La cabecera de Monitorización
muestra solo `Volver` y el título en vertical; en horizontal añade `Historial` a la derecha. En vertical,
`Opciones` contiene `Historial` y `Transferir`. Cuando el perfil no tiene gráficos, solo se muestra el botón
`Añadir gráfico` del estado vacío, en el centro; en cuanto el perfil tiene al menos un gráfico, el botón de
añadir se muestra al final de la lista, debajo del último gráfico, con borde fino y sin relleno. Esto se aplica
en ambas orientaciones. `Añadir gráfico` abre un selector agrupado por hardware con búsqueda por nombre de
sensor o de hardware.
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
propios e independientes del resto. El gráfico se puede mover arrastrando desde cualquier punto de su
superficie; el asa superior izquierda se conserva como indicador visual. Al arrastrar el asa inferior derecha,
el tamaño cambia en directo mientras
se mueve el dedo, y al soltar se guarda. Los demás gráficos no se reordenan ni cambian de tamaño. El tamaño mínimo es el necesario
para que el título y el valor sigan siendo legibles; el máximo permite ocupar la pantalla. Los gráficos pueden
superponerse y se colocan a mano. Un gráfico nuevo se coloca en un hueco libre con un tamaño inicial; si no hay
hueco para ese tamaño, se añade encima para que se pueda mover.

En la vista a pantalla completa la disposición ocupa toda la pantalla física, sin rejilla ni barras de
desplazamiento; los gráficos pueden llegar hasta los bordes. Las asas de mover y redimensionar quedan
excluidas de los gestos del sistema para poder agarrarlas también junto a los bordes. La pantalla de gestión
no muestra el lienzo: muestra la lista de tarjetas descrita arriba.

### Precisión de los valores (T41)

El PC no redondea las lecturas al transmitirlas. La app adapta el número de decimales a la unidad solo al
mostrarlo y no rellena ceros: un valor que llega como 50 se ve como `50`, y uno que llega como 61,8125 se ve
como `61,8 °C`. Las temperaturas y los porcentajes usan hasta un decimal; la tensión, la corriente, la
potencia y la energía, hasta tres; los tamaños en GB y MB, hasta dos; el resto, hasta uno. El valor recibido se
conserva para el trazado y el historial; el redondeo solo afecta al texto que se muestra.

Algunos sensores de LibreHardwareMonitor ya llegan como enteros, por ejemplo `GPU Core` de temperatura en la
RTX 4080 SUPER (50 °C), mientras que `GPU Hot Spot` sí trae decimales. HWiNFO puede leer otro sensor o usar otra
fuente, así que una diferencia de precisión no implica que MonitorPro esté redondeando mal; no se inventan
decimales. El resumen compacto del panel mantiene los porcentajes enteros por diseño.

## Transferencia de perfiles (T31 y T33)

En la gestión de Monitorización, en horizontal el botón `Transferir` está en la barra lateral y en vertical
dentro del menú `Opciones`; en ambos casos abre un diálogo con `Exportar perfiles` e `Importar perfiles`. Tocar
fuera del diálogo o usar Atrás lo cierra. La exportación guarda todos los perfiles en un archivo JSON elegido
con el selector del sistema;
la app propone `monitorpro-perfiles.json`. El archivo incluye el identificador y la versión del formato y las
definiciones de los perfiles y sus gráficos: nombres, sensores, tipos, colores, rangos, títulos y disposición.
No incluye credenciales, la dirección del PC ni lecturas.

La importación lee el archivo con el selector del sistema y admite hasta 1 MiB. Comprueba el formato
`monitorpro.monitoring.profiles`, la versión 1 y las mismas reglas de perfiles y gráficos de T21; si algo no
cuadra, no aplica ningún cambio y muestra un aviso en español. Los perfiles importados se añaden a los
actuales: reciben identificadores nuevos y, si su nombre coincide con uno local, se renombran con un sufijo
numérico como `General (2)`. El perfil seleccionado no cambia. Si la suma supera el máximo de 16 perfiles, se
rechaza la importación completa. La app no añade permisos de almacenamiento: la lectura y la escritura usan el
selector de documentos de Android.

## Historial (T11/T22)

En horizontal, el botón `Historial` de la barra superior de la gestión de Monitorización aparece siempre que
haya un perfil seleccionado, aunque esté vacío; en vertical está dentro del menú `Opciones`. Al pulsarlo se abre
directamente el panel del informe descrito en la sección siguiente, sin pantalla intermedia de gráficos ni
botón `Informe`. La pantalla de gráficos de T11 ya no está accesible; su caché Room se conserva en la app,
aunque el informe no la usa.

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
- `FOREGROUND_SERVICE_DATA_SYNC`: habilita el servicio en primer plano de las transferencias activas de T26,
  declarado como `dataSync`.
- `RECEIVE_BOOT_COMPLETED`: permite relanzar el Modo vigilancia tras reiniciar el móvil o actualizar la app
  si el usuario lo había activado. El receptor está exportado para recibir broadcasts del sistema; solo actúa
  si la vigilancia estaba activada.
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`: muestra el diálogo de exención de batería solo cuando el usuario
  pulsa `Permitir en segundo plano`; no se pide al instalar ni al activar el modo.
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

La dirección y el puerto guardados son los del QR. Desde T30, si el PC cambia de IP o vuelve a aparecer, la app
lo localiza por mDNS y actualiza la dirección guardada solo si la conexión TLS con la huella fijada llega a
`GET /api/v1/me` y el PC acepta el token. El descubrimiento se refresca al volver a primer plano y cuando la
telemetría encadena su primer reintento de reconexión. mDNS no sustituye la identidad del certificado. Si el
certificado o el token no son válidos, la dirección no se modifica. Tampoco se ofrece entrada manual de host y
puerto.

El `Hello` debe declarar protocolo `1` y API `v1`; si no, la conexión se detiene como incompatible. Un 401 se
muestra como credencial no reconocida (el dispositivo pudo revocarse), un 403 como falta del permiso monitor y
un fallo de huella como certificado cambiado. La rotación del certificado exige volver a emparejar.

## Alertas locales (T13 y T25)

- `Ajustes` muestra una tarjeta `Alertas locales`, independiente de `Conexión y emparejamiento`.
- El modo se activa con el interruptor `Modo vigilancia`. Antes hay que permitir las notificaciones; con el
  permiso concedido, el interruptor inicia el servicio en primer plano.
- En T25, si el usuario dejó la vigilancia activada, un receptor de arranque la relanza tras reiniciar el
  móvil o actualizar la app. La tarjeta muestra una guía de ejecución en segundo plano y un botón para pedir
  la exención de batería al sistema; también recuerda activar el autoarranque del fabricante.
- El servicio sondea `GET /api/v1/alerts/events` cada 15 segundos y reintenta cada 30 si falla la red. La
  consulta usa el token y el certificado fijado del emparejamiento.
- El servicio carga la dirección del emparejamiento al iniciar su bucle y no hace su propio descubrimiento
  mDNS. Si T30 actualiza la dirección mientras la app está en ejecución, el servicio que ya estuviera corriendo
  no la recarga: hay que reiniciar la vigilancia para que use la nueva dirección.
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

## Release firmada (T32)

El build de release activa R8 (`isMinifyEnabled = true`) y la reducción de recursos
(`isShrinkResources = true`). La firma se configura con un archivo `keystore.properties` local en
`src/android`, ignorado por Git; el keystore se guarda fuera del repositorio. El archivo debe definir:

```properties
storeFile=/ruta/fuera/del/repositorio/monitorpro-release.jks
storePassword=...
keyAlias=monitorpro-release
keyPassword=...
```

Si el archivo no existe, `assembleRelease` genera un APK sin firmar; la CI no tiene la clave y no firma
releases. El keystore y las contraseñas no se versionan y deben guardarse en una copia segura: sin ellos no se
puede actualizar una instalación con esa firma sin desinstalarla.

El APK se genera con:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:assembleRelease
Pop-Location
```

Queda en `src/android/app/build/outputs/apk/release/MonitorPC.apk` y se firma con APK Signature Scheme v2
(RSA 4096), compatible con `minSdk` 26. R8 necesita la regla de `proguard-rules.pro` que conserva los campos de
los mensajes `protobuf-javalite`: la librería localiza por reflexión los campos oneof como `payload_`. Las
reglas de Kotlin Serialization, Room, CameraX y el resto de dependencias las aportan sus propios artefactos.
Desde T43 el archivo se llama `MonitorPC.apk`; la etiqueta visible de la app sigue siendo MonitorPro.

La release usa una firma distinta de la build de depuración, así que Android no permite instalarla encima de
la app de desarrollo. Para pasar a la release hay que exportar antes los perfiles con T31, desinstalar la app,
instalar el APK de release, volver a emparejar por QR e importar los perfiles.

## Pruebas

Con la toolchain cargada:

```powershell
Push-Location .\src\android
.\gradlew.bat --no-daemon :app:ktlintCheck :app:detekt :app:lintDebug `
    :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
Pop-Location
```

La release se comprueba además con `:app:lintRelease` y `:app:assembleRelease`; estos comandos requieren el
keystore local descrito arriba.

Las pruebas JVM cubren el parseo del QR, nombres de dispositivo, validación de red, huella SHA-256, TLS
fijado, API de emparejamiento, registro y rotación del QR, reconexión del WebSocket, cabecera
`Authorization`, redacción de secretos, acumulación de catálogo, lecturas y volúmenes, selección de las
temperaturas de CPU y GPU, formato y precisión de números, perfiles y su renombrado, gráficos, historial de 60 segundos,
rangos —incluido el rango 0–100 de temperaturas y porcentajes, el margen mínimo de los sensores de tamaño y
los rangos de capacidad de `Unidades`—, disposición, límites de tamaño, título, disposición libre, conversión
de la rejilla a lienzo libre y posiciones de la vista a pantalla completa, y el historial del PC (API HTTP,
ventana alineada, lotes de 16, caché Room, cierre del cliente fuera del hilo principal, modelos, resumen,
selección de sensores, resolución automática y estados del controlador del informe), además de la API de
eventos de alerta, el cursor, la paginación, la política de notificaciones, el formato de números, el
notificador de transferencias en segundo plano y la
política de reinicio de la vigilancia tras arranque o actualización, y el
explorador de archivos Android (API HTTP con `Range` y errores, cola persistente, reanudación, conflictos,
descargas —incluida la descarga simultánea de varios archivos—, navegación, borrado, borrado del historial y
  rediseño de Transferencias), el resumen real de CPU, RAM y almacenamiento, la salud del panel de T24 y la
  frescura de T27, la limpieza Android (cliente HTTP, validación de respuestas, selección, ejecución y
  estados), la política de visibilidad de las barras del sistema, la selección de candidatos de
  redescubrimiento mDNS, la verificación de la dirección candidata y la transferencia de perfiles de
  monitorización (códec, validación, fusión de nombres y límite de 16). En el PC de desarrollo pasan 236
  pruebas JVM en 48 suites.

En el repositorio hay 96 pruebas instrumentadas (17 suites):

- `AndroidPairingStoreTest` (4 pruebas): guardado, lectura, cifrado en reposo, borrado y detección de
  corrupción con Android Keystore. Usan preferencias y una clave de prueba propias, no tocan el emparejamiento
  real.
- `ControlPcHomeTest` (2): tarjeta de emparejamiento y tarjeta de conexión con recuento de sensores.
- `MainActivityTest` (1): arranque de la actividad y nombre visible de la app, aceptando la marca MonitorPro
  de la cabecera o el nombre MonitorPro de la pantalla de emparejamiento.
- `DashboardScreenTest` (9): cabecera y secciones, resumen real, apertura de Ajustes y de las tres tarjetas,
  estado de carga alta, datos parciales, datos atrasados con su línea de frescura, reconexión y ausencia de
  la barra `Actualizar`, y área táctil de 48 dp del botón de Ajustes.
- `CleanupScreenTest` (10): resumen y categorías, selección, confirmación, estados de carga, vacío, permiso,
  red y error, ejecución bloqueante, resultado y confirmación caducada.
- `SettingsScreenTest` (8): PC vinculado, apertura de conexión, ajustes de Android, vuelta atrás, la
  tarjeta de alertas con el interruptor de vigilancia, el permiso de notificaciones, la falta de permiso de
  monitorización, la guía de batería con y sin exención concedida, el interruptor de barras del sistema y el
  de modo tablero.
- `DisplaySettingsStoreTest` (1): persistencia de las preferencias de mostrar siempre las barras y del modo
  tablero.
- `AndroidAlertWatchStoreTest` (1): persistencia del estado de vigilancia, el cursor y el error.
- `AlertNotificationsTest` (2): creación de los canales de alerta y vigilancia, y título y texto de las
  notificaciones para umbrales `Above` y `Below`.
- `MonitoringScreenTest` (24): estado vacío con el botón inferior de añadir y sin botón superior de añadir
  gráfico; las acciones de historial y transferencia se abren desde la barra lateral o superior en horizontal y
  desde el menú Opciones en vertical; fila de
  perfil con título, tipo, sensor y valor, mínimo y máximo compactos de un circular, alta de perfil, renombrado
  del perfil seleccionado, búsqueda y alta de gráfico, alta de un gráfico de `Unidades` con rango de
  capacidad, quitar un gráfico desde la lista, configurar un gráfico nuevo al añadirlo, cancelar ese alta,
  cambiar el sensor desde `Parámetros`, cambio de tipo y título desde el menú de parámetros, eliminar un
  gráfico desde el menú de pulsación larga, etiquetas de rango de capacidad con el mínimo en MB, etiquetas
  0–100 °C en un circular, campos de rango automático desactivados, primera pulsación que selecciona un
  perfil y muestra su lista y segunda que abre el visor, edición de disposición desde el menú de pulsación
  larga, redimensionado libre de un gráfico sin tocar al otro, movimiento libre desde cualquier punto del
  gráfico, apertura de la vista de solo gráficos y vuelta
  atrás, salida del modo edición con Atrás, confirmación de borrado de perfil y el diálogo de transferencia con
  sus acciones de exportar e importar.
- `MonitoringColorPickerDialogTest` (1): los deslizadores de tono, saturación y brillo
  reflejan su valor al cambiarlo.
- `HistoryReportScreenTest` (3): estado inicial y validación, selección de sensores con búsqueda, cambio de
  periodo y generación de la petición, y estados de guardado, generando, sin datos y error.
- `AndroidHistoryReportRendererTest` (1): renderiza un PDF válido con `PdfDocument` y comprueba con
  `PdfRenderer` que se abre y tiene al menos una página.
- `RoomHistoryCacheTest` (2): guardado, reemplazo y borrado de series, y separación por rango con limpieza
  total.
- `TransfersScreenTest` (21): inicio con el selector de modos —lateral en horizontal y superior en vertical—,
  carga, estado vacío, permisos, cola, conflicto,
  detalle, navegador, descarga, borrado y errores, el pop-up de progreso con opción de ocultarlo o cancelar una
  subida o descarga activa, la etiqueta **Cancelar** en las tarjetas locales, varias
  descargas locales, la selección múltiple de archivos, el cambio de modos y el menú visible en navegador y
  detalle, la confirmación para borrar el historial
  y el borrado de una entrada desde el detalle.
- `AndroidTransferQueueStoreTest` (2): persistencia real de la cola, filtrado por dispositivo y cola
  corrupta.
- `TransferNotificationsTest` (4): canal de transferencias, notificación de subida con progreso y cola,
  descarga con progreso indeterminado y estado de cancelación.

Las 96 pruebas instrumentadas pasaron en un móvil Android 13 (API 33) por ADB inalámbrico. Para conservar
los datos del emparejamiento, se instala con `install -r` y se lanza la instrumentación directamente. No se
usa `connectedDebugAndroidTest` de Gradle si hay datos que conservar: al terminar desinstala la app y borra
sus preferencias locales, incluido el emparejamiento.

T26 cubre con pruebas automáticas el mapeo de la transferencia activa, el ciclo de arranque y parada del
notificador y la construcción de las notificaciones. La transferencia real en segundo plano y la cancelación
desde la notificación se comprobaron a mano en el móvil el 22 de diciembre de 2026.

T27 cubre con pruebas JVM el cálculo del umbral de frescura y el estado `Stale`, y con `DashboardScreenTest`
la línea de frescura y el paso a datos atrasados. La validación manual en el móvil se completó el 22 de
diciembre de 2026: se comprobó que el panel muestra `Datos de hace 1 s` con telemetría en vivo.

T29 cubre con pruebas JVM la visibilidad de las barras del sistema; `DisplaySettingsStoreTest` comprueba la
persistencia de la preferencia, y `DashboardScreenTest` y `SettingsScreenTest` el área táctil del botón de
Ajustes y el interruptor de barras. La validación manual en el móvil se completó el 22 de diciembre de 2026: el
usuario confirmó que el interruptor activa y desactiva las barras del sistema. TalkBack y la exploración táctil
no se activaron en el móvil; esa condición se cubre con `SystemBarsPolicyTest` y los listeners de
`AccessibilityManager`.

T30 cubre con pruebas JVM la selección de candidatos de redescubrimiento (`PairingRediscoveryTest`) y la
verificación de un endpoint candidato con el certificado fijado y el token (`HttpPairingEndpointVerifierTest`).
La comprobación manual se hizo en Android 13 (API 33) con el APK final: se guardó temporalmente una IP
incorrecta en el emparejamiento y la app recuperó la real por mDNS, verificó el certificado y el token y volvió a
`En vivo` sin pedir QR. El usuario confirmó la tarea el 2026-12-22.

T31 cubre con pruebas JVM el códec, la validación del archivo, la fusión con identificadores y nombres nuevos
y el límite de 16 (`MonitoringProfileTransferTest`), además del guardado a través del controlador
(`MonitoringControllerTest`). `MonitoringScreenTest` añade dos pruebas del diálogo y sus acciones. La
comprobación manual en Android 13 (API 33) se hizo con el selector del sistema: se exportó el perfil local a
Descargas, se importó el mismo archivo y la app mostró `General (2)` y `Perfiles importados: 1.`. Después se
restauraron los perfiles originales del móvil. El usuario confirmó la tarea el 2026-12-22.

T32 no añade pruebas unitarias porque no cambia el código de la app. Se ejecutaron `:app:ktlintCheck`,
`:app:detekt`, `:app:lintDebug`, `:app:lintRelease`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
`:app:assembleDebugAndroidTest` y `:app:assembleRelease`; pasan las 233 pruebas JVM en 47 suites. La release
minificada se probó en Android 13 (API 33) con una copia temporal firmada con la clave de depuración para no
perder el emparejamiento: arrancó, conectó con el PC, cargó el perfil y su gráfico, exportó e importó perfiles y
cargó las raíces de Transferencia y la vista previa de Limpieza. El APK final firmado con la clave de release se
verificó con `apksigner` (esquema v2, RSA 4096); instalarlo en el móvil requiere la migración descrita arriba.
El usuario confirmó la tarea el 2026-12-22.

T33 no añade pruebas nuevas: adapta `MonitoringScreenTest` para abrir `Historial` y `Transferir` desde la
barra lateral o superior en horizontal y desde el menú `Opciones` en vertical. El 23 de diciembre de 2026 se
ejecutaron las 45 pruebas de `MonitoringScreenTest` y `TransfersScreenTest` en Android 13 (API 33) en vertical
y horizontal, y pasan en ambas orientaciones. La suite completa de 95 pruebas instrumentadas pasa en vertical.
Se ejecutaron además `ktlintCheck`, `detekt`, `lintDebug`, `lintRelease`, `testDebugUnitTest` (233 pruebas JVM
en 47 suites), `assembleDebug`, `assembleDebugAndroidTest` y `assembleRelease`.
El usuario confirmó la tarea el 2026-12-23.

T36 corrige los deslizadores de tono, saturación y brillo del selector de color: el callback de cada
`Slider` actualiza ahora su `SliderState`, que es lo que mueve la barra, además de las variables de color
que ya refrescaban la vista previa y el porcentaje. Añade `MonitoringColorPickerDialogTest` (1 prueba
instrumentada) para comprobar que las tres barras actualizan su estado. El 23 de diciembre de 2026 se
ejecutó en un móvil CPH2197 con Android 13 (API 33): pasan las 96 pruebas instrumentadas. El usuario
confirmó que las tres barras se mueven correctamente.

T39 aumenta la legibilidad del resumen del panel. En horizontal, el título pasa de 15 a 17 sp, el subtítulo de
8 a 10 sp y la frescura de 8 a 9 sp; en vertical, de 19/12/11 a 20/13/12 sp. Las etiquetas
CPU/RAM/Almacenamiento pasan de 9 a 10 sp. En vertical, las métricas reparten el ancho de forma desigual
(CPU y RAM 0,9; Almacenamiento 1,2) para que «Almacenamiento» se lea completo. No cambia la disposición,
los colores, las cadenas ni la lógica. No añade pruebas unitarias; `ktlintCheck`, `detekt`, `lintDebug`,
`testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest` pasan. La comprobación visual se realizó en el
CPH2197 (Android 13) en vertical y horizontal el 23 de diciembre de 2026; el usuario confirmó la tarea.

T42 añade `Modo tablero` en Ajustes: un interruptor desactivado por defecto que mantiene la pantalla
encendida mientras MonitorPro está en primer plano, también sin cargador. `DisplaySettingsStoreTest` (1) y
`SettingsScreenTest` (8) se ampliaron sin añadir pruebas nuevas; el 1 de enero de 2027 pasaron en el CPH2197
con Android 13, junto con `ktlintCheck`, `detekt`, `lintDebug`, `testDebugUnitTest`, `assembleDebug` y
`assembleDebugAndroidTest`. En la prueba manual, con el modo activado y el móvil sin cargador, se bajó
temporalmente el tiempo de apagado de pantalla a 15 segundos; MonitorPro siguió con la pantalla encendida
tras 25 segundos sin tocarla. Después se restauró el tiempo a 30 minutos. El usuario confirmó la tarea el 2027-01-01.

T43 no añade pruebas: cambia solo el nombre del archivo de release. El 1 de enero de 2027 se ejecutaron
`ktlintCheck`, `detekt`, `lintDebug`, `lintRelease`, `testDebugUnitTest`, `assembleDebug`,
`assembleDebugAndroidTest` y `assembleRelease`; el resultado es
`src/android/app/build/outputs/apk/release/MonitorPC.apk`. `apksigner verify` lo da por válido con APK
Signature Scheme v2 y RSA 4096; el paquete y la etiqueta `MonitorPro` no cambian. El APK de depuración sigue
en `src/android/app/build/outputs/apk/debug/app-debug.apk`.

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
La recuperación de la vigilancia tras reinicio y la guía de batería de T25 se validaron manualmente el 22 de
diciembre de 2026: tras reiniciar y desbloquear el móvil, sin abrir MonitorPro, volvieron el servicio y la
notificación de vigilancia; la exención de batería ya estaba concedida.

Los móviles usados hasta ahora tienen Android 15 (API 35) y Android 13 (API 33), así que la tarjeta
`Permiso de red local` de Android 17 no se ha podido probar; esa parte queda pendiente en un dispositivo
Android 17.
