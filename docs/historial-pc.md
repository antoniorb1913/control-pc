# Historial en el PC (T10)

El agente de escritorio guarda un resumen del historial en SQLite y lo expone por
`GET /api/v1/history` para que el cliente Android pueda consultarlo en T11. No se guardan
las muestras en bruto: el historial almacena agregados por minuto con mínimo, máximo,
suma y número de muestras; la media se calcula al consultar.

## Captura

- El hub de telemetría inicia el sondeo de sensores al arrancar el agente, aunque no haya
  ningún cliente WebSocket conectado. Así el historial se alimenta desde el primer minuto.
- Las lecturas se agrupan en minutos UTC. Solo se guardan las que tienen estado `ok` y un
  valor finito; los estados no disponibles, obsoletos o con error no se promedian.
- Los volúmenes lógicos se guardan con estos identificadores, los mismos que usa la app
  Android para el grupo `Unidades`:
  - `monitoring-volume:<letra>:free` (GiB libres)
  - `monitoring-volume:<letra>:used` (GiB usados)
  - `monitoring-volume:<letra>:total` (GiB totales)
  - `monitoring-volume:<letra>:used_percent` (porcentaje usado)
  - `monitoring-volume:<letra>:free_percent` (porcentaje libre)

  La letra se normaliza a mayúsculas y se quita el `:`. Los valores y porcentajes se
  calculan igual que en Android: `used_percent = usado * 100 / total`, con el resultado
  limitado a 0–100, y `free_percent = 100 - used_percent`. Los volúmenes con total cero
  se omiten. La lista de volúmenes no se guarda si Windows falla al consultarla en ese
  muestreo.

El minuto en curso se mantiene en memoria hasta que empieza el siguiente minuto o hasta
que el agente se detiene de forma ordenada. La API devuelve, por tanto, minutos cerrados;
el minuto actual puede tardar hasta un minuto en aparecer. Si una escritura falla, los
agregados pendientes se conservan y se reintentan en el siguiente muestreo; la pestaña
Estado del agente muestra un aviso.

## Esquema SQLite

La base del agente pasa a `PRAGMA user_version = 2`. La migración añade la tabla
`history_buckets` y conserva las tablas `devices` y `audit_log` existentes:

| Campo | Tipo | Notas |
|---|---|---|
| `series_id` | `TEXT` | Identificador de la serie; forma parte de la clave primaria |
| `bucket_seconds` | `INTEGER` | Granularidad del agregado almacenado; 60 en T10 |
| `bucket_start_utc` | `INTEGER` | Inicio del minuto, en segundos Unix UTC |
| `sample_count` | `INTEGER` | Número de muestras válidas del minuto |
| `min_value` | `REAL` | Mínimo del minuto |
| `max_value` | `REAL` | Máximo del minuto |
| `sum_value` | `REAL` | Suma de las muestras del minuto |

La clave primaria es `(series_id, bucket_seconds, bucket_start_utc)`. Las escrituras
usan `INSERT ... ON CONFLICT DO UPDATE` para combinar recuentos, mínimos, máximos y
sumas si el agente se reinicia a mitad de un minuto. Hay un índice por
`bucket_start_utc` para poder eliminar los datos caducados. La tabla existente en la base
de un agente con T07 se crea al arrancar la nueva versión; no se pierde ningún
dispositivo ni auditoría.

Los identificadores de sensores son los mismos que publica el catálogo de telemetría.
El historial no guarda nombres, unidades ni hardware: el cliente Android los obtiene del
catálogo en vivo o de su caché y los usa al pintar el historial.

## Retención

La retención se configura en `src/pc/DesktopAgent/appsettings.json`, que se copia junto
al ejecutable del agente. En una instalación de T18, el archivo está en
`C:\Program Files\Control PC\Agent\appsettings.json` y editarlo requiere permisos de administrador:

```json
{
  "History": {
    "RetentionDays": 7
  }
}
```

- Por defecto se conservan 7 días. Se aceptan valores de 1 a 365 días.
- Si falta el archivo o la sección, se usan los valores por defecto. Si el valor no es
  válido, el agente no arranca y muestra un error en español.
- Los datos anteriores al corte se eliminan al iniciar el agente y después de cada
  volcado de agregados. La retención reduce el tamaño de la base, pero no cambia la
  resolución de un minuto mientras el dato esté conservado.

Los datos que quedan en memoria del minuto en curso se pierden si el proceso se cierra de
forma abrupta; el resto de minutos ya volcados se conserva.

