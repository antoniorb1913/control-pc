# Tareas

Listado ordenado de tareas del MVP. El flujo y los estados están definidos en `AGENTS.md`, apartado 6. La rama se asigna al crear la tarea y no se cambia.

| ID | Nombre corto | Descripción | Estado | Rama |
|---|---|---|---|---|
| T01 | Fundaciones y documentación base | README, tareas, historial, ADR iniciales, requisitos de entorno, estructura y configuración base de calidad. | `✅ confirmada` | `chore/T01-fundaciones` |
| T02 | Entorno, esqueleto y CI base | Instalar y fijar .NET SDK, JDK y Android SDK; crear solución .NET y proyecto Android; configurar dotnet format, ktlint, detekt, Android Lint, pruebas base y CI. | `✅ confirmada` | `chore/T02-entorno-y-esqueleto` |
| T03 | Validación de sensores | Prototipo con LHM y PawnIO; inventario de sensores del PC real y documentar cobertura, estados y limitaciones. | `✅ confirmada` | `feat/T03-validacion-sensores` |
| T04 | Servicio de sensores e IPC | Windows Service, catálogo con IDs estables, lectura a 1 Hz, estados, named pipe con ACL y pruebas con fuente simulada. | `✅ confirmada` | `feat/T04-servicio-sensores` |
| T05 | API segura y emparejamiento | TLS local, API base, QR temporal, tokens por dispositivo con permisos y revocación, límite de intentos, mDNS, firewall/red privada y SQLite base de emparejamientos y auditoría. | `✅ confirmada` | `feat/T05-api-segura` |
| T06 | App de escritorio WPF | Bandeja del sistema, estado del servicio, pantalla de emparejamiento con QR, dispositivos emparejados, revocación y configuración de red. | `✅ confirmada` | `feat/T06-app-escritorio` |
| T07 | Telemetría en el PC | Contrato Protobuf y WebSocket de telemetría: snapshot, deltas, suscripciones, estados, reconexión y volúmenes lógicos C:/D: con la temperatura del NVMe asociado. | `✅ confirmada` | `feat/T07-telemetria-pc` |
| T08 | Android base y emparejamiento | Proyecto Android, descubrimiento, escáner QR, fijado de certificado, credencial en Keystore, conexión TLS y reconexión. | `✅ confirmada` | `feat/T08-android-base` |
| T09 | Dashboard Android en vivo | Indicadores circulares personalizables por grupos, tarjetas de disco por unidad, estados offline/error, tema oscuro y personalización persistente (añadir, quitar, reordenar y redimensionar tarjetas). | `✅ confirmada` | `feat/T09-dashboard-android` |
| T10 | Historial en el PC | Esquema SQLite, retención, agregados min/max/media, consultas reducidas y API de historial. | `✅ confirmada` | `feat/T10-historial-pc` |
| T11 | Historial en Android | Pantalla de historial por rangos, gráficas, caché Room y estados de carga y error. | `✅ confirmada` | `feat/T11-historial-android` |
| T12 | Motor de alertas en el PC | Reglas por umbral, duración, histéresis, cooldown, horas de silencio y eventos de alerta. | `✅ confirmada` | `feat/T12-alertas-pc` |
| T13 | Alertas locales en Android | Notificaciones locales y modo vigilancia con servicio en primer plano; sin push externo. | `✅ confirmada` | `feat/T13-alertas-android` |
| T14 | API de archivos en el PC | Raíces autorizadas configurables, listado, metadatos, descarga con Range, subida reanudable con SHA-256, borrado a papelera, historial de transferencias por dispositivo y auditoría. | `✅ confirmada` | `feat/T14-archivos-pc` |
| T15 | Explorador de archivos Android | Nuevo diseño de transferencias del panel: recientes, detalle, nueva transferencia entre cada móvil y el PC (sin móvil a móvil), selección y descarga simultánea de varios archivos, subida con cola y reanudación, conflictos, progreso y borrado a papelera. | `✅ confirmada` | `feat/T15-archivos-android` |
| T16 | Motor de limpieza en el PC | Módulos seguros para vaciar la papelera de reciclaje y borrar Descargas y temporales del usuario y de Windows; vista previa, confirmación, omisión de bloqueados y auditoría; los temporales de Windows usan un ayudante elevado acotado. | `✅ confirmada` | `feat/T16-limpieza-pc` |
| T17 | Limpieza en Android | Nuevo diseño de limpieza: tarjeta con tamaño, desglose por categorías, selección, ejecución y estados vacíos; solo PC. | `✅ confirmada` | `feat/T17-limpieza-android` |
| T18 | Instalador Windows | Instalador del servicio y del agente, regla de firewall, arranque con sesión y desinstalación limpia; decisión Inno Setup/WiX en ADR. | `✅ confirmada` | `chore/T18-instalador-windows` |
| T19 | Endurecimiento y release interna | Revisión de seguridad y rendimiento, completar documentación técnica, pruebas finales y release interna. | `✅ confirmada` | `chore/T19-endurecimiento-release` |
| T20 | Rediseño del panel y navegación Android | Nuevo panel principal en horizontal con tres tarjetas (Monitorización, Transferencia de archivos y Limpieza), Ajustes en la esquina superior derecha, estados de conexión, modo inmersivo y retirada del dashboard T09. | `✅ confirmada` | `feat/T20-rediseno-panel-android` |
| T21 | Monitorización con perfiles y gráficos Android | Perfiles en barra lateral con lista de sus gráficos en la gestión, alta, baja y renombrado de perfiles, quitar gráficos desde la lista, selector de hardware y sensor con grupo de Unidades, gráficos circulares, barras y líneas, cambio de sensor, color con degradado, título personalizado, fondo negro de gráficos, vista de solo gráficos a pantalla completa con edición de parámetros y disposición libre, rangos, unidades, posición y tamaño independientes por gráfico con vista previa en directo y persistencia. | `✅ confirmada` | `feat/T21-perfiles-monitorizacion-android` |
| T22 | Informe de historial en Android | Exportar a PDF un resumen de sensores elegidos por el usuario y un periodo con presets o fechas personalizadas, con mínimo, máximo, media y hora del pico, guardado en Descargas y sin gráficos. El botón Historial abre directamente este panel y deja de mostrar la pantalla de gráficos de T11. | `✅ confirmada` | `feat/T22-informe-historial` |
| T23 | Mejoras de transferencias | Rediseño de Transferencias en Android con pestañas Inicio/Descargar/Subir, navegador compacto e Inicio en dos columnas; borrado de una entrada o de todo el historial de transferencias del dispositivo, con confirmación y sin borrar archivos. | `✅ confirmada` | `feat/T23-mejoras-transferencias` |
| T24 | Rediseño visual del panel Android | Adoptar el diseño de referencia en el panel principal: cabecera de marca, resumen real de CPU, RAM y almacenamiento, tres tarjetas con iconos 3D PNG sin barra inferior, estados de conexión y adaptación al móvil. | `✅ confirmada` | `feat/T24-rediseno-panel-android` |
| T25 | Vigilancia tras reinicio y batería | Hacer que el Modo vigilancia se reactive tras reiniciar el móvil y guiar al usuario para permitir la ejecución en segundo plano, sin cambiar el resto de alertas. | `✅ confirmada` | `feat/T25-vigilancia-reinicio` |
| T26 | Transferencias en segundo plano | Mantener vivo el proceso con un servicio en primer plano mientras hay una transferencia activa, con notificación de progreso y cancelación, reutilizando la cola persistente actual. | `✅ confirmada` | `feat/T26-transferencias-segundo-plano` |
| T27 | Resumen de salud y frescura | Mostrar en el panel la edad de la última lectura y marcar la telemetría como atrasada cuando dejan de llegar muestras, manteniendo coherente el indicador de conexión. | `✅ confirmada` | `feat/T27-salud-frescura` |
| T28 | Tuerca de Ajustes | Cambiar la tuerca del botón de Ajustes del panel por un icono blanco con menos dientes, sin cambiar el tamaño ni el resto de la interfaz. | `✅ confirmada` | `feat/T28-tuerca-ajustes` |
| T29 | Accesibilidad y modo inmersivo | Mantener el modo inmersivo por defecto, permitir mostrar siempre las barras del sistema desde Ajustes, respetar TalkBack y la exploración táctil, ampliar el área táctil de los botones de solo icono y completar descripciones de accesibilidad. | `✅ confirmada` | `feat/T29-accesibilidad-inmersiva` |
| T30 | Redescubrimiento del PC por mDNS | Si el PC cambia de IP o vuelve a aparecer, localizarlo por mDNS y actualizar host y puerto del emparejamiento tras verificar el certificado fijado y el token, sin volver a escanear el QR. | `✅ confirmada` | `feat/T30-redescubrimiento-mdns` |
| T31 | Exportar e importar perfiles de monitorización | Exportar todos los perfiles a un JSON versionado e importarlos mediante el selector de archivos de Android, validando formato, versión y límites. La importación añade perfiles con identificadores nuevos y nombres únicos sin borrar los locales. | `✅ confirmada` | `feat/T31-exportar-importar-perfiles` |
| T32 | Release firmada con minify | Configurar la firma de release con un keystore local fuera del repositorio, activar R8 y la reducción de recursos y generar un APK de release firmado y verificado en el móvil. | `✅ confirmada` | `chore/T32-release-firmada-minify` |
| T33 | Disposición vertical de interiores y panel | Mejorar la disposición vertical de Transferencia, Monitorización y el panel principal: barra de modos compacta, acciones de perfil y menú Opciones, Añadir gráfico al final de la lista, más espacio bajo las cabeceras interiores y tarjetas del panel más bajas. Conservar la disposición horizontal actual. | `✅ confirmada` | `feat/T33-disposicion-vertical` |
| T34 | Arranque manual, servicios e icono de la app de escritorio | Dejar de arrancar el agente con Windows por defecto, añadir en la app la opción Iniciar con Windows mediante el registro del usuario, mostrar la ventana principal en primer plano al abrir el ejecutable e iniciar los servicios de sensores y limpieza cuando estén parados, con un permiso de inicio limitado concedido por el instalador. Esperar a que el servicio de sensores responda antes de terminar la carga para que la primera consulta no se adelante al arranque del pipe. Cerrar la ventana con la X la oculta en la bandeja sin notificación ni sonido. La ventana no tiene botón Salir; el cierre completo se hace con Salir en la bandeja. Cerrar las conexiones WebSocket activas y acotar el apagado de la API para que Salir desde la bandeja no agote el tiempo de espera. Usar el logo del proyecto en el ejecutable, la ventana, la bandeja de notificaciones y el instalador. Los servicios siguen siendo automáticos y sin ventana. | `✅ confirmada` | `feat/T34-arranque-manual-pc` |
| T35 | Diseño del agente de escritorio | Aplicar al agente WPF la identidad visual de la app móvil con un acabado más suave y adaptado a escritorio en la ventana, la cabecera, la navegación y las seis pestañas, sin cambiar la estructura ni la lógica. | `✅ confirmada` | `feat/T35-diseno-escritorio` |
| T36 | Barras de color en Monitorización | Corregir el selector de color de los gráficos para que los sliders de tono, saturación y brillo reflejen su valor al cambiar la barra, sin modificar la conversión HSV ni el resto del editor. | `✅ confirmada` | `fix/T36-barras-color-monitorizacion` |
| T37 | Endurecimiento de los canales locales | Restringir los named pipes del servicio de sensores y del ayudante de limpieza para que solo atiendan clientes de la sesión interactiva activa, con pruebas y documentación actualizada, sin cambiar la API ni la interfaz. | `✅ confirmada` | `feat/T37-endurecimiento-ipc-local` |

El rediseño de Android se ejecutó antes de retomar T10: primero T20 y después T21. Las tareas T14–T17 ya incorporan el nuevo diseño. T23 se añadió después de T22 y se implementó antes de retomar T16. El resto de la tabla conserva su orden.

## Backlog futuro

Estas ideas no forman parte del MVP y no tienen tarea asignada. Si el usuario decide abordar alguna, se crea una tarea nueva y se actualiza el alcance en `AGENTS.md`:

- Cliente iOS.
- Widgets de Android.
- Modo tablero con pantalla siempre encendida.
- Subida de varios archivos a la vez desde el móvil.
- Limpieza programada.
- Varios PC.
- Búsqueda y miniaturas en el explorador de archivos.
- Fuentes adicionales de sensores.

El acceso por Internet y el control de ventiladores no son backlog: están fuera de alcance.
