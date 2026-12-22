# Archivos en el PC

Estado: API implementada en T14 y validada manualmente en el PC de desarrollo. El cliente Android de
transferencias está implementado y validado manualmente en T15. T23 añade el borrado del historial de
transferencias terminadas y está validado manualmente; su detalle está en
[archivos-android.md](archivos-android.md).

La API de archivos permite que un móvil con permiso `files` consulte las carpetas autorizadas, liste su
contenido, lea metadatos, descargue archivos, los suba de forma reanudable y los envíe a la papelera de
Windows. Las carpetas autorizadas solo se añaden o se quitan desde la pestaña **Archivos** del agente de
escritorio; la red nunca puede añadir una raíz.

## Principios de seguridad

- Las raíces viven en SQLite. Cada una es una carpeta existente de un disco local fijo; no se aceptan
  unidades de red, extraíbles, CD ni rutas UNC. Añadir una unidad completa exige una confirmación local
  reforzada.
- La raíz seleccionada no puede ser un enlace simbólico ni un punto de unión. Al resolver una ruta se
  comprueban todos los segmentos: cualquier componente reparseado bloquea la operación.
- Las rutas de la API son relativas a la raíz, se normalizan con `/` y se rechazan `..`, rutas absolutas,
  segmentos vacíos, caracteres no válidos de Windows, nombres reservados, puntos o espacios finales y rutas
  demasiado largas.
- Los nombres que empiezan por `.controlpc-` están reservados para el agente. No se listan, no se pueden
  pedir por la API y no se pueden usar como destino.
- Las descargas, metadatos y listados validan la contención antes de tocar el disco. Las subidas escriben
  primero un temporal en el mismo directorio que el destino, verifican su SHA-256 y solo después mueven el
  archivo con un `File.Move` atómico.
- No se ejecuta, abre ni interpreta ningún archivo recibido. Tampoco se crean carpetas, se renombran
  archivos ni se mueven entre ubicaciones.
- Todas las rutas `/api/v1/files/...` exigen un token de dispositivo con permiso `files`. Las operaciones
  están aisladas por dispositivo: cada móvil solo ve y modifica sus propias transferencias.
- Las operaciones quedan en la auditoría local: `file_root_added`, `file_root_removed`, `file_downloaded`,
  `file_uploaded` y `file_deleted`. Los errores de la API no devuelven trazas ni rutas internas.

## Límites

| Límite | Valor |
|---|---|
| Tamaño máximo por archivo | 50 GiB (53 687 091 200 bytes) |
| Tamaño máximo por bloque de subida | 4 MiB (4 194 304 bytes) |
| Historial de transferencias por consulta | 50 por defecto; máximo 100 |
| Longitud de una ruta relativa | 1024 caracteres |
| Longitud de un segmento | 255 caracteres |
| Cuerpo de las peticiones JSON | 1 MiB, el límite general de la API |
| Cuerpo de un bloque de subida | `maxChunkBytes`; la API eleva el límite de esa petición |

`GET /api/v1/files/roots` devuelve `maxUploadBytes` y `maxChunkBytes` para que el cliente pueda aplicar
los mismos límites antes de enviar datos.

No hay caducidad automática de sesiones de subida y T14 no borra temporales abandonados. Una sesión que
no se completa, cancela o falla se queda en estado `in_progress` hasta que se cancela o el temporal
desaparezca. El historial de transferencias no se poda automáticamente; T23 añade borrado manual de las
transferencias terminadas mediante la API.

## Formato común

- Base: `/api/v1`.
- Cuerpo JSON en camelCase.
- Los campos sin valor se omiten en las respuestas JSON.
- Cabecera de autenticación: `Authorization: Bearer <token>`.
- Errores JSON:

```json
{
  "error": "invalid_path",
  "message": "La ruta no es válida."
}
```

Los identificadores de raíz, subida y transferencia son cadenas hexadecimales de 32 caracteres. Las rutas
de los ejemplos son ilustrativas y no corresponden a un equipo concreto.

## Raíces

### Listar raíces

