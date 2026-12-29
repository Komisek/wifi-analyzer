package cz.wifianalyzer.ui.connection

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.R
import cz.wifianalyzer.domain.ConnectedWifiInfo
import cz.wifianalyzer.domain.FrequencyChannelMapper
import cz.wifianalyzer.domain.NetworkSignalHistory
import cz.wifianalyzer.domain.ProbeMethod
import cz.wifianalyzer.domain.QualityTargetResult
import cz.wifianalyzer.ui.QualityTestUiState
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.SignalHistoryChart
import cz.wifianalyzer.ui.components.SignalMeter
import cz.wifianalyzer.ui.components.displaySsid
import cz.wifianalyzer.ui.components.localizedLabel
import cz.wifianalyzer.ui.components.vendorLabel
import cz.wifianalyzer.ui.networks.SaveSnapshotDialog
import cz.wifianalyzer.ui.theme.SignalColors

@Composable
fun ConnectionScreen(viewModel: WifiAnalyzerViewModel) {
    val connectedWifi by viewModel.connectedWifi.collectAsState()
    val connectedHistory by viewModel.connectedSignalHistory.collectAsState()
    val qualityState by viewModel.qualityState.collectAsState()
    val recording by viewModel.historyRecording.collectAsState()
    val prefs by viewModel.persistedPreferences.collectAsState()
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveQuality by remember { mutableStateOf(false) }

    if (connectedWifi == null) {
        NotConnectedState()
    } else {
        ConnectedState(
            wifiInfo = connectedWifi!!,
            signalHistory = connectedHistory,
            qualityState = qualityState.copy(customHost = qualityState.customHost.ifBlank { prefs.customPingHost }),
            recording = recording,
            onSaveSnapshot = { showSaveDialog = true },
            onToggleRecording = { viewModel.toggleHistoryRecording(null) },
            onStartQuality = { viewModel.startQualityTest(it) },
            onHostChange = { viewModel.setCustomPingHost(it) },
            onSaveQuality = {
                saveQuality = true
                showSaveDialog = true
            }
        )
    }

    if (showSaveDialog) {
        SaveSnapshotDialog(
            onSave = { label ->
                if (saveQuality) viewModel.saveQualityResults(label) else viewModel.saveSnapshot(label)
                showSaveDialog = false
                saveQuality = false
            },
            onDismiss = {
                showSaveDialog = false
                saveQuality = false
            }
        )
    }
}

