package io.github.jnbp.watchmixer.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Colors
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Palette
import io.github.jnbp.watchmixer.face.PhoneColors

/** What a colour of one's own is for. */
private enum class Use(@param:StringRes val title: Int) { DIAL(R.string.own_dial), INK(R.string.own_ink), HANDS(R.string.own_hands), ACCENT(R.string.own_accent) }

private fun Palette.of(use: Use): String = when (use) {
    Use.DIAL -> dial
    Use.INK -> ink
    Use.HANDS -> hands ?: ink
    Use.ACCENT -> accent
}

private fun Palette.with(use: Use, color: String): Palette = when (use) {
    Use.DIAL -> copy(dial = color)
    // The hands keep their colour when the numerals get another one, once it was chosen.
    Use.INK -> copy(ink = color)
    Use.HANDS -> copy(hands = color)
    Use.ACCENT -> copy(accent = color)
}

/** The colours this design has right now, as the start for own ones. */
fun Design.asOwnColors(phone: PhonePalette, hour: Int): Design {
    val dark = isDark(hour)
    val colors = colorsWith(phone)
    return copy(colors = ColorSets.own(if (dark) colors.dark else colors.light, dark), phoneColors = PhoneColors.OFF)
}

/** Every colour of the watch by itself, or all of them out of a photo. */
@Composable
fun OwnColors(model: AppModel, design: Design, onPhoto: () -> Unit) {
    val dark = design.isDark(sampleTime().hour)
    val palette = (if (dark) design.colors.dark else design.colors.light).let { if (design.black) it.copy(dial = "#000000") else it }
    var use by rememberSaveable { mutableStateOf(Use.DIAL) }
    // Grey and black have no hue of their own, so the sliders remember theirs while a finger is at work.
    val color = palette.of(use)
    var kept by remember { mutableStateOf("" to FloatArray(3)) }
    val sliders = if (kept.first == color) kept.second else Colors.toHsv(color)

    fun change(at: Int, value: Float) {
        val next = sliders.copyOf().also { it[at] = value }
        val mixed = Colors.fromHsv(next[0], next[1], next[2])
        kept = mixed to next
        // Another colour for the dial ends the black one.
        model.adjust(design.copy(colors = ColorSets.own(palette.with(use, mixed), dark), black = design.black && use != Use.DIAL))
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            for (one in Use.entries) {
                val chosen = one == use
                Row(
                    Modifier.clip(CircleShape).background(if (chosen) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceVariant)
                        .selectable(chosen, role = Role.Tab) { use = one }.heightIn(min = 48.dp).padding(start = 10.dp, end = 14.dp),
                    Arrangement.spacedBy(8.dp),
                    Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(24.dp).background(palette.of(one).color(), CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    Text(stringResource(one.title), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        val (hue, saturation, brightness) = sliders
        ColorSlider(stringResource(R.string.own_hue), hue / 360, List(13) { Colors.fromHsv(it * 30f % 360, 0.75f, 0.9f).color() }, model) { change(0, (it * 360).coerceAtMost(359.9f)) }
        ColorSlider(stringResource(R.string.own_saturation), saturation, listOf(0f, 1f).map { Colors.fromHsv(hue, it, brightness.coerceAtLeast(0.35f)).color() }, model) { change(1, it) }
        ColorSlider(stringResource(R.string.own_brightness), brightness, listOf(0f, 1f).map { Colors.fromHsv(hue, saturation, it).color() }, model) { change(2, it) }
        if (Colors.contrast(palette.dial, palette.ink) < 3f || Colors.contrast(palette.dial, palette.of(Use.HANDS)) < 3f) {
            Text(stringResource(R.string.own_contrast), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        val kept = design.colors in model.library.colors
        val hour = sampleTime().hour
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (model.mixingTrial) Button({ model.keepForAll(hour) }) { Text(stringResource(R.string.own_for_all)) }
            // Kept colours stand in the row above, for every look.
            else FilledTonalButton(onClick = { if (kept) model.forgetColors(design.colors) else model.keepColors() }) {
                Icon(painterResource(if (kept) R.drawable.ic_check else R.drawable.ic_plus), null, Modifier.size(20.dp))
                Text(stringResource(if (kept) R.string.own_forget else R.string.own_keep), Modifier.padding(start = 8.dp))
            }
            FilledTonalButton(onPhoto) {
                Icon(painterResource(R.drawable.ic_photo), null, Modifier.size(20.dp))
                Text(stringResource(R.string.own_from_photo), Modifier.padding(start = 8.dp))
            }
        }
    }
}

private fun String.color() = Color(toColorInt())

/** A slider on a track that shows what it does. */
@Composable
private fun ColorSlider(name: String, value: Float, track: List<Color>, model: AppModel, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val ring = MaterialTheme.colorScheme.onBackground
    Box(
        Modifier.fillMaxWidth().height(44.dp).semantics {
            contentDescription = name
            setProgress { goal ->
                change(goal.coerceIn(0f, 1f))
                model.adjusted()
                true
            }
        }.progressSemantics(value.coerceIn(0f, 1f)).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                fun at(x: Float) = ((x - THUMB.toPx()) / (size.width - 2 * THUMB.toPx())).coerceIn(0f, 1f)
                change(at(down.position.x))
                horizontalDrag(down.id) {
                    it.consume()
                    change(at(it.position.x))
                }
                model.adjusted()
            }
        }.drawBehind {
            val thumb = THUMB.toPx()
            val high = 14.dp.toPx()
            drawRoundRect(Brush.horizontalGradient(track, thumb, size.width - thumb), Offset(0f, center.y - high / 2), size.copy(height = high), CornerRadius(high / 2))
            val at = Offset(thumb + value * (size.width - 2 * thumb), center.y)
            drawCircle(ring, thumb, at)
            drawCircle(Color.White, thumb - 2.dp.toPx(), at)
        },
    )
}

private val THUMB = 13.dp