`GET /api/v1/files/roots` exige `files`. Devuelve las raíces ordenadas por nombre, ruta e identificador:

```json
{
  "roots": [
    {
      "id": "5c7f2b6f2f9e4e2a8a0b3f0f7a9c1d2e",
      "name": "Descargas",
      "path": "C:\\Users\\Ejemplo\\Descargas"
    }
  ],
  "maxUploadBytes": 53687091200,
  "maxChunkBytes": 4194304
}
```

La ruta absoluta es la que se autorizó en el PC. La raíz no se puede añadir ni quitar por la API.

## Listado y metadatos

### Listar una carpeta

`GET /api/v1/files/roots/{rootId}/entries?path=<ruta>` exige `files`. El parámetro `path` es opcional: si
se omite, se lista la raíz. El valor debe viajar codificado como parámetro de consulta, por ejemplo
`?path=documentos%2Ffacturas`. La ruta usa `/` como separador.

```json
{
  "rootId": "5c7f2b6f2f9e4e2a8a0b3f0f7a9c1d2e",
  "path": "documentos",
  "entries": [
    {
      "name": "facturas",
      "path": "documentos/facturas",
      "kind": "directory",
      "createdAtUtc": "2026-12-15T10:00:00+00:00",
      "modifiedAtUtc": "2026-12-18T18:42:31+00:00"
    },
    {
      "name": "resumen.txt",
      "path": "documentos/resumen.txt",
      "kind": "file",
      "sizeBytes": 1234,
      "createdAtUtc": "2026-12-15T10:00:00+00:00",
      "modifiedAtUtc": "2026-12-18T18:42:31+00:00"
    }
  ]
}
```

- Se devuelve un solo nivel, sin recursión. Las carpetas aparecen antes que los archivos y cada grupo se
  ordena por nombre sin distinguir mayúsculas.
- Se omiten los enlaces simbólicos, los puntos de unión y las entradas con nombres reservados o no
  válidos. Los archivos y carpetas ocultos normales sí se muestran.
- La ruta no puede salir de la raíz. Un componente inexistente devuelve `404 directory_not_found`; una
  ruta que apunta a un archivo devuelve `400 not_a_directory`.

### Metadatos

`GET /api/v1/files/roots/{rootId}/metadata?path=<ruta>` exige `files`. `path` es opcional y, si se omite,
devuelve los metadatos de la raíz. La respuesta envuelve la entrada:

```json
{
  "rootId": "5c7f2b6f2f9e4e2a8a0b3f0f7a9c1d2e",
  "entry": {
    "name": "resumen.txt",
    "path": "documentos/resumen.txt",
    "kind": "file",
    "sizeBytes": 1234,
    "createdAtUtc": "2026-12-15T10:00:00+00:00",
    "modifiedAtUtc": "2026-12-18T18:42:31+00:00"
  }
}
```

## Descarga

`GET /api/v1/files/roots/{rootId}/content?path=<ruta>` exige `files`. `path` identifica un archivo, no una
carpeta.

- Sin `Range` devuelve `200 OK`, el archivo completo, `Content-Length` y `Accept-Ranges: bytes`.
- Con `Range: bytes=a-b` devuelve `206 Partial Content`, el tramo y `Content-Range: bytes a-b/total`. Se
  admiten `bytes=a-`, `bytes=-n` y cualquier rango de un solo tramo; un rango que termina después del final
  se recorta al último byte.
- Un rango insatisfacible, varias cabeceras o un rango en un archivo vacío devuelven
  `416 range_not_satisfiable` con `Content-Range: bytes */<tamaño>`.
- La respuesta usa `Content-Type: application/octet-stream` y `Cache-Control: no-store`. No hay `HEAD`.

Cada petición que supera la validación crea una fila de transferencia de dirección `download`. En una
descarga completa `totalBytes` y `transferredBytes` son el tamaño del archivo; en una petición con `Range`
ambos son el tamaño del tramo solicitado. La fila se crea en estado `in_progress` y pasa a `completed` si
termina o a `failed` si el cliente corta la conexión o el archivo cambia de tamaño. Un rango parcial no es
una sesión de descarga: T15 solo necesita guardar el tramo recibido y pedir el siguiente.

