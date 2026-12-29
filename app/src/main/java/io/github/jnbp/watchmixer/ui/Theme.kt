package io.github.jnbp.watchmixer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val light = lightColorScheme(
    primary = Color(0xFF23303D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD0DFEC),
    onPrimaryContainer = Color(0xFF172430),
    secondary = Color(0xFF4A6076),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE4EE),
    onSecondaryContainer = Color(0xFF1D2B38),
    tertiary = Color(0xFF8A5A00),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1A2129),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A2129),
    surfaceVariant = Color(0xFFE9EDF1),
    onSurfaceVariant = Color(0xFF52606D),
    surfaceContainerLow = Color(0xFFF4F6F8),
    surfaceContainer = Color(0xFFEDF0F3),
    surfaceContainerHigh = Color(0xFFE6EAEE),
    surfaceContainerHighest = Color(0xFFDFE4E9),
    outline = Color(0xFF75828F),
    outlineVariant = Color(0xFFCBD3DA),
)

private val dark = darkColorScheme(
    primary = Color(0xFFC6D8E8),
    onPrimary = Color(0xFF172430),
    primaryContainer = Color(0xFF33475A),
    onPrimaryContainer = Color(0xFFDCEAF6),
    secondary = Color(0xFFB4C7D9),
    onSecondary = Color(0xFF1D2B38),
    secondaryContainer = Color(0xFF2C3A48),
    onSecondaryContainer = Color(0xFFD9E5F0),
    tertiary = Color(0xFFF0C272),
    background = Color(0xFF10151A),
    onBackground = Color(0xFFE3E8ED),
    surface = Color(0xFF10151A),
    onSurface = Color(0xFFE3E8ED),
    surfaceVariant = Color(0xFF26303A),
    onSurfaceVariant = Color(0xFFAAB7C3),
    surfaceContainerLow = Color(0xFF161C22),
    surfaceContainer = Color(0xFF1B232A),
    surfaceContainerHigh = Color(0xFF232C35),
    surfaceContainerHighest = Color(0xFF2C3640),
    outline = Color(0xFF83919E),
    outlineVariant = Color(0xFF3B4753),
)

/** The dark stage that shows watches in space, the same in every theme. */
object StageColors {
    val background = Color(0xFF090D14)
    val glow = Color(0xFF22406E)
    val soft = Color(0xFFB4C1D6)
    val button = Color(0xFFD5E2F3)
    val onButton = Color(0xFF0C1E3E)
}

private val shapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun WatchMixerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (darkTheme) dark else light, shapes = shapes, content = content)
