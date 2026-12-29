package com.example.vpn

import com.example.data.ConnectionState
import com.example.data.RoutingMode
import com.example.data.TrafficSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TunnelRuntimeState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val connectedAtMillis: Long = 0L,
    val activeServerName: String = "",
    val activeServerProtocol: String = "",
    val effectiveMode: RoutingMode = RoutingMode.CONFIG,
    val networkLabel: String = "Wi-Fi",
    val localHttpPort: Int = 10808,
    val localSocksPort: Int = 10809,
    val statusMessage: String? = null,
    val traffic: TrafficSnapshot = TrafficSnapshot(),
)

object TunnelStateHolder {
    private val _state = MutableStateFlow(TunnelRuntimeState())
    val state: StateFlow<TunnelRuntimeState> = _state.asStateFlow()

    fun setState(
        connectionState: ConnectionState,
        serverName: String = _state.value.activeServerName,
        protocol: String = _state.value.activeServerProtocol,
        effectiveMode: RoutingMode = _state.value.effectiveMode,
        localHttpPort: Int = _state.value.localHttpPort,
        localSocksPort: Int = _state.value.localSocksPort,
        message: String? = null,
    ) {
        _state.update { current ->
            current.copy(
                connectionState = connectionState,
                connectedAtMillis = when (connectionState) {
                    ConnectionState.CONNECTED -> if (current.connectedAtMillis > 0L) current.connectedAtMillis else System.currentTimeMillis()
                    ConnectionState.DISCONNECTED, ConnectionState.ERROR -> 0L
                    else -> current.connectedAtMillis
                },
                activeServerName = serverName,
                activeServerProtocol = protocol,
                effectiveMode = effectiveMode,
                localHttpPort = localHttpPort,
                localSocksPort = localSocksPort,
                statusMessage = message,
                traffic = if (connectionState == ConnectionState.DISCONNECTED) {
                    TrafficSnapshot()
                } else current.traffic,
            )
        }
    }

    fun updateNetworkLabel(label: String, effectiveMode: RoutingMode) {
        _state.update { it.copy(networkLabel = label, effectiveMode = effectiveMode) }
    }

    fun recordRequestCount(policy: String) {
        _state.update { current ->
            val t = current.traffic
            val updated = when (policy.uppercase()) {
                "PROXY" -> t.copy(proxyRequests = t.proxyRequests + 1)
                "REJECT" -> t.copy(rejectedRequests = t.rejectedRequests + 1)
                else -> t.copy(directRequests = t.directRequests + 1)
            }
            current.copy(traffic = updated)
        }
    }

    fun pushTrafficSample(
        upPerSec: Long,
        downPerSec: Long,
        sessionUp: Long,
        sessionDown: Long,
        isWifi: Boolean,
        deltaTotal: Long,
    ) {
        _state.update { current ->
            val t = current.traffic
            val nextUpHistory = (t.uploadHistory.drop(1) + upPerSec)
            val nextDownHistory = (t.downloadHistory.drop(1) + downPerSec)
            current.copy(
                traffic = t.copy(
                    uploadBytesPerSec = upPerSec,
                    downloadBytesPerSec = downPerSec,
                    sessionUploadBytes = sessionUp,
                    sessionDownloadBytes = sessionDown,
                    wifiBytes = if (isWifi) t.wifiBytes + deltaTotal else t.wifiBytes,
                    cellularBytes = if (!isWifi) t.cellularBytes + deltaTotal else t.cellularBytes,
                    uploadHistory = nextUpHistory,
                    downloadHistory = nextDownHistory,
                )
            )
        }
    }
}
