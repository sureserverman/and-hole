package org.andhole.android.feature.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import org.andhole.android.core.designsystem.components.AhAppBar
import org.andhole.android.core.designsystem.theme.AhTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.andhole.android.data.db.DatabaseProvider
import org.andhole.android.data.prefs.AppPreferences
import org.andhole.android.data.runtime.DiagnosticLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SettingsContentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private val SettingsSectionGap = 8.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    backupVm: SettingsBackupViewModel,
) {
    val activityContext = LocalContext.current
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModelFactory(prefs))
    val upstreamVm: UpstreamPolicyViewModel =
        viewModel(
            factory =
                UpstreamPolicyViewModelFactory(
                    db = DatabaseProvider.get(activityContext),
                    prefs = prefs,
                ),
        )
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { backupVm.importBackupJson(it) }
        }

    LaunchedEffect(backupVm) {
        backupVm.backupEvents.collect { ev ->
            when (ev) {
                is SettingsBackupEvent.ShareUri -> {
                    val send =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_STREAM, ev.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    activityContext.startActivity(Intent.createChooser(send, "Export backup"))
                }
                is SettingsBackupEvent.Message ->
                    Toast.makeText(activityContext, ev.text, Toast.LENGTH_LONG).show()
            }
        }
    }
    val bindAllIfaces by vm.bindAllIfaces.collectAsStateWithLifecycle()
    val blockingMode by vm.blockingMode.collectAsStateWithLifecycle()
    val blockingIpv4 by vm.blockingIpv4.collectAsStateWithLifecycle()
    val blockingIpv6 by vm.blockingIpv6.collectAsStateWithLifecycle()
    val cacheMaxEntries by vm.cacheMaxEntries.collectAsStateWithLifecycle()
    val cacheTtlSeconds by vm.cacheTtlSeconds.collectAsStateWithLifecycle()
    val dnssecEnabled by vm.dnssecEnabled.collectAsStateWithLifecycle()
    val privacyLevel by vm.privacyLevel.collectAsStateWithLifecycle()
    val rateLimitMax by vm.rateLimitMax.collectAsStateWithLifecycle()
    val rateLimitWindowSeconds by vm.rateLimitWindowSeconds.collectAsStateWithLifecycle()
    val appLockEnabled by vm.appLockEnabled.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val diagnosticEvents by DiagnosticLog.events.collectAsStateWithLifecycle()
    val autoStart by vm.autoStart.collectAsStateWithLifecycle()
    val retentionDays by vm.retentionDays.collectAsStateWithLifecycle()
    val maxRows by vm.maxRows.collectAsStateWithLifecycle()
    val upstreamState by upstreamVm.uiState.collectAsStateWithLifecycle()
    val dnsActions = LocalDnsListenerActions.current
    var draftId by remember { mutableStateOf<Long?>(null) }
    var draftLabel by remember { mutableStateOf("") }
    var draftHost by remember { mutableStateOf("") }
    var draftPort by remember { mutableStateOf("853") }
    var draftTlsName by remember { mutableStateOf("") }
    var draftEnabled by remember { mutableStateOf(true) }
    var draftKind by remember { mutableStateOf("DOT") }
    var draftDohPath by remember { mutableStateOf("/dns-query") }
    var resolverError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = AhTheme.colors.bg,
        topBar = {
            AhAppBar(
                title = "Settings",
                sub = "preferences · upstream · privacy",
                modifier = Modifier.testTag("settings_top_bar_title"),
            )
        },
    ) { innerPadding ->
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(SettingsContentPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsSectionGap),
        ) {
            Text("DNS listener", style = MaterialTheme.typography.titleSmall)
            Text(
                "Start the foreground service to listen on 127.0.0.1 (see Home for port). " +
                    "Use Stop when you no longer need loopback DNS.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(stringResource(R.string.settings_oem_battery_title), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(R.string.settings_oem_battery_body),
                style = MaterialTheme.typography.bodySmall,
            )
            if (dnsActions != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = dnsActions.startListener,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Start DNS listener")
                    }
                    Button(
                        onClick = dnsActions.stopListener,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Stop DNS listener")
                    }
                }
            } else {
                Text(
                    "DNS controls are unavailable in this build context.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Text("Upstream resolvers (DoT)", style = MaterialTheme.typography.titleSmall)
            if (upstreamState.resolvers.isEmpty()) {
                Text("No resolvers configured.", style = MaterialTheme.typography.bodySmall)
            } else {
                upstreamState.resolvers.forEachIndexed { index, resolver ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${index + 1}. ${resolver.label} — ${resolver.kind} · ${resolver.host}:${resolver.port}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = {
                                draftId = resolver.id
                                draftLabel = resolver.label
                                draftHost = resolver.host
                                draftPort = resolver.port.toString()
                                draftTlsName = resolver.tlsServerName.orEmpty()
                                draftEnabled = resolver.enabled
                                draftKind = resolver.kind
                                draftDohPath = resolver.dohPath
                                resolverError = null
                            }) { Text("Edit") }
                            OutlinedIconButton(
                                onClick = { upstreamVm.moveUp(resolver.id) },
                                modifier = Modifier.testTag("settings_resolver_move_up_${resolver.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Move up",
                                )
                            }
                            OutlinedIconButton(
                                onClick = { upstreamVm.moveDown(resolver.id) },
                                modifier = Modifier.testTag("settings_resolver_move_down_${resolver.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Move down",
                                )
                            }
                            OutlinedButton(onClick = { upstreamVm.delete(resolver.id) }) { Text("Delete") }
                            Spacer(modifier = Modifier.weight(1f))
                            Switch(
                                checked = resolver.enabled,
                                onCheckedChange = { upstreamVm.setResolverEnabled(resolver.id, it) },
                                modifier =
                                    Modifier
                                        .testTag("settings_resolver_enabled_${resolver.id}")
                                        .semantics { contentDescription = "Enabled" },
                            )
                        }
                    }
                }
            }
            Text(if (draftId == null) "Add resolver" else "Edit resolver", style = MaterialTheme.typography.labelLarge)
            Text("Transport kind", style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    "DOT" to "DNS-over-TLS",
                    "DOH" to "DNS-over-HTTPS",
                    "UDP" to "Plain UDP",
                ).forEach { (kind, body) ->
                    OutlinedButton(
                        onClick = {
                            draftKind = kind
                            // Reset port defaults to whatever the transport usually uses.
                            if (draftId == null) {
                                draftPort = when (kind) {
                                    "DOH" -> "443"
                                    "UDP" -> "53"
                                    else -> "853"
                                }
                            }
                        },
                        enabled = draftKind != kind,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_resolver_kind_$kind"),
                    ) {
                        Text(text = if (draftKind == kind) "● $kind" else kind, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (draftKind == "UDP") {
                Text(
                    "⚠ Plain UDP DNS is unencrypted. Use only on a trusted network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AhTheme.colors.danger,
                )
            }
            OutlinedTextField(
                value = draftLabel,
                onValueChange = { draftLabel = it },
                label = { Text("Label") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = draftHost,
                onValueChange = { draftHost = it },
                label = { Text("Host") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = draftPort,
                onValueChange = { draftPort = it },
                label = { Text("Port") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            if (draftKind == "DOT") {
                OutlinedTextField(
                    value = draftTlsName,
                    onValueChange = { draftTlsName = it },
                    label = { Text("TLS server name (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            if (draftKind == "DOH") {
                OutlinedTextField(
                    value = draftDohPath,
                    onValueChange = { draftDohPath = it },
                    label = { Text("DoH path") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_resolver_doh_path"),
                    singleLine = true,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = {
                    resolverError =
                        upstreamVm.saveResolver(
                            id = draftId,
                            label = draftLabel,
                            host = draftHost,
                            portText = draftPort,
                            tlsServerName = draftTlsName,
                            enabled = draftEnabled,
                            kind = draftKind,
                            dohPath = draftDohPath,
                        )
                    if (resolverError == null) {
                        draftId = null
                        draftKind = "DOT"
                        draftDohPath = "/dns-query"
                        draftLabel = ""
                        draftHost = ""
                        draftPort = "853"
                        draftTlsName = ""
                        draftEnabled = true
                    }
                }) { Text(if (draftId == null) "Add resolver" else "Save resolver") }
                OutlinedButton(onClick = {
                    draftId = null
                    draftLabel = ""
                    draftHost = ""
                    draftPort = "853"
                    draftTlsName = ""
                    draftEnabled = true
                    resolverError = null
                }) { Text("Reset") }
                Spacer(modifier = Modifier.weight(1f))
                Switch(
                    checked = draftEnabled,
                    onCheckedChange = { draftEnabled = it },
                    modifier =
                        Modifier
                            .testTag("settings_draft_resolver_enabled")
                            .semantics { contentDescription = "Enabled" },
                )
            }
            resolverError?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

            Text(stringResource(R.string.settings_dns_bind_all_title), style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.settings_dns_bind_all_body),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = bindAllIfaces,
                    onCheckedChange = vm::setBindAllInterfaces,
                )
            }

            Text("DNS engine", style = MaterialTheme.typography.titleSmall)
            Text(
                "Pi-hole-aligned engine settings — blocking response shape, in-memory cache, " +
                    "and DNSSEC opt-in. Changes apply on the next listener rebuild (within ~2 s).",
                style = MaterialTheme.typography.bodySmall,
            )

            Text("Blocking response mode", style = MaterialTheme.typography.bodyMedium)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(
                    "NULL" to "NOERROR · 0.0.0.0 / :: (default)",
                    "NXDOMAIN" to "NXDOMAIN · no answer",
                    "NODATA" to "NOERROR · no answer",
                    "IP" to "NOERROR · configured A / AAAA literal",
                ).forEach { (mode, body) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("settings_blocking_mode_$mode"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Switch(
                            checked = blockingMode == mode,
                            onCheckedChange = { if (it) vm.setBlockingMode(mode) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode, style = MaterialTheme.typography.bodySmall)
                            Text(body, style = MaterialTheme.typography.bodySmall, color = AhTheme.colors.textMute)
                        }
                    }
                }
            }
            if (blockingMode == "IP") {
                OutlinedTextField(
                    value = blockingIpv4,
                    onValueChange = vm::setBlockingIpv4,
                    label = { Text("IPv4 literal (e.g. 10.0.0.1)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_blocking_ipv4"),
                )
                OutlinedTextField(
                    value = blockingIpv6,
                    onValueChange = vm::setBlockingIpv6,
                    label = { Text("IPv6 literal (e.g. fd00::1)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_blocking_ipv6"),
                )
            }

            Text("DNS cache", style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { vm.setCacheMaxEntries((cacheMaxEntries - 64).coerceAtLeast(0)) },
                    modifier = Modifier.testTag("settings_cache_size_minus"),
                ) { Text("−") }
                Text(
                    "Max entries: $cacheMaxEntries (0 = disabled)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { vm.setCacheMaxEntries(cacheMaxEntries + 64) },
                    modifier = Modifier.testTag("settings_cache_size_plus"),
                ) { Text("+") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { vm.setCacheTtlSeconds((cacheTtlSeconds - 30).coerceAtLeast(0)) },
                    modifier = Modifier.testTag("settings_cache_ttl_minus"),
                ) { Text("−") }
                Text(
                    "TTL ceiling: ${cacheTtlSeconds}s (0 = pass-through)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { vm.setCacheTtlSeconds(cacheTtlSeconds + 30) },
                    modifier = Modifier.testTag("settings_cache_ttl_plus"),
                ) { Text("+") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("DNSSEC", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Request DNSSEC-validated answers from upstream resolvers. Best-effort: " +
                            "the on-device engine forwards the AD/DO bits but does not re-validate. " +
                            "Trust depends on the upstream.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = dnssecEnabled,
                    onCheckedChange = vm::setDnssecEnabled,
                    modifier = Modifier.testTag("settings_dnssec_toggle"),
                )
            }

            Text("Rate limit", style = MaterialTheme.typography.titleSmall)
            Text(
                "Pi-hole-style global query cap; the controller answers REFUSED above the cap. " +
                    "0 disables. Pi-hole default is 1000 queries per 60 s.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { vm.setRateLimitMax((rateLimitMax - 50).coerceAtLeast(0)) },
                    modifier = Modifier.testTag("settings_rate_max_minus"),
                ) { Text("−") }
                Text(
                    "Max: $rateLimitMax queries (0 = disabled)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { vm.setRateLimitMax(rateLimitMax + 50) },
                    modifier = Modifier.testTag("settings_rate_max_plus"),
                ) { Text("+") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { vm.setRateLimitWindowSeconds((rateLimitWindowSeconds - 10).coerceAtLeast(0)) },
                    modifier = Modifier.testTag("settings_rate_window_minus"),
                ) { Text("−") }
                Text(
                    "Window: ${rateLimitWindowSeconds}s",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { vm.setRateLimitWindowSeconds(rateLimitWindowSeconds + 10) },
                    modifier = Modifier.testTag("settings_rate_window_plus"),
                ) { Text("+") }
            }

            Text("Privacy", style = MaterialTheme.typography.titleSmall)
            Text(
                "Control what the query log records. Pi-hole-aligned levels: OFF records " +
                    "everything; HIDE_DOMAINS records every query but masks the qname as ***; " +
                    "ANONYMOUS records nothing. Dashboard top-N also respects the level.",
                style = MaterialTheme.typography.bodySmall,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(
                    "OFF" to "Record everything (default)",
                    "HIDE_DOMAINS" to "Mask qname; counts and timing still recorded",
                    "ANONYMOUS" to "Do not record any queries",
                ).forEach { (level, body) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_privacy_$level"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Switch(
                            checked = privacyLevel == level,
                            onCheckedChange = { if (it) vm.setPrivacyLevel(level) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(level, style = MaterialTheme.typography.bodySmall)
                            Text(body, style = MaterialTheme.typography.bodySmall, color = AhTheme.colors.textMute)
                        }
                    }
                }
            }

            Text("Theme", style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(
                    "AUTO" to "Follow system",
                    "LIGHT" to "Light",
                    "DARK" to "Dark",
                    "HIGH_CONTRAST" to "High contrast",
                ).forEach { (mode, body) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_theme_$mode"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Switch(
                            checked = themeMode == mode,
                            onCheckedChange = { if (it) vm.setThemeMode(mode) },
                        )
                        Text(body, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }

            Text("App lock", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Require unlock to open app",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Prompts for biometric (or device PIN/pattern) before showing any " +
                            "screen. Single-device analog of Pi-hole's web admin password.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = appLockEnabled,
                    onCheckedChange = vm::setAppLockEnabled,
                    modifier = Modifier.testTag("settings_app_lock_toggle"),
                )
            }

            Text("Boot", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Start DNS listener automatically after device boot",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = autoStart,
                    onCheckedChange = vm::setAutoStart,
                )
            }

            Text("Query log retention", style = MaterialTheme.typography.titleSmall)
            Text(
                "Control how long query logs are kept on-device. Lower values reduce storage usage.",
                style = MaterialTheme.typography.bodySmall,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { vm.setRetentionDays(retentionDays - 1) },
                        modifier = Modifier.testTag("settings_retention_days_minus"),
                    ) { Text("−") }
                    Text(
                        "Keep days: $retentionDays (0 = forever)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { vm.setRetentionDays(retentionDays + 1) },
                        modifier = Modifier.testTag("settings_retention_days_plus"),
                    ) { Text("+") }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { vm.setMaxRows(maxRows - 1000) },
                        modifier = Modifier.testTag("settings_log_max_rows_minus"),
                    ) { Text("−") }
                    Text(
                        "Max rows: $maxRows (0 = unlimited)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { vm.setMaxRows(maxRows + 1000) },
                        modifier = Modifier.testTag("settings_log_max_rows_plus"),
                    ) { Text("+") }
                }
            }

            Text("Diagnostics", style = MaterialTheme.typography.titleSmall)
            Text(
                "Live tail of the foreground DNS service and refresh engine. Cleared on app " +
                    "restart. ${diagnosticEvents.size} event(s).",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { DiagnosticLog.clear() },
                    modifier = Modifier.testTag("settings_diagnostics_clear"),
                ) { Text("Clear tail") }
            }
            val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_diagnostics_list"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                diagnosticEvents.takeLast(30).asReversed().forEach { e ->
                    Text(
                        text = "${timeFormat.format(Date(e.timestampMs))} ${e.level.name} ${e.tag}: ${e.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = when (e.level) {
                            DiagnosticLog.Level.ERROR -> AhTheme.colors.danger
                            DiagnosticLog.Level.WARN -> AhTheme.colors.warn
                            DiagnosticLog.Level.INFO -> AhTheme.colors.textMute
                        },
                    )
                }
                if (diagnosticEvents.isEmpty()) {
                    Text(
                        "No events yet — the DNS service and refresh engine will emit here as they run.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AhTheme.colors.textDim,
                    )
                }
            }

            Text(stringResource(R.string.settings_backup_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.settings_backup_body), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { backupVm.exportBackupJson() },
                    modifier = Modifier.testTag("settings_export_backup"),
                ) {
                    Text(stringResource(R.string.settings_export))
                }
                Button(
                    onClick = {
                        importLauncher.launch(arrayOf("application/json", "application/*", "*/*"))
                    },
                    modifier = Modifier.testTag("settings_import_backup"),
                ) {
                    Text(stringResource(R.string.settings_import))
                }
            }
        }
    }
}

