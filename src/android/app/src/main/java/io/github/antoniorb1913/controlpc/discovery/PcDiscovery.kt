package io.github.antoniorb1913.controlpc.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import io.github.antoniorb1913.controlpc.AppContract
import java.util.Locale

internal data class DiscoveredPc(
    val serviceName: String,
    val host: String,
    val port: Int,
    val apiVersion: String,
    val fingerprintPrefix: String,
)

internal enum class PcDiscoveryError {
    Unavailable,
    PermissionDenied,
    StartFailed,
}

internal fun fingerprintPrefixFromServiceName(serviceName: String): String? {
    val prefix = serviceName.trim().substringAfterLast(' ')

    val valid =
        prefix.length == AppContract.FINGERPRINT_PREFIX_LENGTH &&
            prefix.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }

    if (!valid) {
        return null
    }

    return prefix.lowercase(Locale.ROOT)
}

internal fun matchesPairing(
    discovered: DiscoveredPc,
    fingerprint: String,
): Boolean =
    discovered.apiVersion == AppContract.API_VERSION &&
        discovered.fingerprintPrefix == fingerprint.take(AppContract.FINGERPRINT_PREFIX_LENGTH)

internal class PcDiscovery(
    context: Context,
    private val onServicesChanged: (List<DiscoveredPc>) -> Unit,
    private val onError: (PcDiscoveryError) -> Unit,
) {
    private val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var session: DiscoverySession? = null

    fun start() {
        stop()

        val manager = nsdManager

        if (manager == null) {
            onError(PcDiscoveryError.Unavailable)
            return
        }

        val newSession = DiscoverySession(manager)
        session = newSession
        newSession.start()
    }

    fun stop() {
        session?.stop()
        session = null
    }

    private inner class DiscoverySession(
        private val manager: NsdManager,
    ) {
        private val handler = Handler(Looper.getMainLooper())
        private val foundServices = mutableSetOf<String>()
        private val resolvedServices = linkedMapOf<String, DiscoveredPc>()
        private val pendingResolutions = ArrayDeque<NsdServiceInfo>()
        private var activeResolution: String? = null
        private var listener: NsdManager.DiscoveryListener? = null
        private var active = true

        fun start() {
            val discoveryListener = discoveryListener()
            listener = discoveryListener

            try {
                manager.discoverServices(
                    AppContract.MDNS_SERVICE_TYPE,
                    NsdManager.PROTOCOL_DNS_SD,
                    discoveryListener,
                )
            } catch (_: SecurityException) {
                deactivate(PcDiscoveryError.PermissionDenied)
            } catch (_: IllegalArgumentException) {
                deactivate(PcDiscoveryError.StartFailed)
            }
        }

        fun stop() {
            if (!active) {
                return
            }

            active = false
            pendingResolutions.clear()
            foundServices.clear()
            resolvedServices.clear()
            activeResolution = null
            onServicesChanged(emptyList())

            try {
                listener?.let(manager::stopServiceDiscovery)
            } catch (_: IllegalArgumentException) {
                // La sesión ya estaba detenida.
            }

            listener = null
        }

        private fun discoveryListener(): NsdManager.DiscoveryListener =
            object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    // El inicio correcto no cambia la lista.
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    // El cierre lo controla stop().
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    postIfActive {
                        enqueueResolution(serviceInfo)
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    postIfActive {
                        val name = serviceInfo.serviceName
                        foundServices.remove(name)
                        resolvedServices.remove(name)
                        publishServices()
                    }
                }

                override fun onStartDiscoveryFailed(
                    serviceType: String,
                    errorCode: Int,
                ) {
                    postIfActive {
                        deactivate(PcDiscoveryError.StartFailed)
                    }
                }

                override fun onStopDiscoveryFailed(
                    serviceType: String,
                    errorCode: Int,
                ) {
                    // No hay nada que reintentar: la sesión ya está detenida.
                }
            }

        private fun enqueueResolution(serviceInfo: NsdServiceInfo) {
            val name = serviceInfo.serviceName

            if (!foundServices.add(name)) {
                return
            }

            if (resolvedServices.containsKey(name) || activeResolution == name) {
                return
            }

            pendingResolutions.addLast(serviceInfo)
            resolveNext()
        }

        @Suppress("DEPRECATION")
        private fun resolveNext() {
            if (!active || activeResolution != null) {
                return
            }

            val serviceInfo = pendingResolutions.removeFirstOrNull() ?: return
            activeResolution = serviceInfo.serviceName

            try {
                manager.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(
                            failedInfo: NsdServiceInfo,
                            errorCode: Int,
                        ) {
                            postIfActive {
                                finishResolution(failedInfo.serviceName)
                            }
                        }

                        override fun onServiceResolved(resolvedInfo: NsdServiceInfo) {
                            postIfActive {
                                finishResolution(resolvedInfo.serviceName)
                                acceptResolvedService(resolvedInfo)
                            }
                        }
                    },
                )
            } catch (_: SecurityException) {
                activeResolution = null
                deactivate(PcDiscoveryError.PermissionDenied)
            } catch (_: IllegalArgumentException) {
                activeResolution = null
                resolveNext()
            }
        }

        private fun finishResolution(serviceName: String) {
            if (activeResolution == serviceName) {
                activeResolution = null
            }

            resolveNext()
        }

        private fun acceptResolvedService(serviceInfo: NsdServiceInfo) {
            val name = serviceInfo.serviceName

            if (foundServices.contains(name)) {
                buildDiscoveredPc(serviceInfo)?.let { discovered ->
                    resolvedServices[discovered.serviceName] = discovered
                    publishServices()
                }
            }
        }

        private fun publishServices() {
            onServicesChanged(
                resolvedServices.values.sortedBy { it.serviceName },
            )
        }

        private fun postIfActive(action: () -> Unit) {
            handler.post {
                if (active) {
                    action()
                }
            }
        }

        private fun deactivate(error: PcDiscoveryError) {
            if (!active) {
                return
            }

            active = false
            session = null
            onError(error)

            try {
                listener?.let(manager::stopServiceDiscovery)
            } catch (_: IllegalArgumentException) {
                // La sesión ya no estaba activa en el sistema.
            }
        }
    }
}
