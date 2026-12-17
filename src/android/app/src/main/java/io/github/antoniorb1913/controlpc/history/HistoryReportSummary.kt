package io.github.antoniorb1913.controlpc.history

internal fun buildHistoryReport(
    pcName: String,
    request: HistoryReportRequest,
    resolutionSeconds: Int,
    seriesBySensor: Map<String, HistorySeries>,
    generatedAtMillis: Long,
): HistoryReport =
    HistoryReport(
        pcName = pcName,
        fromUtcMillis = request.fromUtcMillis,
        toUtcMillis = request.toUtcMillis,
        resolutionSeconds = resolutionSeconds,
        generatedAtMillis = generatedAtMillis,
        rows =
            request.sensors.map { sensor ->
                summarizeHistorySensor(sensor, seriesBySensor[sensor.id]?.points.orEmpty())
            },
    )

private fun summarizeHistorySensor(
    sensor: HistoryReportSensorInfo,
    points: List<HistoryPoint>,
): HistoryReportRow {
    if (points.isEmpty()) {
        return HistoryReportRow(
            sensor = sensor,
            hasData = false,
            minimum = null,
            maximum = null,
            average = null,
            peakUtcMillis = null,
        )
    }

    var peak = points.first()
    points.forEach { point ->
        if (point.maximum > peak.maximum) {
            peak = point
        }
    }

    val totalSamples = points.sumOf { point -> point.sampleCount.toLong() }
    val average =
        if (totalSamples > 0L) {
            points.sumOf { point -> point.average * point.sampleCount } / totalSamples.toDouble()
        } else {
            points.sumOf { point -> point.average } / points.size
        }

    return HistoryReportRow(
        sensor = sensor,
        hasData = true,
        minimum = points.minOf { point -> point.minimum },
        maximum = points.maxOf { point -> point.maximum },
        average = average,
        peakUtcMillis = peak.startUtcMillis,
    )
}
