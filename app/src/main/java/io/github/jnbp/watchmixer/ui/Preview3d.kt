package io.github.jnbp.watchmixer.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Draft
import io.github.jnbp.watchmixer.R

private enum class Solid(@param:StringRes val title: Int, @param:StringRes val text: Int) {
    TURN(R.string.solid_turn, R.string.solid_turn_text),
    OPEN(R.string.solid_open, R.string.solid_open_text),
    WRIST(R.string.solid_wrist, R.string.solid_wrist_text),
}

/** The draft as a watch in space, to turn, to take apart and as it looks on the wrist. */
@Composable
fun Preview3d(model: AppModel, draft: Draft, onClose: () -> Unit) {
    GestureBack(onBack = onClose)
    var mode by rememberSaveable { mutableStateOf(Solid.TURN) }
    var turn by remember { mutableStateOf(Offset.Zero) }
    val time by runningTime(draft.design.glide)
    val fields = model.library.fields
    val labels = partLabels()
    val watches = remember(draft.design, fields, labels) { listOf(StageWatch(draft.design, fields, labels)) }
    val name = stringResource(R.string.preview)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing).clipToBounds(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The strap of a turned watch reaches beyond the stage, below these bars.
        val back = MaterialTheme.colorScheme.background
        Row(Modifier.zIndex(1f).fillMaxWidth().background(back).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            Text(draft.name ?: stringResource(templateName(draft.template)), style = MaterialTheme.typography.titleMedium)
        }
        Stage(
            watches,
            Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = name }
                .turnable(mode) { turn = Offset(turn.x + it.x, (turn.y + it.y).coerceIn(-0.35f, 0.35f)) },
            time,
            speed = if (turn != Offset.Zero) 14f else 5f,
        ) { _, _ ->
            val yaw = turn.x * 4
            val pitch = turn.y * 3
            val deep = draft.design.depth
            when (mode) {
                Solid.TURN -> Pose(pitch = -0.15f + pitch, yaw = 0.28f + yaw).deep(deep)
                Solid.OPEN -> Pose(x = -0.42f, y = -0.25f, pitch = -0.58f + pitch, yaw = 0.6f + yaw, scale = 0.72f, explode = 0.8f)
                Solid.WRIST -> Pose(y = 0.1f, pitch = -0.85f + pitch, yaw = 0.32f + yaw, scale = 1.05f).deep(deep)
            }
        }
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to back.copy(alpha = 0f), 0.2f to back)).padding(start = 16.dp, end = 16.dp, top = 44.dp, bottom = 16.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterHorizontally,
        ) {
            Text(stringResource(mode.text), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (mode == Solid.OPEN) {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    for (part in parts.filter { it.id in listOf("numerals", "hands", "surface") }) {
                        FilledTonalButton(onClick = { model.part = part.id; onClose() }) { Text(stringResource(part.title)) }
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Solid.entries.forEach { Pill(stringResource(it.title), it == mode) { mode = it; turn = Offset.Zero } }
            }
        }
    }
}

/** The names of the layers of an opened watch. */
@Composable
fun partLabels(): List<StageLabel> {
    val hands = stringResource(R.string.part_hands)
    val numerals = stringResource(R.string.part_numerals)
    val surface = stringResource(R.string.part_surface)
    return remember(hands, numerals, surface) {
        listOf(
            StageLabel(surface, Part3d.GROUND, -0.95f, -0.9f),
            StageLabel(numerals, Part3d.DIAL, 0.3f, -1.12f),
            StageLabel(hands, Part3d.HANDS, -0.75f, 0.75f),
        )
    }
}
