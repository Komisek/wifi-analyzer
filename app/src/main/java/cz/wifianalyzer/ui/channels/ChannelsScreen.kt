package cz.wifianalyzer.ui.channels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.domain.*
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.theme.NetworkGraphColors
import cz.wifianalyzer.ui.theme.SignalColors
import kotlin.math.abs

@Composable
fun ChannelsScreen(viewModel: WifiAnalyzerViewModel) {
    val scanResults by viewModel.scanResults.collectAsState()
    val recommendations by viewModel.channelRecommendations.collectAsState()
    
    var selectedBand by remember { mutableStateOf(WifiBand.BAND_2_4_GHZ) }
    
    val bandNetworks = remember(scanResults, selectedBand) {
        scanResults.filter { it.band == selectedBand }
    }
    
    val bandRecommendations = recommendations[selectedBand] ?: emptyList()
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Band selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WifiBand.entries.forEach { band ->
                FilterChip(
                    selected = selectedBand == band,
                    onClick = { selectedBand = band },
                    label = { Text(band.label) }
                )
            }
        }
        
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Channel graph
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Obsazenost kanálů",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        if (bandNetworks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Žádné sítě na ${selectedBand.label}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            ChannelGraph(
                                networks = bandNetworks,
                                band = selectedBand,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            )
                        }
                    }
                }
            }
            
            // Channel optimizer
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Doporučené kanály",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        Text(
                            text = when (selectedBand) {
                                WifiBand.BAND_2_4_GHZ -> "Na 2,4 GHz preferujte nepřekrývající se kanály 1, 6 nebo 11."
                                WifiBand.BAND_5_GHZ -> "DFS kanály (52-144) mohou být vynuceny k přepnutí kvůli radaru."
                                WifiBand.BAND_6_GHZ -> "PSC kanály jsou preferované pro rychlejší vyhledávání klienty."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            
            // Top recommendations
            items(bandRecommendations.take(5)) { recommendation ->
                ChannelRecommendationItem(recommendation = recommendation)
            }
        }
    }
}

