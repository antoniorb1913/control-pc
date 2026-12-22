package io.github.antoniorb1913.controlpc.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

@Composable
internal fun PortraitHeaderSpacing(modifier: Modifier = Modifier) {
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT) {
        Spacer(modifier = modifier.height(PORTRAIT_HEADER_EXTRA_GAP))
    }
}

private val PORTRAIT_HEADER_EXTRA_GAP = 12.dp
