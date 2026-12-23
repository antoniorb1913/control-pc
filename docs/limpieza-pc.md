# Limpieza en el PC (T16)

Estado: motor de limpieza del PC implementado y validado manualmente el 21 de diciembre de 2026. La pantalla
Android equivalente está implementada y validada manualmente en T17; su detalle está en
[limpieza-android.md](limpieza-android.md).

## Categorías

La limpieza solo puede actuar sobre cuatro categorías fijas. El cliente elige cuáles quiere limpiar, pero no
puede indicar rutas, patrones ni comandos.

| Identificador | Nombre | Contenido | Operación |
|---|---|---|---|
| `recycle_bin` | Papelera de reciclaje | Papelera de todas las unidades | Vaciar |
| `downloads` | Descargas | Contenido de la carpeta conocida de Descargas del usuario | Eliminar |
| `user_temp` | Temporales del usuario | Contenido de `%TEMP%` | Eliminar |
| `windows_temp` | Temporales de Windows | Contenido de `%SystemRoot%\Temp` | Eliminar mediante el ayudante elevado |

En todas las categorías se conserva la carpeta raíz y se elimina su contenido. Las subcarpetas vacías también
se eliminan. No se siguen enlaces simbólicos ni puntos de unión: si aparecen dentro de una categoría se borra
el propio enlace, nunca su destino. Si la propia ruta raíz es un enlace, la categoría se marca como no
disponible. En la papelera de reciclaje, el vaciado usa la API de Shell de Windows para todas las unidades.

La limpieza es manual y permanente una vez confirmada. T16 no implementa umbral de antigüedad ni limpieza
programada: la vista previa muestra el alcance actual y el usuario confirma la operación.

## Vista previa y confirmación

- La vista previa indica para cada categoría si está disponible, cuántos archivos y bytes contiene y, cuando
  no está disponible, el motivo en español. El cálculo de Descargas y temporales solo cuenta archivos
  accesibles; el ayudante calcula los temporales de Windows.
- Si la papelera de reciclaje está vacía, vaciarla no llama a Windows y termina correctamente con cero
  elementos.
- Al limpiar se omiten los archivos bloqueados o sin permiso. El resultado devuelve cuántos se borraron y
  cuántos se omitieron, con sus bytes. La limpieza continúa con el resto de entradas y categorías.
- El agente no borra las carpetas raíz. Tampoco convierte la limpieza de Descargas en un envío a la papelera;
  la eliminación de esa categoría es permanente tras confirmar, como indica la vista previa.

## API

Las dos rutas exigen el permiso `cleanup` y las usa el cliente Android de T17:

- `GET /api/v1/cleanup/preview`: devuelve las cuatro categorías con su disponibilidad, archivos, bytes y un
  `confirmationToken` con caducidad de cinco minutos.
- `POST /api/v1/cleanup/execute`: recibe el token y los identificadores de las categorías seleccionadas.

El token se genera con 256 bits aleatorios, se asocia al dispositivo que pidió la vista previa y se consume en
el primer intento válido. No se escribe en logs ni en la auditoría. Una confirmación caducada, de otro
dispositivo o ya usada devuelve `cleanup_confirmation_invalid`. Solo se pueden seleccionar categorías que
estuvieran disponibles en esa vista previa.

Ejemplo de vista previa:

```json
{
  "confirmationToken": "…",
  "expiresAtUtc": "2026-12-21T13:05:00+00:00",
  "categories": [
    {
      "id": "recycle_bin",
      "name": "Papelera de reciclaje",
      "available": true,
      "files": 2,
      "bytes": 2048
    },
    {
      "id": "downloads",
      "name": "Descargas",
      "available": true,
      "files": 1,
      "bytes": 12
    },
    {
      "id": "user_temp",
      "name": "Temporales del usuario",
      "available": true,
      "files": 0,
      "bytes": 0
    },
    {
      "id": "windows_temp",
      "name": "Temporales de Windows",
      "available": false,
      "files": 0,
      "bytes": 0,
      "unavailableReason": "El ayudante de limpieza de temporales de Windows no está disponible."
    }
  ]
}
```

Ejemplo de ejecución:

```json
{
  "confirmationToken": "…",
  "categories": ["downloads", "user_temp"]
}
```

```json
{
  "completedAtUtc": "2026-12-21T13:00:15+00:00",
  "categories": [
    {
      "id": "downloads",
      "name": "Descargas",
      "success": true,
      "deletedFiles": 1,
      "deletedBytes": 12,
      "skippedFiles": 0,
      "skippedBytes": 0
    },
    {
      "id": "user_temp",
      "name": "Temporales del usuario",
      "success": true,
      "deletedFiles": 0,
      "deletedBytes": 0,
      "skippedFiles": 0,
      "skippedBytes": 0
    }
  ]
}
```

