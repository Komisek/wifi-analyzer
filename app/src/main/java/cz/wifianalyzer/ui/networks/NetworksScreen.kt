package cz.wifianalyzer.ui.networks

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.domain.WifiBand
import cz.wifianalyzer.ui.SortOption
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworksScreen(
    viewModel: WifiAnalyzerViewModel,
    onNetworkSelect: ((String) -> Unit)? = null
) {
    val scanResults by viewModel.scanResults.collectAsState()
    val lastScanTimestamp by viewModel.lastScanTimestamp.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val selectedBandFilter by viewModel.selectedBandFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val autoScanEnabled by viewModel.autoScanEnabled.collectAsState()
    val showThrottlingTip by viewModel.showThrottlingTip.collectAsState()
    val selectedNetworks by viewModel.selectedNetworksForGraph.collectAsState()
    
    var showSortMenu by remember { mutableStateOf(false) }
    var showAutoScanDialog by remember { mutableStateOf(false) }
    
    val connectedWifi by viewModel.connectedWifi.collectAsState()
    
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            viewModel.onPermissionsGranted()
        }
    }
    
    val filteredNetworks = remember(scanResults, selectedBandFilter, searchQuery, sortOption) {
        viewModel.getFilteredAndSortedNetworks()
    }
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Status cards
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
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Hledat SSID nebo BSSID...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Hledat")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Vymazat")
                        }
                    }
                },
                singleLine = true
            )
            
            // Band filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedBandFilter == null,
                    onClick = { viewModel.setBandFilter(null) },
                    label = { Text("Vše") }
                )
                FilterChip(
                    selected = selectedBandFilter == WifiBand.BAND_2_4_GHZ,
                    onClick = { viewModel.setBandFilter(WifiBand.BAND_2_4_GHZ) },
                    label = { Text("2,4 GHz") }
                )
                FilterChip(
                    selected = selectedBandFilter == WifiBand.BAND_5_GHZ,
                    onClick = { viewModel.setBandFilter(WifiBand.BAND_5_GHZ) },
                    label = { Text("5 GHz") }
                )
                FilterChip(
                    selected = selectedBandFilter == WifiBand.BAND_6_GHZ,
                    onClick = { viewModel.setBandFilter(WifiBand.BAND_6_GHZ) },
                    label = { Text("6 GHz") }
                )
            }
            
            // Controls row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Last scan time
                Column {
                    Text(
                        text = "${filteredNetworks.size} sítí",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (lastScanTimestamp > 0) {
                        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        Text(
                            text = "Poslední sken: ${timeFormat.format(Date(lastScanTimestamp))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Sort button
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            @Suppress("DEPRECATION")
                            Icon(Icons.Default.Sort, contentDescription = "Řazení")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        viewModel.setSortOption(option)
                                        showSortMenu = false
                                    },
                                    leadingIcon = {
                                        if (sortOption == option) {
                                            Icon(Icons.Default.Check, contentDescription = null)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    
                    // Auto-scan button
                    IconButton(onClick = { showAutoScanDialog = true }) {
                        Icon(
                            imageVector = if (autoScanEnabled) Icons.Default.Autorenew else Icons.Default.Timer,
                            contentDescription = "Auto-sken",
                            tint = if (autoScanEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    
                    // Manual scan button
                    FilledTonalButton(
                        onClick = { viewModel.startScan() },
                        enabled = !isScanning
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Skenovat")
                    }
                }
            }
            
            // Throttling tip
            AnimatedVisibility(visible = showThrottlingTip) {
                ThrottlingTipCard(
                    onDismiss = { viewModel.dismissThrottlingTip() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            
            // Network list
            PullToRefreshBox(
                isRefreshing = isScanning,
                onRefresh = { viewModel.startScan() },
                modifier = Modifier.fillMaxSize()
            ) {
                if (filteredNetworks.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.WifiFind,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (scanResults.isEmpty()) "Žádné sítě nalezeny" else "Žádné sítě odpovídají filtru",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.startScan() }) {
                                Text("Spustit sken")
                            }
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
    
    // Auto-scan dialog
    if (showAutoScanDialog) {
        AutoScanDialog(
            enabled = autoScanEnabled,
            onEnabledChange = { viewModel.setAutoScan(it) },
            onDismiss = { showAutoScanDialog = false }
        )
    }
}

@Composable
private fun AutoScanDialog(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Automatické skenování") },
        text = {
            Column {
                Text("Automaticky skenovat Wi-Fi sítě v pravidelných intervalech.")
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Povoleno")
                    Switch(
                        checked = enabled,
                        onCheckedChange = onEnabledChange
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Interval: 10 sekund",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Pozor: Android může omezit frekvenci skenování.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Zavřít")
            }
        }
    )
}
