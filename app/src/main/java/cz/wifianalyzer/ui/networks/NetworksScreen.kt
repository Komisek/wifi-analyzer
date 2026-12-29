package cz.wifianalyzer.ui.networks

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.R
import cz.wifianalyzer.domain.NetworkFilterCriteria
import cz.wifianalyzer.domain.NetworkSortOption
import cz.wifianalyzer.domain.SecurityType
import cz.wifianalyzer.domain.SsidGroup
import cz.wifianalyzer.domain.WifiBand
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworksScreen(
    viewModel: WifiAnalyzerViewModel,
    onNetworkSelect: ((String) -> Unit)? = null
) {
    val scanResults by viewModel.scanResults.collectAsState()
    val lastScanTimestamp by viewModel.lastScanTimestamp.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val autoScanEnabled by viewModel.autoScanEnabled.collectAsState()
    val showThrottlingTip by viewModel.showThrottlingTip.collectAsState()
    val selectedNetworks by viewModel.selectedNetworksForGraph.collectAsState()
    val connectedWifi by viewModel.connectedWifi.collectAsState()
    val prefs by viewModel.persistedPreferences.collectAsState()
    val criteria by viewModel.filterCriteria.collectAsState()
    val ouiReady by viewModel.ouiReady.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var showAutoScanDialog by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<Pair<String, String>?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) viewModel.onPermissionsGranted()
    }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val payload = pendingExport
        if (uri != null && payload != null) {
            viewModel.writeExport(uri, payload.first)
        }
        pendingExport = null
    }

    val filteredNetworks = remember(scanResults, criteria, ouiReady) {
        viewModel.filteredNetworks()
    }
    val groupedNetworks = remember(scanResults, criteria, connectedWifi, ouiReady) {
        viewModel.groupedNetworks()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!viewModel.hasRequiredPermissions()) {
            PermissionRequiredCard(
                onRequestPermission = {
                    permissionLauncher.launch(viewModel.getRequiredPermissions().toTypedArray())
                },
                modifier = Modifier.padding(16.dp)
            )
        } else if (!viewModel.isWifiEnabled()) {
            WifiDisabledCard(modifier = Modifier.padding(16.dp))
        } else if (!viewModel.isLocationEnabled()) {
            LocationDisabledCard(modifier = Modifier.padding(16.dp))
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search_action))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                },
                singleLine = true
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = prefs.band == null,
                    onClick = { viewModel.setBandFilter(null) },
                    label = { Text(stringResource(R.string.filter_all)) }
                )
                FilterChip(
                    selected = prefs.band == WifiBand.BAND_2_4_GHZ,
                    onClick = { viewModel.setBandFilter(WifiBand.BAND_2_4_GHZ) },
                    label = { Text(stringResource(R.string.filter_2_4ghz)) }
                )
                FilterChip(
                    selected = prefs.band == WifiBand.BAND_5_GHZ,
                    onClick = { viewModel.setBandFilter(WifiBand.BAND_5_GHZ) },
                    label = { Text(stringResource(R.string.filter_5ghz)) }
                )
                FilterChip(
                    selected = prefs.band == WifiBand.BAND_6_GHZ,
                    onClick = { viewModel.setBandFilter(WifiBand.BAND_6_GHZ) },
                    label = { Text(stringResource(R.string.filter_6ghz)) }
                )
                FilterChip(
                    selected = showFilters || prefs.securityTypes.isNotEmpty() ||
                        prefs.minRssiDbm > NetworkFilterCriteria.MIN_RSSI_DBM || prefs.groupBySsid,
                    onClick = { showFilters = !showFilters },
                    label = { Text(stringResource(R.string.filters)) },
                    leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            AnimatedVisibility(visible = showFilters) {
                FilterPanel(
                    selectedSecurity = prefs.securityTypes,
                    minRssi = prefs.minRssiDbm,
                    groupBySsid = prefs.groupBySsid,
                    onToggleSecurity = viewModel::toggleSecurityFilter,
                    onClearSecurity = viewModel::clearSecurityFilters,
                    onMinRssi = viewModel::setMinRssi,
                    onGroupBySsid = viewModel::setGroupBySsid
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = pluralStringResource(R.plurals.networks_count, filteredNetworks.size, filteredNetworks.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (lastScanTimestamp > 0) {
                        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        Text(
                            text = "${stringResource(R.string.last_scan)} ${timeFormat.format(Date(lastScanTimestamp))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.Sort, contentDescription = stringResource(R.string.sort_action))
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            NetworkSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.localizedLabel()) },
                                    onClick = {
                                        viewModel.setSortOption(option)
                                        showSortMenu = false
                                    },
                                    leadingIcon = {
                                        if (prefs.sortOption == option) {
                                            Icon(Icons.Default.Check, contentDescription = null)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    IconButton(onClick = { showAutoScanDialog = true }) {
                        Icon(
                            imageVector = if (autoScanEnabled) Icons.Default.Autorenew else Icons.Default.Timer,
                            contentDescription = stringResource(R.string.auto_scan_action),
                            tint = if (autoScanEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(onClick = { showSaveDialog = true }) {
                        Icon(Icons.Default.Save, contentDescription = stringResource(R.string.save_snapshot))
                    }

                    Box {
                        IconButton(onClick = { showExportMenu = true }) {
                            Icon(Icons.Default.Share, contentDescription = stringResource(R.string.export))
                        }
                        DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_csv)) },
                                onClick = {
                                    pendingExport = viewModel.exportScanCsv() to "text/csv"
                                    createDocument.launch("wifi-scan.csv")
                                    showExportMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_json)) },
                                onClick = {
                                    pendingExport = viewModel.exportScanJson() to "application/json"
                                    createDocument.launch("wifi-scan.json")
                                    showExportMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share_csv)) },
                                onClick = {
                                    viewModel.shareExport("wifi-scan.csv", "text/csv", viewModel.exportScanCsv())
                                    showExportMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share_json)) },
                                onClick = {
                                    viewModel.shareExport("wifi-scan.json", "application/json", viewModel.exportScanJson())
                                    showExportMenu = false
                                }
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { viewModel.startScan() },
                        enabled = !isScanning
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.scan_button))
                    }
                }
            }

            AnimatedVisibility(visible = showThrottlingTip) {
                ThrottlingTipCard(
                    onDismiss = { viewModel.dismissThrottlingTip() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            PullToRefreshBox(
                isRefreshing = isScanning,
                onRefresh = { viewModel.startScan() },
                modifier = Modifier.fillMaxSize()
            ) {
                if (filteredNetworks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.WifiFind,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (scanResults.isEmpty()) {
                                    stringResource(R.string.no_networks)
                                } else {
                                    stringResource(R.string.no_networks_filter)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.startScan() }) {
                                Text(stringResource(R.string.start_scan))
                            }
                        }
                    }
                } else if (prefs.groupBySsid) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(groupedNetworks, key = { it.ssid.ifBlank { it.accessPoints.first().bssid } }) { group ->
                            SsidGroupItem(
                                group = group,
                                selectedNetworks = selectedNetworks,
                                connectedBssid = connectedWifi?.takeIf { !it.isBssidRedacted }?.bssid,
                                onSelect = onNetworkSelect ?: { viewModel.toggleNetworkSelection(it) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredNetworks, key = { it.bssid }) { network ->
                            WifiNetworkItem(
                                network = network,
                                isSelected = network.bssid in selectedNetworks,
                                isConnected = connectedWifi?.let { connected ->
                                    !connected.isBssidRedacted &&
                                        connected.bssid.equals(network.bssid, ignoreCase = true)
                                } == true,
                                onSelect = onNetworkSelect?.let { { it(network.bssid) } }
                                    ?: { viewModel.toggleNetworkSelection(network.bssid) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAutoScanDialog) {
        AutoScanDialog(
            enabled = autoScanEnabled,
            onEnabledChange = { viewModel.setAutoScan(it) },
            onDismiss = { showAutoScanDialog = false }
        )
    }

    if (showSaveDialog) {
        SaveSnapshotDialog(
            onSave = {
                viewModel.saveSnapshot(it)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false }
        )
    }
}

@Composable
private fun FilterPanel(
    selectedSecurity: Set<SecurityType>,
    minRssi: Int,
    groupBySsid: Boolean,
    onToggleSecurity: (SecurityType) -> Unit,
    onClearSecurity: () -> Unit,
    onMinRssi: (Int) -> Unit,
    onGroupBySsid: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.filter_security), style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedSecurity.isEmpty(),
                onClick = onClearSecurity,
                label = { Text(stringResource(R.string.filter_all)) }
            )
            listOf(
                SecurityType.OPEN,
                SecurityType.WEP,
                SecurityType.WPA,
                SecurityType.WPA2,
                SecurityType.WPA3,
                SecurityType.WPA2_WPA3,
                SecurityType.OWE,
                SecurityType.EAP,
                SecurityType.EAP_WPA3
            ).forEach { type ->
                FilterChip(
                    selected = type in selectedSecurity,
                    onClick = { onToggleSecurity(type) },
                    label = { Text(type.localizedLabel()) }
                )
            }
        }

        Text(
            text = if (minRssi <= NetworkFilterCriteria.MIN_RSSI_DBM) {
                stringResource(R.string.filter_min_signal_any)
            } else {
                stringResource(R.string.filter_min_signal_value, minRssi)
            },
            style = MaterialTheme.typography.labelLarge
        )
        Slider(
            value = minRssi.toFloat(),
            onValueChange = { onMinRssi(it.toInt()) },
            valueRange = NetworkFilterCriteria.MIN_RSSI_DBM.toFloat()..NetworkFilterCriteria.MAX_RSSI_DBM.toFloat(),
            steps = 13
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.group_by_ssid))
            Switch(checked = groupBySsid, onCheckedChange = onGroupBySsid)
        }
    }
}

