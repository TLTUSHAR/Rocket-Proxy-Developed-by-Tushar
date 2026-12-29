package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DnsHostEntity
import com.example.data.DnsMode
import com.example.data.RewriteRuleEntity
import com.example.data.RewriteType
import com.example.data.RoutingRuleEntity
import com.example.data.RulePolicy
import com.example.data.RuleType
import com.example.ui.RocketViewModel
import com.example.ui.components.PolicyBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.RocketTheme

@Composable
fun ConfigScreen(
    viewModel: RocketViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val configs by viewModel.configs.collectAsStateWithLifecycle()
    val activeConfig by viewModel.activeConfig.collectAsStateWithLifecycle()
    val rules by viewModel.activeRules.collectAsStateWithLifecycle()
    val rewrites by viewModel.rewrites.collectAsStateWithLifecycle()
    val hosts by viewModel.dnsHosts.collectAsStateWithLifecycle()

    var subTab by remember { mutableIntStateOf(0) } // 0 Rules, 1 Rewrites, 2 Hosts, 3 DNS
    var policyFilter by remember { mutableStateOf("ALL") }

    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showAddRewriteDialog by remember { mutableStateOf(false) }
    var showAddHostDialog by remember { mutableStateOf(false) }
    var showRawEditor by remember { mutableStateOf(false) }
    var showImportUrlDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { content ->
                val displayName = uri.lastPathSegment?.substringAfterLast("/") ?: "imported.conf"
                viewModel.importConfigFromRaw(displayName, content)
            }
        }
    }

    val filteredRules = remember(rules, policyFilter) {
        if (policyFilter == "ALL") rules
        else rules.filter { it.policy.equals(policyFilter, ignoreCase = true) }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Config", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = activeConfig?.name ?: "default.conf",
                            style = MonoCodeSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { showImportUrlDialog = true },
                            modifier = Modifier.testTag("config_import_url_button"),
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = "Import config from URL")
                        }
                        IconButton(
                            onClick = { filePicker.launch(arrayOf("text/*", "*/*")) },
                            modifier = Modifier.testTag("config_import_file_button"),
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = "Import config file")
                        }
                        IconButton(
                            onClick = { showRawEditor = true },
                            modifier = Modifier.testTag("config_raw_editor_button"),
                        ) {
                            Icon(Icons.Outlined.Code, contentDescription = "Edit raw config")
                        }
                    }
                }
            }

            // Profiles Strip
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(configs, key = { "cfg_${it.id}" }) { cfg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (cfg.isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (cfg.isActive) MaterialTheme.colorScheme.primary else RocketTheme.colors.cardBorderSubtle,
                            ),
                            modifier = Modifier.clickable { viewModel.activateConfig(cfg) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (cfg.isActive) Icons.Rounded.CheckCircle else Icons.Outlined.Description,
                                    contentDescription = cfg.name,
                                    tint = if (cfg.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(cfg.name, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Section Sub-Tabs
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf(
                        "Rules (${rules.size})",
                        "Rewrites (${rewrites.size})",
                        "Hosts (${hosts.size})",
                        "Encrypted DNS",
                    )
                    items(tabs.indices.toList()) { idx ->
                        FilterChip(
                            selected = subTab == idx,
                            onClick = { subTab = idx },
                            label = { Text(tabs[idx]) },
                            modifier = Modifier.testTag("config_tab_$idx"),
                        )
                    }
                }
            }

            when (subTab) {
                0 -> {
                    // Rules tab
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                items(listOf("ALL", "PROXY", "DIRECT", "REJECT")) { filter ->
                                    FilterChip(
                                        selected = policyFilter == filter,
                                        onClick = { policyFilter = filter },
                                        label = { Text(filter, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = { showAddRuleDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("add_rule_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add rule", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }

                    items(filteredRules, key = { "rule_${it.id}" }) { rule ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = rule.type,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        PolicyBadge(rule.policy)
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = rule.value.ifBlank { "All unmatched traffic" },
                                        style = MonoCodeSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (rule.comment.isNotBlank()) {
                                        Text(
                                            text = rule.comment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { viewModel.toggleRule(rule) },
                                )
                                IconButton(onClick = { viewModel.deleteRule(rule) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete rule",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Rewrites & Ad-Block tab
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionHeader("URL Rewrites & Filters", modifier = Modifier.weight(1f))
                            Button(
                                onClick = { showAddRewriteDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add rewrite", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                    items(rewrites, key = { "rw_${it.id}" }) { rw ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(rw.name, style = MaterialTheme.typography.titleSmall)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                rw.rewriteType.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(rw.pattern, style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Switch(checked = rw.enabled, onCheckedChange = { viewModel.toggleRewrite(rw) })
                                IconButton(onClick = { viewModel.deleteRewrite(rw) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete rewrite")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Local DNS Hosts tab
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionHeader("Local DNS Mapping", modifier = Modifier.weight(1f))
                            Button(
                                onClick = { showAddHostDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add host", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                    if (hosts.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Outlined.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("No Local Host Mappings", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Override domain resolution locally (e.g., dev.local -> 192.168.1.20).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(hosts, key = { "host_${it.id}" }) { h ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.domain, style = MaterialTheme.typography.titleSmall)
                                        Text(h.ipAddress, style = MonoCodeSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Switch(checked = h.enabled, onCheckedChange = { viewModel.toggleDnsHost(h) })
                                    IconButton(onClick = { viewModel.deleteDnsHost(h) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete host")
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // Encrypted DNS tab
                    item {
                        SectionHeader("Encrypted DNS Resolver (DoH / DoT)")
                    }
                    items(DnsMode.entries) { mode ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (prefs.dnsMode == mode) MaterialTheme.colorScheme.primary else RocketTheme.colors.cardBorderSubtle,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setDnsMode(mode) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = prefs.dnsMode == mode,
                                    onClick = { viewModel.setDnsMode(mode) },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (mode == DnsMode.CUSTOM) prefs.customDohUrl.ifBlank { "Set custom DoH endpoint below" } else mode.endpoint,
                                        style = MonoCodeSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = mode.protocolTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (prefs.dnsMode == DnsMode.CUSTOM) {
                        item {
                            var customUrl by remember(prefs.customDohUrl) { mutableStateOf(prefs.customDohUrl) }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customUrl,
                                    onValueChange = { customUrl = it },
                                    label = { Text("Custom DoH Endpoint URL") },
                                    placeholder = { Text("https://dns.example.com/dns-query") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedButton(onClick = { viewModel.setCustomDohUrl(customUrl) }) {
                                    Text("Save DoH Endpoint")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRuleDialog && activeConfig != null) {
        AddRuleDialog(
            configId = activeConfig!!.id,
            onDismiss = { showAddRuleDialog = false },
            onSave = {
                viewModel.saveRule(it)
                showAddRuleDialog = false
            },
        )
    }

    if (showAddRewriteDialog) {
        AddRewriteDialog(
            onDismiss = { showAddRewriteDialog = false },
            onSave = {
                viewModel.saveRewrite(it)
                showAddRewriteDialog = false
            },
        )
    }

    if (showAddHostDialog) {
        AddDnsHostDialog(
            onDismiss = { showAddHostDialog = false },
            onSave = {
                viewModel.saveDnsHost(it)
                showAddHostDialog = false
            },
        )
    }

    if (showRawEditor && activeConfig != null) {
        var raw by remember(activeConfig?.id) { mutableStateOf(activeConfig?.rawContent.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showRawEditor = false },
            title = { Text("Edit ${activeConfig?.name}") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    textStyle = MonoCodeSmall,
                    minLines = 10,
                    maxLines = 18,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateActiveConfigRaw(raw)
                    showRawEditor = false
                }) { Text("Save & Parse") }
            },
            dismissButton = {
                TextButton(onClick = { showRawEditor = false }) { Text("Cancel") }
            },
        )
    }

    if (showImportUrlDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportUrlDialog = false },
            title = { Text("Import Config from URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Profile Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Config .conf URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = url.startsWith("http://", true) || url.startsWith("https://", true),
                    onClick = {
                        viewModel.importConfigFromUrl(name, url)
                        showImportUrlDialog = false
                    },
                ) { Text("Download") }
            },
            dismissButton = {
                TextButton(onClick = { showImportUrlDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AddRuleDialog(
    configId: Long,
    onDismiss: () -> Unit,
    onSave: (RoutingRuleEntity) -> Unit,
) {
    var selectedType by remember { mutableStateOf(RuleType.DOMAIN_SUFFIX) }
    var selectedPolicy by remember { mutableStateOf(RulePolicy.PROXY) }
    var value by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Routing Rule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Rule Type", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RuleType.entries) { rt ->
                        FilterChip(
                            selected = selectedType == rt,
                            onClick = { selectedType = rt },
                            label = { Text(rt.syntax, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (selectedType != RuleType.FINAL) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text("Pattern / Value") },
                        placeholder = { Text(selectedType.hint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("Policy Action", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RulePolicy.entries.forEach { p ->
                        FilterChip(
                            selected = selectedPolicy == p,
                            onClick = { selectedPolicy = p },
                            label = { Text(p.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedType == RuleType.FINAL || value.isNotBlank(),
                onClick = {
                    onSave(
                        RoutingRuleEntity(
                            configId = configId,
                            type = selectedType.syntax,
                            value = value.trim(),
                            policy = selectedPolicy.label,
                            comment = comment.trim(),
                            priority = if (selectedType == RuleType.FINAL) 999 else 50,
                        )
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AddRewriteDialog(
    onDismiss: () -> Unit,
    onSave: (RewriteRuleEntity) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(RewriteType.REJECT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add URL Rewrite") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("Regex Pattern") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RewriteType.entries.forEach { rt ->
                        FilterChip(selected = type == rt, onClick = { type = rt }, label = { Text(rt.label) })
                    }
                }
                if (type != RewriteType.REJECT) {
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target URL / Header") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && pattern.isNotBlank(),
                onClick = {
                    onSave(RewriteRuleEntity(name = name.trim(), pattern = pattern.trim(), rewriteType = type.label, target = target.trim()))
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AddDnsHostDialog(
    onDismiss: () -> Unit,
    onSave: (DnsHostEntity) -> Unit,
) {
    var domain by remember { mutableStateOf("") }
    var ip by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Local DNS Mapping") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Domain (e.g. nas.local)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("IP Address (e.g. 192.168.1.50)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = domain.isNotBlank() && ip.isNotBlank(),
                onClick = { onSave(DnsHostEntity(domain = domain.trim(), ipAddress = ip.trim())) },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
