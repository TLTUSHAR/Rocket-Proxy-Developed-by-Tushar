package com.example.network

import android.os.SystemClock
import com.example.data.DnsAnswerRecord
import com.example.data.DnsMode
import com.example.data.DnsQueryResult
import com.example.data.ProxyServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SubscriptionFetchResult(
    val servers: List<ProxyServerEntity>,
    val usedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireAt: Long = 0L,
    val error: String? = null,
)

data class PingResult(
    val reachable: Boolean,
    val latencyMs: Int?,
    val detail: String,
)

object NetworkTools {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun tcpPing(host: String, port: Int, timeoutMs: Int = 3500): PingResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val start = SystemClock.elapsedRealtime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host.trim(), port), timeoutMs)
                }
                val rtt = (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
                PingResult(reachable = true, latencyMs = rtt, detail = "$rtt ms")
            }.getOrElse { ex ->
                PingResult(reachable = false, latencyMs = null, detail = ex.localizedMessage ?: "Timeout")
            }
        }

    suspend fun httpUrlTest(url: String): PingResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim().ifBlank { "https://cp.cloudflare.com/generate_204" }
        val request = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "RocketProxy/1.0")
            .head()
            .build()
        runCatching {
            val start = SystemClock.elapsedRealtime()
            httpClient.newCall(request).execute().use { response ->
                val rtt = (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
                PingResult(
                    reachable = response.isSuccessful || response.code == 204 || response.code in 300..399,
                    latencyMs = rtt,
                    detail = "HTTP ${response.code} · $rtt ms",
                )
            }
        }.getOrElse { ex ->
            PingResult(reachable = false, latencyMs = null, detail = ex.localizedMessage ?: "Failed")
        }
    }

    suspend fun fetchSubscription(url: String): SubscriptionFetchResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
            return@withContext SubscriptionFetchResult(emptyList(), error = "URL must start with http:// or https://")
        }
        runCatching {
            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "Shadowrocket/2.2 RocketProxy/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SubscriptionFetchResult(
                        emptyList(),
                        error = "Server returned HTTP ${response.code}",
                    )
                }
                val body = response.body?.string().orEmpty()
                val servers = ProxyUriParser.parseBatch(body)
                val userInfo = response.header("Subscription-Userinfo").orEmpty()
                val upload = extractInfoValue(userInfo, "upload")
                val download = extractInfoValue(userInfo, "download")
                val total = extractInfoValue(userInfo, "total")
                val expire = extractInfoValue(userInfo, "expire") * 1000L

                if (servers.isEmpty()) {
                    SubscriptionFetchResult(
                        emptyList(),
                        usedBytes = upload + download,
                        totalBytes = total,
                        expireAt = expire,
                        error = "No supported proxy URIs found in subscription payload",
                    )
                } else {
                    SubscriptionFetchResult(
                        servers = servers,
                        usedBytes = upload + download,
                        totalBytes = total,
                        expireAt = expire,
                    )
                }
            }
        }.getOrElse { ex ->
            SubscriptionFetchResult(emptyList(), error = ex.localizedMessage ?: "Network request failed")
        }
    }

    suspend fun fetchRemoteText(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "RocketProxy/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
        }
    }

    suspend fun queryDnsOverHttps(
        domain: String,
        recordType: String = "A",
        dnsMode: DnsMode,
        customDohUrl: String = "",
    ): DnsQueryResult = withContext(Dispatchers.IO) {
        val cleanDomain = domain.trim()
        val baseUrl = when (dnsMode) {
            DnsMode.DOH_GOOGLE -> "https://dns.google/resolve"
            DnsMode.DOH_QUAD9 -> "https://dns.quad9.net/dns-query"
            DnsMode.CUSTOM -> customDohUrl.trim().ifBlank { "https://cloudflare-dns.com/dns-query" }
            else -> "https://cloudflare-dns.com/dns-query"
        }
        val separator = if (baseUrl.contains("?")) "&" else "?"
        val encodedName = URLEncoder.encode(cleanDomain, "UTF-8")
        val fullUrl = "$baseUrl${separator}name=$encodedName&type=$recordType"

        val request = Request.Builder()
            .url(fullUrl)
            .header("Accept", "application/dns-json")
            .build()

        runCatching {
            val start = SystemClock.elapsedRealtime()
            httpClient.newCall(request).execute().use { response ->
                val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                if (!response.isSuccessful) {
                    return@withContext DnsQueryResult(
                        domain = cleanDomain,
                        recordType = recordType,
                        resolver = baseUrl,
                        latencyMs = elapsed,
                        error = "DoH HTTP ${response.code}",
                    )
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val status = json.optInt("Status", 0)
                val answersArr = json.optJSONArray("Answer")
                val answers = buildList {
                    if (answersArr != null) {
                        for (i in 0 until answersArr.length()) {
                            val item = answersArr.getJSONObject(i)
                            add(
                                DnsAnswerRecord(
                                    name = item.optString("name", cleanDomain),
                                    type = dnsTypeName(item.optInt("type", 1)),
                                    ttl = item.optInt("TTL", 0),
                                    data = item.optString("data", ""),
                                )
                            )
                        }
                    }
                }
                DnsQueryResult(
                    domain = cleanDomain,
                    recordType = recordType,
                    resolver = baseUrl,
                    latencyMs = elapsed,
                    answers = answers,
                    error = if (status != 0 && answers.isEmpty()) "DNS status code $status" else null,
                )
            }
        }.getOrElse { ex ->
            DnsQueryResult(
                domain = cleanDomain,
                recordType = recordType,
                resolver = baseUrl,
                latencyMs = 0L,
                error = ex.localizedMessage ?: "DNS lookup failed",
            )
        }
    }

    private fun extractInfoValue(header: String, key: String): Long {
        if (header.isBlank()) return 0L
        val regex = Regex("$key=(\\d+)", RegexOption.IGNORE_CASE)
        return regex.find(header)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    }

    private fun dnsTypeName(code: Int): String = when (code) {
        1 -> "A"
        2 -> "NS"
        5 -> "CNAME"
        12 -> "PTR"
        15 -> "MX"
        16 -> "TXT"
        28 -> "AAAA"
        else -> "TYPE$code"
    }
}
