package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import io.github.antoniorb1913.controlpc.qr.QrCodeAnalyzer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal class QrCameraSession(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val onQrScanned: (String) -> Unit,
    private val onCameraError: () -> Unit,
) {
    private val active = AtomicBoolean(true)
    private val analyzerExecutor = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    private var cameraProvider: ProcessCameraProvider? = null

    fun start() {
        previewView.post {
            if (active.get()) {
                cameraProviderFuture.addListener(Runnable { bindCamera() }, mainExecutor)
            }
        }
    }

    fun dispose() {
        active.set(false)
        cameraProvider?.unbindAll()
        analyzerExecutor.shutdown()
    }

    private fun bindCamera() {
        if (!active.get()) {
            return
        }

        try {
            val provider = cameraProviderFuture.get()
            val preview =
                Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
            val analysis =
                ImageAnalysis
                    .Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()
                    .also {
                        it.setAnalyzer(
                            analyzerExecutor,
                            QrCodeAnalyzer { content ->
                                if (active.get()) {
                                    mainExecutor.execute {
                                        if (active.get()) {
                                            onQrScanned(content)
                                        }
                                    }
                                }
                            },
                        )
                    }

            provider.unbindAll()
            cameraProvider = provider
            provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis,
            )
        } catch (_: Exception) {
            if (active.get()) {
                onCameraError()
            }
        }
    }
}
