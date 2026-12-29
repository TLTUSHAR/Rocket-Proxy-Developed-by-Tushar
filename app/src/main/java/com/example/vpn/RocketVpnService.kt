package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.ProxyInfo
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.RocketProxyApp
import com.example.data.AppPreferences
import com.example.data.ConnectionState
import com.example.data.DnsHostEntity
import com.example.data.ProxyServerEntity
import com.example.data.RewriteRuleEntity
import com.example.data.RoutingMode
import com.example.data.RoutingRuleEntity
import com.example.data.TrafficLogEntity
import com.example.data.formatSpeed
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.nio.ByteBuffer

class RocketVpnService : VpnService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ ->
        // Prevent uncaught IO/socket exceptions on background VPN coroutines from crashing the process
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private var tunInterface: ParcelFileDescriptor? = null
    private var localProxyServer: LocalProxyServer? = null
    private var tunnelReaderJob: Job? = null
    private var statsJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile private var currentPrefs: AppPreferences = AppPreferences()
    @Volatile private var currentServer: ProxyServerEntity? = null
    @Volatile private var currentRules: List<RoutingRuleEntity> = emptyList()
    @Volatile private var currentRewrites: List<RewriteRuleEntity> = emptyList()
    @Volatile private var currentHosts: List<DnsHostEntity> = emptyList()
    @Volatile private var activeIsWifi: Boolean = true

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                return START_NOT_STICKY
            }

            else -> {
                startTunnel()
                return START_STICKY
            }
        }
    }

    private fun startTunnel() {
        createNotificationChannel()
        TunnelStateHolder.setState(ConnectionState.CONNECTING, message = "Initializing local rule tunnel…")
        startForegroundWithType(buildNotification("Starting tunnel…"))

        val repo = (application as RocketProxyApp).container.repository
        serviceScope.launch {
            try {
                currentPrefs = repo.preferences.first()
                val activeConfig = repo.getActiveConfigOnce()
                if (activeConfig != null) {
                    currentRules = repo.getRulesOnce(activeConfig.id)
                }
                currentRewrites = repo.getEnabledRewrites()
                currentHosts = repo.getEnabledDnsHosts()
                currentServer = currentPrefs.selectedServerId?.let { repo.getServerById(it) }
                    ?: repo.getAllServersOnce().firstOrNull()

                // Observe live preference / rule updates while tunnel is running
                observeLiveUpdates()
                registerNetworkMonitor()

                val httpPort = currentPrefs.localHttpPort
                val socksPort = currentPrefs.localSocksPort

                localProxyServer?.stop()
                localProxyServer = LocalProxyServer(
                    vpnService = this@RocketVpnService,
                    scope = serviceScope,
                    httpPort = httpPort,
                    socksPort = socksPort,
                    serverProvider = { currentServer },
                    modeProvider = { resolveEffectiveMode() },
                    rulesProvider = { currentRules },
                    rewritesProvider = { currentRewrites },
                    hostsProvider = { currentHosts },
                    adBlockProvider = { currentPrefs.adBlockEnabled },
                    bypassLanProvider = { currentPrefs.bypassLan },
                    onLog = { log ->
                        serviceScope.launch { repo.appendLog(log) }
                    },
                ).also { it.start() }

                val builder = Builder()
                    .setSession("RocketProxy")
                    .setMtu(1500)
                    .addAddress("10.254.0.1", 24)
                    .addDnsServer("1.1.1.1")
                    .addDnsServer("8.8.8.8")

                if (currentPrefs.ipv6Enabled) {
                    runCatching { builder.addAddress("fdfe:dcba:9876::1", 64) }
                }

                // Route traffic safely using Android's HTTP proxy hint on API 29+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    builder.setHttpProxy(ProxyInfo.buildDirectProxy("127.0.0.1", httpPort))
                }
                runCatching { builder.addDisallowedApplication(packageName) }

                tunInterface?.close()
                tunInterface = builder.establish()

                val serverLabel = currentServer?.name ?: "Rule Filter (Direct)"
                val protocolLabel = currentServer?.protocol ?: "LOCAL"
                TunnelStateHolder.setState(
                    connectionState = ConnectionState.CONNECTED,
                    serverName = serverLabel,
                    protocol = protocolLabel,
                    effectiveMode = resolveEffectiveMode(),
                    localHttpPort = httpPort,
                    localSocksPort = socksPort,
                    message = "Local HTTP :$httpPort · SOCKS5 :$socksPort",
                )

                repo.appendLog(
                    TrafficLogEntity(
                        host = "127.0.0.1",
                        port = httpPort,
                        method = "TUNNEL",
                        protocol = "VPN",
                        matchedRule = "SESSION-START",
                        policy = resolveEffectiveMode().name,
                        serverName = serverLabel,
                        status = "ACTIVE",
                        detail = "HTTP :$httpPort / SOCKS5 :$socksPort established",
                    )
                )

                startTunDrainLoop()
                startTrafficSampler()
            } catch (ex: Exception) {
                TunnelStateHolder.setState(
                    ConnectionState.ERROR,
                    message = ex.localizedMessage ?: "Failed to start VPN tunnel",
                )
                stopSelf()
            }
        }
    }

    private fun observeLiveUpdates() {
        val repo = (application as RocketProxyApp).container.repository
        serviceScope.launch {
            repo.preferences.collectLatest { prefs ->
                currentPrefs = prefs
                currentServer = prefs.selectedServerId?.let { repo.getServerById(it) }
                    ?: repo.getAllServersOnce().firstOrNull()
                TunnelStateHolder.updateNetworkLabel(
                    label = if (activeIsWifi) "Wi-Fi" else "Cellular",
                    effectiveMode = resolveEffectiveMode(),
                )
            }
        }
        serviceScope.launch {
            repo.activeConfig.collectLatest { cfg ->
                if (cfg != null) {
                    repo.observeRules(cfg.id).collectLatest { currentRules = it }
                }
            }
        }
        serviceScope.launch {
            repo.rewrites.collectLatest { currentRewrites = it.filter { r -> r.enabled } }
        }
        serviceScope.launch {
            repo.dnsHosts.collectLatest { currentHosts = it.filter { h -> h.enabled } }
        }
    }

    private fun resolveEffectiveMode(): RoutingMode {
        return if (currentPrefs.routingMode == RoutingMode.SCENE) {
            if (activeIsWifi) currentPrefs.sceneWifiMode else currentPrefs.sceneCellularMode
        } else {
            currentPrefs.routingMode
        }
    }

    private fun registerNetworkMonitor() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
        activeIsWifi = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != false
        TunnelStateHolder.updateNetworkLabel(
            if (activeIsWifi) "Wi-Fi" else "Cellular",
            resolveEffectiveMode(),
        )

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                activeIsWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                TunnelStateHolder.updateNetworkLabel(
                    if (activeIsWifi) "Wi-Fi" else "Cellular",
                    resolveEffectiveMode(),
                )
            }
        }
        networkCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    private fun startTunDrainLoop() {
        tunnelReaderJob?.cancel()
        val fd = tunInterface?.fileDescriptor ?: return
        tunnelReaderJob = serviceScope.launch(Dispatchers.IO) {
            val stream = FileInputStream(fd)
            val buffer = ByteBuffer.allocate(32_767)
            while (isActive) {
                val read = runCatching { stream.read(buffer.array()) }.getOrDefault(-1)
                if (read < 0) break
                buffer.clear()
                if (read == 0) delay(25)
            }
        }
    }

    private fun startTrafficSampler() {
        statsJob?.cancel()
        statsJob = serviceScope.launch(Dispatchers.IO) {
            val uid = Process.myUid()
            var lastUidTx = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
            var lastUidRx = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
            var lastProxyUp = 0L
            var lastProxyDown = 0L
            var sessionUp = 0L
            var sessionDown = 0L

            while (isActive) {
                delay(1000L)
                val nowUidTx = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
                val nowUidRx = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
                val nowProxyUp = localProxyServer?.bytesUp?.get() ?: 0L
                val nowProxyDown = localProxyServer?.bytesDown?.get() ?: 0L

                val dUp = ((nowUidTx - lastUidTx).coerceAtLeast(0L)) + ((nowProxyUp - lastProxyUp).coerceAtLeast(0L))
                val dDown = ((nowUidRx - lastUidRx).coerceAtLeast(0L)) + ((nowProxyDown - lastProxyDown).coerceAtLeast(0L))

                lastUidTx = nowUidTx
                lastUidRx = nowUidRx
                lastProxyUp = nowProxyUp
                lastProxyDown = nowProxyDown

                sessionUp += dUp
                sessionDown += dDown

                TunnelStateHolder.pushTrafficSample(
                    upPerSec = dUp,
                    downPerSec = dDown,
                    sessionUp = sessionUp,
                    sessionDown = sessionDown,
                    isWifi = activeIsWifi,
                    deltaTotal = dUp + dDown,
                )

                val manager = getSystemService(NotificationManager::class.java)
                val mode = resolveEffectiveMode().label
                runCatching {
                    manager?.notify(
                        NOTIFICATION_ID,
                        buildNotification("$mode · ↑ ${formatSpeed(dUp)}  ↓ ${formatSpeed(dDown)}"),
                    )
                }
            }
        }
    }

    private fun stopTunnel() {
        TunnelStateHolder.setState(ConnectionState.DISCONNECTING)
        tunnelReaderJob?.cancel()
        statsJob?.cancel()
        networkCallback?.let { cb ->
            runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        localProxyServer?.stop()
        localProxyServer = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        TunnelStateHolder.setState(ConnectionState.DISCONNECTED)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active RocketProxy local rule tunnel status and live speed"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RocketVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("RocketProxy Active")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.vpn_notification_disconnect), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        private const val CHANNEL_ID = "rocketproxy_vpn"
        private const val NOTIFICATION_ID = 1001
    }
}