## Subida reanudable

Las subidas se hacen en tres pasos: crear la sesión, enviar bloques y consultar el resultado final. Una
subida completa no se publica en el destino hasta que se recibe el último bloque y se comprueba su
SHA-256.

### Crear una sesión

`POST /api/v1/files/uploads` exige `files` y un cuerpo JSON:

```json
{
  "rootId": "5c7f2b6f2f9e4e2a8a0b3f0f7a9c1d2e",
  "path": "documentos/informe.pdf",
  "sizeBytes": 104857600,
  "sha256": "<64 caracteres hexadecimales>",
  "overwrite": false
}
```

- `sha256` es obligatorio y debe ser el SHA-256 del archivo completo. Se aceptan mayúsculas y
  minúsculas; se guarda en minúsculas.
- `overwrite` es opcional y vale `false` por defecto. Si el destino existe y no se permite sobrescribir,
  la creación devuelve `409 file_conflict`. Si se permite, el archivo original sigue visible hasta que la
  subida termina bien.
- Se comprueba que el directorio padre exista, que el disco tenga espacio libre y que el tamaño no supere
  `maxUploadBytes`.
- Se crea una sesión y un temporal oculto para la API en el mismo directorio, con el nombre
  `.controlpc-upload-{id}.part`. La respuesta es `201 Created`:

```json
{
  "id": "a2c4e6f80b1d4c3a9e7f6d5c4b3a2918",
  "rootId": "5c7f2b6f2f9e4e2a8a0b3f0f7a9c1d2e",
  "path": "documentos/informe.pdf",
  "name": "informe.pdf",
  "direction": "upload",
  "status": "in_progress",
  "totalBytes": 104857600,
  "transferredBytes": 0,
  "sha256": "<64 caracteres hexadecimales>",
  "createdAtUtc": "2026-12-20T21:00:00+00:00",
  "updatedAtUtc": "2026-12-20T21:00:00+00:00"
}
```

Si `sizeBytes` es `0`, la sesión se confirma en la misma petición y la respuesta ya tiene estado
`completed`.

### Consultar una sesión

`GET /api/v1/files/uploads/{uploadId}` exige `files`. Devuelve el mismo objeto de transferencia. El
cliente usa `transferredBytes` para saber en qué desplazamiento reanudar. La sesión solo se ve desde el
dispositivo que la creó.

### Enviar un bloque

`PUT /api/v1/files/uploads/{uploadId}` exige `files`. El cuerpo son los bytes en bruto del bloque y la
cabecera `Content-Range` identifica su posición:

```http
PUT /api/v1/files/uploads/a2c4e6f80b1d4c3a9e7f6d5c4b3a2918 HTTP/1.1
Content-Range: bytes 0-1048575/104857600
Content-Type: application/octet-stream

<bytes del bloque>
```

- `start` debe ser exactamente el `transferredBytes` actual y `total` debe coincidir con `sizeBytes`.
- El bloque no puede superar `maxChunkBytes`. Si el cliente envía `Content-Length`, debe coincidir con el
  tamaño del bloque.
- Un bloque que no empieza en el desplazamiento actual devuelve `409 upload_conflict` y no mueve el
  contador. El cliente debe consultar la sesión y reanudar en el valor correcto.
- Una vez escritos los bytes, la respuesta `200` actualiza `transferredBytes`. Cuando llega el último
  bloque, el agente verifica el SHA-256 y el destino, mueve el temporal al nombre final y devuelve la
  sesión con estado `completed`.
- Un SHA-256 incorrecto devuelve `422 hash_mismatch`, marca la sesión como `failed` y borra el temporal sin
  tocar el destino. Un conflicto que aparezca durante la subida se trata igual con
  `409 file_conflict`.
- Si el temporal desaparece (por ejemplo, porque la raíz se quitó o el archivo se borró por fuera), la
  petición devuelve `410 upload_lost`; hay que crear otra sesión.
