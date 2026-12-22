# Alertas en el PC (T12)

Estado: implementado y validado manualmente en el PC de desarrollo.

El agente de escritorio evalúa reglas sobre las mismas muestras de telemetría que alimentan el historial.
Las reglas viven en `appsettings.json`, los eventos se guardan en SQLite y se exponen por una API de solo
lectura para que T13 pueda generar notificaciones locales en Android. Esta tarea no incluye notificaciones ni
la pantalla de alertas del móvil.

## Configuración

Las reglas se leen al arrancar el agente desde `appsettings.json`, en la carpeta del ejecutable. En una
instalación de T18, el archivo está en `C:\Program Files\Control PC\Agent\appsettings.json` y editarlo requiere
permisos de administrador. Un cambio en el archivo no se aplica hasta reiniciar el agente. Junto al bloque
`History` actual:

```json
{
  "History": {
    "RetentionDays": 7
  },
  "Alerts": {
    "Enabled": true,
    "QuietHours": {
      "Start": "23:00",
      "End": "08:00"
    },
    "Rules": [
      {
        "Id": "disk-c-free-bajo",
        "Name": "Poco espacio libre en C:",
        "SensorId": "monitoring-volume:C:free_percent",
        "Comparison": "Below",
        "Threshold": 10,
        "DurationSeconds": 60,
        "Hysteresis": 2,
        "CooldownSeconds": 1800,
        "Enabled": true
      }
    ]
  }
}
```

`Alerts` es opcional. Si no existe, el agente arranca sin reglas. `Enabled` desactiva la evaluación completa si
se pone `false`; por defecto es `true`.

`QuietHours` es opcional y, si se indica, debe incluir `Start` y `End` con formato `HH:mm` y horas distintas.
Se interpreta en la zona horaria local del PC; `Start` es inclusivo y `End` exclusivo. Admite ventanas que
cruzan medianoche. Para desactivar las horas de silencio se omite el bloque completo.

Cada elemento de `Rules` admite:

| Campo | Obligatorio | Descripción |
|---|---|---|
| `Id` | Sí | Identificador estable de la regla; único, de 1 a 64 caracteres |
| `Name` | Sí | Nombre visible en los eventos; de 1 a 120 caracteres |
| `SensorId` | Sí | Sensor del catálogo o serie sintética de volumen, hasta 512 caracteres |
| `Comparison` | Sí | `Above` o `Below`, sin distinguir mayúsculas |
| `Threshold` | Sí | Umbral finito en las unidades del sensor |
| `DurationSeconds` | No | Segundos continuos cumpliendo la condición antes de disparar; 0 por defecto |
| `Hysteresis` | No | Margen para resolver la alerta; no negativo, 0 por defecto |
| `CooldownSeconds` | No | Espera mínima entre dos eventos `raised` de la regla; 0 por defecto |
| `Enabled` | No | `true` por defecto |

Se admiten hasta 128 reglas. `DurationSeconds` y `CooldownSeconds` deben estar entre 0 y 604800 segundos.
Una regla cuyo `SensorId` no aparezca en la telemetría simplemente no dispara.

Los sensores reales del servicio tienen identificadores estables tipo `s_...`; pueden consultarse con
`SensorProbe --pipe catalog` o con las series que use el historial. Los volúmenes lógicos se exponen con las
series sintéticas `monitoring-volume:<unidad>:free`, `:used`, `:total`, `:used_percent` y `:free_percent`; por
ejemplo `monitoring-volume:C:free_percent`. Los valores se comparan sin unidad y con la escala actual de la
app (GiB para capacidades y porcentaje para porcentajes).

## Comportamiento del motor

El motor recibe cada muestra de telemetría después de publicarla, igual que el grabador del historial. Solo
usa lecturas válidas (`SensorState.Ok` y valor finito) y los valores sintéticos de los volúmenes.

Para una regla:

- `Above` considera cumplida la condición cuando el valor es mayor o igual que el umbral; `Below`, cuando es
  menor o igual.
- La condición debe mantenerse `DurationSeconds` antes de crear el evento `raised`. El tiempo se mide con la
  marca de la muestra; una lectura ausente o no válida reinicia la espera.
- Una alerta activa se resuelve cuando el valor cruza el margen de histéresis: en `Above`, cuando baja
  estrictamente de `Threshold - Hysteresis`; en `Below`, cuando sube estrictamente de
  `Threshold + Hysteresis`. La histéresis no retrasa la resolución con un tiempo adicional.
- Tras cada `raised`, la regla respeta `CooldownSeconds` antes de volver a disparar. Si la condición sigue
  cumplida cuando termina el cooldown y se cumple la duración, la alerta se vuelve a disparar.
