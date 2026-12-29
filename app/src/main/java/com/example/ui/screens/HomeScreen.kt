package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ConnectionState
import com.example.data.ProxyServerEntity
import com.example.data.RoutingMode
import com.example.data.SubscriptionEntity
import com.example.data.formatBytes
import com.example.data.formatUptime
import com.example.ui.RocketViewModel
import com.example.ui.components.HeroConnectionCard
import com.example.ui.components.ImportUriDialog
import com.example.ui.components.LatencyPill
import com.example.ui.components.ProtocolBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.ServerEditorDialog
import com.example.ui.components.ShareUriDialog
import com.example.ui.components.SubscriptionDialog
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.RocketTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: RocketViewModel,
    onToggleVpn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val tunnel by viewModel.tunnelState.collectAsStateWithLifecycle()
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val testingAll by viewModel.testingAll.collectAsStateWithLifecycle()
    val testingIds by viewModel.testingServerIds.collectAsStateWithLifecycle()
    val syncingSubIds by viewModel.syncingSubIds.collectAsStateWithLifecycle()
    val urlTesting by viewModel.urlTesting.collectAsStateWithLifecycle()
    val urlTestResult by viewModel.urlTestResult.collectAsStateWithLifecycle()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tunnel.connectionState) {
        while (tunnel.connectionState == ConnectionState.CONNECTED) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var showAddServerDialog by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<ProxyServerEntity?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importSeedText by remember { mutableStateOf("") }
    var showSubDialog by remember { mutableStateOf(false) }
    var shareTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val selectedServer = servers.firstOrNull { it.id == prefs.selectedServerId } ?: servers.firstOrNull()
    val groupedServers = remember(servers) { servers.groupBy { it.groupName.ifBlank { "Local" } } }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = "RocketProxy logo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "RocketProxy",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Rule-based Proxy Utility",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { showImportDialog = true; importSeedText = readClipboardText(context) },
                            modifier = Modifier.testTag("top_import_uri_button"),
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = "Import from clipboard")
                        }
                        IconButton(
                            onClick = { showAddServerDialog = true },
                            modifier = Modifier.testTag("top_add_server_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add proxy server")
                        }
                    }
                }
            }

            // Hero Toggle Card
            item {
                HeroConnectionCard(
                    connectionState = tunnel.connectionState,
                    uptimeText = formatUptime(tunnel.connectedAtMillis, nowMillis),
                    activeServerName = selectedServer?.name ?: "Rule Filter (Direct)",
                    effectiveModeLabel = "${prefs.routingMode.label} Mode",
                    networkLabel = tunnel.networkLabel,
                    upSpeed = tunnel.traffic.uploadBytesPerSec,
                    downSpeed = tunnel.traffic.downloadBytesPerSec,
                    statusMessage = tunnel.statusMessage,
                    onToggle = onToggleVpn,
                )
            }

            // Global Routing Mode Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader(
                        title = "Global Routing",
                        trailingText = prefs.routingMode.subtitle,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        RoutingMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = prefs.routingMode == mode,
                                onClick = { viewModel.setRoutingMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, RoutingMode.entries.size),
                                modifier = Modifier.testTag("routing_mode_${mode.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Quick Action Chips Row
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        QuickActionButton(
                            icon = Icons.Outlined.Speed,
                            label = if (testingAll) "Testing…" else "Test All",
                            busy = testingAll,
                            testTag = "test_all_button",
                            onClick = { viewModel.testAllServers() },
                        )
                    }
                    item {
                        QuickActionButton(
                            icon = Icons.Outlined.NetworkCheck,
                            label = if (urlTesting) "Checking…" else "URL Test",
                            busy = urlTesting,
                            testTag = "url_test_button",
                            onClick = { viewModel.runUrlTest() },
                        )
                    }
                    item {
                        QuickActionButton(
                            icon = Icons.Outlined.CloudDownload,
                            label = "Add Sub",
                            busy = false,
                            testTag = "add_sub_button",
                            onClick = { showSubDialog = true },
                        )
                    }
                    item {
                        QuickActionButton(
                            icon = Icons.Outlined.ContentPaste,
                            label = "Paste URI",
                            busy = false,
                            testTag = "paste_uri_button",
                            onClick = {
                                importSeedText = readClipboardText(context)
                                showImportDialog = true
                            },
                        )
                    }
                }
            }

            // URL Test Feedback Banner
            item {
                AnimatedVisibility(visible = urlTestResult != null) {
                    val res = urlTestResult
                    if (res != null) {
                        val semantic = RocketTheme.colors
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (res.reachable) semantic.connectedContainer else semantic.rejectContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Connectivity Test: ${res.detail}",
                                    style = MonoCodeSmall,
                                    color = if (res.reachable) semantic.connected else semantic.reject,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (res.reachable) "OK" else "FAIL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (res.reachable) semantic.connected else semantic.reject,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Subscriptions Section
            if (subscriptions.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Subscriptions",
                        trailingText = "${subscriptions.size} active",
                    )
                }
                items(subscriptions, key = { "sub_${it.id}" }) { sub ->
                    SubscriptionCard(
                        sub = sub,
                        isSyncing = syncingSubIds.contains(sub.id),
                        onSync = { viewModel.syncSubscription(sub) },
                        onDelete = { viewModel.deleteSubscription(sub) },
                    )
                }
            }

            // Servers Section
            item {
                SectionHeader(
                    title = "Proxy Servers",
                    trailingText = "${servers.size} nodes",
                )
            }

            if (servers.isEmpty()) {
                item {
                    EmptyServersCard(
                        onAddManual = { showAddServerDialog = true },
                        onPasteUri = {
                            importSeedText = readClipboardText(context)
                            showImportDialog = true
                        },
                        onAddSub = { showSubDialog = true },
                    )
                }
            } else {
                groupedServers.forEach { (group, groupNodes) ->
                    item(key = "group_$group") {
                        Text(
                            text = group,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )
                    }
                    items(groupNodes, key = { "srv_${it.id}" }) { server ->
                        ServerNodeCard(
                            server = server,
                            selected = server.id == selectedServer?.id,
                            isTesting = testingIds.contains(server.id),
                            onSelect = { viewModel.selectServer(server) },
                            onPing = { viewModel.pingServer(server) },
                            onEdit = { editingServer = server },
                            onShare = {
                                shareTarget = server.name to viewModel.exportServerUri(server)
                            },
                            onDelete = { viewModel.deleteServer(server) },
                        )
                    }
                }
            }
        }
    }

    if (showAddServerDialog) {
        ServerEditorDialog(
            initial = null,
            onDismiss = { showAddServerDialog = false },
            onSave = {
                viewModel.saveServer(it)
                showAddServerDialog = false
            },
        )
    }

    editingServer?.let { target ->
        ServerEditorDialog(
            initial = target,
            onDismiss = { editingServer = null },
            onSave = {
                viewModel.updateServer(it)
                editingServer = null
            },
        )
    }

    if (showImportDialog) {
        ImportUriDialog(
            initialText = importSeedText,
            onDismiss = { showImportDialog = false },
            onImport = { text ->
                viewModel.importFromUriText(text)
                showImportDialog = false
            },
        )
    }

    if (showSubDialog) {
        SubscriptionDialog(
            onDismiss = { showSubDialog = false },
            onAdd = { name, url ->
                viewModel.addAndSyncSubscription(name, url)
                showSubDialog = false
            },
        )
    }

    shareTarget?.let { (name, uri) ->
        ShareUriDialog(
            serverName = name,
            uri = uri,
            onCopy = {
                copyToClipboard(context, "Proxy URI", uri)
                shareTarget = null
            },
            onDismiss = { shareTarget = null },
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    busy: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.testTag(testTag),
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SubscriptionCard(
    sub: SubscriptionEntity,
    isSyncing: Boolean,
    onSync: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sub.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = buildString {
                            append("${sub.nodeCount} nodes")
                            if (sub.lastUpdatedAt > 0L) {
                                append(" · Updated ${dateFmt.format(Date(sub.lastUpdatedAt))}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(onClick = onSync, enabled = !isSyncing) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Sync subscription")
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete subscription",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (sub.totalBytes > 0L) {
                val progress = (sub.usedBytes.toFloat() / sub.totalBytes.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "${formatBytes(sub.usedBytes)} / ${formatBytes(sub.totalBytes)} used",
                    style = MonoCodeSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            sub.lastError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = RocketTheme.colors.reject,
                )
            }
        }
    }
}

@Composable
private fun ServerNodeCard(
    server: ProxyServerEntity,
    selected: Boolean,
    isTesting: Boolean,
    onSelect: () -> Unit,
    onPing: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = RocketTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else colors.cardBorderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("server_card_${server.id}"),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (selected) "Selected node" else "Select node",
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ProtocolBadge(server.protocol)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${server.host}:${server.port}" + if (server.tls) " · TLS" else "",
                        style = MonoCodeSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clickable(onClick = onPing),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LatencyPill(
                            latencyMs = server.latencyMs,
                            isReachable = server.isReachable,
                            isTesting = isTesting,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onShare) {
                    Icon(
                        Icons.Outlined.Share,
                        contentDescription = "Export URI",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Edit server",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete server",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyServersCard(
    onAddManual: () -> Unit,
    onPasteUri: () -> Unit,
    onAddSub: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Router,
                    contentDescription = "No proxy nodes yet",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(28.dp),
                )
            }
            Text(
                text = "No Proxy Servers Added",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Add a SOCKS5, HTTP, HTTPS, Shadowsocks, VMess, VLESS, or Trojan node—or sync a subscription URL. You can also toggle the VPN switch above to run local rule-based ad-blocking and traffic logging right away.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAddManual, modifier = Modifier.testTag("empty_add_server_button")) {
                    Text("Add Server")
                }
                OutlinedButton(onClick = onPasteUri, modifier = Modifier.testTag("empty_paste_uri_button")) {
                    Text("Paste URI")
                }
                OutlinedButton(onClick = onAddSub, modifier = Modifier.testTag("empty_add_sub_button")) {
                    Text("Sub URL")
                }
            }
        }
    }
}

private fun readClipboardText(context: Context): String {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return ""
    return cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
