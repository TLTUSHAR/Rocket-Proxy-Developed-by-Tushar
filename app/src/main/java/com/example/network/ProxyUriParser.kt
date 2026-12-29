package com.example.network

import android.util.Base64
import com.example.data.ProxyProtocol
import com.example.data.ProxyServerEntity
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object ProxyUriParser {

    fun parseBatch(rawInput: String): List<ProxyServerEntity> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        val candidateText = if (looksLikeProxyUri(trimmed) || trimmed.contains("\n")) {
            trimmed
        } else {
            decodeBase64Flexible(trimmed).ifBlank { trimmed }
        }

        return candidateText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { parseSingleUri(it) }
            .toList()
    }

    fun parseSingleUri(raw: String): ProxyServerEntity? {
        val uriStr = raw.trim()
        return runCatching {
            when {
                uriStr.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(uriStr)
                uriStr.startsWith("ssr://", ignoreCase = true) -> parseShadowsocksR(uriStr)
                uriStr.startsWith("vmess://", ignoreCase = true) -> parseVmess(uriStr)
                uriStr.startsWith("vless://", ignoreCase = true) -> parseVlessOrTrojan(uriStr, ProxyProtocol.VLESS)
                uriStr.startsWith("trojan://", ignoreCase = true) -> parseVlessOrTrojan(uriStr, ProxyProtocol.TROJAN)
                uriStr.startsWith("socks5://", ignoreCase = true) ||
                    uriStr.startsWith("socks://", ignoreCase = true) -> parseSocksOrHttp(uriStr, ProxyProtocol.SOCKS5)
                uriStr.startsWith("https://", ignoreCase = true) -> parseSocksOrHttp(uriStr, ProxyProtocol.HTTPS)
                uriStr.startsWith("http://", ignoreCase = true) -> parseSocksOrHttp(uriStr, ProxyProtocol.HTTP)
                else -> null
            }
        }.getOrNull()
    }

    fun exportUri(server: ProxyServerEntity): String {
        if (server.rawUri.isNotBlank()) return server.rawUri
        val remark = urlEncode(server.name)
        return when (ProxyProtocol.fromString(server.protocol)) {
            ProxyProtocol.SOCKS5 -> {
                val auth = if (server.username.isNotBlank()) "${urlEncode(server.username)}:${urlEncode(server.password)}@" else ""
                "socks5://$auth${server.host}:${server.port}#$remark"
            }

            ProxyProtocol.HTTP -> {
                val auth = if (server.username.isNotBlank()) "${urlEncode(server.username)}:${urlEncode(server.password)}@" else ""
                "http://$auth${server.host}:${server.port}#$remark"
            }

            ProxyProtocol.HTTPS -> {
                val auth = if (server.username.isNotBlank()) "${urlEncode(server.username)}:${urlEncode(server.password)}@" else ""
                "https://$auth${server.host}:${server.port}#$remark"
            }

            ProxyProtocol.SHADOWSOCKS -> {
                val userInfo = encodeBase64Url("${server.cipher.ifBlank { "aes-256-gcm" }}:${server.password}")
                val pluginPart = if (server.plugin.isNotBlank()) {
                    val full = if (server.pluginOpts.isNotBlank()) "${server.plugin};${server.pluginOpts}" else server.plugin
                    "?plugin=${urlEncode(full)}"
                } else ""
                "ss://$userInfo@${server.host}:${server.port}$pluginPart#$remark"
            }

            ProxyProtocol.VMESS -> {
                val json = JSONObject().apply {
                    put("v", "2")
                    put("ps", server.name)
                    put("add", server.host)
                    put("port", server.port.toString())
                    put("id", server.password)
                    put("aid", "0")
                    put("net", server.transport.ifBlank { "tcp" })
                    put("tls", if (server.tls) "tls" else "")
                    put("sni", server.sni)
                    put("path", server.path)
                }
                "vmess://${encodeBase64Std(json.toString())}"
            }

            ProxyProtocol.VLESS -> {
                val security = if (server.tls) "tls" else "none"
                val params = buildList {
                    add("encryption=none")
                    add("security=$security")
                    add("type=${server.transport.ifBlank { "tcp" }}")
                    if (server.sni.isNotBlank()) add("sni=${urlEncode(server.sni)}")
                    if (server.path.isNotBlank()) add("path=${urlEncode(server.path)}")
                }.joinToString("&")
                "vless://${server.password}@${server.host}:${server.port}?$params#$remark"
            }

            ProxyProtocol.TROJAN -> {
                val params = buildList {
                    if (server.sni.isNotBlank()) add("sni=${urlEncode(server.sni)}")
                    if (server.allowInsecure) add("allowInsecure=1")
                    if (server.transport.isNotBlank()) add("type=${server.transport}")
                }.joinToString("&")
                val q = if (params.isNotEmpty()) "?$params" else ""
                "trojan://${urlEncode(server.password)}@${server.host}:${server.port}$q#$remark"
            }

            ProxyProtocol.SHADOWSOCKSR -> {
                val passB64 = encodeBase64Url(server.password)
                val inner = "${server.host}:${server.port}:origin:${server.cipher.ifBlank { "aes-256-cfb" }}:plain:$passB64/?remarks=${encodeBase64Url(server.name)}"
                "ssr://${encodeBase64Url(inner)}"
            }
        }
    }

    private fun parseShadowsocks(uriStr: String): ProxyServerEntity? {
        val withoutScheme = uriStr.substringAfter("://")
        val fragment = withoutScheme.substringAfter("#", "")
        val name = if (fragment.isNotBlank()) urlDecode(fragment) else ""
        val mainPart = withoutScheme.substringBefore("#")

        // SIP002 format: ss://base64(method:pass)@host:port/?plugin=...
        return if (mainPart.contains("@")) {
            val userInfoRaw = mainPart.substringBefore("@")
            val hostPortQuery = mainPart.substringAfter("@")
            val hostPort = hostPortQuery.substringBefore("?").substringBefore("/")
            val query = hostPortQuery.substringAfter("?", "")
            val params = parseQuery(query)

            val decodedUser = if (userInfoRaw.contains(":")) userInfoRaw else decodeBase64Flexible(userInfoRaw)
            val method = decodedUser.substringBefore(":", "aes-256-gcm")
            val password = decodedUser.substringAfter(":", "")
            val (host, port) = splitHostPort(hostPort) ?: return null

            val pluginFull = params["plugin"].orEmpty()
            val pluginName = pluginFull.substringBefore(";")
            val pluginOpts = pluginFull.substringAfter(";", "")

            ProxyServerEntity(
                name = name.ifBlank { "$host:$port" },
                protocol = ProxyProtocol.SHADOWSOCKS.name,
                host = host,
                port = port,
                password = password,
                cipher = method,
                plugin = pluginName,
                pluginOpts = pluginOpts,
                rawUri = uriStr,
            )
        } else {
            // Legacy ss://base64(method:password@host:port)
            val decoded = decodeBase64Flexible(mainPart)
            if (!decoded.contains("@")) return null
            val left = decoded.substringBefore("@")
            val right = decoded.substringAfter("@")
            val method = left.substringBefore(":", "aes-256-gcm")
            val password = left.substringAfter(":", "")
            val (host, port) = splitHostPort(right) ?: return null
            ProxyServerEntity(
                name = name.ifBlank { "$host:$port" },
                protocol = ProxyProtocol.SHADOWSOCKS.name,
                host = host,
                port = port,
                password = password,
                cipher = method,
                rawUri = uriStr,
            )
        }
    }

    private fun parseShadowsocksR(uriStr: String): ProxyServerEntity? {
        val decoded = decodeBase64Flexible(uriStr.substringAfter("://"))
        val main = decoded.substringBefore("/?")
        val query = decoded.substringAfter("/?", "")
        val parts = main.split(":")
        if (parts.size < 6) return null
        val host = parts[0]
        val port = parts[1].toIntOrNull() ?: return null
        val cipher = parts[3]
        val password = decodeBase64Flexible(parts[5])
        val params = parseQuery(query)
        val remark = params["remarks"]?.let { decodeBase64Flexible(it) }.orEmpty()
        return ProxyServerEntity(
            name = remark.ifBlank { "$host:$port" },
            protocol = ProxyProtocol.SHADOWSOCKSR.name,
            host = host,
            port = port,
            password = password,
            cipher = cipher,
            plugin = parts[2],
            pluginOpts = parts[4],
            rawUri = uriStr,
        )
    }

    private fun parseVmess(uriStr: String): ProxyServerEntity? {
        val encoded = uriStr.substringAfter("://").substringBefore("#").trim()
        val decoded = decodeBase64Flexible(encoded)
        val json = JSONObject(decoded)
        val host = json.optString("add").trim()
        val port = json.optString("port").toIntOrNull() ?: json.optInt("port", 0)
        if (host.isEmpty() || port !in 1..65535) return null
        val name = json.optString("ps").ifBlank { "$host:$port" }
        val uuid = json.optString("id")
        val net = json.optString("net", "tcp").ifBlank { "tcp" }
        val tls = json.optString("tls").equals("tls", ignoreCase = true)
        val sni = json.optString("sni").ifBlank { json.optString("host") }
        val path = json.optString("path")
        return ProxyServerEntity(
            name = name,
            protocol = ProxyProtocol.VMESS.name,
            host = host,
            port = port,
            password = uuid,
            cipher = json.optString("scy", "auto"),
            transport = net,
            tls = tls,
            sni = sni,
            path = path,
            rawUri = uriStr,
        )
    }

    private fun parseVlessOrTrojan(uriStr: String, protocol: ProxyProtocol): ProxyServerEntity? {
        val uri = URI(uriStr)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 443
        val password = uri.userInfo?.let { urlDecode(it) }.orEmpty()
        val params = parseQuery(uri.rawQuery.orEmpty())
        val remark = uri.fragment?.let { urlDecode(it) }.orEmpty()
        val security = params["security"].orEmpty()
        val tls = protocol == ProxyProtocol.TROJAN || security.equals("tls", true) || security.equals("reality", true)
        return ProxyServerEntity(
            name = remark.ifBlank { "$host:$port" },
            protocol = protocol.name,
            host = host,
            port = port,
            password = password,
            transport = params["type"]?.ifBlank { "tcp" } ?: "tcp",
            tls = tls,
            sni = params["sni"] ?: params["peer"] ?: "",
            allowInsecure = params["allowInsecure"] == "1" || params["insecure"] == "1",
            path = params["path"].orEmpty(),
            rawUri = uriStr,
        )
    }

    private fun parseSocksOrHttp(uriStr: String, protocol: ProxyProtocol): ProxyServerEntity? {
        val normalized = if (uriStr.startsWith("socks://", ignoreCase = true)) {
            "socks5://" + uriStr.substringAfter("://")
        } else {
            uriStr
        }
        val uri = URI(normalized)
        val host = uri.host ?: return null
        val defaultPort = when (protocol) {
            ProxyProtocol.SOCKS5 -> 1080
            ProxyProtocol.HTTPS -> 443
            else -> 8080
        }
        val port = if (uri.port > 0) uri.port else defaultPort
        val userInfo = uri.rawUserInfo?.let { rawInfo ->
            if (!rawInfo.contains(":") && rawInfo.length > 4) {
                decodeBase64Flexible(rawInfo).ifBlank { urlDecode(rawInfo) }
            } else {
                urlDecode(rawInfo)
            }
        }.orEmpty()
        val username = userInfo.substringBefore(":", "")
        val password = if (userInfo.contains(":")) userInfo.substringAfter(":") else ""
        val remark = uri.fragment?.let { urlDecode(it) }.orEmpty()
        return ProxyServerEntity(
            name = remark.ifBlank { "$host:$port" },
            protocol = protocol.name,
            host = host,
            port = port,
            username = username,
            password = password,
            tls = protocol == ProxyProtocol.HTTPS,
            rawUri = uriStr,
        )
    }

    private fun looksLikeProxyUri(value: String): Boolean {
        val lower = value.lowercase()
        return listOf("ss://", "ssr://", "vmess://", "vless://", "trojan://", "socks://", "socks5://", "http://", "https://")
            .any { lower.startsWith(it) }
    }

    private fun splitHostPort(input: String): Pair<String, Int>? {
        return if (input.startsWith("[")) {
            val end = input.indexOf("]")
            if (end <= 1) return null
            val host = input.substring(1, end)
            val port = input.substringAfter("]:", "").toIntOrNull() ?: return null
            host to port
        } else {
            val idx = input.lastIndexOf(":")
            if (idx <= 0) return null
            val host = input.substring(0, idx)
            val port = input.substring(idx + 1).toIntOrNull() ?: return null
            if (port !in 1..65535) return null
            host to port
        }
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf("=")
            if (idx <= 0) null
            else urlDecode(pair.substring(0, idx)) to urlDecode(pair.substring(idx + 1))
        }.toMap()
    }

    private fun decodeBase64Flexible(input: String): String {
        val cleaned = input.trim().replace("\n", "").replace("\r", "").replace(" ", "")
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            val bytes = Base64.decode(padded, Base64.URL_SAFE or Base64.NO_WRAP)
            String(bytes, StandardCharsets.UTF_8)
        }.recoverCatching {
            val bytes = Base64.decode(padded, Base64.DEFAULT)
            String(bytes, StandardCharsets.UTF_8)
        }.getOrDefault("")
    }

    private fun encodeBase64Url(value: String): String =
        Base64.encodeToString(value.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    private fun encodeBase64Std(value: String): String =
        Base64.encodeToString(value.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

    private fun urlDecode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun urlEncode(value: String): String =
        runCatching { URLEncoder.encode(value, "UTF-8") }.getOrDefault(value)
}
