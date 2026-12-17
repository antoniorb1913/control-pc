package io.github.antoniorb1913.controlpc.monitoring

internal class MonitoringReducer(
    private val newId: () -> String,
) {
    fun reduce(
        document: MonitoringDocument,
        action: MonitoringAction,
    ): MonitoringDocument? =
        when (action) {
            is MonitoringAction.SelectProfile ->
                if (document.profiles.none { it.id == action.profileId }) {
                    null
                } else {
                    document.copy(selectedProfileId = action.profileId)
                }
            is MonitoringAction.AddProfile -> addProfile(document, action)
            is MonitoringAction.RenameProfile -> renameProfile(document, action)
            MonitoringAction.DeleteProfile -> deleteSelectedProfile(document)
            is MonitoringAction.AddChart -> addChart(document, action)
            is MonitoringAction.UpdateChart -> updateChart(document, action)
            is MonitoringAction.RemoveChart -> removeChart(document, action)
            is MonitoringAction.MoveChart -> moveChart(document, action)
            is MonitoringAction.ResizeChart -> resizeChart(document, action)
            is MonitoringAction.ConvertToFreeLayout -> convertToFreeLayout(document, action)
            is MonitoringAction.UpdateChartBounds -> updateChartBounds(document, action)
        }

    private fun addProfile(
        document: MonitoringDocument,
        action: MonitoringAction.AddProfile,
    ): MonitoringDocument? {
        val name = action.name.trim()
        val nameTaken = document.profiles.any { it.name.equals(name, ignoreCase = true) }
        val canAdd =
            isValidMonitoringProfileName(name) &&
                !nameTaken &&
                document.profiles.size < MONITORING_MAX_PROFILES
        return if (!canAdd) {
            null
        } else {
            val profileId =
                generateUniqueMonitoringId(
                    existing = document.profiles.mapTo(mutableSetOf()) { it.id },
                    newId = newId,
                )
            val profile = MonitoringProfile(id = profileId, name = name)
            document.copy(
                profiles = document.profiles + profile,
                selectedProfileId = profileId,
            )
        }
    }

    private fun deleteSelectedProfile(document: MonitoringDocument): MonitoringDocument? {
        val selectedId = document.selectedProfileId
        val index = selectedId?.let { id -> document.profiles.indexOfFirst { it.id == id } } ?: -1
        return if (selectedId == null || document.profiles.size <= 1 || index < 0) {
            null
        } else {
            val remaining = document.profiles.filterNot { it.id == selectedId }
            val nextSelected = remaining[index.coerceAtMost(remaining.lastIndex)]
            document.copy(
                profiles = remaining,
                selectedProfileId = nextSelected.id,
            )
        }
    }

    private fun renameProfile(
        document: MonitoringDocument,
        action: MonitoringAction.RenameProfile,
    ): MonitoringDocument? {
        val name = action.name.trim()
        val profile = document.profiles.firstOrNull { it.id == action.profileId } ?: return null
        val nameTaken =
            document.profiles.any {
                it.id != action.profileId && it.name.equals(name, ignoreCase = true)
            }
        return when {
            !isValidMonitoringProfileName(name) || nameTaken -> null
            profile.name == name -> null
            else ->
                document.copy(
                    profiles =
                        document.profiles.map {
                            if (it.id == profile.id) profile.copy(name = name) else it
                        },
                )
        }
    }

    private fun addChart(
        document: MonitoringDocument,
        action: MonitoringAction.AddChart,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document)
        val sensorId = action.sensorId.trim()
        return if (profile == null ||
            !isValidMonitoringSensorId(sensorId) ||
            profile.charts.size >= MONITORING_MAX_CHARTS_PER_PROFILE
        ) {
            null
        } else {
            val existingIds = profile.charts.mapTo(mutableSetOf()) { it.id }
            val requestedId = action.chartId?.trim()
            val chartId =
                if (requestedId == null) {
                    generateUniqueMonitoringId(existingIds, newId)
                } else if (isValidMonitoringId(requestedId) && requestedId !in existingIds) {
                    requestedId
                } else {
                    return null
                }
            val chart =
                MonitoringChart(
                    id = chartId,
                    sensorId = sensorId,
                    rangeMin = action.rangeMin,
                    rangeMax = action.rangeMax,
                    bounds = if (profile.freeLayout) defaultMonitoringFreeBounds(profile.charts) else null,
                )
            if (isValidMonitoringChart(chart)) {
                replaceSelectedProfile(document, profile.copy(charts = profile.charts + chart))
            } else {
                null
            }
        }
    }

    private fun updateChart(
        document: MonitoringDocument,
        action: MonitoringAction.UpdateChart,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document)
        val chart = action.chart
        val index = profile?.charts?.indexOfFirst { it.id == chart.id } ?: -1
        val layoutConsistent =
            profile != null && index >= 0 && (chart.bounds != null) == profile.freeLayout
        return if (profile == null || !layoutConsistent || !isValidMonitoringChart(chart)) {
            null
        } else {
            val charts = profile.charts.toMutableList()
            charts[index] = chart
            replaceSelectedProfile(document, profile.copy(charts = charts))
        }
    }

    private fun removeChart(
        document: MonitoringDocument,
        action: MonitoringAction.RemoveChart,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document)
        return if (profile == null || profile.charts.none { it.id == action.chartId }) {
            null
        } else {
            replaceSelectedProfile(
                document,
                profile.copy(charts = profile.charts.filterNot { it.id == action.chartId }),
            )
        }
    }

    private fun moveChart(
        document: MonitoringDocument,
        action: MonitoringAction.MoveChart,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document)
        return if (profile == null || profile.freeLayout) {
            null
        } else {
            val fromIndex = profile.charts.indexOfFirst { it.id == action.chartId }
            if (fromIndex < 0 ||
                action.targetIndex !in profile.charts.indices ||
                action.targetIndex == fromIndex
            ) {
                null
            } else {
                val charts = profile.charts.toMutableList()
                val chart = charts.removeAt(fromIndex)
                charts.add(action.targetIndex, chart)
                replaceSelectedProfile(document, profile.copy(charts = charts, manualLayout = true))
            }
        }
    }

    private fun resizeChart(
        document: MonitoringDocument,
        action: MonitoringAction.ResizeChart,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document)
        val chart = profile?.charts?.firstOrNull { it.id == action.chartId }
        return if (profile == null || profile.freeLayout || chart == null) {
            null
        } else if (action.widthUnits !in MONITORING_MIN_CHART_UNITS..MONITORING_MAX_CHART_UNITS ||
            action.heightUnits !in MONITORING_MIN_CHART_UNITS..MONITORING_MAX_CHART_UNITS
        ) {
            null
        } else if (chart.widthUnits == action.widthUnits && chart.heightUnits == action.heightUnits) {
            null
        } else {
            replaceSelectedProfile(
                document,
                profile.copy(
                    charts =
                        profile.charts.map {
                            if (it.id == action.chartId) {
                                it.copy(
                                    widthUnits = action.widthUnits,
                                    heightUnits = action.heightUnits,
                                )
                            } else {
                                it
                            }
                        },
                    manualLayout = true,
                ),
            )
        }
    }

    private fun convertToFreeLayout(
        document: MonitoringDocument,
        action: MonitoringAction.ConvertToFreeLayout,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document) ?: return null
        val charts =
            profile.charts.mapNotNull { chart ->
                action.boundsByChartId[chart.id]?.let { chart.copy(bounds = it) }
            }
        return when {
            profile.freeLayout || profile.charts.isEmpty() -> null
            action.boundsByChartId.keys != profile.charts.map { it.id }.toSet() -> null
            charts.size != profile.charts.size -> null
            !charts.all(::isValidMonitoringChart) -> null
            else ->
                replaceSelectedProfile(
                    document,
                    profile.copy(
                        charts = charts,
                        manualLayout = true,
                        freeLayout = true,
                    ),
                )
        }
    }

    private fun updateChartBounds(
        document: MonitoringDocument,
        action: MonitoringAction.UpdateChartBounds,
    ): MonitoringDocument? {
        val profile = selectedMonitoringProfile(document)
        val chart = profile?.charts?.firstOrNull { it.id == action.chartId }
        if (profile == null || chart == null) {
            return null
        }
        return when {
            !profile.freeLayout -> null
            !isValidMonitoringChartBounds(action.bounds) || chart.bounds == action.bounds -> null
            else -> {
                val updated = chart.copy(bounds = action.bounds)
                if (isValidMonitoringChart(updated)) {
                    replaceSelectedProfile(
                        document,
                        profile.copy(
                            charts = profile.charts.map { if (it.id == chart.id) updated else it },
                            manualLayout = true,
                        ),
                    )
                } else {
                    null
                }
            }
        }
    }
}

private fun replaceSelectedProfile(
    document: MonitoringDocument,
    profile: MonitoringProfile,
): MonitoringDocument? {
    val selectedId = document.selectedProfileId ?: return null
    return document.copy(
        profiles =
            document.profiles.map {
                if (it.id == selectedId) profile else it
            },
    )
}

internal fun selectedMonitoringProfile(document: MonitoringDocument): MonitoringProfile? =
    document.profiles.firstOrNull { it.id == document.selectedProfileId }

internal fun generateUniqueMonitoringId(
    existing: Set<String>,
    newId: () -> String,
): String {
    repeat(ID_GENERATION_ATTEMPTS) {
        val candidate = newId()
        if (isValidMonitoringId(candidate) && candidate !in existing) {
            return candidate
        }
    }
    error("No se pudo generar un identificador único para la monitorización.")
}

private const val ID_GENERATION_ATTEMPTS = 3
