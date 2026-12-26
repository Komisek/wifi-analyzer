package cz.wifianalyzer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Technical dark-friendly color scheme
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4FC3F7),          // Light Blue
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF004D61),
    onPrimaryContainer = Color(0xFFB8EAFF),
    secondary = Color(0xFF80CBC4),         // Teal
    onSecondary = Color(0xFF003733),
    secondaryContainer = Color(0xFF00504A),
    onSecondaryContainer = Color(0xFFA0F0E8),
    tertiary = Color(0xFFFFB74D),          // Orange/Amber for warnings
    onTertiary = Color(0xFF462B00),
    tertiaryContainer = Color(0xFF643F00),
    onTertiaryContainer = Color(0xFFFFDDB3),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0D1B2A),        // Deep dark blue
    onBackground = Color(0xFFE0E6ED),
    surface = Color(0xFF1B2838),           // Slightly lighter surface
    onSurface = Color(0xFFE0E6ED),
    surfaceVariant = Color(0xFF263545),
    onSurfaceVariant = Color(0xFFBFC8D6),
    outline = Color(0xFF8A939F),
    outlineVariant = Color(0xFF3F4A5A)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006685),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDE9FF),
    onPrimaryContainer = Color(0xFF001F2A),
    secondary = Color(0xFF006A62),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF73F8E8),
    onSecondaryContainer = Color(0xFF00201D),
    tertiary = Color(0xFF825500),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB3),
    onTertiaryContainer = Color(0xFF291800),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6FEFF),
    onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF6FEFF),
    onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFDCE4EB),
    onSurfaceVariant = Color(0xFF40484E),
    outline = Color(0xFF70787E),
    outlineVariant = Color(0xFFC0C8CF)
)

// Signal quality colors
object SignalColors {
    val excellent = Color(0xFF4CAF50)   // Green
    val good = Color(0xFF8BC34A)        // Light Green
    val fair = Color(0xFFFFC107)        // Amber
    val weak = Color(0xFFFF9800)        // Orange
    val veryWeak = Color(0xFFF44336)    // Red
    
    fun forRssi(rssi: Int): Color = when {
        rssi >= -50 -> excellent
        rssi >= -60 -> good
        rssi >= -70 -> fair
        rssi >= -80 -> weak
        else -> veryWeak
    }
}

// Band colors for channel graph
object BandColors {
    val band2_4GHz = Color(0xFF42A5F5)  // Blue
    val band5GHz = Color(0xFFAB47BC)    // Purple
    val band6GHz = Color(0xFF26A69A)    // Teal
}

// Network graph colors (for distinguishing multiple networks)
val NetworkGraphColors = listOf(
    Color(0xFF4FC3F7),  // Light Blue
    Color(0xFFFF7043),  // Deep Orange
    Color(0xFF66BB6A),  // Green
    Color(0xFFFFCA28),  // Amber
    Color(0xFFEC407A),  // Pink
    Color(0xFF7E57C2),  // Deep Purple
    Color(0xFF26A69A),  // Teal
    Color(0xFFFFEE58),  // Yellow
    Color(0xFF8D6E63),  // Brown
    Color(0xFF78909C),  // Blue Grey
    Color(0xFFD4E157),  // Lime
    Color(0xFF29B6F6),  // Light Blue
)

@Composable
fun WiFiAnalyzerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
