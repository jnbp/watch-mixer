package io.github.jnbp.watchmixer.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import io.github.jnbp.watchmixer.face.ColorSet
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Palette
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.SceneBuilder
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay

val LocalFacePainter = staticCompositionLocalOf<FacePainter> { error("No painter") }

/** The Material You colours of this phone: a full set, and accents that go with any dial. */
data class PhonePalette(val full: ColorSet, val lightAccent: String, val darkAccent: String)

/** Another number with every own font that is loaded. */
val LocalOwnFont = compositionLocalOf { 0 }

val LocalPhonePalette = staticCompositionLocalOf<PhonePalette> { error("No phone colours") }

fun phonePalette(context: Context): PhonePalette {
    fun hex(color: Color) = "#%06x".format(color.toArgb() and 0xffffff)
    val light = dynamicLightColorScheme(context)
    val dark = dynamicDarkColorScheme(context)
    return PhonePalette(
        ColorSet(
            "phone",
            Palette(hex(light.primaryContainer), hex(light.onPrimaryContainer), hex(light.tertiary)),
            Palette(hex(dark.primaryContainer), hex(dark.onPrimaryContainer), hex(dark.tertiary)),
        ),
        lightAccent = hex(light.primary),
        darkAccent = hex(dark.primary),
    )
}

/** The colours a design is drawn with. */
fun Design.colorsWith(phone: PhonePalette): ColorSet = when (phoneColors) {
    PhoneColors.OFF -> colors
    PhoneColors.ACCENTS -> ColorSet("accents", colors.light.copy(accent = phone.lightAccent), colors.dark.copy(accent = phone.darkAccent))
    PhoneColors.ALL -> phone.full
}

fun Design.isDark(hour: Int): Boolean = mode == Mode.DARK || (mode == Mode.DAY_NIGHT && (hour >= 20 || hour < 7))

fun Design.scene(phone: PhonePalette, fields: Fields, hour: Int): Scene {
    val colors = colorsWith(phone)
    return SceneBuilder(this, if (isDark(hour)) colors.dark else colors.light, fields, colors.dark.accent).build()
}

@Composable
fun FaceView(
    design: Design,
    modifier: Modifier = Modifier,
    fields: Fields = Fields(),
    time: FaceTime = sampleTime(),
    ambient: Boolean = false,
) {
    val painter = LocalFacePainter.current
    val phone = LocalPhonePalette.current
    val scene = remember(design, fields, phone, time.hour) { design.scene(phone, fields, time.hour) }
    val font = LocalOwnFont.current
    Canvas(modifier.aspectRatio(1f)) {
        // Another own font has to be drawn anew.
        font
        drawIntoCanvas { painter.draw(it.nativeCanvas, size.minDimension, scene, time, fields, ambient) }
    }
}

/** Eight past ten, when the hands frame the dial, on today's date. */
@Composable
fun sampleTime(): FaceTime {
    val context = LocalContext.current
    return remember { sampleTime(context) }
}

fun sampleTime(context: Context): FaceTime = now(context).copy(hour = 10, minute = 8, second = 37f)

/** The running time. Only redraws for every frame if the seconds glide. */
@Composable
fun runningTime(glide: Boolean): State<FaceTime> {
    val context = LocalContext.current
    return produceState(now(context), glide) {
        while (true) {
            // Android pauses the frames while the app is not on screen.
            withFrameMillis { }
            if (!glide) delay(1000 - System.currentTimeMillis() % 1000)
            value = now(context)
        }
    }
}

private fun now(context: Context): FaceTime {
    val calendar = Calendar.getInstance()
    return FaceTime(
        hour = calendar.get(Calendar.HOUR_OF_DAY),
        minute = calendar.get(Calendar.MINUTE),
        second = calendar.get(Calendar.SECOND) + calendar.get(Calendar.MILLISECOND) / 1000f,
        day = calendar.get(Calendar.DAY_OF_MONTH),
        weekday = calendar.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()).orEmpty(),
        hours24 = DateFormat.is24HourFormat(context),
    )
}
