package io.github.antoniorb1913.controlpc.discovery

import android.net.nsd.NsdServiceInfo
import android.os.Build
import io.github.antoniorb1913.controlpc.AppContract
import io.github.antoniorb1913.controlpc.network.isPrivateIpv4
import io.github.antoniorb1913.controlpc.network.isValidPort
import java.net.InetAddress

internal fun buildDiscoveredPc(serviceInfo: NsdServiceInfo): DiscoveredPc? {
    val name = serviceInfo.serviceName
    val prefix = fingerprintPrefixFromServiceName(name)
    val apiVersion = readAttribute(serviceInfo, "api")
    val serviceVersion = readAttribute(serviceInfo, "v")
    val host = findPrivateIpv4(serviceInfo)
    val validPrefix = prefix != null
    val validAttributes =
        apiVersion == AppContract.API_VERSION &&
            serviceVersion == AppContract.QR_VERSION
    val validHost = host != null && isValidPort(serviceInfo.port)
    val valid = validPrefix && validAttributes && validHost

    if (!valid) {
        return null
    }

    return DiscoveredPc(
        serviceName = name,
        host = host,
        port = serviceInfo.port,
        apiVersion = apiVersion,
        fingerprintPrefix = prefix,
    )
}

@Suppress("DEPRECATION")
private fun findPrivateIpv4(serviceInfo: NsdServiceInfo): String? {
    val addresses: List<InetAddress> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            serviceInfo.hostAddresses
        } else {
            listOfNotNull(serviceInfo.host)
        }

    return addresses
        .firstOrNull { isPrivateIpv4(it.hostAddress.orEmpty()) }
        ?.hostAddress
}

private fun readAttribute(
    serviceInfo: NsdServiceInfo,
    key: String,
): String? =
    serviceInfo.attributes[key]
        ?.toString(Charsets.UTF_8)
        ?.takeIf { it.isNotEmpty() }
