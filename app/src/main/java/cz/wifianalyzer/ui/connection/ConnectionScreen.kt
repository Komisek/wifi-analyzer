package cz.wifianalyzer.ui.connection

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.domain.ConnectedWifiInfo
import cz.wifianalyzer.domain.FrequencyChannelMapper
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.SignalMeter
import cz.wifianalyzer.ui.theme.SignalColors

@Composable
fun ConnectionScreen(viewModel: WifiAnalyzerViewModel) {
    val connectedWifi by viewModel.connectedWifi.collectAsState()
    
    if (connectedWifi == null) {
        NotConnectedState()
    } else {
        ConnectedState(wifiInfo = connectedWifi!!)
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
private fun ConnectedState(wifiInfo: ConnectedWifiInfo) {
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
        
        // Wi-Fi details
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        icon = Icons.Default.Wifi,
                        title = "Informace o Wi-Fi"
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    DetailRow("BSSID", wifiInfo.bssid)
                    DetailRow("Frekvence", "${wifiInfo.frequencyMhz} MHz")
                    DetailRow("Kanál", "${wifiInfo.channel}")
                    DetailRow("Pásmo", wifiInfo.band.label)
                    DetailRow("Šířka kanálu", wifiInfo.channelWidth.label)
                    DetailRow("Wi-Fi standard", wifiInfo.wifiStandard.label)
                    DetailRow("Zabezpečení", wifiInfo.securityType.label)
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
