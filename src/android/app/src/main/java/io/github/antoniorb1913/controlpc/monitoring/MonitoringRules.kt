package io.github.antoniorb1913.controlpc.monitoring

import java.util.Locale

internal fun isValidMonitoringId(value: String): Boolean =
    value.isNotBlank() && value.length <= MONITORING_MAX_ID_LENGTH

internal fun isValidMonitoringSensorId(value: String): Boolean =
    value.isNotBlank() && value.length <= MONITORING_MAX_SENSOR_ID_LENGTH

internal fun isValidMonitoringProfileName(value: String): Boolean =
    value.isNotBlank() && value.length <= MONITORING_MAX_PROFILE_NAME_LENGTH

internal fun isValidMonitoringChart(chart: MonitoringChart): Boolean {
    val boundsValid = chart.bounds?.let(::isValidMonitoringChartBounds) ?: true
    return isValidMonitoringChartFields(chart) &&
        isValidMonitoringChartRange(chart) &&
        isValidMonitoringChartTitle(chart) &&
        boundsValid
}

private fun isValidMonitoringChartFields(chart: MonitoringChart): Boolean =
    isValidMonitoringId(chart.id) &&
        isValidMonitoringSensorId(chart.sensorId) &&
        chart.colorArgb in 0L..MONITORING_MAX_CHART_COLOR_ARGB &&
        chart.widthUnits in MONITORING_MIN_CHART_UNITS..MONITORING_MAX_CHART_UNITS &&
        chart.heightUnits in MONITORING_MIN_CHART_UNITS..MONITORING_MAX_CHART_UNITS

private fun isValidMonitoringChartRange(chart: MonitoringChart): Boolean =
    if (chart.rangeMin != null && chart.rangeMax != null) {
        chart.rangeMin.isFinite() && chart.rangeMax.isFinite() && chart.rangeMin < chart.rangeMax
    } else {
        (chart.rangeMin == null || chart.rangeMin.isFinite()) &&
            (chart.rangeMax == null || chart.rangeMax.isFinite())
    }

private fun isValidMonitoringChartTitle(chart: MonitoringChart): Boolean {
    val title = chart.title
    return title == null ||
        (title.isNotBlank() && title.length <= MONITORING_MAX_CHART_TITLE_LENGTH)
}

internal fun isValidMonitoringChartBounds(bounds: MonitoringChartBounds): Boolean =
    bounds.left.isFinite() &&
        bounds.top.isFinite() &&
        bounds.width.isFinite() &&
        bounds.height.isFinite() &&
        bounds.left >= 0f &&
        bounds.top >= 0f &&
        bounds.width > 0f &&
        bounds.height > 0f &&
        bounds.left + bounds.width <= 1f + BOUNDS_EPSILON &&
        bounds.top + bounds.height <= 1f + BOUNDS_EPSILON

internal fun validateMonitoringDocument(document: MonitoringDocument) {
    require(document.version == MONITORING_DOCUMENT_VERSION) {
        "La versión de la configuración de monitorización no es compatible."
    }
    require(document.profiles.isNotEmpty()) {
        "La configuración de monitorización no contiene perfiles."
    }
    require(document.profiles.size <= MONITORING_MAX_PROFILES) {
        "La configuración de monitorización tiene demasiados perfiles."
    }

    val profileIds = mutableSetOf<String>()
    val profileNames = mutableSetOf<String>()
    document.profiles.forEach { profile ->
        validateMonitoringProfile(profile, profileIds, profileNames)
    }
    require(document.selectedProfileId in profileIds) {
        "El perfil seleccionado no existe."
    }
}

private fun validateMonitoringProfile(
    profile: MonitoringProfile,
    profileIds: MutableSet<String>,
    profileNames: MutableSet<String>,
) {
    require(isValidMonitoringId(profile.id)) {
        "La configuración contiene un perfil con identificador no válido."
    }
    require(isValidMonitoringProfileName(profile.name)) {
        "La configuración contiene un perfil con un nombre no válido."
    }
    require(profileIds.add(profile.id)) {
        "La configuración contiene perfiles duplicados."
    }
    require(profileNames.add(profile.name.lowercase(Locale.ROOT))) {
        "La configuración contiene nombres de perfil duplicados."
    }
    require(profile.charts.size <= MONITORING_MAX_CHARTS_PER_PROFILE) {
        "La configuración contiene demasiados gráficos."
    }
    val boundsConsistent =
        if (profile.freeLayout) {
            profile.charts.all { it.bounds != null }
        } else {
            profile.charts.none { it.bounds != null }
        }
    require(boundsConsistent) {
        "La configuración contiene posiciones de gráficos no válidas."
    }

    val chartIds = mutableSetOf<String>()
    profile.charts.forEach { chart ->
        require(isValidMonitoringChart(chart)) {
            "La configuración contiene un gráfico no válido."
        }
        require(chartIds.add(chart.id)) {
            "La configuración contiene gráficos duplicados."
        }
    }
}

private const val BOUNDS_EPSILON = 0.001f
