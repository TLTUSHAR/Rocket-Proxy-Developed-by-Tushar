package com.example.data

import com.example.network.RuleEngine
import kotlinx.coroutines.flow.Flow

class RocketRepository(
    private val db: RocketDatabase,
    val settings: SettingsStore,
) {
    private val serverDao = db.proxyServerDao()
    private val subDao = db.subscriptionDao()
    private val configDao = db.configProfileDao()
    private val ruleDao = db.routingRuleDao()
    private val rewriteDao = db.rewriteRuleDao()
    private val hostDao = db.dnsHostDao()
    private val logDao = db.trafficLogDao()

    val servers: Flow<List<ProxyServerEntity>> = serverDao.observeAll()
    val subscriptions: Flow<List<SubscriptionEntity>> = subDao.observeAll()
    val configs: Flow<List<ConfigProfileEntity>> = configDao.observeAll()
    val activeConfig: Flow<ConfigProfileEntity?> = configDao.observeActive()
    val rewrites: Flow<List<RewriteRuleEntity>> = rewriteDao.observeAll()
    val dnsHosts: Flow<List<DnsHostEntity>> = hostDao.observeAll()
    val trafficLogs: Flow<List<TrafficLogEntity>> = logDao.observeRecent()
    val preferences: Flow<AppPreferences> = settings.preferencesFlow

    fun observeRules(configId: Long): Flow<List<RoutingRuleEntity>> = ruleDao.observeByConfig(configId)

    suspend fun ensureDefaultConfigSeeded() {
        if (configDao.count() > 0) return

        val rawStarterConf = buildString {
            appendLine("[General]")
            appendLine("bypass-system = true")
            appendLine("skip-proxy = 127.0.0.1, 192.168.0.0/16, 10.0.0.0/8, 172.16.0.0/12, localhost")
            appendLine("dns-server = https://cloudflare-dns.com/dns-query")
            appendLine("ipv6 = true")
            appendLine()
            appendLine("[Rule]")
            appendLine("DOMAIN-SUFFIX,local,DIRECT")
            appendLine("IP-CIDR,127.0.0.0/8,DIRECT")
            appendLine("IP-CIDR,10.0.0.0/8,DIRECT")
            appendLine("IP-CIDR,172.16.0.0/12,DIRECT")
            appendLine("IP-CIDR,192.168.0.0/16,DIRECT")
            appendLine("IP-CIDR6,fc00::/7,DIRECT")
            appendLine("DOMAIN-SUFFIX,doubleclick.net,REJECT")
            appendLine("DOMAIN-SUFFIX,googlesyndication.com,REJECT")
            appendLine("DOMAIN-SUFFIX,googleadservices.com,REJECT")
            appendLine("DOMAIN-KEYWORD,adservice,REJECT")
            appendLine("DOMAIN-SUFFIX,analytics.google.com,REJECT")
            appendLine("DOMAIN-SUFFIX,google.com,PROXY")
            appendLine("DOMAIN-SUFFIX,github.com,PROXY")
            appendLine("DOMAIN-SUFFIX,cloudflare.com,PROXY")
            appendLine("FINAL,PROXY")
        }

        val configId = configDao.insert(
            ConfigProfileEntity(
                name = "default.conf",
                description = "Standard LAN bypass, ad-block & fallback rule profile",
                isActive = true,
                rawContent = rawStarterConf,
            )
        )

        val starterRules = listOf(
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "local", policy = RulePolicy.DIRECT.label, comment = "Local mDNS domains", priority = 0),
            RoutingRuleEntity(configId = configId, type = RuleType.IP_CIDR.syntax, value = "127.0.0.0/8", policy = RulePolicy.DIRECT.label, comment = "Loopback", priority = 1),
            RoutingRuleEntity(configId = configId, type = RuleType.IP_CIDR.syntax, value = "10.0.0.0/8", policy = RulePolicy.DIRECT.label, comment = "Private LAN", priority = 2),
            RoutingRuleEntity(configId = configId, type = RuleType.IP_CIDR.syntax, value = "172.16.0.0/12", policy = RulePolicy.DIRECT.label, comment = "Private LAN", priority = 3),
            RoutingRuleEntity(configId = configId, type = RuleType.IP_CIDR.syntax, value = "192.168.0.0/16", policy = RulePolicy.DIRECT.label, comment = "Home / Office LAN", priority = 4),
            RoutingRuleEntity(configId = configId, type = RuleType.IP_CIDR6.syntax, value = "fc00::/7", policy = RulePolicy.DIRECT.label, comment = "IPv6 Private", priority = 5),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "doubleclick.net", policy = RulePolicy.REJECT.label, comment = "Ad tracker", priority = 6),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "googlesyndication.com", policy = RulePolicy.REJECT.label, comment = "Ad network", priority = 7),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "googleadservices.com", policy = RulePolicy.REJECT.label, comment = "Ad services", priority = 8),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_KEYWORD.syntax, value = "adservice", policy = RulePolicy.REJECT.label, comment = "Ad keyword block", priority = 9),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "analytics.google.com", policy = RulePolicy.REJECT.label, comment = "Telemetry tracker", priority = 10),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "google.com", policy = RulePolicy.PROXY.label, comment = "Search & services", priority = 11),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "github.com", policy = RulePolicy.PROXY.label, comment = "Code hosting", priority = 12),
            RoutingRuleEntity(configId = configId, type = RuleType.DOMAIN_SUFFIX.syntax, value = "cloudflare.com", policy = RulePolicy.PROXY.label, comment = "CDN & DNS", priority = 13),
            RoutingRuleEntity(configId = configId, type = RuleType.FINAL.syntax, value = "", policy = RulePolicy.PROXY.label, comment = "Fallback policy", priority = 999),
        )
        ruleDao.insertAll(starterRules)

        rewriteDao.insertAll(
            listOf(
                RewriteRuleEntity(
                    name = "Block Ad Telemetry Pixel",
                    pattern = "^https?://([^/]*\\.)?doubleclick\\.net/.*",
                    rewriteType = RewriteType.REJECT.label,
                    target = "",
                    enabled = true,
                ),
                RewriteRuleEntity(
                    name = "Force HTTPS Example",
                    pattern = "^http://example\\.com/(.*)",
                    rewriteType = RewriteType.REDIRECT_302.label,
                    target = "https://example.com/$1",
                    enabled = false,
                ),
            )
        )
    }

    // Server operations
    suspend fun saveServer(server: ProxyServerEntity): Long = serverDao.insert(server)
    suspend fun updateServer(server: ProxyServerEntity) = serverDao.update(server)
    suspend fun deleteServer(id: Long) = serverDao.deleteById(id)
    suspend fun getAllServersOnce(): List<ProxyServerEntity> = serverDao.getAllOnce()
    suspend fun getServerById(id: Long): ProxyServerEntity? = serverDao.getById(id)
    suspend fun updateServerLatency(id: Long, latencyMs: Int?, reachable: Boolean) =
        serverDao.updateLatency(id, latencyMs, reachable, System.currentTimeMillis())

    // Subscription operations
    suspend fun saveSubscription(sub: SubscriptionEntity): Long = subDao.insert(sub)
    suspend fun updateSubscription(sub: SubscriptionEntity) = subDao.update(sub)
    suspend fun deleteSubscription(id: Long) {
        serverDao.deleteBySubscription(id)
        subDao.deleteById(id)
    }
    suspend fun replaceSubscriptionServers(subscriptionId: Long, groupName: String, servers: List<ProxyServerEntity>) {
        serverDao.deleteBySubscription(subscriptionId)
        val tagged = servers.mapIndexed { index, s ->
            s.copy(id = 0, subscriptionId = subscriptionId, groupName = groupName, sortOrder = index)
        }
        serverDao.insertAll(tagged)
    }

    // Config & Rule operations
    suspend fun getActiveConfigOnce(): ConfigProfileEntity? = configDao.getActiveOnce()
    suspend fun getRulesOnce(configId: Long): List<RoutingRuleEntity> = ruleDao.getByConfigOnce(configId)
    suspend fun setActiveConfig(configId: Long) = configDao.setActive(configId)

    suspend fun createConfig(name: String, description: String, rawContent: String, sourceUrl: String = ""): Long {
        val id = configDao.insert(
            ConfigProfileEntity(
                name = name.ifBlank { "custom.conf" },
                description = description,
                sourceUrl = sourceUrl,
                isActive = false,
                rawContent = rawContent,
                updatedAt = System.currentTimeMillis(),
            )
        )
        val parsedRules = RuleEngine.parseConfigRules(id, rawContent)
        if (parsedRules.isNotEmpty()) {
            ruleDao.insertAll(parsedRules)
        }
        return id
    }

    suspend fun updateConfigRaw(profile: ConfigProfileEntity, newRawContent: String) {
        configDao.update(profile.copy(rawContent = newRawContent, updatedAt = System.currentTimeMillis()))
        val parsed = RuleEngine.parseConfigRules(profile.id, newRawContent)
        if (parsed.isNotEmpty()) {
            ruleDao.deleteByConfig(profile.id)
            ruleDao.insertAll(parsed)
        }
    }

    suspend fun deleteConfig(id: Long) {
        ruleDao.deleteByConfig(id)
        configDao.deleteById(id)
    }

    suspend fun saveRule(rule: RoutingRuleEntity) {
        ruleDao.insert(rule)
        syncConfigRawFromRules(rule.configId)
    }

    suspend fun updateRule(rule: RoutingRuleEntity) {
        ruleDao.update(rule)
        syncConfigRawFromRules(rule.configId)
    }

    suspend fun deleteRule(id: Long, configId: Long) {
        ruleDao.deleteById(id)
        syncConfigRawFromRules(configId)
    }

    private suspend fun syncConfigRawFromRules(configId: Long) {
        val active = configDao.getActiveOnce() ?: return
        if (active.id != configId) return
        val rules = ruleDao.getByConfigOnce(configId)
        val ruleLines = rules.filter { it.enabled }.joinToString("\n") { r ->
            if (r.type == RuleType.FINAL.syntax) {
                "FINAL,${r.policy}"
            } else {
                "${r.type},${r.value},${r.policy}"
            }
        }
        val header = active.rawContent.substringBefore("[Rule]", missingDelimiterValue = "[General]\nbypass-system = true\n")
        val updatedRaw = "${header.trimEnd()}\n\n[Rule]\n$ruleLines\n"
        configDao.update(active.copy(rawContent = updatedRaw, updatedAt = System.currentTimeMillis()))
    }

    // Rewrite operations
    suspend fun saveRewrite(rule: RewriteRuleEntity) = rewriteDao.insert(rule)
    suspend fun updateRewrite(rule: RewriteRuleEntity) = rewriteDao.update(rule)
    suspend fun deleteRewrite(rule: RewriteRuleEntity) = rewriteDao.delete(rule)
    suspend fun getEnabledRewrites(): List<RewriteRuleEntity> = rewriteDao.getEnabledOnce()

    // DNS Host mapping operations
    suspend fun saveDnsHost(host: DnsHostEntity) = hostDao.insert(host)
    suspend fun updateDnsHost(host: DnsHostEntity) = hostDao.update(host)
    suspend fun deleteDnsHost(host: DnsHostEntity) = hostDao.delete(host)
    suspend fun getEnabledDnsHosts(): List<DnsHostEntity> = hostDao.getEnabledOnce()

    // Traffic log operations
    suspend fun appendLog(log: TrafficLogEntity) {
        logDao.insert(log)
        logDao.pruneOld()
    }

    suspend fun clearLogs() = logDao.clearAll()

    suspend fun exportFullBackupText(): String {
        val servers = serverDao.getAllOnce()
        val active = configDao.getActiveOnce()
        val rules = active?.let { ruleDao.getByConfigOnce(it.id) }.orEmpty()
        val hosts = hostDao.getEnabledOnce()
        return buildString {
            appendLine("# RocketProxy Configuration Export")
            appendLine("# Active Profile: ${active?.name ?: "default.conf"}")
            appendLine()
            appendLine("[Proxy]")
            servers.forEach { s ->
                val uri = s.rawUri.ifBlank { "${s.protocol.lowercase()}://${s.host}:${s.port}#${s.name}" }
                appendLine("${s.name} = $uri")
            }
            appendLine()
            appendLine("[Host]")
            hosts.forEach { appendLine("${it.domain} = ${it.ipAddress}") }
            appendLine()
            appendLine("[Rule]")
            rules.forEach { r ->
                val prefix = if (r.enabled) "" else "# "
                if (r.type == RuleType.FINAL.syntax) {
                    appendLine("${prefix}FINAL,${r.policy}")
                } else {
                    appendLine("${prefix}${r.type},${r.value},${r.policy}")
                }
            }
        }
    }
}
