# Validación de sensores (T03)

## Equipo y entorno

- **Fecha de la captura:** 15 de diciembre de 2026.
- **Sistema:** Windows 11 Pro (versión 10.0.26300).
- **CPU:** AMD Ryzen 7 9800X3D (8 núcleos, 16 hilos).
- **Placa base:** MSI MAG X870E TOMAHAWK WIFI (MS-7E59), con SuperIO Nuvoton NCT6687D-R.
- **GPU:** NVIDIA GeForce RTX 4080 SUPER.
- **Almacenamiento:** 2 NVMe (`CT1000P5PSSD8` y `Samsung SSD 980 500GB`).
- **Memoria:** 2 módulos Corsair CMH32GX5M2B6200C36 (32 GB).
- **Librería de sensores:** LibreHardwareMonitorLib 0.9.6 (MPL 2.0).
- **Driver:** PawnIO 2.2.0.0, ya instalado y en ejecución por Remote System Monitor Server.
- **Categorías habilitadas en la sonda:** CPU, GPU, memoria, placa base, controladora, red, almacenamiento, PSU y monitor de potencia; batería desactivada.

Los resultados son válidos para este PC y estas versiones. No garantizan la misma cobertura en otro hardware.

## Método

La sonda `ControlPc.SensorProbe` abre LibreHardwareMonitorLib, espera 500 ms, actualiza todos los nodos y guarda una instantánea en JSON. Se ejecutó dos veces:

1. Sin permisos de administrador.
2. Con permisos de administrador, aceptando un UAC.

El JSON bruto se guardó en `.tmp/` (ignorado por Git) y no se versiona porque contiene identificadores de adaptadores de red y datos específicos del equipo. La información pública está resumida en este documento.

## Resultado general

| Ejecución | Administrador | Hardware de primer nivel | Sensores | Con valor |
|---|---:|---:|---:|---:|
| Normal | No | 61 | 388 | 364 |
| Elevada | Sí | 65 (+1 SuperIO) | 511 | 499 |

Conclusiones inmediatas:

- **Sin administrador la lectura es incompleta y no sirve para la app:** desaparecen el SuperIO de la placa, los DIMM, el almacenamiento y parte de la CPU. Además, la temperatura de CPU puede aparecer como 0 y los relojes o potencias como 0 sin ser valores reales.
- **Con administrador la cobertura es completa:** la ejecución elevada no registró errores de actualización y 499 de los 511 sensores devolvieron valor.
- Los 12 sensores sin valor fueron 4 velocidades de lectura/escritura de los NVMe y 8 utilizaciones de red; no son temperaturas ni medidas críticas.
- El SuperIO es un subhardware de la placa; por eso hay 65 hardware de primer nivel pero 66 nodos al contarlos todos.

## Cobertura por grupo (ejecución elevada)

| Grupo | Nodos | Sensores | Cobertura observada |
|---|---:|---:|---|
| CPU Ryzen 7 9800X3D | 1 | 64 | 2 temperaturas (`Core (Tctl/Tdie)` y `CCD1 (Tdie)`), 18 cargas, 19 relojes, 9 potencias, 8 voltajes y factores. Todos con valor. |
| Placa base + SuperIO NCT6687D-R | 1 + 1 | 38 | 5 temperaturas (CPU, System, VRM MOS, Chipset, CPU Socket), 10 sensores RPM, 10 controles en porcentaje y 13 voltajes. |
| GPU RTX 4080 SUPER | 1 | 40 | 3 temperaturas (Core, Hot Spot, Memory Junction), 2 ventiladores, cargas, relojes, potencia, voltaje y memoria. Todos con valor. |
| Memoria | 4 | 48 | 2 temperaturas reales de DIMM, uso de memoria total y virtual, y sensores de límites y timings. |
| Almacenamiento | 2 | 41 | Temperaturas, vida útil, espacio, lectura/escritura y umbrales de los 2 NVMe. 4 sensores de velocidad sin valor. |
| Red | 56 | 280 | Casi todo son adaptadores virtuales, filtros del sistema y duplicados. 8 utilizaciones sin valor. |
| **Total** | **65 (+1 SuperIO)** | **511** | **499 con valor.** |

Filtrados los nodos de red, quedan 231 sensores de hardware; 227 tienen valor.

### Muestras de la instantánea

Valores de una única captura; sirven para comprobar que las magnitudes son coherentes, no como referencia de rendimiento.

| Sensor | Valor |
|---|---:|
| CPU Core (Tctl/Tdie) | 43,875 °C |
| CPU CCD1 (Tdie) | 34,5 °C |
| CPU Package (potencia) | 35,09 W |
| CPU Cores (Average, reloj) | 3887 MHz |
| Placa CPU Core | 43 °C |
| Placa VRM MOS | 39,5 °C |
| Placa CPU Socket | 43,5 °C |
| Placa Chipset | 45,5 °C |
| Ventilador CPU | 2277 RPM |
| Ventilador System #1 | 915 RPM |
| Ventilador System #2 | 872 RPM |
| GPU Core | 52 °C |
| GPU Hot Spot | 64,4 °C |
| GPU Memory Junction | 64 °C |
| GPU Fan 1 y 2 | 0 RPM |
| DIMM #1 / DIMM #3 | 38,25 °C / 35,5 °C |
| NVMe CT1000P5PSSD8 (compuesta) | 53 °C |
| NVMe Samsung SSD 980 (compuesta) | 41 °C |

Las unidades se interpretan según el tipo de sensor de LibreHardwareMonitor: temperatura en °C, ventilador en RPM, tensión en V, potencia en W y frecuencia en MHz.

## Calidad y estados observados

