package cz.wifianalyzer.ui.signal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.R
import cz.wifianalyzer.domain.NetworkSignalHistory
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.displaySsid
import cz.wifianalyzer.ui.components.localizedLabel
import cz.wifianalyzer.ui.theme.NetworkGraphColors
import cz.wifianalyzer.ui.theme.SignalColors

@Composable
fun SignalScreen(viewModel: WifiAnalyzerViewModel) {
    val signalHistory by viewModel.signalHistory.collectAsState()
    val connectedHistory by viewModel.connectedSignalHistory.collectAsState()
    val selectedNetworks by viewModel.selectedNetworksForGraph.collectAsState()
    val isPaused by viewModel.signalRecordingPaused.collectAsState()
    val connectedWifi by viewModel.connectedWifi.collectAsState()
    val scanResults by viewModel.scanResults.collectAsState()
    
    // Get histories for selected networks and connected network
    val displayedHistories = remember(signalHistory, connectedHistory, selectedNetworks, connectedWifi) {
        val histories = mutableListOf<NetworkSignalHistory>()
        
        connectedHistory?.let { history ->
            histories.add(
                history.copy(
                    ssid = connectedWifi?.displaySsid ?: history.ssid,
                    bssid = connectedWifi?.bssid ?: history.bssid
                )
            )
        }
        
        selectedNetworks.forEach { bssid ->
            if (!bssid.equals(connectedWifi?.bssid, ignoreCase = true)) {
                signalHistory[bssid]?.let { histories.add(it) }
            }
        }
        
        histories
    }
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Controls
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.signal_over_time),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Pause/Resume
                        IconButton(onClick = { viewModel.toggleSignalRecording() }) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = stringResource(if (isPaused) R.string.resume else R.string.pause),
                                tint = if (isPaused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        
                        // Clear history
                        IconButton(onClick = { viewModel.clearSignalHistory() }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.clear_history)
                            )
                        }
                        
                        // Add connected network
                        connectedWifi?.let {
                            IconButton(onClick = { viewModel.selectConnectedNetwork() }) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.add_connected_network)
                                )
                            }
                        }
                    }
                }
                
                if (isPaused) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.recording_paused),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }
        
        // Signal graph
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            if (displayedHistories.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.select_networks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.or_connect),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            } else {
                SignalTimeGraph(
                    histories = displayedHistories,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .padding(16.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Network stats and legend
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(displayedHistories) { history ->
                val colorIndex = displayedHistories.indexOf(history)
                val color = NetworkGraphColors[colorIndex % NetworkGraphColors.size]
                val isConnected = connectedWifi != null &&
                    history.bssid.equals(connectedWifi?.bssid, ignoreCase = true)
                
                SignalStatsCard(
                    history = history,
                    color = color,
                    isConnected = isConnected,
                    onRemove = { viewModel.toggleNetworkSelection(history.bssid) }
                )
            }
            
            // Show available networks to select
            item {
                Text(
                    text = stringResource(R.string.available_networks),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )
            }
            
            items(scanResults.filter {
                it.bssid !in selectedNetworks &&
                    !it.bssid.equals(connectedWifi?.bssid, ignoreCase = true)
            }.take(5)) { network ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    onClick = { viewModel.toggleNetworkSelection(network.bssid) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = displaySsid(network.ssid, network.hiddenSsid),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${network.rssi} ${stringResource(R.string.dbm)} • ${network.band.localizedLabel()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.add),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalTimeGraph(
    histories: List<NetworkSignalHistory>,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textPaint = remember {
        android.graphics.Paint().apply {
            textSize = with(density) { 10.dp.toPx() }
            color = android.graphics.Color.GRAY
            textAlign = android.graphics.Paint.Align.RIGHT
        }
    }
    
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val padding = 30f
        val graphWidth = width - padding
        val graphHeight = height - padding
        
        // Find time range
        val allMeasurements = histories.flatMap { it.measurements }
        if (allMeasurements.isEmpty()) return@Canvas
        
        val minTime = allMeasurements.minOf { it.timestamp }
        val maxTime = allMeasurements.maxOf { it.timestamp }
        val timeRange = (maxTime - minTime).coerceAtLeast(1000L)
        
        // Draw RSSI grid
        for (rssi in -100..-20 step 20) {
            val y = padding + graphHeight * (1 - (rssi + 100f) / 80f)
            
            drawLine(
                color = Color.Gray.copy(alpha = 0.2f),
                start = Offset(padding, y),
                end = Offset(width, y),
                strokeWidth = 1f
            )
            
            drawContext.canvas.nativeCanvas.drawText(
                "$rssi",
                padding - 5f,
                y + 4f,
                textPaint
            )
        }
        
        // Draw each network's signal line
        histories.forEachIndexed { index, history ->
            val color = NetworkGraphColors[index % NetworkGraphColors.size]
            
            if (history.measurements.size < 2) return@forEachIndexed
            
            val path = Path()
            var isFirst = true
            
            history.measurements.forEach { measurement ->
                val x = padding + graphWidth * (measurement.timestamp - minTime).toFloat() / timeRange
                val y = padding + graphHeight * (1 - (measurement.rssi + 100f) / 80f)
                
                if (isFirst) {
                    path.moveTo(x, y)
                    isFirst = false
                } else {
                    path.lineTo(x, y)
                }
            }
            
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 3f)
            )
            
            // Draw current point
            history.measurements.lastOrNull()?.let { last ->
                val x = padding + graphWidth * (last.timestamp - minTime).toFloat() / timeRange
                val y = padding + graphHeight * (1 - (last.rssi + 100f) / 80f)
                
                drawCircle(
                    color = color,
                    radius = 6f,
                    center = Offset(x, y)
                )
            }
        }
    }
}

@Composable
private fun SignalStatsCard(
    history: NetworkSignalHistory,
    color: Color,
    isConnected: Boolean,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Color indicator
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(color, CircleShape)
            )
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = displaySsid(history.ssid),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    if (isConnected) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = stringResource(R.string.connected_badge),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    history.currentRssi?.let {
                        StatItem(
                            label = stringResource(R.string.current),
                            value = "$it ${stringResource(R.string.dbm)}",
                            valueColor = SignalColors.forRssi(it)
                        )
                    }
                    history.minRssi?.let {
                        StatItem(label = stringResource(R.string.min), value = "$it ${stringResource(R.string.dbm)}")
                    }
                    history.avgRssi?.let {
                        StatItem(label = stringResource(R.string.avg), value = "${it.toInt()} ${stringResource(R.string.dbm)}")
                    }
                    history.maxRssi?.let {
                        StatItem(label = stringResource(R.string.max), value = "$it ${stringResource(R.string.dbm)}")
                    }
                }
                
                val bssidChanges = history.roamingChanges
                if (bssidChanges > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pluralStringResource(R.plurals.roaming_transitions, bssidChanges, bssidChanges),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
            
            if (!isConnected) {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.remove),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}

