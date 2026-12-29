package com.example.vpn

import android.net.VpnService
import android.os.SystemClock
import android.util.Base64
import com.example.data.DnsHostEntity
import com.example.data.ProxyProtocol
import com.example.data.ProxyServerEntity
import com.example.data.RewriteRuleEntity
import com.example.data.RoutingMode
import com.example.data.RoutingRuleEntity
import com.example.data.RulePolicy
import com.example.data.TrafficLogEntity
import com.example.network.RuleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicLong

class LocalProxyServer(
    private val vpnService: VpnService,
    private val scope: CoroutineScope,
    private val httpPort: Int,
    private val socksPort: Int,
    private val serverProvider: () -> ProxyServerEntity?,
    private val modeProvider: () -> RoutingMode,
    private val rulesProvider: () -> List<RoutingRuleEntity>,
    private val rewritesProvider: () -> List<RewriteRuleEntity>,
    private val hostsProvider: () -> List<DnsHostEntity>,
    private val adBlockProvider: () -> Boolean,
    private val bypassLanProvider: () -> Boolean,
    private val onLog: (TrafficLogEntity) -> Unit,
) {
    private var httpServerSocket: ServerSocket? = null
    private var socksServerSocket: ServerSocket? = null
    private var httpJob: Job? = null
    private var socksJob: Job? = null

    val bytesUp = AtomicLong(0L)
    val bytesDown = AtomicLong(0L)

    fun start() {
        httpJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress("127.0.0.1", httpPort))
                httpServerSocket = ss
                while (isActive && !ss.isClosed) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        runCatching { handleHttpClient(client) }
                            .onFailure { runCatching { client.close() } }
                    }
                }
            }
        }

        socksJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress("127.0.0.1", socksPort))
                socksServerSocket = ss
                while (isActive && !ss.isClosed) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        runCatching { handleSocks5Client(client) }
                            .onFailure { runCatching { client.close() } }
                    }
                }
            }
        }
    }

    fun stop() {
        httpJob?.cancel()
        socksJob?.cancel()
        runCatching { httpServerSocket?.close() }
        runCatching { socksServerSocket?.close() }
        httpServerSocket = null
        socksServerSocket = null
    }

    private fun handleHttpClient(client: Socket) {
        val start = SystemClock.elapsedRealtime()
        try {
            client.use { c ->
                c.soTimeout = 30_000
                val input = BufferedInputStream(c.getInputStream())
                val output = BufferedOutputStream(c.getOutputStream())
                val headerBytes = readHttpHeader(input) ?: return
            val headerText = String(headerBytes, StandardCharsets.ISO_8859_1)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val tokens = requestLine.split(" ")
            if (tokens.size < 2) return

            val method = tokens[0].uppercase()
            val target = tokens[1]
            val userAgent = lines.firstOrNull { it.startsWith("User-Agent:", true) }?.substringAfter(":")?.trim()

            val (host, port) = parseHttpTarget(method, target, lines) ?: return
            val evaluation = RuleEngine.evaluate(
                host = host,
                userAgent = userAgent,
                mode = modeProvider(),
                rules = rulesProvider(),
                rewrites = rewritesProvider(),
                adBlockEnabled = adBlockProvider(),
                bypassLan = bypassLanProvider(),
            )

            TunnelStateHolder.recordRequestCount(evaluation.policy.label)
            val selectedServer = serverProvider()

            if (evaluation.policy == RulePolicy.REJECT) {
                val resp = "HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                output.write(resp.toByteArray(StandardCharsets.ISO_8859_1))
                output.flush()
                onLog(
                    TrafficLogEntity(
                        host = host,
                        port = port,
                        method = method,
                        protocol = if (method == "CONNECT") "HTTPS" else "HTTP",
                        matchedRule = evaluation.matchedRuleLabel,
                        policy = RulePolicy.REJECT.label,
                        serverName = "Blocked",
                        latencyMs = SystemClock.elapsedRealtime() - start,
                        status = "403",
                        detail = "Blocked by routing rule",
                    )
                )
                return
            }

            val resolvedHost = RuleEngine.resolveLocalHost(host, hostsProvider()) ?: host
            val (upstreamSocket, routeNote, serverLabel) = openUpstream(
                targetHost = resolvedHost,
                targetPort = port,
                policy = evaluation.policy,
                server = selectedServer,
            )

            if (upstreamSocket == null) {
                val resp = "HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                output.write(resp.toByteArray(StandardCharsets.ISO_8859_1))
                output.flush()
                onLog(
                    TrafficLogEntity(
                        host = host,
                        port = port,
                        method = method,
                        protocol = if (method == "CONNECT") "HTTPS" else "HTTP",
                        matchedRule = evaluation.matchedRuleLabel,
                        policy = evaluation.policy.label,
                        serverName = serverLabel,
                        latencyMs = SystemClock.elapsedRealtime() - start,
                        status = "502",
                        detail = routeNote,
                    )
                )
                return
            }

            upstreamSocket.use { up ->
                val connectLatency = SystemClock.elapsedRealtime() - start
                if (method == "CONNECT") {
                    output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    output.flush()
                } else {
                    val rewrittenRequest = rewriteHttpForwardRequest(headerText, target, host, port)
                    up.getOutputStream().write(rewrittenRequest.toByteArray(StandardCharsets.ISO_8859_1))
                    up.getOutputStream().flush()
                }

                val (upCount, downCount) = relayBidirectional(input, output, up.getInputStream(), up.getOutputStream())
                bytesUp.addAndGet(upCount)
                bytesDown.addAndGet(downCount)
                onLog(
                    TrafficLogEntity(
                        host = host,
                        port = port,
                        method = method,
                        protocol = if (method == "CONNECT") "HTTPS" else "HTTP",
                        matchedRule = evaluation.matchedRuleLabel,
                        policy = evaluation.policy.label,
                        serverName = serverLabel,
                        latencyMs = connectLatency,
                        uploadBytes = upCount,
                        downloadBytes = downCount,
                        status = "200",
                        detail = routeNote,
                    )
                )
            }
        }
        } catch (_: IOException) {
            // Expected on client timeout, reset, or abrupt disconnect
        } catch (_: Exception) {
            // Guard worker thread against malformed client requests
        }
    }

    private fun handleSocks5Client(client: Socket) {
        val start = SystemClock.elapsedRealtime()
        try {
        client.use { c ->
            c.soTimeout = 30_000
            val input = BufferedInputStream(c.getInputStream())
            val output = BufferedOutputStream(c.getOutputStream())

            val ver = input.read()
            if (ver != 0x05) return
            val nMethods = input.read()
            if (nMethods < 0) return
            repeat(nMethods) { if (input.read() < 0) return }
            output.write(byteArrayOf(0x05, 0x00))
            output.flush()

            val reqVer = input.read()
            val cmd = input.read()
            input.read() // reserved
            val atyp = input.read()
            if (reqVer != 0x05 || cmd != 0x01) {
                output.write(byteArrayOf(0x05, 0x07, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                output.flush()
                return
            }

            val host = when (atyp) {
                0x01 -> {
                    val buf = ByteArray(4)
                    readFully(input, buf) ?: return
                    InetAddress.getByAddress(buf).hostAddress ?: return
                }

                0x03 -> {
                    val len = input.read()
                    if (len <= 0) return
                    val buf = ByteArray(len)
                    readFully(input, buf) ?: return
                    String(buf, StandardCharsets.US_ASCII)
                }

                0x04 -> {
                    val buf = ByteArray(16)
                    readFully(input, buf) ?: return
                    InetAddress.getByAddress(buf).hostAddress ?: return
                }

                else -> return
            }
            val portBytes = ByteArray(2)
            readFully(input, portBytes) ?: return
            val port = ((portBytes[0].toInt() and 0xFF) shl 8) or (portBytes[1].toInt() and 0xFF)

            val evaluation = RuleEngine.evaluate(
                host = host,
                mode = modeProvider(),
                rules = rulesProvider(),
                rewrites = rewritesProvider(),
                adBlockEnabled = adBlockProvider(),
                bypassLan = bypassLanProvider(),
            )
            TunnelStateHolder.recordRequestCount(evaluation.policy.label)

            if (evaluation.policy == RulePolicy.REJECT) {
                output.write(byteArrayOf(0x05, 0x02, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                output.flush()
                onLog(
                    TrafficLogEntity(
                        host = host,
                        port = port,
                        method = "SOCKS5",
                        protocol = "TCP",
                        matchedRule = evaluation.matchedRuleLabel,
                        policy = RulePolicy.REJECT.label,
                        serverName = "Blocked",
                        latencyMs = SystemClock.elapsedRealtime() - start,
                        status = "BLOCKED",
                    )
                )
                return
            }

            val resolvedHost = RuleEngine.resolveLocalHost(host, hostsProvider()) ?: host
            val (upstreamSocket, routeNote, serverLabel) = openUpstream(
                targetHost = resolvedHost,
                targetPort = port,
                policy = evaluation.policy,
                server = serverProvider(),
            )
            if (upstreamSocket == null) {
                output.write(byteArrayOf(0x05, 0x05, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                output.flush()
                return
            }

            upstreamSocket.use { up ->
                output.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                output.flush()
                val connectLatency = SystemClock.elapsedRealtime() - start
                val (upCount, downCount) = relayBidirectional(input, output, up.getInputStream(), up.getOutputStream())
                bytesUp.addAndGet(upCount)
                bytesDown.addAndGet(downCount)
                onLog(
                    TrafficLogEntity(
                        host = host,
                        port = port,
                        method = "SOCKS5",
                        protocol = "TCP",
                        matchedRule = evaluation.matchedRuleLabel,
                        policy = evaluation.policy.label,
                        serverName = serverLabel,
                        latencyMs = connectLatency,
                        uploadBytes = upCount,
                        downloadBytes = downCount,
                        status = "OK",
                        detail = routeNote,
                    )
                )
            }
        }
        } catch (_: IOException) {
            // Expected on client timeout, reset, or abrupt disconnect
        } catch (_: Exception) {
            // Guard worker thread against malformed client requests
        }
    }

    private fun openUpstream(
        targetHost: String,
        targetPort: Int,
        policy: RulePolicy,
        server: ProxyServerEntity?,
    ): Triple<Socket?, String, String> {
        if (policy == RulePolicy.DIRECT || server == null) {
            return runCatching {
                val socket = Socket()
                vpnService.protect(socket)
                socket.connect(InetSocketAddress(targetHost, targetPort), 10_000)
                Triple(socket, "Direct protected socket", "DIRECT")
            }.getOrElse {
                Triple(null, it.localizedMessage ?: "Direct connect failed", "DIRECT")
            }
        }

        val proto = ProxyProtocol.fromString(server.protocol)
        return when (proto) {
            ProxyProtocol.HTTP, ProxyProtocol.HTTPS -> openViaHttpProxy(server, targetHost, targetPort)
            ProxyProtocol.SOCKS5 -> openViaSocks5Proxy(server, targetHost, targetPort)
            else -> {
                // Non-native encrypted tunnel protocols require bundled native core binaries.
                // Fall back honestly to direct protected routing while logging protocol status clearly.
                runCatching {
                    val socket = Socket()
                    vpnService.protect(socket)
                    socket.connect(InetSocketAddress(targetHost, targetPort), 10_000)
                    Triple(
                        socket,
                        "${proto.label} core not bundled; routed direct with local rule filtering",
                        "${server.name} (Rule-Only)",
                    )
                }.getOrElse {
                    Triple(null, it.localizedMessage ?: "Fallback connect failed", server.name)
                }
            }
        }
    }

    private fun openViaHttpProxy(
        server: ProxyServerEntity,
        targetHost: String,
        targetPort: Int,
    ): Triple<Socket?, String, String> {
        return runCatching {
            val socket = Socket()
            vpnService.protect(socket)
            socket.connect(InetSocketAddress(server.host, server.port), 10_000)
            val req = buildString {
                append("CONNECT $targetHost:$targetPort HTTP/1.1\r\n")
                append("Host: $targetHost:$targetPort\r\n")
                if (server.username.isNotBlank()) {
                    val creds = "${server.username}:${server.password}"
                    val token = Base64.encodeToString(creds.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                    append("Proxy-Authorization: Basic $token\r\n")
                }
                append("\r\n")
            }
            socket.getOutputStream().write(req.toByteArray(StandardCharsets.ISO_8859_1))
            socket.getOutputStream().flush()
            val header = readHttpHeader(socket.getInputStream()) ?: error("Empty proxy response")
            val firstLine = String(header, StandardCharsets.ISO_8859_1).lineSequence().firstOrNull().orEmpty()
            if (!firstLine.contains("200")) {
                socket.close()
                error("Upstream proxy rejected: $firstLine")
            }
            Triple(socket, "Forwarded via HTTP proxy", server.name)
        }.getOrElse {
            Triple(null, it.localizedMessage ?: "HTTP proxy failed", server.name)
        }
    }

    private fun openViaSocks5Proxy(
        server: ProxyServerEntity,
        targetHost: String,
        targetPort: Int,
    ): Triple<Socket?, String, String> {
        return runCatching {
            val socket = Socket()
            vpnService.protect(socket)
            socket.connect(InetSocketAddress(server.host, server.port), 10_000)
            val out = socket.getOutputStream()
            val inp = socket.getInputStream()

            val hasAuth = server.username.isNotBlank()
            out.write(if (hasAuth) byteArrayOf(0x05, 0x02, 0x00, 0x02) else byteArrayOf(0x05, 0x01, 0x00))
            out.flush()
            val greet = ByteArray(2)
            readFully(inp, greet) ?: error("SOCKS5 greeting closed")
            if (greet[1] == 0x02.toByte()) {
                val u = server.username.toByteArray(StandardCharsets.UTF_8)
                val p = server.password.toByteArray(StandardCharsets.UTF_8)
                val authReq = ByteArray(3 + u.size + p.size)
                authReq[0] = 0x01
                authReq[1] = u.size.toByte()
                u.copyInto(authReq, 2)
                authReq[2 + u.size] = p.size.toByte()
                p.copyInto(authReq, 3 + u.size)
                out.write(authReq)
                out.flush()
                val authResp = ByteArray(2)
                readFully(inp, authResp) ?: error("SOCKS5 auth closed")
                if (authResp[1] != 0x00.toByte()) error("SOCKS5 auth rejected")
            }

            val hostBytes = targetHost.toByteArray(StandardCharsets.US_ASCII)
            val req = ByteArray(7 + hostBytes.size)
            req[0] = 0x05
            req[1] = 0x01
            req[2] = 0x00
            req[3] = 0x03
            req[4] = hostBytes.size.toByte()
            hostBytes.copyInto(req, 5)
            req[5 + hostBytes.size] = ((targetPort shr 8) and 0xFF).toByte()
            req[6 + hostBytes.size] = (targetPort and 0xFF).toByte()
            out.write(req)
            out.flush()

            val replyHead = ByteArray(4)
            readFully(inp, replyHead) ?: error("SOCKS5 connect reply closed")
            if (replyHead[1] != 0x00.toByte()) error("SOCKS5 connect error ${replyHead[1]}")
            val skipLen = when (replyHead[3].toInt() and 0xFF) {
                0x01 -> 4 + 2
                0x04 -> 16 + 2
                0x03 -> (inp.read().coerceAtLeast(0)) + 2
                else -> 0
            }
            if (skipLen > 0) readFully(inp, ByteArray(skipLen))
            Triple(socket, "Forwarded via SOCKS5 proxy", server.name)
        }.getOrElse {
            Triple(null, it.localizedMessage ?: "SOCKS5 proxy failed", server.name)
        }
    }

    private fun relayBidirectional(
        clientIn: InputStream,
        clientOut: OutputStream,
        upIn: InputStream,
        upOut: OutputStream,
    ): Pair<Long, Long> {
        val uploaded = AtomicLong(0L)
        val downloaded = AtomicLong(0L)
        val upThread = Thread {
            val buf = ByteArray(8192)
            runCatching {
                while (true) {
                    val n = clientIn.read(buf)
                    if (n <= 0) break
                    upOut.write(buf, 0, n)
                    upOut.flush()
                    uploaded.addAndGet(n.toLong())
                }
            }
        }
        val downThread = Thread {
            val buf = ByteArray(8192)
            runCatching {
                while (true) {
                    val n = upIn.read(buf)
                    if (n <= 0) break
                    clientOut.write(buf, 0, n)
                    clientOut.flush()
                    downloaded.addAndGet(n.toLong())
                }
            }
        }
        upThread.start()
        downThread.start()
        runCatching { upThread.join(60_000) }
        runCatching { downThread.join(60_000) }
        return uploaded.get() to downloaded.get()
    }

    private fun readHttpHeader(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var matched = 0
        return try {
            while (out.size() < 32_768) {
                val b = input.read()
                if (b < 0) return if (out.size() > 0) out.toByteArray() else null
                out.write(b)
                matched = when {
                    (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
                    (matched == 1 || matched == 3) && b == '\n'.code -> matched + 1
                    b == '\r'.code -> 1
                    else -> 0
                }
                if (matched == 4) return out.toByteArray()
            }
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun parseHttpTarget(method: String, target: String, lines: List<String>): Pair<String, Int>? {
        if (method == "CONNECT") {
            val host = target.substringBefore(":")
            val port = target.substringAfter(":", "443").toIntOrNull() ?: 443
            return host to port
        }
        val hostHeader = lines.firstOrNull { it.startsWith("Host:", true) }?.substringAfter(":")?.trim()
        val raw = if (target.startsWith("http://", true) || target.startsWith("https://", true)) {
            target.substringAfter("://").substringBefore("/")
        } else {
            hostHeader ?: return null
        }
        val host = raw.substringBefore(":")
        val defaultPort = if (target.startsWith("https://", true)) 443 else 80
        val port = raw.substringAfter(":", defaultPort.toString()).toIntOrNull() ?: defaultPort
        return host to port
    }

    private fun rewriteHttpForwardRequest(header: String, target: String, host: String, port: Int): String {
        val path = if (target.startsWith("http://", true)) {
            val afterScheme = target.substringAfter("://")
            val idx = afterScheme.indexOf("/")
            if (idx >= 0) afterScheme.substring(idx) else "/"
        } else target
        val lines = header.split("\r\n").toMutableList()
        if (lines.isNotEmpty()) {
            val first = lines[0].split(" ")
            if (first.size >= 3) {
                lines[0] = "${first[0]} $path ${first[2]}"
            }
        }
        return lines.joinToString("\r\n")
    }

    private fun readFully(input: InputStream, buf: ByteArray): ByteArray? {
        return try {
            var offset = 0
            while (offset < buf.size) {
                val n = input.read(buf, offset, buf.size - offset)
                if (n < 0) return null
                offset += n
            }
            buf
        } catch (_: IOException) {
            null
        }
    }
}
