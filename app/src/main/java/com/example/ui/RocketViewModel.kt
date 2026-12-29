package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.ConfigProfileEntity
import com.example.data.DnsHostEntity
import com.example.data.DnsMode
import com.example.data.DnsQueryResult
import com.example.data.ProxyServerEntity
import com.example.data.RewriteRuleEntity
import com.example.data.RocketRepository
import com.example.data.RoutingMode
import com.example.data.RoutingRuleEntity
import com.example.data.SubscriptionEntity
import com.example.data.ThemeMode
import com.example.data.TrafficLogEntity
import com.example.network.NetworkTools
import com.example.network.PingResult
import com.example.network.ProxyUriParser
import com.example.vpn.TunnelRuntimeState
import com.example.vpn.TunnelStateHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@OptIn(ExperimentalCoroutinesApi::class)
class RocketViewModel(
    private val repository: RocketRepository,
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val tunnelState: StateFlow<TunnelRuntimeState> = TunnelStateHolder.state

    val servers: StateFlow<List<ProxyServerEntity>> = repository.servers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionEntity>> = repository.subscriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val configs: StateFlow<List<ConfigProfileEntity>> = repository.configs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeConfig: StateFlow<ConfigProfileEntity?> = repository.activeConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeRules: StateFlow<List<RoutingRuleEntity>> = repository.activeConfig
        .flatMapLatest { cfg -> if (cfg != null) repository.observeRules(cfg.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rewrites: StateFlow<List<RewriteRuleEntity>> = repository.rewrites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dnsHosts: StateFlow<List<DnsHostEntity>> = repository.dnsHosts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trafficLogs: StateFlow<List<TrafficLogEntity>> = repository.trafficLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _testingAll = MutableStateFlow(false)
    val testingAll: StateFlow<Boolean> = _testingAll.asStateFlow()

    private val _testingServerIds = MutableStateFlow<Set<Long>>(emptySet())
    val testingServerIds: StateFlow<Set<Long>> = _testingServerIds.asStateFlow()

    private val _syncingSubIds = MutableStateFlow<Set<Long>>(emptySet())
    val syncingSubIds: StateFlow<Set<Long>> = _syncingSubIds.asStateFlow()

    private val _urlTestResult = MutableStateFlow<PingResult?>(null)
    val urlTestResult: StateFlow<PingResult?> = _urlTestResult.asStateFlow()

    private val _urlTesting = MutableStateFlow(false)
    val urlTesting: StateFlow<Boolean> = _urlTesting.asStateFlow()

    private val _dnsQuerying = MutableStateFlow(false)
    val dnsQuerying: StateFlow<Boolean> = _dnsQuerying.asStateFlow()

    private val _dnsResult = MutableStateFlow<DnsQueryResult?>(null)
    val dnsResult: StateFlow<DnsQueryResult?> = _dnsResult.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultConfigSeeded()
        }
    }

    private fun toast(text: String) {
        viewModelScope.launch { _messages.emit(text) }
    }

    // Server actions
    fun selectServer(server: ProxyServerEntity) {
        viewModelScope.launch {
            repository.settings.setSelectedServerId(server.id)
        }
    }

    fun saveServer(server: ProxyServerEntity) {
        viewModelScope.launch {
            val id = repository.saveServer(server)
            if (preferences.value.selectedServerId == null) {
                repository.settings.setSelectedServerId(id)
            }
            toast("Saved ${server.name}")
        }
    }

    fun updateServer(server: ProxyServerEntity) {
        viewModelScope.launch {
            repository.updateServer(server)
            toast("Updated ${server.name}")
        }
    }

    fun deleteServer(server: ProxyServerEntity) {
        viewModelScope.launch {
            repository.deleteServer(server.id)
            if (preferences.value.selectedServerId == server.id) {
                val next = servers.value.firstOrNull { it.id != server.id }?.id
                repository.settings.setSelectedServerId(next)
            }
            toast("Deleted ${server.name}")
        }
    }

    fun importFromUriText(rawText: String, onComplete: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val parsed = ProxyUriParser.parseBatch(rawText)
            if (parsed.isEmpty()) {
                toast("No valid proxy URIs detected")
                onComplete(0)
                return@launch
            }
            parsed.forEachIndexed { idx, s ->
                val id = repository.saveServer(s)
                if (idx == 0 && preferences.value.selectedServerId == null) {
                    repository.settings.setSelectedServerId(id)
                }
            }
            toast("Imported ${parsed.size} server${if (parsed.size == 1) "" else "s"}")
            onComplete(parsed.size)
        }
    }

    fun exportServerUri(server: ProxyServerEntity): String = ProxyUriParser.exportUri(server)

    // Latency tests
    fun pingServer(server: ProxyServerEntity) {
        viewModelScope.launch {
            _testingServerIds.update { it + server.id }
            val result = NetworkTools.tcpPing(server.host, server.port)
            repository.updateServerLatency(server.id, result.latencyMs, result.reachable)
            _testingServerIds.update { it - server.id }
        }
    }

    fun testAllServers() {
        val current = servers.value
        if (current.isEmpty()) {
            toast("Add a server first to run latency tests")
            return
        }
        viewModelScope.launch {
            _testingAll.value = true
            _testingServerIds.value = current.map { it.id }.toSet()
            val semaphore = Semaphore(6)
            current.map { server ->
                async {
                    semaphore.withPermit {
                        val res = NetworkTools.tcpPing(server.host, server.port)
                        repository.updateServerLatency(server.id, res.latencyMs, res.reachable)
                        _testingServerIds.update { it - server.id }
                    }
                }
            }.awaitAll()
            _testingAll.value = false
            toast("Connectivity test completed for ${current.size} nodes")
        }
    }

    fun runUrlTest(customUrl: String? = null) {
        val url = customUrl ?: preferences.value.connectivityTestUrl
        viewModelScope.launch {
            _urlTesting.value = true
            val res = NetworkTools.httpUrlTest(url)
            _urlTestResult.value = res
            _urlTesting.value = false
            toast(if (res.reachable) "URL test: ${res.detail}" else "URL test failed: ${res.detail}")
        }
    }

    // Subscription actions
    fun addAndSyncSubscription(name: String, url: String) {
        viewModelScope.launch {
            val cleanName = name.trim().ifBlank { "Subscription" }
            val cleanUrl = url.trim()
            val id = repository.saveSubscription(SubscriptionEntity(name = cleanName, url = cleanUrl))
            syncSubscription(SubscriptionEntity(id = id, name = cleanName, url = cleanUrl))
        }
    }

    fun syncSubscription(sub: SubscriptionEntity) {
        viewModelScope.launch {
            _syncingSubIds.update { it + sub.id }
            val result = NetworkTools.fetchSubscription(sub.url)
            if (result.error == null && result.servers.isNotEmpty()) {
                repository.replaceSubscriptionServers(sub.id, sub.name, result.servers)
                repository.updateSubscription(
                    sub.copy(
                        nodeCount = result.servers.size,
                        lastUpdatedAt = System.currentTimeMillis(),
                        usedBytes = result.usedBytes,
                        totalBytes = result.totalBytes,
                        expireAt = result.expireAt,
                        lastError = null,
                    )
                )
                toast("Synced ${result.servers.size} nodes from ${sub.name}")
            } else {
                repository.updateSubscription(
                    sub.copy(
                        lastUpdatedAt = System.currentTimeMillis(),
                        lastError = result.error ?: "Empty payload",
                    )
                )
                toast("Sync failed: ${result.error ?: "No nodes found"}")
            }
            _syncingSubIds.update { it - sub.id }
        }
    }

    fun deleteSubscription(sub: SubscriptionEntity) {
        viewModelScope.launch {
            repository.deleteSubscription(sub.id)
            toast("Removed ${sub.name}")
        }
    }

    // Config & Rule actions
    fun activateConfig(config: ConfigProfileEntity) {
        viewModelScope.launch {
            repository.setActiveConfig(config.id)
            toast("Activated ${config.name}")
        }
    }

    fun importConfigFromUrl(name: String, url: String) {
        viewModelScope.launch {
            val res = NetworkTools.fetchRemoteText(url)
            res.onSuccess { text ->
                val cleanName = name.trim().ifBlank { url.substringAfterLast("/").substringBefore("?").ifBlank { "imported.conf" } }
                val id = repository.createConfig(cleanName, "Imported from URL", text, url)
                repository.setActiveConfig(id)
                toast("Imported $cleanName")
            }.onFailure { err ->
                toast("Config download failed: ${err.localizedMessage}")
            }
        }
    }

    fun importConfigFromRaw(name: String, rawContent: String) {
        viewModelScope.launch {
            val cleanName = name.trim().ifBlank { "local.conf" }
            val id = repository.createConfig(cleanName, "Imported local profile", rawContent)
            repository.setActiveConfig(id)
            toast("Loaded $cleanName")
        }
    }

    fun updateActiveConfigRaw(rawContent: String) {
        val active = activeConfig.value ?: return
        viewModelScope.launch {
            repository.updateConfigRaw(active, rawContent)
            toast("Saved ${active.name}")
        }
    }

    fun deleteConfig(config: ConfigProfileEntity) {
        if (config.isActive) {
            toast("Switch to another profile before deleting")
            return
        }
        viewModelScope.launch {
            repository.deleteConfig(config.id)
            toast("Deleted ${config.name}")
        }
    }

    fun saveRule(rule: RoutingRuleEntity) {
        viewModelScope.launch {
            repository.saveRule(rule)
            toast("Rule saved")
        }
    }

    fun toggleRule(rule: RoutingRuleEntity) {
        viewModelScope.launch {
            repository.updateRule(rule.copy(enabled = !rule.enabled))
        }
    }

    fun deleteRule(rule: RoutingRuleEntity) {
        viewModelScope.launch {
            repository.deleteRule(rule.id, rule.configId)
            toast("Rule deleted")
        }
    }

    // Rewrite & Host actions
    fun saveRewrite(rule: RewriteRuleEntity) {
        viewModelScope.launch {
            repository.saveRewrite(rule)
            toast("Rewrite rule saved")
        }
    }

    fun toggleRewrite(rule: RewriteRuleEntity) {
        viewModelScope.launch {
            repository.updateRewrite(rule.copy(enabled = !rule.enabled))
        }
    }

    fun deleteRewrite(rule: RewriteRuleEntity) {
        viewModelScope.launch {
            repository.deleteRewrite(rule)
        }
    }

    fun saveDnsHost(host: DnsHostEntity) {
        viewModelScope.launch {
            repository.saveDnsHost(host)
            toast("DNS mapping saved")
        }
    }

    fun toggleDnsHost(host: DnsHostEntity) {
        viewModelScope.launch {
            repository.updateDnsHost(host.copy(enabled = !host.enabled))
        }
    }

    fun deleteDnsHost(host: DnsHostEntity) {
        viewModelScope.launch {
            repository.deleteDnsHost(host)
        }
    }

    // Diagnostics
    fun runDnsLookup(domain: String, recordType: String) {
        if (domain.isBlank()) {
            toast("Enter a domain name to resolve")
            return
        }
        viewModelScope.launch {
            _dnsQuerying.value = true
            val prefs = preferences.value
            val result = NetworkTools.queryDnsOverHttps(
                domain = domain,
                recordType = recordType,
                dnsMode = prefs.dnsMode,
                customDohUrl = prefs.customDohUrl,
            )
            _dnsResult.value = result
            _dnsQuerying.value = false
            repository.appendLog(
                TrafficLogEntity(
                    host = domain.trim(),
                    port = 443,
                    method = "DNS-$recordType",
                    protocol = prefs.dnsMode.protocolTag,
                    matchedRule = "DIAGNOSTIC",
                    policy = "DIRECT",
                    serverName = prefs.dnsMode.label,
                    latencyMs = result.latencyMs,
                    status = if (result.error == null) "OK" else "ERR",
                    detail = result.answers.firstOrNull()?.data ?: result.error.orEmpty(),
                )
            )
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            toast("Traffic logs cleared")
        }
    }

    suspend fun buildExportBackup(): String = repository.exportFullBackupText()

    // Preferences
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.settings.setThemeMode(mode) }
    fun setRoutingMode(mode: RoutingMode) = viewModelScope.launch { repository.settings.setRoutingMode(mode) }
    fun setDnsMode(mode: DnsMode) = viewModelScope.launch { repository.settings.setDnsMode(mode) }
    fun setCustomDohUrl(url: String) = viewModelScope.launch { repository.settings.setCustomDohUrl(url) }
    fun setLocalHttpPort(port: Int) = viewModelScope.launch { repository.settings.setLocalHttpPort(port) }
    fun setLocalSocksPort(port: Int) = viewModelScope.launch { repository.settings.setLocalSocksPort(port) }
    fun setIpv6Enabled(enabled: Boolean) = viewModelScope.launch { repository.settings.setIpv6Enabled(enabled) }
    fun setUdpRelayEnabled(enabled: Boolean) = viewModelScope.launch { repository.settings.setUdpRelayEnabled(enabled) }
    fun setBypassLan(enabled: Boolean) = viewModelScope.launch { repository.settings.setBypassLan(enabled) }
    fun setHttpsInspection(enabled: Boolean) = viewModelScope.launch { repository.settings.setHttpsInspection(enabled) }
    fun setAdBlockEnabled(enabled: Boolean) = viewModelScope.launch { repository.settings.setAdBlockEnabled(enabled) }
    fun setAutoReconnect(enabled: Boolean) = viewModelScope.launch { repository.settings.setAutoReconnect(enabled) }
    fun setSceneWifiMode(mode: RoutingMode) = viewModelScope.launch { repository.settings.setSceneWifiMode(mode) }
    fun setSceneCellularMode(mode: RoutingMode) = viewModelScope.launch { repository.settings.setSceneCellularMode(mode) }
    fun setTestUrl(url: String) = viewModelScope.launch { repository.settings.setTestUrl(url) }

    class Factory(private val repository: RocketRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RocketViewModel(repository) as T
        }
    }
}
