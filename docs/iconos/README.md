# Iconos y logo de MonitorPro (T24)

Recursos generados el 21 de diciembre de 2026 para las tres tarjetas del panel y los estados interiores de
MonitorPro. Cada uno es un PNG independiente de 1024 × 1024 con canal alfa, objeto centrado, margen
transparente y sombra suave. Las tarjetas de Transferencia y Limpieza incluyen además destellos discretos:

- [Monitorización](monitorizacion-1024.png): cuatro barras azul eléctrico y cian sobre una plataforma de cristal oscuro con reflejos cian y turquesa.
- [Transferencia](transferencia-1024.png): dos carpetas violetas más anchas y cuadradas, con una hoja, dos flechas blancas mayores y destellos.
- [Limpieza](limpieza-1024.png): brocha azul y cian con tres grupos de cerdas anchas, mango grueso, base de cristal oscuro con reflejos turquesa y destellos.

En la revisión final de T24, Monitorización y Transferencia están espejadas horizontalmente. Transferencia se
rediseñó con una carpeta más ancha, flechas blancas mayores y una perspectiva algo más frontal. Las plataformas de Monitorización y Limpieza
recibieron un acabado de cristal oscuro con reflejos cian y turquesa, conservando su forma, tamaño y
posición; la de Monitorización incorpora además reflejos sutiles de las barras. La brocha de Limpieza se
rediseñó con tres grupos de cerdas anchas, mango más grueso y una unión más natural.

## Ilustraciones 3D de interiores (FASE 2 de T24)

- [Monitorización vacío](monitorizacion-vacio-1024.png): moneda de cristal azul oscuro con arco de medición
  cian y turquesa, latido blanco elevado, destellos y sombra. Sustituye al indicador plano de «Sin gráficos»
  en el estado vacío de Monitorización.
- [Papelera de limpieza](limpieza-papelera-1024.png): papelera de cristal verde y turquesa con tapa, asa,
  ranuras verticales, plataforma oscura con borde luminoso y destellos. Sustituye al icono plano de la
  papelera dentro de Limpieza.

La app usa los recortes `illustration_monitoring_empty.png` e `illustration_cleanup_trash.png` en
`src/android/app/src/main/res/drawable-nodpi/`.

## Logo de la app

- [Logo de MonitorPro](logo-monitorpro-1254.png): logo original para el icono del APK, con fondo azul oscuro
  y la M en cian, azul y magenta. Se movió desde la raíz del repositorio a esta carpeta.

La app Android usa este logo como icono adaptativo: el fondo es `ic_launcher_background` (`#050B16`) y el
foreground se genera en `mipmap-mdpi`…`mipmap-xxxhdpi` con el logo centrado al 84/108 del lienzo para que la M
quede dentro de la zona segura. Incluye una capa monocroma con la silueta de la M para los iconos temáticos.
El nombre visible de la app es **MonitorPro**; el identificador
`io.github.antoniorb1913.controlpc` no cambia para conservar actualizaciones y emparejamientos.

## Icono de Windows (T34)

El agente de escritorio usa este mismo logo en `src/pc/DesktopAgent/Assets/ControlPc.ico`, con transparencia y
tamaños de 16, 20, 24, 28, 32, 36, 40, 48, 56, 64, 72, 80, 96, 128 y 256 px. Se usa en el icono del ejecutable y
de la ventana, en la bandeja del sistema y en el ejecutable del instalador. El nombre de la app de Windows sigue
siendo Control PC.

Son renders 3D propios hechos con Three.js a partir de la captura de referencia, no recortes de esa captura.
Mantienen la paleta, la composición, la perspectiva, la iluminación y el tipo de sombra de la referencia,
pero no son una copia píxel a píxel de sus ilustraciones originales.

La app usa versiones recortadas de estos mismos renders, sin el margen transparente sobrante, en
`src/android/app/src/main/res/drawable-nodpi/dashboard_icon_monitoring.png`,
`dashboard_icon_transfer.png` y `dashboard_icon_cleanup.png`. Los PNG de 1024 × 1024 de esta carpeta son los
recursos independientes de mayor resolución.

## Iconos del agente de escritorio (T35)

La interfaz WPF reutiliza los recortes de Monitorización, Transferencia y Limpieza en
`src/pc/DesktopAgent/Assets/Monitorizacion3D.png`, `Transferencia3D.png` y `Limpieza3D.png`. Son copias de los
recursos de Android, sin retoques para T35. El ejecutable, la ventana y la bandeja de notificaciones siguen
usando `ControlPc.ico`.

## Iconos vectoriales del resumen

Los iconos de CPU, RAM y almacenamiento de la barra de resumen se dibujan con Compose Canvas en
`DashboardSummaryArtwork.kt`: chip con patillas y núcleo, un módulo de memoria con dos ranuras, dos
ventanas centrales y patillas, y discos verdes apilados. Reproducen las formas de la referencia con los colores de acento de la app y no
usan recursos PNG nuevos.