- Las sesiones sobreviven a un reinicio del agente porque el estado está en SQLite y el temporal sigue en
  el directorio. La API no elimina temporalmente un bloque aceptado si la conexión se corta antes de
  actualizar el contador; al reintentar, el temporal se trunca al desplazamiento confirmado.

### Cancelar una sesión

`DELETE /api/v1/files/uploads/{uploadId}` exige `files`. Si la sesión está en curso, la marca como
`cancelled`, borra el temporal y devuelve `204 No Content`. Si ya terminó, devuelve
`409 upload_conflict`.

## Borrado a la papelera

`DELETE /api/v1/files/roots/{rootId}/entries?path=<ruta>` exige `files`. `path` es obligatorio y puede
apuntar a un archivo o a una carpeta dentro de una raíz. La raíz en sí no se puede borrar.

- La operación usa `SHFileOperationW` en Windows con `FOF_ALLOWUNDO`, por lo que el elemento se envía a la
  papelera de reciclaje en lugar de borrarse permanentemente. Se pide a Windows que avise si tuviera que
  destruirse de forma permanente; si Windows muestra ese aviso, la petición espera la respuesta local.
- Si el elemento no existe devuelve `404 file_not_found`; si la ruta cruza un enlace devuelve
  `400 invalid_path`.
- Si la papelera falla o la operación se cancela en el PC se devuelve `503 file_delete_failed`.
- El borrado no crea una fila en el historial de transferencias. Sí queda en la auditoría como
  `file_deleted` con el dispositivo que lo pidió.
- T15 debe pedir confirmación en el móvil antes de llamar a esta ruta. La API no pregunta al usuario.

## Historial de transferencias

`GET /api/v1/files/transfers?limit=<n>` exige `files`. Devuelve las transferencias del dispositivo
autenticado, de la más reciente a la más antigua. `limit` es opcional, por defecto 50 y debe estar entre 1
y 100.

```json
{
  "transfers": [
    {
      "id": "a2c4e6f80b1d4c3a9e7f6d5c4b3a2918",
      "rootId": "5c7f2b6f2f9e4e2a8a0b3f0f7a9c1d2e",
      "path": "documentos/informe.pdf",
      "name": "informe.pdf",
      "direction": "upload",
      "status": "completed",
      "totalBytes": 104857600,
      "transferredBytes": 104857600,
      "sha256": "<64 caracteres hexadecimales>",
      "createdAtUtc": "2026-12-20T21:00:00+00:00",
      "updatedAtUtc": "2026-12-20T21:10:00+00:00",
      "completedAtUtc": "2026-12-20T21:10:00+00:00"
    }
  ]
}
```

- `direction` es `download` o `upload`.
- `status` es `in_progress`, `completed`, `failed` o `cancelled`.
- `sha256` solo está presente en las subidas.
- `error` contiene el código de error guardado si la transferencia falló; no es un mensaje de usuario.
- Las transferencias descargadas con `Range` son filas independientes cuyo `totalBytes` es el tamaño del
  tramo pedido.
- Las filas de subida y descarga no se borran al cancelar o fallar. Las sesiones de subida que quedan en
  curso no se limpian automáticamente.

### Borrado del historial

- `DELETE /api/v1/files/transfers/{transferId}` elimina una transferencia terminada del dispositivo
  autenticado y responde `204 No Content`. Si no existe o pertenece a otro dispositivo, responde
  `404 file_transfer_not_found`; si sigue en curso, `409 file_transfer_in_progress`.
- `DELETE /api/v1/files/transfers` elimina todas las transferencias terminadas del dispositivo autenticado
  y responde `204 No Content`; las que siguen en curso se conservan.
- No se borran archivos y no se afecta al historial de otro dispositivo. Ambas rutas exigen `files`.

## Códigos de error

