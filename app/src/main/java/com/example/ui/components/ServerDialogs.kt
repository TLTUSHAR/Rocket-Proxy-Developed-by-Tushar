package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ProxyProtocol
import com.example.data.ProxyServerEntity
import com.example.ui.theme.MonoCodeSmall

@Composable
fun ServerEditorDialog(
    initial: ProxyServerEntity?,
    onDismiss: () -> Unit,
    onSave: (ProxyServerEntity) -> Unit,
) {
    var selectedProtocol by remember {
        mutableStateOf(ProxyProtocol.fromString(initial?.protocol ?: ProxyProtocol.SOCKS5.name))
    }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var host by remember { mutableStateOf(initial?.host.orEmpty()) }
    var port by remember { mutableStateOf(initial?.port?.toString() ?: "1080") }
    var username by remember { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember { mutableStateOf(initial?.password.orEmpty()) }
    var cipher by remember { mutableStateOf(initial?.cipher?.ifBlank { "aes-256-gcm" } ?: "aes-256-gcm") }
    var transport by remember { mutableStateOf(initial?.transport?.ifBlank { "tcp" } ?: "tcp") }
    var sni by remember { mutableStateOf(initial?.sni.orEmpty()) }
    var path by remember { mutableStateOf(initial?.path.orEmpty()) }
    var plugin by remember { mutableStateOf(initial?.plugin.orEmpty()) }
    var tls by remember { mutableStateOf(initial?.tls ?: false) }
    var udpRelay by remember { mutableStateOf(initial?.udpRelay ?: true) }
    var allowInsecure by remember { mutableStateOf(initial?.allowInsecure ?: false) }

    val parsedPort = port.toIntOrNull()
    val canSave = host.isNotBlank() && parsedPort != null && parsedPort in 1..65535

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Proxy Node" else "Edit Proxy Node") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Protocol", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ProxyProtocol.entries) { proto ->
                        FilterChip(
                            selected = selectedProtocol == proto,
                            onClick = {
                                selectedProtocol = proto
                                if (initial == null) {
                                    port = when (proto) {
                                        ProxyProtocol.SOCKS5 -> "1080"
                                        ProxyProtocol.HTTP -> "8080"
                                        ProxyProtocol.HTTPS, ProxyProtocol.TROJAN, ProxyProtocol.VLESS -> "443"
                                        else -> "8388"
                                    }
                                    tls = proto == ProxyProtocol.HTTPS || proto == ProxyProtocol.TROJAN
                                }
                            },
                            label = { Text(proto.label) },
                        )
                    }
                }

                if (!selectedProtocol.supportsDirectTunnel) {
                    Text(
                        text = "${selectedProtocol.label} supports full URI parsing, subscription sync & real TCP ping. Direct socket tunnel forwarding works natively for HTTP, HTTPS & SOCKS5.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Remark / Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_name_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host / IP") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(2f)
                            .testTag("server_host_input"),
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("server_port_input"),
                    )
                }

                if (selectedProtocol in listOf(ProxyProtocol.SOCKS5, ProxyProtocol.HTTP, ProxyProtocol.HTTPS)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(
                            when (selectedProtocol) {
                                ProxyProtocol.VMESS, ProxyProtocol.VLESS -> "UUID"
                                else -> "Password (optional)"
                            }
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (selectedProtocol == ProxyProtocol.SHADOWSOCKS || selectedProtocol == ProxyProtocol.SHADOWSOCKSR) {
                    OutlinedTextField(
                        value = cipher,
                        onValueChange = { cipher = it },
                        label = { Text("Method / Cipher") },
                        placeholder = { Text("aes-256-gcm, chacha20-ietf-poly1305") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = plugin,
                        onValueChange = { plugin = it },
                        label = { Text("Plugin (v2ray-plugin, obfs, kcptun)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (selectedProtocol in listOf(ProxyProtocol.VMESS, ProxyProtocol.VLESS, ProxyProtocol.TROJAN)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = transport,
                            onValueChange = { transport = it },
                            label = { Text("Transport") },
                            placeholder = { Text("tcp / ws / grpc") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = sni,
                            onValueChange = { sni = it },
                            label = { Text("TLS SNI") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = path,
                        onValueChange = { path = it },
                        label = { Text("Path (ws / grpc)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enable TLS", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = tls, onCheckedChange = { tls = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("UDP Relay", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = udpRelay, onCheckedChange = { udpRelay = it })
                }

                if (tls) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Allow Insecure TLS", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val cleanHost = host.trim()
                    val cleanPort = parsedPort ?: 1080
                    val entity = (initial ?: ProxyServerEntity(
                        name = "",
                        protocol = selectedProtocol.name,
                        host = cleanHost,
                        port = cleanPort,
                    )).copy(
                        name = name.trim().ifBlank { "$cleanHost:$cleanPort" },
                        protocol = selectedProtocol.name,
                        host = cleanHost,
                        port = cleanPort,
                        username = username.trim(),
                        password = password.trim(),
                        cipher = cipher.trim(),
                        transport = transport.trim().ifBlank { "tcp" },
                        tls = tls,
                        sni = sni.trim(),
                        path = path.trim(),
                        plugin = plugin.trim(),
                        udpRelay = udpRelay,
                        allowInsecure = allowInsecure,
                        rawUri = "",
                    )
                    onSave(entity)
                },
                modifier = Modifier.testTag("save_server_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ImportUriDialog(
    initialText: String = "",
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Proxy URIs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste one or more URIs (ss://, ssr://, vmess://, vless://, trojan://, socks5://, http://) or a Base64 subscription payload.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("socks5://user:pass@host:1080#Node") },
                    minLines = 4,
                    maxLines = 8,
                    textStyle = MonoCodeSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_uri_input"),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = { onImport(text) },
                modifier = Modifier.testTag("confirm_import_uri_button"),
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun SubscriptionDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val valid = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subscription") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Fetch Base64 or plain URI node lists over HTTP/HTTPS and auto-track data quota if provided.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subscription Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sub_name_input"),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Subscription URL") },
                    placeholder = { Text("https://example.com/sub") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sub_url_input"),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onAdd(name, url) },
                modifier = Modifier.testTag("save_sub_button"),
            ) {
                Text("Add & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ShareUriDialog(
    serverName: String,
    uri: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export $serverName") },
        text = {
            OutlinedTextField(
                value = uri,
                onValueChange = {},
                readOnly = true,
                minLines = 3,
                maxLines = 6,
                textStyle = MonoCodeSmall,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = onCopy) {
                Text("Copy URI")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Spacer(modifier = Modifier.width(2.dp))
                Text("Close")
            }
        },
    )
}
