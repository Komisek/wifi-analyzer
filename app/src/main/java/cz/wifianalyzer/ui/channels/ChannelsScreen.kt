package cz.wifianalyzer.ui.channels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.R
import cz.wifianalyzer.domain.*
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.components.localizedDisplaySsid
import cz.wifianalyzer.ui.components.localizedLabel
import cz.wifianalyzer.ui.components.localizedText
import cz.wifianalyzer.ui.theme.NetworkGraphColors
import cz.wifianalyzer.ui.theme.SignalColors

private const val GRAPH_MIN_RSSI = -100f
private const val GRAPH_MAX_RSSI = -10f
private const val GRAPH_RSSI_RANGE = GRAPH_MAX_RSSI - GRAPH_MIN_RSSI

@Composable
fun ChannelsScreen(viewModel: WifiAnalyzerViewModel) {
    val scanResults by viewModel.scanResults.collectAsState()
    val channelAdvice by viewModel.channelAdvice.collectAsState()
    val connectedWifi by viewModel.connectedWifi.collectAsState()

    var selectedBand by remember { mutableStateOf(WifiBand.BAND_2_4_GHZ) }
    var highlightedBssid by remember { mutableStateOf<String?>(null) }

    val bandNetworks = remember(scanResults, selectedBand) {
        scanResults
            .filter { it.band == selectedBand }
            .sortedByDescending { it.rssi }
    }

    val plottedNetworks = remember(bandNetworks) {
        bandNetworks.mapIndexed { index, network ->
            PlottedNetwork(
                network = network,
                color = NetworkGraphColors[index % NetworkGraphColors.size]
            )
        }
    }

    val advice = channelAdvice[selectedBand]
    val displayedRecommendations = advice?.displayedRecommendations.orEmpty()

    LaunchedEffect(selectedBand) {
        highlightedBssid = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                    label = { Text(band.localizedLabel()) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.channel_occupancy),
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
                                    text = stringResource(R.string.no_networks_on_band, selectedBand.localizedLabel()),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            ChannelGraph(
                                plottedNetworks = plottedNetworks,
                                band = selectedBand,
                                connectedWifi = connectedWifi,
                                scanResults = scanResults,
                                highlightedBssid = highlightedBssid,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(248.dp)
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            ChannelLegend(
                                plottedNetworks = plottedNetworks,
                                connectedWifi = connectedWifi,
                                scanResults = scanResults,
                                highlightedBssid = highlightedBssid,
                                onNetworkClick = { bssid ->
                                    highlightedBssid = if (highlightedBssid.equals(bssid, ignoreCase = true)) {
                                        null
                                    } else {
                                        bssid
                                    }
                                }
                            )
                        }
                    }
                }
            }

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
                                text = stringResource(R.string.recommended_channels),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        advice?.verdict?.let { verdict ->
                            Text(
                                text = verdict.localizedText(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        advice?.connectionNote?.let { note ->
                            Text(
                                text = note.localizedText(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        Text(
                            text = when (selectedBand) {
                                WifiBand.BAND_2_4_GHZ -> stringResource(R.string.channel_tip_24)
                                WifiBand.BAND_5_GHZ -> stringResource(R.string.channel_tip_5)
                                WifiBand.BAND_6_GHZ -> stringResource(R.string.channel_tip_6)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(displayedRecommendations, key = { it.channel }) { recommendation ->
                ChannelRecommendationItem(recommendation = recommendation)
            }
        }
    }
}

private data class PlottedNetwork(
    val network: WifiNetwork,
    val color: Color
)

@Composable
private fun ChannelLegend(
    plottedNetworks: List<PlottedNetwork>,
    connectedWifi: ConnectedWifiInfo?,
    scanResults: List<WifiNetwork>,
    highlightedBssid: String?,
    onNetworkClick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.channel_legend),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        plottedNetworks.forEach { plotted ->
            val network = plotted.network
            val isConnected = ChannelRecommendationEngine.isConnectedScan(
                network = network,
                connectedWifi = connectedWifi,
                scans = scanResults
            )
            val isHighlighted = highlightedBssid != null &&
                network.bssid.equals(highlightedBssid, ignoreCase = true)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isHighlighted) {
                            Modifier
                                .border(1.dp, plotted.color, RoundedCornerShape(10.dp))
                                .background(plotted.color.copy(alpha = 0.12f))
                        } else if (isConnected) {
                            Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onNetworkClick(network.bssid) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(plotted.color, CircleShape)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = network.localizedDisplaySsid(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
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

                    Text(
                        text = stringResource(
                            R.string.channel_with_width,
                            network.channel,
                            network.channelWidth.localizedLabel()
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${network.rssi} ${stringResource(R.string.dbm)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = SignalColors.forRssi(network.rssi)
                )
            }
        }
    }
}

@Composable
private fun ChannelGraph(
    plottedNetworks: List<PlottedNetwork>,
    band: WifiBand,
    connectedWifi: ConnectedWifiInfo?,
    scanResults: List<WifiNetwork>,
    highlightedBssid: String?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val axisTextSizePx = with(density) { 10.dp.toPx() }
    val labelTextSizePx = with(density) { 9.dp.toPx() }
    val leftPaddingPx = with(density) { 42.dp.toPx() }
    val rightPaddingPx = with(density) { 12.dp.toPx() }
    val topPaddingPx = with(density) { 22.dp.toPx() }
    val bottomPaddingPx = with(density) { 28.dp.toPx() }
    val labelGapPx = with(density) { 6.dp.toPx() }

    val axisPaint = remember(axisTextSizePx) {
        android.graphics.Paint().apply {
            textSize = axisTextSizePx
            color = android.graphics.Color.GRAY
            isAntiAlias = true
        }
    }
    val labelPaint = remember(labelTextSizePx) {
        android.graphics.Paint().apply {
            textSize = labelTextSizePx
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
        }
    }

    val scrollState = rememberScrollState()

    val graphWidth = when (band) {
        WifiBand.BAND_2_4_GHZ -> 440.dp
        WifiBand.BAND_5_GHZ -> 840.dp
        WifiBand.BAND_6_GHZ -> 640.dp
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
            val graphLeft = leftPaddingPx
            val graphTop = topPaddingPx
            val graphRight = width - rightPaddingPx
            val graphBottom = height - bottomPaddingPx
            val graphWidthPx = graphRight - graphLeft
            val graphHeightPx = graphBottom - graphTop

            val (minChannel, maxChannel) = when (band) {
                WifiBand.BAND_2_4_GHZ -> 1 to 14
                WifiBand.BAND_5_GHZ -> 32 to 177
                WifiBand.BAND_6_GHZ -> 1 to 233
            }

            val channelRange = (maxChannel - minChannel).coerceAtLeast(1)

            drawGridAndLabels(
                band = band,
                minChannel = minChannel,
                maxChannel = maxChannel,
                graphLeft = graphLeft,
                graphTop = graphTop,
                graphWidth = graphWidthPx,
                graphHeight = graphHeightPx,
                axisPaint = axisPaint
            )

            clipRect(
                left = graphLeft,
                top = 0f,
                right = graphRight,
                bottom = graphBottom
            ) {
                plottedNetworks.forEach { plotted ->
                    val isHighlighted = highlightedBssid == null ||
                        plotted.network.bssid.equals(highlightedBssid, ignoreCase = true)
                    drawNetworkCurve(
                        network = plotted.network,
                        color = plotted.color,
                        minChannel = minChannel,
                        channelRange = channelRange,
                        graphLeft = graphLeft,
                        graphTop = graphTop,
                        graphWidth = graphWidthPx,
                        graphHeight = graphHeightPx,
                        graphBottom = graphBottom,
                        emphasized = isHighlighted
                    )
                }
            }

            drawNetworkLabels(
                plottedNetworks = plottedNetworks,
                connectedWifi = connectedWifi,
                scanResults = scanResults,
                highlightedBssid = highlightedBssid,
                minChannel = minChannel,
                channelRange = channelRange,
                graphLeft = graphLeft,
                graphTop = graphTop,
                graphWidth = graphWidthPx,
                graphHeight = graphHeightPx,
                graphRight = graphRight,
                canvasWidth = width,
                labelPaint = labelPaint,
                labelGapPx = labelGapPx
            )
        }
    }
}

private fun DrawScope.drawGridAndLabels(
    band: WifiBand,
    minChannel: Int,
    maxChannel: Int,
    graphLeft: Float,
    graphTop: Float,
    graphWidth: Float,
    graphHeight: Float,
    axisPaint: android.graphics.Paint
) {
    val channelRange = (maxChannel - minChannel).coerceAtLeast(1)
    val graphBottom = graphTop + graphHeight

    axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
    for (rssi in -100..-20 step 20) {
        val y = rssiToY(rssi.toFloat(), graphTop, graphHeight)

        drawLine(
            color = Color.Gray.copy(alpha = 0.2f),
            start = Offset(graphLeft, y),
            end = Offset(graphLeft + graphWidth, y),
            strokeWidth = 1f
        )

        drawContext.canvas.nativeCanvas.drawText(
            "$rssi",
            graphLeft - 8f,
            y + axisPaint.textSize / 3f,
            axisPaint
        )
    }

    val topY = rssiToY(GRAPH_MAX_RSSI, graphTop, graphHeight)
    drawLine(
        color = Color.Gray.copy(alpha = 0.12f),
        start = Offset(graphLeft, topY),
        end = Offset(graphLeft + graphWidth, topY),
        strokeWidth = 1f
    )

    val channelStep = when (band) {
        WifiBand.BAND_2_4_GHZ -> 1
        WifiBand.BAND_5_GHZ -> 4
        WifiBand.BAND_6_GHZ -> 20
    }

    val validChannels = FrequencyChannelMapper.getValidChannels(band)
    axisPaint.textAlign = android.graphics.Paint.Align.CENTER

    validChannels.filter { (it - minChannel) % channelStep == 0 || it == minChannel || it == maxChannel }
        .forEach { channel ->
            val x = graphLeft + graphWidth * (channel - minChannel).toFloat() / channelRange

            drawLine(
                color = Color.Gray.copy(alpha = 0.1f),
                start = Offset(x, graphTop),
                end = Offset(x, graphBottom),
                strokeWidth = 1f
            )

            drawContext.canvas.nativeCanvas.drawText(
                "$channel",
                x,
                graphBottom + axisPaint.textSize + 6f,
                axisPaint
            )
        }
}

private fun DrawScope.drawNetworkCurve(
    network: WifiNetwork,
    color: Color,
    minChannel: Int,
    channelRange: Int,
    graphLeft: Float,
    graphTop: Float,
    graphWidth: Float,
    graphHeight: Float,
    graphBottom: Float,
    emphasized: Boolean
) {
    val centerX = graphLeft + graphWidth * (network.channel - minChannel).toFloat() / channelRange
    val peakY = rssiToY(network.rssi.toFloat(), graphTop, graphHeight)

    val channelSpan = network.channelSpan
    val spanWidth = (channelSpan.last - channelSpan.first + 1).toFloat()
    val curveWidth = graphWidth * spanWidth / channelRange

    val path = Path()
    val steps = 50
    val amplitude = (graphBottom - peakY).coerceAtLeast(0f)

    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = centerX - curveWidth / 2 + curveWidth * t
        val normalizedX = (t - 0.5f) * 4
        val curveY = kotlin.math.exp(-normalizedX * normalizedX / 2.0).toFloat()
        val y = (graphBottom - curveY * amplitude).coerceIn(graphTop, graphBottom)

        if (i == 0) {
            path.moveTo(x, graphBottom)
            path.lineTo(x, y)
        } else {
            path.lineTo(x, y)
        }
    }

    path.lineTo(centerX + curveWidth / 2, graphBottom)
    path.close()

    val fillAlpha = if (emphasized) 0.30f else 0.08f
    val strokeAlpha = if (emphasized) 1f else 0.25f

    drawPath(
        path = path,
        color = color.copy(alpha = fillAlpha)
    )

    drawPath(
        path = path,
        color = color.copy(alpha = strokeAlpha),
        style = Stroke(width = if (emphasized) 2.5f else 1.5f)
    )
}

private data class LabelPlacement(
    val text: String,
    val x: Float,
    val y: Float,
    val color: Color,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

private fun DrawScope.drawNetworkLabels(
    plottedNetworks: List<PlottedNetwork>,
    connectedWifi: ConnectedWifiInfo?,
    scanResults: List<WifiNetwork>,
    highlightedBssid: String?,
    minChannel: Int,
    channelRange: Int,
    graphLeft: Float,
    graphTop: Float,
    graphWidth: Float,
    graphHeight: Float,
    graphRight: Float,
    canvasWidth: Float,
    labelPaint: android.graphics.Paint,
    labelGapPx: Float
) {
    val graphBottom = graphTop + graphHeight
    val ordered = plottedNetworks.sortedWith(
        compareByDescending<PlottedNetwork> {
            highlightedBssid != null && it.network.bssid.equals(highlightedBssid, ignoreCase = true)
        }.thenByDescending {
            ChannelRecommendationEngine.isConnectedScan(it.network, connectedWifi, scanResults)
        }.thenByDescending { it.network.rssi }
    )

    val placed = mutableListOf<LabelPlacement>()

    ordered.forEach { plotted ->
        val network = plotted.network
        val isDimmed = highlightedBssid != null &&
            !network.bssid.equals(highlightedBssid, ignoreCase = true)
        if (isDimmed) return@forEach

        val displaySsid = if (network.displaySsid.length > 12) {
            network.displaySsid.take(12) + "…"
        } else {
            network.displaySsid
        }

        val textWidth = labelPaint.measureText(displaySsid)
        val textHeight = labelPaint.textSize
        val centerX = graphLeft + graphWidth * (network.channel - minChannel).toFloat() / channelRange
        val peakY = rssiToY(network.rssi.toFloat(), graphTop, graphHeight)

        val candidateYs = listOf(
            peakY - labelGapPx,
            peakY + textHeight + labelGapPx,
            peakY - textHeight - labelGapPx
        )

        val placement = candidateYs.firstNotNullOfOrNull { rawY ->
            val baseline = rawY.coerceIn(textHeight + 2f, graphBottom - 4f)
            val halfWidth = textWidth / 2f
            val x = centerX.coerceIn(halfWidth + 4f, canvasWidth - halfWidth - 4f)
            val left = x - halfWidth
            val right = x + halfWidth
            val top = baseline - textHeight
            val bottom = baseline + 2f

            if (left < 2f || right > canvasWidth - 2f) return@firstNotNullOfOrNull null
            if (top < 2f) return@firstNotNullOfOrNull null

            val overlaps = placed.any { existing ->
                left < existing.right + 4f &&
                    right > existing.left - 4f &&
                    top < existing.bottom + 2f &&
                    bottom > existing.top - 2f
            }
            if (overlaps) {
                null
            } else {
                LabelPlacement(displaySsid, x, baseline, plotted.color, left, top, right, bottom)
            }
        }

        if (placement != null) {
            placed.add(placement)
        }
    }

    placed.forEach { label ->
        labelPaint.color = android.graphics.Color.argb(
            255,
            (label.color.red * 255).toInt(),
            (label.color.green * 255).toInt(),
            (label.color.blue * 255).toInt()
        )
        drawContext.canvas.nativeCanvas.drawText(
            label.text,
            label.x,
            label.y,
            labelPaint
        )
    }
}

private fun rssiToY(rssi: Float, graphTop: Float, graphHeight: Float): Float {
    val clamped = rssi.coerceIn(GRAPH_MIN_RSSI, GRAPH_MAX_RSSI)
    val normalized = (clamped - GRAPH_MIN_RSSI) / GRAPH_RSSI_RANGE
    return graphTop + graphHeight * (1f - normalized)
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
            containerColor = if (recommendation.isCurrent) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = scoreColor.copy(alpha = 0.2f)
            ) {
                Text(
                    text = stringResource(R.string.channel, recommendation.channel),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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

                    if (recommendation.isCurrent) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = stringResource(R.string.current_channel_badge),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (recommendation.isDfs) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.dfs_short),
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
                                text = stringResource(R.string.psc_short),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = recommendation.explanation.localizedText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