- **Nulos y no disponibles.** LibreHardwareMonitor devuelve valores nulos o `NaN`/infinito cuando un sensor no está disponible. La sonda convierte esos valores a `null` y marca el estado como `no_disponible`; nunca guarda un `NaN` en JSON.
- **Ceros engañosos sin administrador.** En la ejecución normal, la temperatura de CPU apareció como 0 y los relojes/potencias de CPU como 0. El servicio final debe ejecutarse elevado y no debe tratar esos ceros como lecturas válidas.
- **Temperaturas que no son temperaturas.** De los 31 sensores de tipo `Temperature`, solo 17 son lecturas reales: 5 de placa, 2 de CPU, 3 de GPU, 2 de DIMM y 5 de NVMe. Los otros 14 son resolución o límites (`Warning Temperature`, `Critical Temperature`, `Thermal Sensor High Limit`, etc.) y no deben mostrarse como temperatura ni usarse en alertas.
- **Ventiladores.** Hay 12 sensores `Fan`: 10 del SuperIO y 2 de la GPU. En el SuperIO solo 3 de los 10 daban RPM mayores que 0 en la captura; el resto parecen cabeceras sin ventilador o ventiladores detenidos. Los 2 de la GPU estaban a 0. Los 10 sensores `Control` del SuperIO son porcentajes de control, no RPM. La app no escribirá en ellos.
- **Ventiladores de GPU a 0.** La GPU estaba a 52 °C con los dos ventiladores a 0 RPM, compatible con el modo de apagado en reposo. Con LHM no se puede distinguir por sí solo entre ese modo y una avería.
- **Precisión de la fuente.** `GPU Core` de temperatura llega como entero (50 °C en la RTX 4080 SUPER), mientras que `GPU Hot Spot` trae decimales (61,8125 °C). La app conserva la precisión recibida y no rellena ni inventa decimales; HWiNFO puede leer otra fuente o usar otra resolución.
- **Red.** LHM enumera 56 nodos de red, incluidos adaptadores virtuales, filtros de Windows y duplicados. El servicio final debe filtrar a adaptadores físicos/activos o permitir elegirlos; no debe presentar 56 tarjetas de red.
- **Nombres duplicados.** Hay sensores con el mismo nombre (por ejemplo, varios `D3D Copy` en la GPU y adaptadores repetidos). El nombre visible no sirve como identificador interno; T04 debe usar el identificador de LHM y, si hace falta, una identidad de dispositivo estable.
- **Identificadores dependientes del orden.** Los identificadores de LHM como `/nvme/0` o `/memory/dimm/1` pueden cambiar si cambia el hardware. Sirven para esta sonda, pero T04/T10 deben definir identificadores estables propios.
- **Nombres localizados.** Algunos nombres provienen del sistema operativo (por ejemplo, los adaptadores de red). Los identificadores internos no deben depender del texto visible.
- **Sin errores de actualización.** La pasada elevada no obtuvo errores de hardware. La pasada sin permisos tampoco lanzó errores, pero devolvió menos hardware y valores incompletos.

## PawnIO y permisos

- PawnIO 2.2.0.0 ya estaba instalado y en ejecución antes de T03, instalado por Remote System Monitor Server.
- LibreHardwareMonitorLib 0.9.6 usa PawnIO para el acceso de bajo nivel. La lectura completa necesita además ejecutar el proceso con permisos de administrador.
- T04 debe comprobar al arrancar que PawnIO está disponible y mostrar un estado claro si falta. El instalador de T18 verifica que el servicio `PawnIO` existe y avisa si falta; no lo incluye ni depende de Remote System Monitor.
- La sonda no instala drivers ni modifica la configuración de PawnIO.

## Limitaciones y recomendaciones para T04

1. El servicio de sensores debe ejecutarse elevado; el agente de usuario seguirá sin privilegios.
2. No enviar los 511 sensores sin filtrar. Como mínimo hay que excluir límites, resoluciones, adaptadores virtuales, ventiladores sin uso y sensores de sistema que no aportan al panel.
3. Mantener el catálogo completo en el PC y exponer al móvil una selección curada; conservar los sensores descartados solo como metadatos.
4. Normalizar `NaN`/infinito a `no_disponible` y considerar sospechosos los ceros de temperatura o reloj que aparecen sin permisos.
5. Tratar los sensores `Control` como datos de solo lectura; el control de ventiladores está fuera de alcance.
6. Filtrar la red por adaptador físico/activo; no confiar en el nombre visible.
7. Medir el coste real de actualizar 231 sensores de hardware a 1 Hz cuando se implemente T04; el servicio debe actualizar en un hilo separado y enviar solo cambios.
8. Los valores de esta captura son una instantánea; los umbrales y alertas deben calibrarse con datos de uso real.

## Reproducir la sonda

En una terminal de PowerShell **como administrador**, desde la raíz del repositorio:

```powershell
. .\scripts\use-toolchain.ps1
dotnet run --project .\src\pc\SensorProbe\ControlPc.SensorProbe.csproj -c Release -- --json .tmp\sensor-inventory.json
```

Si se ejecuta sin administrador, la sonda funciona pero avisa de que la cobertura es parcial. El JSON se escribe en `.tmp/`, que está ignorado por Git.

## Errores de la sonda

La sonda escribe los errores por la salida de error y devuelve un código distinto de cero; no muestra diálogos de
error de Windows. Si no puede abrir el named pipe del servicio (porque está parado, no hay permiso o se ejecuta
desde otra sesión de Windows), devuelve 4. Un fallo inesperado se captura en `Main`, se informa como
`Error inesperado de SensorProbe: ...` y devuelve 6. Los argumentos inválidos devuelven 2, un error al guardar el
JSON devuelve 3 y una respuesta no válida del pipe devuelve 5.