@Composable
private fun SsidGroupItem(
    group: SsidGroup,
    selectedNetworks: Set<String>,
    connectedBssid: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(group.connected) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displaySsid(group.ssid, group.hidden),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (group.connected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.connected_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    val bandSummary = group.bands.map { it.localizedLabel() }.joinToString()
                    val channelSummary = group.channels.map { stringResource(R.string.channel, it) }.joinToString()
                    Text(
                        text = stringResource(
                            R.string.group_summary,
                            stringResource(R.string.group_ap_count, group.apCount),
                            bandSummary,
                            channelSummary
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(R.string.rssi_dbm, group.strongestRssi),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = stringResource(
                            if (expanded) R.string.group_collapse else R.string.group_expand
                        )
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    group.accessPoints.forEach { network ->
                        WifiNetworkItem(
                            network = network,
                            isSelected = network.bssid in selectedNetworks,
                            isConnected = connectedBssid != null &&
                                connectedBssid.equals(network.bssid, ignoreCase = true),
                            onSelect = { onSelect(network.bssid) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SaveSnapshotDialog(
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_snapshot_title)) },
        text = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.save_snapshot_label)) },
                placeholder = { Text(stringResource(R.string.save_snapshot_hint)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(label) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun AutoScanDialog(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auto_scan)) },
        text = {
            Column {
                Text(stringResource(R.string.auto_scan_description))
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.auto_scan_enabled))
                    Switch(checked = enabled, onCheckedChange = onEnabledChange)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.auto_scan_interval, 10),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.auto_scan_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}
