package io.github.antoniorb1913.controlpc.dashboard

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal sealed interface DashboardLayoutAction {
    data class Add(
        val type: DashboardCardType,
        val reference: String,
    ) : DashboardLayoutAction

    data class Move(
        val card: DashboardCard,
        val delta: Int,
    ) : DashboardLayoutAction

    data class Resize(
        val card: DashboardCard,
    ) : DashboardLayoutAction

    data class Remove(
        val card: DashboardCard,
    ) : DashboardLayoutAction
}

internal class DashboardLayoutManager(
    private val store: DashboardLayoutStore,
    private val scope: CoroutineScope,
    private val onLayoutChanged: (DashboardLayout) -> Unit,
    private val onLoaded: () -> Unit,
    private val onLoadError: () -> Unit,
    private val onSaveError: () -> Unit,
) {
    private var customLayout: DashboardLayout? = null
    private var groups: List<DashboardGroup> = emptyList()
    private var volumes: List<DashboardVolume> = emptyList()
    private var currentLayout = DashboardLayout()
    private var loaded = false
    private val saveMutex = Mutex()

    fun load() {
        scope.launch {
            var loadFailed = false
            val stored =
                try {
                    withContext(Dispatchers.IO) { store.load() }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    loadFailed = true
                    null
                }

            customLayout = stored
            loaded = true
            currentLayout = resolveDashboardLayout(customLayout, groups, volumes)
            onLoaded()
            onLayoutChanged(currentLayout)
            if (loadFailed) {
                onLoadError()
            }
        }
    }

    fun updateData(
        newGroups: List<DashboardGroup>,
        newVolumes: List<DashboardVolume>,
    ): DashboardLayout {
        groups = newGroups
        volumes = newVolumes
        currentLayout = resolveDashboardLayout(customLayout, groups, volumes)
        return currentLayout
    }

    fun handle(action: DashboardLayoutAction) {
        if (!loaded) {
            return
        }

        val updated = reduce(action)
        if (updated == currentLayout) {
            return
        }

        customLayout = updated
        currentLayout = updated
        onLayoutChanged(updated)
        persist(updated)
    }

    private fun reduce(action: DashboardLayoutAction): DashboardLayout =
        when (action) {
            is DashboardLayoutAction.Add -> {
                currentLayout.add(
                    DashboardCard(
                        type = action.type,
                        reference = action.reference,
                        wide = action.type == DashboardCardType.Volume,
                    ),
                )
            }

            is DashboardLayoutAction.Move -> {
                currentLayout.move(
                    type = action.card.type,
                    reference = action.card.reference,
                    delta = action.delta,
                )
            }

            is DashboardLayoutAction.Resize -> {
                currentLayout.toggleSize(
                    type = action.card.type,
                    reference = action.card.reference,
                )
            }

            is DashboardLayoutAction.Remove -> {
                currentLayout.remove(
                    type = action.card.type,
                    reference = action.card.reference,
                )
            }
        }

    private fun persist(layout: DashboardLayout) {
        scope.launch {
            try {
                saveMutex.withLock {
                    withContext(Dispatchers.IO) { store.save(layout) }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                onSaveError()
            }
        }
    }
}
