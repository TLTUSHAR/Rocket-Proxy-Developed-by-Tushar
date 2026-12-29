package com.example.data

import java.util.Locale

enum class ProxyProtocol(val label: String, val shortCode: String, val supportsDirectTunnel: Boolean) {
    SOCKS5("SOCKS5", "S5", true),
    HTTP("HTTP", "HTTP", true),
    HTTPS("HTTPS", "HTTPS", true),
    SHADOWSOCKS("Shadowsocks", "SS", false),
    VMESS("VMess", "VM", false),
    VLESS("VLESS", "VL", false),
    TROJAN("Trojan", "TJ", false),
    SHADOWSOCKSR("ShadowsocksR", "SSR", false);

    companion object {
        fun fromString(value: String): ProxyProtocol =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.label.equals(value, ignoreCase = true) ||
                    it.shortCode.equals(value, ignoreCase = true)
            } ?: SOCKS5
    }
}

enum class RoutingMode(val label: String, val subtitle: String) {
    CONFIG("Config", "Route by rules"),
    PROXY("Proxy", "All via server"),
    DIRECT("Direct", "Bypass proxy"),
    SCENE("Scene", "Auto by network");

    companion object {
        fun fromString(value: String): RoutingMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CONFIG
    }
}

enum class RuleType(val syntax: String, val hint: String) {
    DOMAIN("DOMAIN", "Exact host, e.g. api.example.com"),
    DOMAIN_SUFFIX("DOMAIN-SUFFIX", "Domain suffix, e.g. google.com"),
    DOMAIN_KEYWORD("DOMAIN-KEYWORD", "Keyword match, e.g. analytics"),
    IP_CIDR("IP-CIDR", "IPv4 range, e.g. 192.168.0.0/16"),
    IP_CIDR6("IP-CIDR6", "IPv6 range, e.g. fc00::/7"),
    GEOIP("GEOIP", "Country code, e.g. LAN, CN, US"),
    USER_AGENT("USER-AGENT", "Agent pattern, e.g. *AdBot*"),
    FINAL("FINAL", "Catch-all fallback rule");

    companion object {
        fun fromSyntax(value: String): RuleType =
            entries.firstOrNull {
                it.syntax.equals(value.trim(), ignoreCase = true) ||
                    it.name.equals(value.trim(), ignoreCase = true)
            } ?: DOMAIN_SUFFIX
    }
}

enum class RulePolicy(val label: String) {
    PROXY("PROXY"),
    DIRECT("DIRECT"),
    REJECT("REJECT");

    companion object {
        fun fromString(value: String): RulePolicy =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: PROXY
    }
}

enum class DnsMode(val label: String, val endpoint: String, val protocolTag: String) {
    SYSTEM("System DNS", "Carrier / Wi-Fi default", "UDP"),
    DOH_CLOUDFLARE("Cloudflare DoH", "https://cloudflare-dns.com/dns-query", "DoH"),
    DOH_GOOGLE("Google DoH", "https://dns.google/resolve", "DoH"),
    DOH_QUAD9("Quad9 DoH", "https://dns.quad9.net/dns-query", "DoH"),
    DOT_CLOUDFLARE("Cloudflare DoT", "tls://1dot1dot1dot1.cloudflare-dns.com", "DoT"),
    CUSTOM("Custom DoH", "", "DoH");

    companion object {
        fun fromString(value: String): DnsMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DOH_CLOUDFLARE
    }
}

enum class RewriteType(val label: String) {
    REJECT("reject"),
    REDIRECT_302("302"),
    REDIRECT_307("307"),
    HEADER("header");

    companion object {
        fun fromString(value: String): RewriteType =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.label.equals(value, ignoreCase = true)
            } ?: REJECT
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromString(value: String): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR,
}

data class TrafficSnapshot(
    val uploadBytesPerSec: Long = 0L,
    val downloadBytesPerSec: Long = 0L,
    val sessionUploadBytes: Long = 0L,
    val sessionDownloadBytes: Long = 0L,
    val wifiBytes: Long = 0L,
    val cellularBytes: Long = 0L,
    val proxyRequests: Int = 0,
    val directRequests: Int = 0,
    val rejectedRequests: Int = 0,
    val uploadHistory: List<Long> = List(30) { 0L },
    val downloadHistory: List<Long> = List(30) { 0L },
)

data class DnsQueryResult(
    val domain: String,
    val recordType: String,
    val resolver: String,
    val latencyMs: Long,
    val answers: List<DnsAnswerRecord> = emptyList(),
    val error: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

data class DnsAnswerRecord(
    val name: String,
    val type: String,
    val ttl: Int,
    val data: String,
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val routingMode: RoutingMode = RoutingMode.CONFIG,
    val dnsMode: DnsMode = DnsMode.DOH_CLOUDFLARE,
    val customDohUrl: String = "",
    val localHttpPort: Int = 10808,
    val localSocksPort: Int = 10809,
    val ipv6Enabled: Boolean = true,
    val udpRelayEnabled: Boolean = true,
    val bypassLan: Boolean = true,
    val httpsInspectionEnabled: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val autoReconnect: Boolean = true,
    val sceneWifiMode: RoutingMode = RoutingMode.DIRECT,
    val sceneCellularMode: RoutingMode = RoutingMode.CONFIG,
    val connectivityTestUrl: String = "https://cp.cloudflare.com/generate_204",
    val selectedServerId: Long? = null,
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (unitIndex == 0) {
        "${bytes} B"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[unitIndex])
    }
}

fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

fun formatUptime(startedAtMillis: Long, nowMillis: Long): String {
    if (startedAtMillis <= 0L || nowMillis <= startedAtMillis) return "00:00:00"
    val totalSeconds = (nowMillis - startedAtMillis) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}