Errores de la API:

| HTTP | Código | Motivo |
|---|---|---|
| 400 | `cleanup_invalid_request` | Cuerpo no válido, ninguna categoría o categoría repetida |
| 400 | `cleanup_invalid_category` | Identificador de categoría desconocido |
| 409 | `cleanup_confirmation_invalid` | Token ausente, caducado, de otro dispositivo o ya usado |
| 409 | `cleanup_category_unavailable` | Categoría no disponible en la vista previa |
| 503 | `cleanup_failed` | Fallo inesperado del agente |

La ruta de vista previa también puede responder `401` sin credencial o `403` sin el permiso `cleanup`.

## Pestaña del agente

La pestaña **Limpieza** del agente muestra las cuatro categorías con su tamaño y número de archivos. Las
categorías no disponibles aparecen desactivadas con el motivo. **Actualizar** vuelve a consultar la vista
previa y **Limpiar seleccionadas** pide confirmación con los nombres y tamaños seleccionados antes de ejecutar.
Al terminar se muestran los archivos eliminados y, si los hay, los omitidos por estar en uso o sin permisos.

## Ayudante elevado de temporales de Windows

El agente de escritorio y su API nunca se elevan. La categoría de temporales de Windows la ejecuta un proceso
separado, `ControlPc.CleanupHelper`, que desde T18 se instala como servicio de Windows con arranque
automático y que:

- requiere permisos de administrador;
- no abre puertos ni hace peticiones de red;
- solo acepta las operaciones fijas de vista previa y limpieza de `%SystemRoot%\Temp`;
- no recibe rutas del cliente;
- se comunica por el named pipe local `ControlPc.CleanupHelper.v1` con un protocolo versionado y comprueba
  que el cliente pertenece a la sesión de consola activa antes de leer la petición.

Si el ayudante no está en ejecución, la categoría de temporales de Windows aparece como no disponible y el
resto de la limpieza sigue funcionando. El instalador de T18 lo instala como servicio y lo arranca; desde T34 el
agente lo inicia al abrirse si está parado, con el permiso de solo inicio que concede el instalador; para
probar el ayudante en desarrollo también se puede iniciar a mano con permisos de administrador:

```powershell
Start-Process -Verb RunAs -FilePath .\src\pc\CleanupHelper\bin\Release\net10.0-windows\ControlPc.CleanupHelper.exe
```

## Auditoría

Cada ejecución que llega a limpiar categorías registra `cleanup_completed` en `audit_log`, con el dispositivo
que la pidió (o sin dispositivo si se hizo desde la pestaña del PC) y un detalle sin rutas ni tokens:
`categoría:estado:archivos_borrados:bytes_borrados:archivos_omitidos:bytes_omitidos`, separado por `;`.
Los fallos de categorías se reflejan con `failed`. No se modifica el esquema de SQLite.

## Pruebas

- `CleanupDirectoryTests` (5): recuento anidado, conservación de la raíz, omisión de bloqueados, enlaces sin
  seguir al destino y raíces ausentes o que no son carpetas.
- `CleanupServiceTests` (7): vista previa, ejecución y auditoría, caducidad y aislamiento por dispositivo,
  selecciones inválidas o no disponibles, fallos independientes por categoría, bloqueados y disponibilidad.
- `CleanupApiTests` (4): permiso `cleanup`, flujo vista previa/ejecución, auditoría, token de un solo uso,
  caducidad, aislamiento por dispositivo y errores de categoría.
- `CleanupHelperClientTests` (3): protocolo real del pipe del ayudante con vista previa y limpieza,
  disponibilidad cuando el pipe no existe y rechazo cuando el validador de sesión deniega el acceso.

Con la toolchain cargada:

```powershell
dotnet format .\src\pc\ControlPc.sln --verify-no-changes --no-restore
dotnet build .\src\pc\ControlPc.sln -c Release --no-restore -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build --no-restore
```

Después de T16 pasan 261 pruebas .NET: 50 de `SensorService`, 12 de `SensorProbe`, 11 de `Core` y 188 de
`DesktopAgent`. El ayudante de limpieza tiene además sus dos pruebas de pipe dentro de estas últimas. Las
pruebas de interfaz WPF no son automáticas; la pestaña se comprueba a mano.

T37 añade tres pruebas .NET: dos en `SensorPipeServerTests` (lectura de la sesión del cliente y rechazo de una
sesión no válida) y una en `CleanupHelperClientTests` (el rechazo no ejecuta la limpieza). T38 añade una prueba
en `SensorProbeTests` (un error inesperado se informa sin escapar). La suite local queda en 279 pruebas; 234
correctas y los 45 fallos conocidos de certificado del entorno.