| HTTP | Código | Significado |
|---|---|---|
| `400` | `invalid_path` | Ruta relativa no válida, absoluta, con `..`, reparseada o reservada. |
| `400` | `invalid_file_request` | Petición o JSON no válidos. |
| `400` | `invalid_root_path` | La carpeta seleccionada en el PC no es autorizable. |
| `400` | `unsupported_root_drive` | La raíz no es un disco local fijo. |
| `400` | `invalid_sha256` | El hash no es hexadecimal de 64 caracteres. |
| `400` | `invalid_content_range` | Bloque o cabecera `Content-Range` no válidos. |
| `400` | `not_a_file` | Se pidió contenido de una carpeta. |
| `400` | `not_a_directory` | Se listó o recorrió un archivo como si fuera una carpeta. |
| `403` | `file_access_denied` | Windows deniega el acceso a la ruta. |
| `404` | `file_root_not_found` | La raíz no existe o ya se quitó. |
| `404` | `file_not_found` | El archivo o carpeta no existe. |
| `404` | `directory_not_found` | La carpeta padre no existe. |
| `404` | `upload_not_found` | La sesión no existe o pertenece a otro dispositivo. |
| `404` | `file_transfer_not_found` | El registro no existe o pertenece a otro dispositivo. |
| `409` | `file_root_exists` | La raíz ya estaba autorizada. |
| `409` | `file_conflict` | El destino ya existe o es una carpeta. |
| `409` | `upload_conflict` | La sesión no está en el estado o desplazamiento esperados. |
| `409` | `file_transfer_in_progress` | La transferencia sigue en curso y no se puede borrar. |
| `410` | `upload_lost` | El temporal ya no existe; hay que reiniciar la subida. |
| `413` | `file_too_large` | El archivo supera el tamaño máximo permitido. |
| `416` | `range_not_satisfiable` | El rango de descarga no es válido. |
| `422` | `hash_mismatch` | El SHA-256 recibido no coincide. |
| `503` | `files_unavailable` | Error interno al consultar los archivos. |
| `503` | `file_operation_failed` | Fallo de E/S durante una operación. |
| `503` | `file_delete_failed` | No se pudo enviar a la papelera. |
| `507` | `insufficient_space` | No hay espacio libre en el disco de destino. |

Los errores de autenticación usan `401 unauthorized` y `403 forbidden` con el formato general de la API.
Los errores `416` incluyen además la cabecera `Content-Range` con el tamaño del archivo.
Los códigos `invalid_root_path`, `unsupported_root_drive` y `file_root_exists` solo los usa la pestaña
Archivos local al autorizar raíces; no se devuelven por la red.

## SQLite

La base del agente pasa a `PRAGMA user_version = 4`. La migración desde v1, v2 o v3 es aditiva y conserva
las tablas anteriores.

- `file_roots`: `id`, `name`, `path` (único sin distinguir mayúsculas), `created_at_utc`.
- `file_transfers`: `id`, `device_id`, `root_id`, `relative_path`, `direction`, `status`,
  `total_bytes`, `transferred_bytes`, `sha256`, `overwrite`, `error_code`, `created_at_utc`,
  `updated_at_utc`, `completed_at_utc`, con un índice por `device_id` y fecha de creación.

Las rutas locales de las raíces se guardan en SQLite y se muestran en la pestaña Archivos. La auditoría
guarda el detalle de las operaciones de archivos; los temporales no forman parte de la API.

## Pruebas

Las pruebas de T14 cubren la normalización de rutas y los nombres reservados, la aceptación de raíces,
la migración a v4, el bloqueo de recorridos y puntos de unión, listados y metadatos, descargas con
`Range`, historial, subidas por bloques con reanudación, SHA-256, conflictos, cancelación, límites de
tamaño, bloques mayores que el límite general de la API y la papelera simulada. Las pruebas de API usan
Kestrel real en loopback, TLS y una base SQLite temporal.

```powershell
. .\scripts\use-toolchain.ps1
dotnet format .\src\pc\ControlPc.sln --verify-no-changes
dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build
```

Las comprobaciones locales actuales pasan con 264 pruebas .NET: 50 de `SensorService`, 12 de
`SensorProbe`, 12 de `Core` y 190 de `DesktopAgent`. La pestaña Archivos y la papelera real se
validaron manualmente en el PC de desarrollo; el flujo completo desde Android se validó en T15, y T23
añade el borrado del historial.
