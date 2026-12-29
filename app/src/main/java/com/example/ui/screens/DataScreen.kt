package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TrafficLogEntity
import com.example.data.formatBytes
import com.example.data.formatSpeed
import com.example.ui.RocketViewModel
import com.example.ui.components.LiveSpeedChart
import com.example.ui.components.PolicyBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.RocketTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DataScreen(
    viewModel: RocketViewModel,
    modifier: Modifier = Modifier,
) {
    val tunnel by viewModel.tunnelState.collectAsStateWithLifecycle()
    val logs by viewModel.trafficLogs.collectAsStateWithLifecycle()
    val dnsQuerying by viewModel.dnsQuerying.collectAsStateWithLifecycle()
    val dnsResult by viewModel.dnsResult.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var logFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedLog by remember { mutableStateOf<TrafficLogEntity?>(null) }

    var dnsDomain by remember { mutableStateOf("cloudflare.com") }
    var dnsType by remember { mutableStateOf("A") }

    val filteredLogs = remember(logs, logFilter, searchQuery) {
        logs.filter { entry ->
            val matchPolicy = logFilter == "ALL" || entry.policy.equals(logFilter, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                entry.host.contains(searchQuery, true) ||
                entry.matchedRule.contains(searchQuery, true)
            matchPolicy && matchQuery
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Data & Inspector", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Live speeds, DoH diagnostics & request logs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { viewModel.clearLogs() },
                        modifier = Modifier.testTag("clear_logs_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear traffic logs")
                    }
                }
            }

            // Live Speed Chart Card
            item {
                val colors = RocketTheme.colors
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.cardBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SpeedReadout("UPLOAD", formatSpeed(tunnel.traffic.uploadBytesPerSec), colors.uploadSeries)
                            SpeedReadout("DOWNLOAD", formatSpeed(tunnel.traffic.downloadBytesPerSec), colors.downloadSeries)
                        }
                        LiveSpeedChart(
                            uploadHistory = tunnel.traffic.uploadHistory,
                            downloadHistory = tunnel.traffic.downloadHistory,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            CompactStat("Wi-Fi", formatBytes(tunnel.traffic.wifiBytes))
                            CompactStat("Cellular", formatBytes(tunnel.traffic.cellularBytes))
                            CompactStat("Session Up", formatBytes(tunnel.traffic.sessionUploadBytes))
                            CompactStat("Session Dn", formatBytes(tunnel.traffic.sessionDownloadBytes))
                        }
                    }
                }
            }

            // Policy Counters Row
            item {
                val colors = RocketTheme.colors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PolicyCounterCard("PROXY", tunnel.traffic.proxyRequests, colors.proxy, Modifier.weight(1f))
                    PolicyCounterCard("DIRECT", tunnel.traffic.directRequests, colors.direct, Modifier.weight(1f))
                    PolicyCounterCard("REJECT", tunnel.traffic.rejectedRequests, colors.reject, Modifier.weight(1f))
                }
            }

            // Real DoH DNS Lookup Diagnostic Card
            item {
                SectionHeader("DNS Lookup Diagnostic", trailingText = prefs.dnsMode.label)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = dnsDomain,
                                onValueChange = { dnsDomain = it },
                                label = { Text("Domain") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dns_lookup_input"),
                            )
                            Button(
                                onClick = { viewModel.runDnsLookup(dnsDomain, dnsType) },
                                enabled = !dnsQuerying,
                                modifier = Modifier.testTag("dns_lookup_button"),
                            ) {
                                if (dnsQuerying) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Outlined.Dns, contentDescription = "Resolve DNS", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Resolve")
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("A", "AAAA", "CNAME", "TXT", "MX").forEach { rt ->
                                FilterChip(
                                    selected = dnsType == rt,
                                    onClick = { dnsType = rt },
                                    label = { Text(rt, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        dnsResult?.let { result ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("${result.domain} (${result.recordType})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        Text("${result.latencyMs} ms", style = MonoCodeSmall, color = RocketTheme.colors.connected)
                                    }
                                    if (result.error != null) {
                                        Text(result.error, style = MaterialTheme.typography.bodySmall, color = RocketTheme.colors.reject)
                                    } else if (result.answers.isEmpty()) {
                                        Text("No records returned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        result.answers.forEach { ans ->
                                            Text(
                                                text = "${ans.type}  ${ans.data}  (TTL ${ans.ttl}s)",
                                                style = MonoCodeSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Traffic Requests Log Section
            item {
                SectionHeader("Recent Requests", trailingText = "${filteredLogs.size} entries")
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter by host or rule…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("ALL", "PROXY", "DIRECT", "REJECT")) { f ->
                        FilterChip(
                            selected = logFilter == f,
                            onClick = { logFilter = f },
                            label = { Text(f, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Timeline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("No Traffic Logs Yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Connect the local tunnel or run a DNS Lookup above to inspect real-time requests.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredLogs, key = { "log_${it.id}" }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedLog = entry },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = entry.method,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${entry.host}:${entry.port}",
                                        style = MonoCodeSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${timeFmt.format(Date(entry.timestamp))} · ${entry.matchedRule.ifBlank { entry.protocol }} · ${entry.latencyMs}ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            PolicyBadge(entry.policy)
                        }
                    }
                }
            }
        }
    }

    selectedLog?.let { entry ->
        AlertDialog(
            onDismissRequest = { selectedLog = null },
            title = { Text("${entry.method} ${entry.host}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailRow("Endpoint", "${entry.host}:${entry.port}")
                    DetailRow("Protocol", entry.protocol)
                    DetailRow("Status", entry.status)
                    DetailRow("Policy", entry.policy)
                    DetailRow("Matched Rule", entry.matchedRule.ifBlank { "—" })
                    DetailRow("Route Target", entry.serverName.ifBlank { "—" })
                    DetailRow("Latency", "${entry.latencyMs} ms")
                    DetailRow("Transfer", "↑ ${formatBytes(entry.uploadBytes)} / ↓ ${formatBytes(entry.downloadBytes)}")
                    if (entry.detail.isNotBlank()) {
                        DetailRow("Detail", entry.detail)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedLog = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SpeedReadout(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoMetricLarge, color = color)
    }
}

@Composable
private fun CompactStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoCodeSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PolicyCounterCard(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
            Text(count.toString(), style = MonoMetricLarge)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MonoCodeSmall, fontWeight = FontWeight.Medium)
    }
}
