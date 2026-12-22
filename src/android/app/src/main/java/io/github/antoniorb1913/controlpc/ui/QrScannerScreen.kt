package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun QrScannerScreen(
    onQrScanned: (String) -> Unit,
    onCancel: () -> Unit,
    onCameraError: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { createPreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        val session =
            QrCameraSession(
                context = context,
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                onQrScanned = onQrScanned,
                onCameraError = onCameraError,
            )
        session.start()
        onDispose {
            session.dispose()
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        ScannerCameraPreview(previewView)
        ScannerOverlay(onCancel)
    }
}

private fun createPreviewView(context: Context): PreviewView =
    PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        keepScreenOn = true
    }

@Composable
private fun ScannerCameraPreview(previewView: PreviewView) {
    val previewDescription = stringResource(R.string.scanner_preview_description)

    AndroidView(
        factory = { previewView },
        modifier =
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = previewDescription },
    )
}

@Composable
private fun ScannerOverlay(onCancel: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
        ) {
            Text(
                text = stringResource(R.string.scanner_title),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.scanner_instruction),
                modifier = Modifier.padding(top = 4.dp),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Box(
            modifier =
                Modifier
                    .size(250.dp)
                    .border(
                        width = 3.dp,
                        color = Color.White,
                        shape = RoundedCornerShape(20.dp),
                    ).align(Alignment.Center),
        )

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .align(Alignment.BottomCenter),
        ) {
            InteriorPrimaryButton(
                text = stringResource(R.string.scanner_cancel),
                onClick = onCancel,
                accent = ControlPcColors.DashboardBlue,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
