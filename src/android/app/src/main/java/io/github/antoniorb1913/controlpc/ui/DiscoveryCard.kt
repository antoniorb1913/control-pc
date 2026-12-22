package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.discovery.DiscoveredPc
import io.github.antoniorb1913.controlpc.discovery.matchesPairing
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DiscoveryCard(
    discoveredPcs: List<DiscoveredPc>,
    discoveryFailed: Boolean,
    pairing: PairingRecord?,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.DashboardBlue,
                    cornerRadius = DISCOVERY_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(DISCOVERY_CARD_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.discovery_title),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
            )

            when {
                discoveryFailed -> Text(stringResource(R.string.discovery_failed))
                discoveredPcs.isEmpty() -> Text(stringResource(R.string.discovery_searching))
                else -> {
                    discoveredPcs.forEachIndexed { index, pc ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        DiscoveryItem(pc, pairing)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryItem(
    pc: DiscoveredPc,
    pairing: PairingRecord?,
) {
    Text(
        text = pc.serviceName,
        style = MaterialTheme.typography.bodyMedium,
        color = ControlPcColors.TextPrimary,
    )
    Text(
        text = "${pc.host}:${pc.port}",
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
    )

    if (pairing != null && matchesPairing(pc, pairing.fingerprint)) {
        Text(
            text = stringResource(R.string.discovery_paired_label),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.DashboardBlue,
        )
    }
}

private val DISCOVERY_CARD_CORNER_RADIUS = 22.dp
