package com.example.network

import com.example.data.DnsHostEntity
import com.example.data.RewriteRuleEntity
import com.example.data.RoutingMode
import com.example.data.RoutingRuleEntity
import com.example.data.RulePolicy
import com.example.data.RuleType
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

data class RuleEvaluation(
    val policy: RulePolicy,
    val matchedRuleLabel: String,
    val rewriteApplied: String? = null,
)

object RuleEngine {

    fun parseConfigRules(configId: Long, rawContent: String): List<RoutingRuleEntity> {
        val result = mutableListOf<RoutingRuleEntity>()
        val lines = rawContent.lines()
        var inRuleSection = !rawContent.contains("[Rule]", ignoreCase = true)
        var priority = 0

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";") || line.startsWith("//")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                inRuleSection = line.equals("[Rule]", ignoreCase = true)
                continue
            }
            if (!inRuleSection) continue

            val commentSplit = line.split("#", limit = 2)
            val body = commentSplit[0].trim()
            val comment = commentSplit.getOrNull(1)?.trim().orEmpty()
            val parts = body.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size < 2) continue

            val typeRaw = parts[0].uppercase()
            if (typeRaw == "FINAL" || typeRaw == "MATCH") {
                val policy = RulePolicy.fromString(parts[1])
                result.add(
                    RoutingRuleEntity(
                        configId = configId,
                        type = RuleType.FINAL.syntax,
                        value = "",
                        policy = policy.label,
                        comment = comment,
                        enabled = true,
                        priority = 999,
                    )
                )
            } else if (parts.size >= 3) {
                val matchedType = RuleType.entries.firstOrNull { it.syntax.equals(typeRaw, ignoreCase = true) }
                    ?: continue
                val value = parts[1]
                val policy = RulePolicy.fromString(parts[2])
                result.add(
                    RoutingRuleEntity(
                        configId = configId,
                        type = matchedType.syntax,
                        value = value,
                        policy = policy.label,
                        comment = comment,
                        enabled = true,
                        priority = priority++,
                    )
                )
            }
        }
        return result
    }

    fun evaluate(
        host: String,
        userAgent: String? = null,
        mode: RoutingMode,
        rules: List<RoutingRuleEntity>,
        rewrites: List<RewriteRuleEntity> = emptyList(),
        adBlockEnabled: Boolean = true,
        bypassLan: Boolean = true,
    ): RuleEvaluation {
        val cleanHost = host.trim().lowercase().removePrefix("[").removeSuffix("]")

        if (bypassLan && isPrivateOrLoopback(cleanHost)) {
            return RuleEvaluation(RulePolicy.DIRECT, "LAN-BYPASS ($cleanHost)")
        }

        if (mode == RoutingMode.DIRECT) {
            return RuleEvaluation(RulePolicy.DIRECT, "GLOBAL-DIRECT")
        }

        // URL rewrite reject check (applies in Config/Proxy modes)
        for (rewrite in rewrites) {
            if (!rewrite.enabled) continue
            val regex = runCatching { Regex(rewrite.pattern, RegexOption.IGNORE_CASE) }.getOrNull() ?: continue
            val testUrl = "https://$cleanHost/"
            if (regex.containsMatchIn(testUrl) && rewrite.rewriteType.equals("reject", ignoreCase = true)) {
                return RuleEvaluation(RulePolicy.REJECT, "REWRITE:${rewrite.name}", rewrite.name)
            }
        }

        if (mode == RoutingMode.PROXY) {
            return RuleEvaluation(RulePolicy.PROXY, "GLOBAL-PROXY")
        }

        // Config rule evaluation
        val enabledRules = rules.filter { it.enabled }.sortedBy { it.priority }
        var finalPolicy = RulePolicy.PROXY

        for (rule in enabledRules) {
            val policy = RulePolicy.fromString(rule.policy)
            if (policy == RulePolicy.REJECT && !adBlockEnabled) continue

            when (RuleType.fromSyntax(rule.type)) {
                RuleType.DOMAIN -> {
                    if (cleanHost == rule.value.lowercase()) {
                        return RuleEvaluation(policy, "${rule.type},${rule.value}")
                    }
                }

                RuleType.DOMAIN_SUFFIX -> {
                    val suffix = rule.value.lowercase().removePrefix(".")
                    if (cleanHost == suffix || cleanHost.endsWith(".$suffix")) {
                        return RuleEvaluation(policy, "${rule.type},${rule.value}")
                    }
                }

                RuleType.DOMAIN_KEYWORD -> {
                    if (cleanHost.contains(rule.value.lowercase())) {
                        return RuleEvaluation(policy, "${rule.type},${rule.value}")
                    }
                }

                RuleType.IP_CIDR, RuleType.IP_CIDR6 -> {
                    if (matchesCidr(cleanHost, rule.value)) {
                        return RuleEvaluation(policy, "${rule.type},${rule.value}")
                    }
                }

                RuleType.GEOIP -> {
                    if (rule.value.equals("LAN", ignoreCase = true) && isPrivateOrLoopback(cleanHost)) {
                        return RuleEvaluation(policy, "GEOIP,LAN")
                    }
                }

                RuleType.USER_AGENT -> {
                    if (!userAgent.isNullOrBlank()) {
                        val pattern = rule.value.replace("*", ".*")
                        val matches = runCatching {
                            Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(userAgent)
                        }.getOrDefault(false)
                        if (matches) {
                            return RuleEvaluation(policy, "${rule.type},${rule.value}")
                        }
                    }
                }

                RuleType.FINAL -> {
                    finalPolicy = policy
                }
            }
        }

        return RuleEvaluation(finalPolicy, "FINAL")
    }

    fun resolveLocalHost(host: String, mappings: List<DnsHostEntity>): String? {
        val clean = host.trim().lowercase()
        return mappings.firstOrNull { mapping ->
            mapping.enabled && (
                mapping.domain.equals(clean, ignoreCase = true) ||
                    (mapping.domain.startsWith("*.") && clean.endsWith(mapping.domain.removePrefix("*")))
                )
        }?.ipAddress
    }

    fun isPrivateOrLoopback(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local")) return true
        val cidrs = listOf(
            "127.0.0.0/8",
            "10.0.0.0/8",
            "172.16.0.0/12",
            "192.168.0.0/16",
            "169.254.0.0/16",
            "fc00::/7",
            "fe80::/10",
            "::1/128",
        )
        return cidrs.any { matchesCidr(host, it) }
    }

    fun matchesCidr(ipCandidate: String, cidr: String): Boolean {
        if (!cidr.contains("/")) return false
        // Only parse literal IPs without triggering DNS resolution
        if (!looksLikeIpLiteral(ipCandidate)) return false

        val parts = cidr.split("/", limit = 2)
        val networkStr = parts[0].trim()
        val prefixLen = parts[1].trim().toIntOrNull() ?: return false

        return runCatching {
            val ip = InetAddress.getByName(ipCandidate)
            val net = InetAddress.getByName(networkStr)
            if ((ip is Inet4Address) != (net is Inet4Address)) return false
            if ((ip is Inet6Address) != (net is Inet6Address)) return false

            val ipBytes = ip.address
            val netBytes = net.address
            val maxBits = ipBytes.size * 8
            if (prefixLen < 0 || prefixLen > maxBits) return false

            val fullBytes = prefixLen / 8
            val remBits = prefixLen % 8
            for (i in 0 until fullBytes) {
                if (ipBytes[i] != netBytes[i]) return false
            }
            if (remBits > 0) {
                val mask = (0xFF shl (8 - remBits)) and 0xFF
                if ((ipBytes[fullBytes].toInt() and mask) != (netBytes[fullBytes].toInt() and mask)) {
                    return false
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun looksLikeIpLiteral(value: String): Boolean {
        if (value.isEmpty()) return false
        if (value.contains(":")) {
            return value.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }
        }
        val octets = value.split(".")
        if (octets.size != 4) return false
        return octets.all { it.toIntOrNull() in 0..255 }
    }
}
