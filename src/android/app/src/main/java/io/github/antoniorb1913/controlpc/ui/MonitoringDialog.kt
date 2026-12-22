package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    heightFraction: Float = DIALOG_HEIGHT_FRACTION,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(DIALOG_OUTER_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(DIALOG_WIDTH_FRACTION)
                        .widthIn(max = DIALOG_MAX_WIDTH)
                        .fillMaxHeight(heightFraction)
                        .interiorGlassPanel(
                            accent = ControlPcColors.MonitorAccent,
                            cornerRadius = DIALOG_CORNER_RADIUS,
                        ),
            ) {
                CompositionLocalProvider(LocalContentColor provides ControlPcColors.TextPrimary) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        MonitoringDialogHeader(title)
                        Column(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = DIALOG_HORIZONTAL_PADDING),
                            verticalArrangement = Arrangement.spacedBy(DIALOG_CONTENT_GAP),
                            content = content,
                        )
                        HorizontalDivider(color = ControlPcColors.Border)
                        MonitoringDialogActions(actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitoringDialogHeader(title: String) {
    Text(
        text = title,
        modifier =
            Modifier.padding(
                start = DIALOG_HORIZONTAL_PADDING,
                top = DIALOG_TITLE_TOP_PADDING,
                end = DIALOG_HORIZONTAL_PADDING,
                bottom = DIALOG_TITLE_BOTTOM_PADDING,
            ),
        style = MaterialTheme.typography.titleLarge,
        color = ControlPcColors.TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MonitoringDialogActions(actions: @Composable RowScope.() -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = DIALOG_ACTIONS_HORIZONTAL_PADDING),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        content = actions,
    )
}

private val DIALOG_OUTER_PADDING = 12.dp
private val DIALOG_HORIZONTAL_PADDING = 24.dp
private val DIALOG_TITLE_TOP_PADDING = 16.dp
private val DIALOG_TITLE_BOTTOM_PADDING = 6.dp
private val DIALOG_ACTIONS_HORIZONTAL_PADDING = 12.dp
private val DIALOG_CONTENT_GAP = 10.dp
private val DIALOG_MAX_WIDTH = 680.dp
private val DIALOG_CORNER_RADIUS = 22.dp
private const val DIALOG_WIDTH_FRACTION = 0.86f
private const val DIALOG_HEIGHT_FRACTION = 0.86f
