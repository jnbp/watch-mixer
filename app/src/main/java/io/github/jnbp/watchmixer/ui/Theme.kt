package io.github.jnbp.watchmixer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.Colors
import io.github.jnbp.watchmixer.face.Design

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

private val shapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val outfit = FontFamily(Font(R.font.wm_outfit, FontWeight.Medium))

private val typography = Typography().run {
    fun TextStyle.own() = copy(fontFamily = outfit, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
    copy(
        displayLarge = displayLarge.own(), displayMedium = displayMedium.own().copy(letterSpacing = (-1.4).sp, lineHeight = 46.sp), displaySmall = displaySmall.own(),
        headlineLarge = headlineLarge.own(), headlineMedium = headlineMedium.own().copy(letterSpacing = (-0.5).sp), headlineSmall = headlineSmall.own(),
        titleLarge = titleLarge.own(), titleMedium = titleMedium.own(), titleSmall = titleSmall.own(),
        bodyLarge = bodyLarge.own(), bodyMedium = bodyMedium.own(), bodySmall = bodySmall.own(),
        labelLarge = labelLarge.own(), labelMedium = labelMedium.own(), labelSmall = labelSmall.own(),
    )
}

/** The colours of a look, which the whole app takes over while it is on stage. */
data class LookColors(val dial: Color, val ink: Color, val accent: Color, val dark: Boolean) {
    /** The room around the watch. The dial has to stand out from it. */
    val back: Color get() = if (dark) lerp(dial, Color.Black, 0.45f) else lerp(lerp(dial, ink, 0.1f), accent, 0.07f)
    val glow: Color get() = if (dark) lerp(dial, ink, 0.15f) else lerp(dial, Color.White, 0.55f)

    /** A calm colour for a card that shows this look. */
    val card: Color get() = if (dark) lerp(dial, ink, 0.17f) else lerp(lerp(dial, accent, 0.26f), ink, 0.07f)
}

fun Design.lookColors(phone: PhonePalette, hour: Int): LookColors {
    val dark = isDark(hour)
    // A black dial does not turn the whole app black. It keeps the colours the look has otherwise.
    val palette = copy(black = false).colorsWith(phone).let { if (dark) it.dark else it.light }
    fun color(text: String) = Color(text.toColorInt())
    // Own colours can lie close together. The app stays readable all the same.
    val ink = if (Colors.contrast(palette.dial, palette.ink) < 4.5f) Colors.readable(palette.dial) else palette.ink
    // Digits may glow in a strong colour, whole pages of text may not.
    val calm = color(ink).let { if (dark && maxOf(it.red, it.green, it.blue) - minOf(it.red, it.green, it.blue) > 0.4f) lerp(it, Color.White, 0.6f) else it }
    // Out of pure black nothing would stand out.
    val dial = color(palette.dial).let { if (dark && it.luminance() < 0.008f) lerp(it, calm, 0.05f) else it }
    return LookColors(dial, calm, color(palette.accent), dark)
}

val LocalLookColors = staticCompositionLocalOf<LookColors> { error("No look") }

/** The theme made from a look. A new look flows in slowly. */
@Composable
fun LookTheme(look: LookColors, flowing: Boolean = true, content: @Composable () -> Unit) {
    val flow = if (flowing) tween<Color>(800) else snap()
    val dial by animateColorAsState(look.dial, flow, label = "dial")
    val ink by animateColorAsState(look.ink, flow, label = "ink")
    val accent by animateColorAsState(look.accent, flow, label = "accent")
    val now = LookColors(dial, ink, accent, look.dark)
    val back by animateColorAsState(look.back, flow, label = "back")
    val scheme = remember(now, back) {
        fun on(part: Float) = lerp(back, ink, part)
        // Buttons and bars lie on a glow, so in the dark they have to be brighter than that.
        val raised = if (now.dark) 0.09f else 0f
        fun light(part: Float) = lerp(back, if (now.dark) lerp(dial, ink, 0.12f) else dial, part)
        (if (look.dark) dark else light).copy(
            primary = ink, onPrimary = dial, primaryContainer = light(1f), onPrimaryContainer = ink,
            secondary = ink, onSecondary = dial, secondaryContainer = on(0.12f + raised), onSecondaryContainer = ink,
            tertiary = accent,
            background = back, onBackground = ink, surface = light(0.7f), onSurface = ink,
            surfaceVariant = on(0.1f + raised), onSurfaceVariant = lerp(ink, back, 0.2f),
            surfaceContainerLow = light(0.4f), surfaceContainer = light(0.6f), surfaceContainerHigh = if (now.dark) on(0.15f) else light(0.8f), surfaceContainerHighest = if (now.dark) on(0.24f) else light(1f),
            outline = on(0.6f), outlineVariant = on(0.28f),
        )
    }
    CompositionLocalProvider(LocalLookColors provides now, LocalContentColor provides ink) {
        MaterialTheme(colorScheme = scheme, shapes = shapes, typography = typography, content = content)
    }
}

@Composable
fun WatchMixerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (darkTheme) dark else light, shapes = shapes, typography = typography, content = content)
