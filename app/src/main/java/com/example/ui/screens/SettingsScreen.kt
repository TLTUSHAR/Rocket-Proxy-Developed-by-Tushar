package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ProxyProtocol
import com.example.data.RoutingMode
import com.example.data.ThemeMode
import com.example.ui.RocketViewModel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.RocketTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: RocketViewModel,
    onOpenDeveloperProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var httpPortText by remember(prefs.localHttpPort) { mutableStateOf(prefs.localHttpPort.toString()) }
    var socksPortText by remember(prefs.localSocksPort) { mutableStateOf(prefs.localSocksPort.toString()) }
    var testUrlText by remember(prefs.connectivityTestUrl) { mutableStateOf(prefs.connectivityTestUrl) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val backup = viewModel.buildExportBackup()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(backup)
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text("Settings", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Tunnel engine, ports, scene rules & developer info",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Contact with Developer Card
            item {
                val devPreview = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_developer_tushar)
                } else null
                SectionHeader(stringResource(R.string.contact_developer_title))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDeveloperProfile)
                        .testTag("contact_developer_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.size(56.dp),
                        ) {
                            AsyncImage(
                                model = R.drawable.img_developer_tushar,
                                contentDescription = stringResource(R.string.developer_name),
                                placeholder = devPreview,
                                error = devPreview,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.developer_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Verified Developer",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.contact_developer_title),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.developer_phone),
                                style = MonoCodeSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Developer Profile",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Appearance
            item {
                SectionHeader("Appearance")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                            label = { Text(mode.label) },
                        )
                    }
                }
            }

            // Tunnel Options
            item {
                SectionHeader("Tunnel & Filtering")
                SettingsCard {
                    ToggleRow("Ad-Block & Reject Rules", "Drop domains matching REJECT rules", prefs.adBlockEnabled) {
                        viewModel.setAdBlockEnabled(it)
                    }
                    ToggleRow("Bypass LAN & Loopback", "Send private subnets directly", prefs.bypassLan) {
                        viewModel.setBypassLan(it)
                    }
                    ToggleRow("IPv6 Support", "Assign IPv6 address on local TUN interface", prefs.ipv6Enabled) {
                        viewModel.setIpv6Enabled(it)
                    }
                    ToggleRow("UDP Relay", "Enable UDP flag for compatible nodes", prefs.udpRelayEnabled) {
                        viewModel.setUdpRelayEnabled(it)
                    }
                    ToggleRow("HTTPS Inspection Flag", "Track TLS CONNECT host metadata in logs", prefs.httpsInspectionEnabled) {
                        viewModel.setHttpsInspection(it)
                    }
                    ToggleRow("Auto-Reconnect", "Restore tunnel preference on restart", prefs.autoReconnect) {
                        viewModel.setAutoReconnect(it)
                    }
                }
            }

            // Local Proxy Ports & Test URL
            item {
                SectionHeader("Local Proxy Listeners")
                SettingsCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = httpPortText,
                            onValueChange = { httpPortText = it.filter(Char::isDigit) },
                            label = { Text("HTTP Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = socksPortText,
                            onValueChange = { socksPortText = it.filter(Char::isDigit) },
                            label = { Text("SOCKS5 Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = testUrlText,
                        onValueChange = { testUrlText = it },
                        label = { Text("Connectivity Test URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            httpPortText.toIntOrNull()?.let { viewModel.setLocalHttpPort(it) }
                            socksPortText.toIntOrNull()?.let { viewModel.setLocalSocksPort(it) }
                            viewModel.setTestUrl(testUrlText)
                        },
                        modifier = Modifier.testTag("save_ports_button"),
                    ) {
                        Text("Apply Listener Settings")
                    }
                }
            }

            // Scene Automation
            item {
                SectionHeader("Scene Automation")
                SettingsCard {
                    Text("When on Wi-Fi", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(RoutingMode.DIRECT, RoutingMode.CONFIG, RoutingMode.PROXY).forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = prefs.sceneWifiMode == mode,
                                onClick = { viewModel.setSceneWifiMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, 3),
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Text("When on Cellular", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(RoutingMode.DIRECT, RoutingMode.CONFIG, RoutingMode.PROXY).forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = prefs.sceneCellularMode == mode,
                                onClick = { viewModel.setSceneCellularMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, 3),
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
            }

            // Backup & Maintenance
            item {
                SectionHeader("Backup & Maintenance")
                SettingsCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { exportLauncher.launch("rocketproxy_backup.conf") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_button"),
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .conf")
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearLogs() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Logs")
                        }
                    }
                }
            }

            // Transparent Protocol Matrix
            item {
                SectionHeader("Protocol Support Matrix")
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Play-compliant pure-Kotlin engine (no external .so downloads).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ProxyProtocol.entries.forEach { proto ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(proto.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (proto.supportsDirectTunnel) "Full Tunnel + URI + Ping" else "URI + Sub + Ping + Rules",
                                style = MonoCodeSmall,
                                color = if (proto.supportsDirectTunnel) RocketTheme.colors.connected else RocketTheme.colors.warning,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // About
            item {
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("RocketProxy v1.0", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Local-first rule-based proxy & traffic inspection utility for Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
