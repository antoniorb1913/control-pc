package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardCard
import io.github.antoniorb1913.controlpc.dashboard.DashboardCardType
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayout
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayoutAction
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume

@Composable
internal fun DashboardEditorScreen(
    state: ControlPcUiState,
    onBack: () -> Unit,
    onAction: (DashboardLayoutAction) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    val volumesById = remember(state.dashboardVolumes) { state.dashboardVolumes.associateBy { it.id } }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DashboardEditorHeader(onBack)
            }

            state.message?.let { message ->
                item {
                    NoticeCard(message = message, onDismiss = onDismissMessage)
                }
            }

            if (!state.dashboardLayoutLoaded) {
                item {
                    LoadingCard()
                }
            } else {
                item {
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.dashboard_add_card))
                    }
                }

                dashboardCardItems(
                    state = state,
                    volumesById = volumesById,
                    onAction = onAction,
                )
            }
        }
    }

    if (showAddDialog) {
        DashboardAddDialog(
            groups = state.dashboardGroups,
            volumes = state.dashboardVolumes,
            existingCards = state.dashboardLayout,
            onAddCard = { type, reference ->
                onAction(DashboardLayoutAction.Add(type, reference))
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@Composable
private fun DashboardEditorHeader(onBack: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.dashboard_back_to_panel))
        }
        Text(
            text = stringResource(R.string.dashboard_edit_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.dashboard_edit_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun LazyListScope.dashboardCardItems(
    state: ControlPcUiState,
    volumesById: Map<String, DashboardVolume>,
    onAction: (DashboardLayoutAction) -> Unit,
) {
    if (state.dashboardLayout.cards.isEmpty()) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.dashboard_editor_empty),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    } else {
        itemsIndexed(
            items = state.dashboardLayout.cards,
            key = { _, card -> card.stableKey },
        ) { index, card ->
            val title =
                when (card.type) {
                    DashboardCardType.Group -> dashboardGroupLabel(card.reference)
                    DashboardCardType.Volume -> {
                        dashboardVolumeTitle(
                            volume = volumesById[card.reference],
                            reference = card.reference,
                        )
                    }
                }
            DashboardEditorCard(
                card = card,
                title = title,
                index = index,
                count = state.dashboardLayout.cards.size,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun DashboardEditorCard(
    card: DashboardCard,
    title: String,
    index: Int,
    count: Int,
    onAction: (DashboardLayoutAction) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        if (card.wide) {
                            R.string.dashboard_card_size_wide
                        } else {
                            R.string.dashboard_card_size_compact
                        },
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
            ) {
                EditorButton(
                    label = stringResource(R.string.dashboard_card_up),
                    enabled = index > 0,
                    onClick = { onAction(DashboardLayoutAction.Move(card, -1)) },
                )
                EditorButton(
                    label = stringResource(R.string.dashboard_card_down),
                    enabled = index < count - 1,
                    onClick = { onAction(DashboardLayoutAction.Move(card, 1)) },
                )
                EditorButton(
                    label =
                        stringResource(
                            if (card.wide) {
                                R.string.dashboard_card_shrink
                            } else {
                                R.string.dashboard_card_expand
                            },
                        ),
                    enabled = true,
                    onClick = { onAction(DashboardLayoutAction.Resize(card)) },
                )
                EditorButton(
                    label = stringResource(R.string.dashboard_card_remove),
                    enabled = true,
                    onClick = { onAction(DashboardLayoutAction.Remove(card)) },
                )
            }
        }
    }
}

@Composable
private fun EditorButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = HORIZONTAL_BUTTON_PADDING),
    ) {
        Text(label)
    }
}

@Composable
private fun DashboardAddDialog(
    groups: List<DashboardGroup>,
    volumes: List<DashboardVolume>,
    existingCards: DashboardLayout,
    onAddCard: (DashboardCardType, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val availableGroups =
        groups.filter { group ->
            !existingCards.contains(DashboardCardType.Group, group.id)
        }
    val availableVolumes =
        volumes.filter { volume ->
            !existingCards.contains(DashboardCardType.Volume, volume.id)
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_add_card)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (availableGroups.isEmpty() && availableVolumes.isEmpty()) {
                    Text(stringResource(R.string.dashboard_add_empty))
                }

                if (availableGroups.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.dashboard_add_groups_section),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    availableGroups.forEach { group ->
                        AddOptionRow(
                            title = dashboardGroupLabel(group.id),
                            onAdd = { onAddCard(DashboardCardType.Group, group.id) },
                        )
                    }
                }

                if (availableVolumes.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.dashboard_add_volumes_section),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    availableVolumes.forEach { volume ->
                        AddOptionRow(
                            title = dashboardVolumeTitle(volume = volume, reference = volume.id),
                            onAdd = { onAddCard(DashboardCardType.Volume, volume.id) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dismiss))
            }
        },
    )
}

@Composable
private fun AddOptionRow(
    title: String,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onAdd) {
            Text(stringResource(R.string.dashboard_add_option))
        }
    }
}

private val HORIZONTAL_BUTTON_PADDING: Dp = 8.dp
