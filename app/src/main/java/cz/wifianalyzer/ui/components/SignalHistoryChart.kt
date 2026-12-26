package cz.wifianalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.domain.ConnectedNetworkIdentity
import cz.wifianalyzer.domain.NetworkSignalHistory
import cz.wifianalyzer.ui.theme.NetworkGraphColors

@Composable
fun SignalHistoryChart(
    histories: List<NetworkSignalHistory>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    showRoamingMarkers: Boolean = false,
    roamingMarkerColor: Color = Color(0xFFFFB74D)
) {
    val density = LocalDensity.current
    val textPaint = remember {
        android.graphics.Paint().apply {
            textSize = with(density) { 10.dp.toPx() }
            color = android.graphics.Color.GRAY
            textAlign = android.graphics.Paint.Align.RIGHT
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val width = size.width
        val canvasHeight = size.height
        val paddingLeft = 36f
        val paddingBottom = 8f
        val graphWidth = width - paddingLeft
        val graphHeight = canvasHeight - paddingBottom

        val allMeasurements = histories.flatMap { it.measurements }
        if (allMeasurements.isEmpty()) return@Canvas

        val minTime = allMeasurements.minOf { it.timestamp }
        val maxTime = allMeasurements.maxOf { it.timestamp }
        val timeRange = (maxTime - minTime).coerceAtLeast(1000L)

        for (rssi in -100..-20 step 20) {
            val y = graphHeight * (1 - (rssi + 100f) / 80f)

            drawLine(
                color = Color.Gray.copy(alpha = 0.2f),
                start = Offset(paddingLeft, y),
                end = Offset(width, y),
                strokeWidth = 1f
            )

            drawContext.canvas.nativeCanvas.drawText(
                "$rssi",
                paddingLeft - 6f,
                y + 4f,
                textPaint
            )
        }

        histories.forEachIndexed { index, history ->
            val color = NetworkGraphColors[index % NetworkGraphColors.size]
            if (history.measurements.isEmpty()) return@forEachIndexed

            if (showRoamingMarkers) {
                ConnectedNetworkIdentity.roamingMarkerIndices(history.measurements).forEach { markerIndex ->
                    val measurement = history.measurements[markerIndex]
                    val x = paddingLeft + graphWidth * (measurement.timestamp - minTime).toFloat() / timeRange
                    drawLine(
                        color = roamingMarkerColor.copy(alpha = 0.85f),
                        start = Offset(x, 0f),
                        end = Offset(x, graphHeight),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                }
            }

            if (history.measurements.size == 1) {
                val only = history.measurements.first()
                val x = paddingLeft + graphWidth * (only.timestamp - minTime).toFloat() / timeRange
                val y = graphHeight * (1 - (only.rssi + 100f) / 80f)
                drawCircle(color = color, radius = 6f, center = Offset(x, y))
                return@forEachIndexed
            }

            val path = Path()
            history.measurements.forEachIndexed { pointIndex, measurement ->
                val x = paddingLeft + graphWidth * (measurement.timestamp - minTime).toFloat() / timeRange
                val y = graphHeight * (1 - (measurement.rssi + 100f) / 80f)
                if (pointIndex == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }

            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 3f)
            )

            history.measurements.lastOrNull()?.let { last ->
                val x = paddingLeft + graphWidth * (last.timestamp - minTime).toFloat() / timeRange
                val y = graphHeight * (1 - (last.rssi + 100f) / 80f)
                drawCircle(color = color, radius = 6f, center = Offset(x, y))
            }
        }
    }
}