## API de historial

`GET /api/v1/history` requiere `Authorization: Bearer <token>` y el permiso `monitor`.
Es una consulta de solo lectura; no existe todavía ningún endpoint de metadatos ni de
administración del historial.

### Parámetros de consulta

| Parámetro | Obligatorio | Descripción |
|---|---|---|
| `fromUtc` | No | Inicio del rango en ISO 8601. Si falta, una hora antes de `toUtc`. |
| `toUtc` | No | Fin del rango en ISO 8601. Si falta, la hora UTC actual. |
| `resolutionSeconds` | No | Resolución en segundos: múltiplo de 60 entre 60 y 86400. Si falta, el servidor elige una. |
| `seriesId` | Sí, repetido | Una o más series. Máximo 16; los identificadores se pueden repetir y se deduplican. |

Las fechas se normalizan a UTC. El rango es `[fromUtc, toUtc)`: incluye el inicio y
excluye el fin. Los agregados se agrupan por resoluciones alineadas con el epoch UTC; un
punto puede empezar antes de `fromUtc` si el rango no está alineado con la resolución,
pero solo incluye minutos cuyo inicio cae dentro del intervalo solicitado.

Si no se indica resolución, el servidor elige la primera de esta lista que deja como
máximo 1440 puntos por serie:

`60`, `300`, `900`, `1800`, `3600`, `21600` y `86400` segundos.

Una resolución explícita que supere 1440 puntos por serie se rechaza con `400`. Las
series siempre se devuelven en el mismo orden en que se pidieron, aunque no tengan
puntos. Un identificador desconocido no es un error: devuelve su serie con `points`
vacío.

Ejemplo:

```http
GET /api/v1/history?fromUtc=2026-12-17T12%3A00%3A00Z&toUtc=2026-12-17T13%3A00%3A00Z&resolutionSeconds=60&seriesId=cpu-temp&seriesId=monitoring-volume:C:used_percent
```

### Respuesta

```json
{
  "fromUtc": "2026-12-17T12:00:00+00:00",
  "toUtc": "2026-12-17T13:00:00+00:00",
  "resolutionSeconds": 60,
  "series": [
    {
      "id": "cpu-temp",
      "points": [
        {
          "startUtc": "2026-12-17T12:00:00+00:00",
          "minimum": 40.0,
          "maximum": 42.5,
          "average": 41.25,
          "sampleCount": 60
        }
      ]
    }
  ]
}
```

Cada punto representa un tramo de la resolución pedida: `minimum`, `maximum` y
`average` son el mínimo, el máximo y la media ponderada por número de muestras de todos
los minutos del tramo, y `sampleCount` es el total de muestras válidas. La media de un
tramo se calcula con la suma y el recuento acumulados, no como media de medias de
minutos.

### Errores

| Código HTTP | `error` | Cuándo |
|---|---|---|
| `401` | `unauthorized` | Falta el token o no es válido. |
| `403` | `forbidden` | El dispositivo no tiene permiso `monitor`. |
| `400` | `invalid_history_query` | Fecha, resolución, rango o número de series no válidos. |
| `503` | `history_unavailable` | No se pudo consultar la base SQLite. |

Los rangos sin datos o sin filas guardadas devuelven `200` con `points` vacíos. La API
no expone valores en bruto ni permite borrar historial.

## Comprobaciones

La lógica está cubierta en `tests/pc/DesktopAgent.Tests` por:

- `AgentStorageTests`: versión del esquema y migración desde la versión 1.
- `HistoryStorageTests`: combinación de agregados, agrupación por resolución y borrado
  por retención.
- `HistoryRecorderTests`: filtrado de estados, agregados por minuto, volúmenes, volcado
  parcial y retención.
- `HistoryQueryServiceTests`: valores por defecto, resolución automática, límites y orden
  de las series.
- `HistoryApiTests`: autenticación, permiso `monitor`, respuesta JSON, validación y
  errores de la API.
- `HistoryConfigurationTests`: carga de la retención desde `appsettings.json`.
- `TelemetryHubTests`: el hub registra muestras incluso sin clientes WebSocket.

Con el agente en marcha, las consultas de la API requieren un dispositivo emparejado con
permiso `monitor`; la comprobación de extremo a extremo y la pantalla de historial en
Android se añadieron en T11, que está confirmada. El detalle de la
pantalla, los rangos y la caché está en [android-app.md](android-app.md).
