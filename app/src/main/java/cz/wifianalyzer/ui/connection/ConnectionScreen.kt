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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.domain.ConnectedWifiInfo
import cz.wifianalyzer.domain.FrequencyChannelMapper
import cz.wifianalyzer.domain.NetworkSignalHistory
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.SignalHistoryChart
import cz.wifianalyzer.ui.components.SignalMeter
import cz.wifianalyzer.ui.theme.SignalColors

@Composable
fun ConnectionScreen(viewModel: WifiAnalyzerViewModel) {
    val connectedWifi by viewModel.connectedWifi.collectAsState()
    val connectedHistory by viewModel.connectedSignalHistory.collectAsState()
    
    if (connectedWifi == null) {
        NotConnectedState()
    } else {
        ConnectedState(
            wifiInfo = connectedWifi!!,
            signalHistory = connectedHistory
        )
    }
}

@Composable
private fun NotConnectedState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Nejste připojeni k Wi-Fi",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Připojte se k Wi-Fi síti pro zobrazení detailů připojení",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun ConnectedState(
    wifiInfo: ConnectedWifiInfo,
    signalHistory: NetworkSignalHistory?
) {
    val signalColor = SignalColors.forRssi(wifiInfo.rssi)
    
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Main info card with signal
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // SSID
                    Text(
                        text = wifiInfo.displaySsid,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    
                    if (wifiInfo.vendor.isNotBlank()) {
                        Text(
                            text = wifiInfo.vendor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Signal meter
                    SignalMeter(
                        rssi = wifiInfo.rssi,
                        size = 100.dp
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "${wifiInfo.rssi} dBm",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = signalColor
                    )
                    
                    Text(
                        text = wifiInfo.signalQuality.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = signalColor
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Quick stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickStat(
                            icon = Icons.Default.Speed,
                            label = "TX",
                            value = "${wifiInfo.txLinkSpeedMbps} Mbps"
                        )
                        QuickStat(
                            icon = Icons.Default.Speed,
                            label = "RX",
                            value = if (wifiInfo.rxLinkSpeedMbps > 0) "${wifiInfo.rxLinkSpeedMbps} Mbps" else "N/A"
                        )
                        QuickStat(
                            icon = Icons.Default.Router,
                            label = "Kanál",
                            value = "${wifiInfo.channel}"
                        )
                    }
                }
            }
        }

        item {
            ConnectedSignalHistoryCard(
                wifiInfo = wifiInfo,
                history = signalHistory
            )
        }
        
        // Wi-Fi details
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        icon = Icons.Default.Wifi,
                        title = "Informace o Wi-Fi"
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    DetailRow("BSSID", wifiInfo.displayBssid)
                    DetailRow("Frekvence", "${wifiInfo.frequencyMhz} MHz")
                    DetailRow("Kanál", "${wifiInfo.channel}")
                    DetailRow("Pásmo", wifiInfo.band.label)
                    DetailRow("Šířka kanálu", wifiInfo.channelWidth.label)
                    DetailRow("Wi-Fi standard", wifiInfo.wifiStandard.label)
                    DetailRow("Zabezpečení", wifiInfo.securityType.label)
                    if (wifiInfo.vendor.isNotBlank()) {
                        DetailRow("Výrobce AP", wifiInfo.vendor)
                    }
                }
            }
        }
        
        // Link speed details
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        icon = Icons.Default.Speed,
                        title = "Rychlost připojení"
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    DetailRow("TX rychlost", "${wifiInfo.txLinkSpeedMbps} Mbps")
                    if (wifiInfo.rxLinkSpeedMbps > 0) {
                        DetailRow("RX rychlost", "${wifiInfo.rxLinkSpeedMbps} Mbps")
                    }
                    if (wifiInfo.maxTxLinkSpeedMbps > 0) {
                        DetailRow("Max TX", "${wifiInfo.maxTxLinkSpeedMbps} Mbps")
                    }
                    if (wifiInfo.maxRxLinkSpeedMbps > 0) {
                        DetailRow("Max RX", "${wifiInfo.maxRxLinkSpeedMbps} Mbps")
                    }
                }
            }
        }
        
        // Network details
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        icon = Icons.Default.Lan,
                        title = "Síťové údaje"
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    wifiInfo.ipv4Address?.let { ip ->
                        DetailRow("IPv4 adresa", ip)
                        wifiInfo.subnetPrefixLength?.let { prefix ->
                            DetailRow("Maska podsítě", "/$prefix")
                        }
                    }
                    
                    wifiInfo.gateway?.let { gateway ->
                        DetailRow("Brána", gateway)
                    }
                    
                    if (wifiInfo.dnsServers.isNotEmpty()) {
                        DetailRow("DNS servery", wifiInfo.dnsServers.joinToString("\n"))
                    }
                    
                    if (wifiInfo.ipv6Addresses.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "IPv6 adresy",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        wifiInfo.ipv6Addresses.forEach { ipv6 ->
                            Text(
                                text = ipv6,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        
        // Additional info
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tipy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    val tips = buildList {
                        if (wifiInfo.rssi < -70) {
                            add("Signál je slabý. Zkuste se přiblížit k routeru nebo zvažte použití repeateru.")
                        }
                        if (wifiInfo.channel in FrequencyChannelMapper.dfsChannels5Ghz) {
                            add("Jste připojeni na DFS kanálu. Radar může vynutit přepnutí kanálu.")
                        }
                        if (wifiInfo.wifiStandard.generation < 6 && wifiInfo.frequencyMhz < 5925) {
                            add("Pro vyšší rychlosti zvažte upgrade na Wi-Fi 6/6E router.")
                        }
                        if (wifiInfo.txLinkSpeedMbps < 100) {
                            add("Nízká přenosová rychlost může být způsobena rušením nebo slabým signálem.")
                        }
                    }
                    
                    if (tips.isEmpty()) {
                        Text(
                            text = "Vaše Wi-Fi připojení vypadá dobře! ✓",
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
private fun QuickStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ConnectedSignalHistoryCard(
    wifiInfo: ConnectedWifiInfo,
    history: NetworkSignalHistory?
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(
                icon = Icons.Default.Timeline,
                title = "Síla signálu v čase"
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (history == null || history.measurements.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Načítám průběh signálu…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                SignalHistoryChart(
                    histories = listOf(history),
                    height = 180.dp,
                    showRoamingMarkers = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SignalStat(
                        label = "Aktuální",
                        value = history.currentRssi?.let { "$it dBm" } ?: "—",
                        valueColor = history.currentRssi?.let { SignalColors.forRssi(it) }
                            ?: MaterialTheme.colorScheme.onSurface
                    )
                    SignalStat(
                        label = "Min",
                        value = history.minRssi?.let { "$it dBm" } ?: "—"
                    )
                    SignalStat(
                        label = "Průměr",
                        value = history.avgRssi?.let { "${it.toInt()} dBm" } ?: "—"
                    )
                    SignalStat(
                        label = "Max",
                        value = history.maxRssi?.let { "$it dBm" } ?: "—"
                    )
                }

                if (history.roamingChanges > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = roamingLabel(history.roamingChanges),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else if (!wifiInfo.isBssidRedacted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sleduji ${wifiInfo.displaySsid} • ${wifiInfo.displayBssid}",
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

private fun roamingLabel(count: Int): String {
    val suffix = when {
        count == 1 -> ""
        count in 2..4 -> "y"
        else -> "ů"
    }
    return if (count == 1) {
        "1 roaming přechod"
    } else {
        "$count roaming přechod$suffix"
    }
}
