package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ConnectionState
import com.example.data.ProxyProtocol
import com.example.data.formatSpeed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.RocketTheme

@Composable
fun HeroConnectionCard(
    connectionState: ConnectionState,
    uptimeText: String,
    activeServerName: String,
    effectiveModeLabel: String,
    networkLabel: String,
    upSpeed: Long,
    downSpeed: Long,
    statusMessage: String?,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = connectionState == ConnectionState.CONNECTED
    val isBusy = connectionState == ConnectionState.CONNECTING || connectionState == ConnectionState.DISCONNECTING
    val colors = RocketTheme.colors

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_alpha",
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_network_hero)
    } else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.heroBackdrop,
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) colors.connected.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
        ),
        tonalElevation = 4.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_network_hero,
                contentDescription = "Network topology hero backdrop",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                alpha = if (isConnected) 0.55f else 0.35f,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.heroBackdrop.copy(alpha = 0.48f),
                                colors.heroBackdrop.copy(alpha = 0.86f),
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (connectionState) {
                                            ConnectionState.CONNECTED -> colors.connected.copy(alpha = pulseAlpha)
                                            ConnectionState.CONNECTING, ConnectionState.DISCONNECTING -> colors.warning
                                            ConnectionState.ERROR -> colors.reject
                                            ConnectionState.DISCONNECTED -> Color.White.copy(alpha = 0.35f)
                                        }
                                    )
                            )
                            Text(
                                text = when (connectionState) {
                                    ConnectionState.CONNECTED -> "CONNECTED"
                                    ConnectionState.CONNECTING -> "CONNECTING…"
                                    ConnectionState.DISCONNECTING -> "STOPPING…"
                                    ConnectionState.ERROR -> "ERROR"
                                    ConnectionState.DISCONNECTED -> "NOT CONNECTED"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (connectionState) {
                                    ConnectionState.CONNECTED -> colors.connected
                                    ConnectionState.CONNECTING, ConnectionState.DISCONNECTING -> colors.warning
                                    ConnectionState.ERROR -> colors.reject
                                    ConnectionState.DISCONNECTED -> Color.White.copy(alpha = 0.72f)
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = activeServerName.ifBlank { "Rule Filter (Direct)" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = statusMessage ?: "$effectiveModeLabel · $networkLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(contentAlignment = Alignment.Center) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = colors.telemetryCyan,
                                strokeWidth = 3.dp,
                            )
                        } else {
                            Switch(
                                checked = isConnected,
                                onCheckedChange = { onToggle() },
                                modifier = Modifier.testTag("vpn_connect_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = colors.connected,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
                                    uncheckedBorderColor = Color.White.copy(alpha = 0.35f),
                                ),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroStatCell("UPTIME", uptimeText, Color.White)
                    HeroStatCell("UPLOAD", "↑ ${formatSpeed(upSpeed)}", colors.uploadSeries)
                    HeroStatCell("DOWNLOAD", "↓ ${formatSpeed(downSpeed)}", colors.downloadSeries)
                }
            }
        }
    }
}

@Composable
private fun HeroStatCell(label: String, value: String, valueColor: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
        )
        Text(
            text = value,
            style = MonoMetricMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun ProtocolBadge(protocol: String, modifier: Modifier = Modifier) {
    val parsed = ProxyProtocol.fromString(protocol)
    val bgColor = when (parsed) {
        ProxyProtocol.SHADOWSOCKS, ProxyProtocol.SHADOWSOCKSR -> MaterialTheme.colorScheme.primaryContainer
        ProxyProtocol.VMESS, ProxyProtocol.VLESS -> MaterialTheme.colorScheme.secondaryContainer
        ProxyProtocol.TROJAN -> RocketTheme.colors.warningContainer
        ProxyProtocol.SOCKS5, ProxyProtocol.HTTP, ProxyProtocol.HTTPS -> RocketTheme.colors.directContainer
    }
    val fgColor = when (parsed) {
        ProxyProtocol.SHADOWSOCKS, ProxyProtocol.SHADOWSOCKSR -> MaterialTheme.colorScheme.onPrimaryContainer
        ProxyProtocol.VMESS, ProxyProtocol.VLESS -> MaterialTheme.colorScheme.onSecondaryContainer
        ProxyProtocol.TROJAN -> RocketTheme.colors.warning
        ProxyProtocol.SOCKS5, ProxyProtocol.HTTP, ProxyProtocol.HTTPS -> RocketTheme.colors.direct
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
    ) {
        Text(
            text = parsed.shortCode,
            style = MaterialTheme.typography.labelSmall,
            color = fgColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun PolicyBadge(policy: String, modifier: Modifier = Modifier) {
    val colors = RocketTheme.colors
    val (bg, fg) = when (policy.uppercase()) {
        "DIRECT" -> colors.directContainer to colors.direct
        "REJECT" -> colors.rejectContainer to colors.reject
        else -> colors.proxyContainer to colors.proxy
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg,
    ) {
        Text(
            text = policy.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun LatencyPill(
    latencyMs: Int?,
    isReachable: Boolean?,
    isTesting: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = RocketTheme.colors
    if (isTesting) {
        CircularProgressIndicator(
            modifier = modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        return
    }

    val (text, color) = when {
        isReachable == false -> "Timeout" to colors.reject
        latencyMs == null -> "Test" to MaterialTheme.colorScheme.onSurfaceVariant
        latencyMs < 150 -> "$latencyMs ms" to colors.connected
        latencyMs < 400 -> "$latencyMs ms" to colors.warning
        else -> "$latencyMs ms" to colors.reject
    }

    Text(
        text = text,
        style = MonoMetricMedium,
        color = color,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(
    title: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun LiveSpeedChart(
    uploadHistory: List<Long>,
    downloadHistory: List<Long>,
    modifier: Modifier = Modifier,
) {
    val colors = RocketTheme.colors
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val upColor = colors.uploadSeries
    val downColor = colors.downloadSeries

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(vertical = 10.dp),
    ) {
        val w = size.width
        val h = size.height
        val count = maxOf(uploadHistory.size, downloadHistory.size, 2)
        val peak = maxOf(
            uploadHistory.maxOrNull() ?: 0L,
            downloadHistory.maxOrNull() ?: 0L,
            1024L,
        ).toFloat()

        // Horizontal guide lines
        for (i in 1..3) {
            val y = h * (i / 4f)
            drawLine(
                color = gridColor.copy(alpha = 0.5f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
            )
        }

        fun drawSeries(values: List<Long>, strokeColor: Color) {
            if (values.size < 2) return
            val stepX = w / (count - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()
            values.forEachIndexed { idx, v ->
                val x = idx * stepX
                val normalized = (v.toFloat() / peak).coerceIn(0f, 1f)
                val y = h - (normalized * (h - 14f)) - 6f
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = (idx - 1) * stepX
                    val midX = (prevX + x) / 2f
                    val prevNorm = (values[idx - 1].toFloat() / peak).coerceIn(0f, 1f)
                    val prevY = h - (prevNorm * (h - 14f)) - 6f
                    linePath.cubicTo(midX, prevY, midX, y, x, y)
                    fillPath.cubicTo(midX, prevY, midX, y, x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(strokeColor.copy(alpha = 0.28f), strokeColor.copy(alpha = 0.0f)),
                ),
            )
            drawPath(
                path = linePath,
                color = strokeColor,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        drawSeries(downloadHistory, downColor)
        drawSeries(uploadHistory, upColor)
    }
}