@Composable
private fun ChannelGraph(
    networks: List<WifiNetwork>,
    band: WifiBand,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textPaint = remember {
        android.graphics.Paint().apply {
            textSize = with(density) { 10.dp.toPx() }
            color = android.graphics.Color.GRAY
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val labelPaint = remember {
        android.graphics.Paint().apply {
            textSize = with(density) { 9.dp.toPx() }
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    
    val scrollState = rememberScrollState()
    
    val graphWidth = when (band) {
        WifiBand.BAND_2_4_GHZ -> 400.dp
        WifiBand.BAND_5_GHZ -> 800.dp
        WifiBand.BAND_6_GHZ -> 600.dp
    }
    
    Box(
        modifier = modifier
            .horizontalScroll(scrollState)
    ) {
        Canvas(
            modifier = Modifier
                .width(graphWidth)
                .fillMaxHeight()
        ) {
            val width = size.width
            val height = size.height
            val padding = 40f
            val graphHeight = height - padding * 2
            val graphWidth = width - padding * 2
            
            // Get channel range for band
            val (minChannel, maxChannel) = when (band) {
                WifiBand.BAND_2_4_GHZ -> 1 to 14
                WifiBand.BAND_5_GHZ -> 32 to 177
                WifiBand.BAND_6_GHZ -> 1 to 233
            }
            
            val channelRange = maxChannel - minChannel
            
            // Draw grid
            drawGridAndLabels(
                band = band,
                minChannel = minChannel,
                maxChannel = maxChannel,
                padding = padding,
                graphWidth = graphWidth,
                graphHeight = graphHeight,
                textPaint = textPaint
            )
            
            // Draw networks as overlapping curves
            networks.forEachIndexed { index, network ->
                val color = NetworkGraphColors[index % NetworkGraphColors.size]
                drawNetworkCurve(
                    network = network,
                    color = color,
                    minChannel = minChannel,
                    channelRange = channelRange,
                    padding = padding,
                    graphWidth = graphWidth,
                    graphHeight = graphHeight,
                    labelPaint = labelPaint
                )
            }
        }
    }
}

private fun DrawScope.drawGridAndLabels(
    band: WifiBand,
    minChannel: Int,
    maxChannel: Int,
    padding: Float,
    graphWidth: Float,
    graphHeight: Float,
    textPaint: android.graphics.Paint
) {
    val channelRange = maxChannel - minChannel
    
    // Draw RSSI scale on left (-100 to -20 dBm)
    for (rssi in -100..-20 step 20) {
        val y = padding + graphHeight * (1 - (rssi + 100f) / 80f)
        
        drawLine(
            color = Color.Gray.copy(alpha = 0.2f),
            start = Offset(padding, y),
            end = Offset(padding + graphWidth, y),
            strokeWidth = 1f
        )
        
        drawContext.canvas.nativeCanvas.drawText(
            "${rssi}",
            padding - 25f,
            y + 4f,
            textPaint
        )
    }
    
    // Draw channel labels
    val channelStep = when (band) {
        WifiBand.BAND_2_4_GHZ -> 1
        WifiBand.BAND_5_GHZ -> 4
        WifiBand.BAND_6_GHZ -> 20
    }
    
    val validChannels = FrequencyChannelMapper.getValidChannels(band)
    
    validChannels.filter { (it - minChannel) % channelStep == 0 || it == minChannel || it == maxChannel }
        .forEach { channel ->
            val x = padding + graphWidth * (channel - minChannel).toFloat() / channelRange
            
            drawLine(
                color = Color.Gray.copy(alpha = 0.1f),
                start = Offset(x, padding),
                end = Offset(x, padding + graphHeight),
                strokeWidth = 1f
            )
            
            drawContext.canvas.nativeCanvas.drawText(
                "$channel",
                x,
                padding + graphHeight + 20f,
                textPaint
            )
        }
}

private fun DrawScope.drawNetworkCurve(
    network: WifiNetwork,
    color: Color,
    minChannel: Int,
    channelRange: Int,
    padding: Float,
    graphWidth: Float,
    graphHeight: Float,
    labelPaint: android.graphics.Paint
) {
    val centerX = padding + graphWidth * (network.channel - minChannel).toFloat() / channelRange
    val centerY = padding + graphHeight * (1 - (network.rssi + 100f) / 80f)
    
    // Calculate width based on channel width
    val channelSpan = network.channelSpan
    val spanWidth = (channelSpan.last - channelSpan.first + 1).toFloat()
    val curveWidth = graphWidth * spanWidth / channelRange
    
    // Draw bell curve
    val path = Path()
    val steps = 50
    
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = centerX - curveWidth / 2 + curveWidth * t
        
        // Gaussian-like curve
        val normalizedX = (t - 0.5f) * 4
        val curveY = kotlin.math.exp(-normalizedX * normalizedX / 2.0).toFloat()
        val y = padding + graphHeight - curveY * (padding + graphHeight - centerY)
        
        if (i == 0) {
            path.moveTo(x, padding + graphHeight)
            path.lineTo(x, y)
        } else {
            path.lineTo(x, y)
        }
    }
    
    path.lineTo(centerX + curveWidth / 2, padding + graphHeight)
    path.close()
    
    // Fill with transparency
    drawPath(
        path = path,
        color = color.copy(alpha = 0.3f)
    )
    
    // Draw outline
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 2f)
    )
    
    // Draw SSID label
    labelPaint.color = android.graphics.Color.argb(
        255,
        (color.red * 255).toInt(),
        (color.green * 255).toInt(),
        (color.blue * 255).toInt()
    )
    
    val displaySsid = if (network.displaySsid.length > 10) {
        network.displaySsid.take(10) + "…"
    } else {
        network.displaySsid
    }
    
    drawContext.canvas.nativeCanvas.drawText(
        displaySsid,
        centerX,
        centerY - 10f,
        labelPaint
    )
}

@Composable
private fun ChannelRecommendationItem(recommendation: ChannelRecommendation) {
    val scoreColor = when {
        recommendation.score >= 80 -> SignalColors.excellent
        recommendation.score >= 60 -> SignalColors.good
        recommendation.score >= 40 -> SignalColors.fair
        recommendation.score >= 20 -> SignalColors.weak
        else -> SignalColors.veryWeak
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Channel number
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = scoreColor.copy(alpha = 0.2f)
            ) {
                Text(
                    text = "CH ${recommendation.channel}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Score and explanation
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Score bar
                    LinearProgressIndicator(
                        progress = { recommendation.score / 100f },
                        modifier = Modifier
                            .width(60.dp)
                            .height(6.dp),
                        color = scoreColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    
                    Text(
                        text = "${recommendation.score}/100",
                        style = MaterialTheme.typography.labelMedium,
                        color = scoreColor
                    )
                    
                    // Special badges
                    if (recommendation.isDfs) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "DFS",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    
                    if (recommendation.isPsc) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "PSC",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = recommendation.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
