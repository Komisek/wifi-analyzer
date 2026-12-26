package cz.wifianalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.wifianalyzer.ui.theme.SignalColors

/**
 * Signal strength indicator with animated bars
 */
@Composable
fun SignalIndicator(
    rssi: Int,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    barCount: Int = 4
) {
    val signalColor = SignalColors.forRssi(rssi)
    val activeBarCount = when {
        rssi >= -50 -> 4
        rssi >= -60 -> 3
        rssi >= -70 -> 2
        rssi >= -80 -> 1
        else -> 0
    }
    
    Canvas(modifier = modifier.size(size)) {
        val barWidth = this.size.width / (barCount * 2 - 1)
        val maxHeight = this.size.height
        
        for (i in 0 until barCount) {
            val barHeight = maxHeight * (i + 1) / barCount
            val x = i * barWidth * 2
            val y = maxHeight - barHeight
            
            val color = if (i < activeBarCount) signalColor else Color.Gray.copy(alpha = 0.3f)
            
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 4)
            )
        }
    }
}

/**
 * Circular signal meter (like a gauge)
 */
@Composable
fun SignalMeter(
    rssi: Int,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val signalColor = SignalColors.forRssi(rssi)
    // Normalize RSSI (-100 to -20) to angle (0 to 180 degrees)
    val normalizedRssi = ((rssi + 100).coerceIn(0, 80).toFloat() / 80f)
    val sweepAngle = normalizedRssi * 180f
    
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = size.toPx() / 8
        val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
        val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
        
        // Background arc
        drawArc(
            color = Color.Gray.copy(alpha = 0.3f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        
        // Active arc
        drawArc(
            color = signalColor,
            startAngle = 180f,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}