- Una lectura ausente mientras la alerta está activa no la resuelve; solo deja de alimentar la condición.

Los eventos son `raised` y `cleared`. Cada uno guarda una copia de `ruleId`, `ruleName`, `sensorId`,
comparación, umbral, valor que provocó la transición, marca UTC y si se generó dentro de `QuietHours`.

Las horas de silencio no ocultan el evento ni posponen la transición: el motor sigue evaluando y guardando el
evento con `quietHours: true`. T13 debe usar ese campo para no mostrar una notificación nueva en silencio; los
eventos `cleared` deben seguir retirando notificaciones existentes. El estado activo y la espera en curso viven
en memoria: al reiniciar el agente las reglas se evalúan desde cero, pero los eventos ya guardados permanecen.
Los eventos no se eliminan automáticamente.

## Persistencia

La base del agente pasa a `PRAGMA user_version = 3`. La migración conserva `devices`, `audit_log` y
`history_buckets`, y añade `alert_events`:

| Campo | Tipo | Notas |
|---|---|---|
| `id` | `INTEGER` | Clave primaria autoincremental; orden de consulta |
| `rule_id` | `TEXT` | Regla que generó el evento |
| `rule_name` | `TEXT` | Nombre de la regla en ese momento |
| `sensor_id` | `TEXT` | Sensor evaluado |
| `event_kind` | `TEXT` | `Raised` o `Cleared` |
| `comparison` | `TEXT` | `Above` o `Below` |
| `threshold_value` | `REAL` | Umbral de la regla |
| `value` | `REAL` | Valor causante del evento |
| `occurred_at_utc` | `INTEGER` | Epoch en segundos UTC |
| `quiet_hours` | `INTEGER` | 1 si el evento se generó en horas de silencio |

El motor escribe los eventos en lotes en la misma base WAL. Si la escritura falla, los reintenta con las
siguientes muestras y lo registra en el log del agente; el fallo no detiene la telemetría.

## API de eventos

`GET /api/v1/alerts/events` requiere un token válido con permiso `monitor`. Parámetros opcionales:

| Parámetro | Valor | Notas |
|---|---|---|
| `afterId` | entero no negativo | Devuelve solo eventos con `id` mayor; por defecto 0 |
| `limit` | 1–100 | Máximo de eventos; por defecto 50 |

La respuesta contiene `events` ordenados por `id` ascendente y `latestEventId`, el mayor identificador
existente en ese momento:

```json
{
  "events": [
    {
      "id": 12,
      "ruleId": "disk-c-free-bajo",
      "ruleName": "Poco espacio libre en C:",
      "sensorId": "monitoring-volume:C:free_percent",
      "kind": "raised",
      "comparison": "below",
      "threshold": 10,
      "value": 9.4,
      "occurredAtUtc": "2026-12-17T18:00:00+00:00",
      "quietHours": false
    }
  ],
  "latestEventId": 12
}
```

Errores: `400 invalid_alert_query` para parámetros no válidos y `503 alerts_unavailable` si no se puede leer
la base. La API no permite crear ni modificar reglas; la configuración sigue en `appsettings.json`. T12 no
añade push ni conexión WebSocket de alertas: T13 consultará este endpoint con `afterId` para recibir solo lo
que no haya procesado.

## Pruebas

Las pruebas de T12 cubren la configuración y sus límites, la validación de reglas, el motor con sensores y
volúmenes sintéticos, duración, histéresis, cooldown, horas de silencio, datos ausentes, reglas desactivadas,
la migración SQLite y la API autenticada con paginación y permisos.

```powershell
. .\scripts\use-toolchain.ps1
dotnet format .\src\pc\ControlPc.sln --verify-no-changes
dotnet build .\src\pc\ControlPc.sln -c Release -warnaserror
dotnet test .\src\pc\ControlPc.sln -c Release --no-build
```

Las comprobaciones locales de T12 pasan con 179 pruebas .NET: 50 de SensorService, 12 de SensorProbe, 11 de
Core y 106 de DesktopAgent.

Además se ejecutó una instancia temporal del agente con la telemetría real del PC y una regla de prueba sobre
`monitoring-volume:C:free_percent`. Generó el evento `raised` en su base temporal.

En la comprobación con el agente real se arrancó el servicio de sensores y el agente, la base pasó de
`user_version = 2` a `3`, una regla temporal sobre la misma serie generó un evento `raised` y la ruta de
alertas respondió `401` sin token. Después se retiraron la regla y el evento de prueba y se dejó el agente con
la configuración sin reglas.