@Composable
private fun NotConnectedState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.not_connected),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.connect_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun ConnectedState(
    wifiInfo: ConnectedWifiInfo,
    signalHistory: NetworkSignalHistory?,
    qualityState: QualityTestUiState,
    recording: Boolean,
    onSaveSnapshot: () -> Unit,
    onToggleRecording: () -> Unit,
    onStartQuality: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onSaveQuality: () -> Unit
) {
    val signalColor = SignalColors.forRssi(wifiInfo.rssi)
    val vendor = vendorLabel(wifiInfo.vendor, wifiInfo.locallyAdministeredMac)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = displaySsid(wifiInfo.displaySsid, wifiInfo.displaySsid.isBlank()),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (vendor != null) {
                        Text(
                            text = vendor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    SignalMeter(rssi = wifiInfo.rssi, size = 100.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${wifiInfo.rssi} ${stringResource(R.string.dbm)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = signalColor
                    )
                    Text(
                        text = wifiInfo.signalQuality.localizedLabel(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = signalColor
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickStat(Icons.Default.Speed, stringResource(R.string.tx_short), "${wifiInfo.txLinkSpeedMbps} ${stringResource(R.string.mbps)}")
                        QuickStat(
                            Icons.Default.Speed,
                            stringResource(R.string.rx_short),
                            if (wifiInfo.rxLinkSpeedMbps > 0) {
                                "${wifiInfo.rxLinkSpeedMbps} ${stringResource(R.string.mbps)}"
                            } else {
                                stringResource(R.string.not_available)
                            }
                        )
                        QuickStat(Icons.Default.Router, stringResource(R.string.channel_label), "${wifiInfo.channel}")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onSaveSnapshot) {
                            Text(stringResource(R.string.save_snapshot))
                        }
                        FilledTonalButton(onClick = onToggleRecording) {
                            Text(
                                stringResource(
                                    if (recording) R.string.stop_recording else R.string.record_history
                                )
                            )
                        }
                    }
                    if (recording) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.recording_history),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item { ConnectedSignalHistoryCard(wifiInfo = wifiInfo, history = signalHistory) }

        item {
            QualityTestCard(
                wifiInfo = wifiInfo,
                state = qualityState,
                onStart = onStartQuality,
                onHostChange = onHostChange,
                onSave = onSaveQuality
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(Icons.Default.Wifi, stringResource(R.string.wifi_info))
                    Spacer(modifier = Modifier.height(12.dp))
                    DetailRow(stringResource(R.string.bssid), wifiInfo.displayBssid)
                    DetailRow(stringResource(R.string.frequency), "${wifiInfo.frequencyMhz} ${stringResource(R.string.mhz)}")
                    DetailRow(stringResource(R.string.channel_label), "${wifiInfo.channel}")
                    DetailRow(stringResource(R.string.band), wifiInfo.band.localizedLabel())
                    DetailRow(stringResource(R.string.channel_width), wifiInfo.channelWidth.localizedLabel())
                    DetailRow(stringResource(R.string.wifi_standard), wifiInfo.wifiStandard.localizedLabel())
                    DetailRow(stringResource(R.string.security), wifiInfo.securityType.localizedLabel())
                    vendor?.let { DetailRow(stringResource(R.string.vendor_ap), it) }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(Icons.Default.Speed, stringResource(R.string.link_speed))
                    Spacer(modifier = Modifier.height(12.dp))
                    DetailRow(stringResource(R.string.tx_speed), "${wifiInfo.txLinkSpeedMbps} ${stringResource(R.string.mbps)}")
                    if (wifiInfo.rxLinkSpeedMbps > 0) {
                        DetailRow(stringResource(R.string.rx_speed), "${wifiInfo.rxLinkSpeedMbps} ${stringResource(R.string.mbps)}")
                    }
                    if (wifiInfo.maxTxLinkSpeedMbps > 0) {
                        DetailRow(stringResource(R.string.max_tx), "${wifiInfo.maxTxLinkSpeedMbps} ${stringResource(R.string.mbps)}")
                    }
                    if (wifiInfo.maxRxLinkSpeedMbps > 0) {
                        DetailRow(stringResource(R.string.max_rx), "${wifiInfo.maxRxLinkSpeedMbps} ${stringResource(R.string.mbps)}")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(Icons.Default.Lan, stringResource(R.string.network_info))
                    Spacer(modifier = Modifier.height(12.dp))
                    wifiInfo.ipv4Address?.let { ip ->
                        DetailRow(stringResource(R.string.ipv4_address), ip)
                        wifiInfo.subnetPrefixLength?.let { prefix ->
                            DetailRow(stringResource(R.string.subnet_mask), "/$prefix")
                        }
                    }
                    wifiInfo.gateway?.let { DetailRow(stringResource(R.string.gateway), it) }
                    if (wifiInfo.dnsServers.isNotEmpty()) {
                        DetailRow(stringResource(R.string.dns_servers), wifiInfo.dnsServers.joinToString("\n"))
                    }
                    if (wifiInfo.ipv6Addresses.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.ipv6_addresses),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        wifiInfo.ipv6Addresses.forEach { ipv6 ->
                            Text(text = ipv6, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(Icons.Default.Info, stringResource(R.string.tips))
                    Spacer(modifier = Modifier.height(8.dp))
                    val tips = buildList {
                        if (wifiInfo.rssi < -70) add(stringResource(R.string.tip_weak_signal))
                        if (wifiInfo.channel in FrequencyChannelMapper.dfsChannels5Ghz) add(stringResource(R.string.tip_dfs))
                        if (wifiInfo.wifiStandard.generation < 6 && wifiInfo.frequencyMhz < 5925) {
                            add(stringResource(R.string.tip_upgrade_wifi6))
                        }
                        if (wifiInfo.txLinkSpeedMbps < 100) add(stringResource(R.string.tip_low_link_speed))
                    }
                    if (tips.isEmpty()) {
                        Text(
                            text = stringResource(R.string.connection_ok),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SignalColors.excellent
                        )
                    } else {
                        tips.forEach { tip ->
                            Text(
                                text = "• $tip",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityTestCard(
    wifiInfo: ConnectedWifiInfo,
    state: QualityTestUiState,
    onStart: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onSave: () -> Unit
) {
    var host by remember(state.customHost) { mutableStateOf(state.customHost) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(Icons.Default.NetworkPing, stringResource(R.string.quality_title))
            Text(
                text = stringResource(R.string.quality_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (wifiInfo.gateway.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.quality_no_gateway),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            OutlinedTextField(
                value = host,
                onValueChange = {
                    host = it
                    onHostChange(it)
                },
                label = { Text(stringResource(R.string.quality_custom_host)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onStart(host) },
                enabled = !state.running,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(if (state.running) R.string.quality_running else R.string.quality_start))
            }
            if (state.running && state.progressLabelRole != null) {
                LinearProgressIndicator(
                    progress = {
                        if (state.progressTotal == 0) 0f else state.progressDone / state.progressTotal.toFloat()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(
                        R.string.quality_progress,
                        state.progressLabelRole.localizedLabel(),
                        state.progressDone,
                        state.progressTotal
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            state.results.forEach { result -> QualityResultRow(result) }
            state.verdict?.let { verdict ->
                Text(
                    text = verdict.localizedLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                OutlinedButton(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.quality_save))
                }
            }
        }
    }
}

@Composable
private fun QualityResultRow(result: QualityTargetResult) {
    val stats = result.stats
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "${result.role.localizedLabel()} · ${result.host}",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = stringResource(
                if (stats.method == ProbeMethod.ICMP) R.string.quality_method_icmp else R.string.quality_method_tcp
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (stats.avgMs != null && stats.minMs != null && stats.maxMs != null) {
            Text(
                text = stringResource(R.string.quality_latency, stats.minMs, stats.avgMs, stats.maxMs),
                style = MaterialTheme.typography.bodySmall
            )
        }
        stats.jitterMs?.let {
            Text(text = stringResource(R.string.quality_jitter, it), style = MaterialTheme.typography.bodySmall)
        }
        Text(
            text = stringResource(R.string.quality_loss, stats.lossPercent),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun QuickStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ConnectedSignalHistoryCard(
    wifiInfo: ConnectedWifiInfo,
    history: NetworkSignalHistory?
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(Icons.Default.Timeline, stringResource(R.string.signal_over_time))
            Spacer(modifier = Modifier.height(12.dp))
            if (history == null || history.measurements.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.loading_signal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                SignalHistoryChart(histories = listOf(history), height = 180.dp, showRoamingMarkers = true)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SignalStat(
                        label = stringResource(R.string.current),
                        value = history.currentRssi?.let { "$it ${stringResource(R.string.dbm)}" } ?: "—",
                        valueColor = history.currentRssi?.let { SignalColors.forRssi(it) }
                            ?: MaterialTheme.colorScheme.onSurface
                    )
                    SignalStat(stringResource(R.string.min), history.minRssi?.let { "$it ${stringResource(R.string.dbm)}" } ?: "—")
                    SignalStat(stringResource(R.string.avg), history.avgRssi?.let { "${it.toInt()} ${stringResource(R.string.dbm)}" } ?: "—")
                    SignalStat(stringResource(R.string.max), history.maxRssi?.let { "$it ${stringResource(R.string.dbm)}" } ?: "—")
                }
                if (history.roamingChanges > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = pluralStringResource(
                            R.plurals.roaming_transitions,
                            history.roamingChanges,
                            history.roamingChanges
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else if (!wifiInfo.isBssidRedacted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.tracking_network,
                            displaySsid(wifiInfo.displaySsid, wifiInfo.displaySsid.isBlank()),
                            wifiInfo.displayBssid
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalStat(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
