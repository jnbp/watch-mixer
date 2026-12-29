package io.github.jnbp.watchmixer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.SendState
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.FaceSpec
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The own looks: the first one large, because the watch starts with it, and the others as a collection. */
@Composable
fun LooksPage(model: AppModel, onSettings: () -> Unit, onNew: () -> Unit) {
    val looks = model.library.looks
    val sending = model.sending
    val arrived = model.sendState == SendState.DONE || model.sendState == SendState.INSTALLED
    // Once around for joy when a transfer has just ended, not on every visit.
    var joy by remember { mutableStateOf(false) }
    var wasSending by remember { mutableStateOf(sending) }
    LaunchedEffect(sending) {
        joy = false
        if (wasSending && !sending && arrived) {
            joy = true
            delay(1600)
            joy = false
        }
        wasSending = sending
    }
    BoxWithConstraints {
        val room = (maxHeight * 0.42f).coerceIn(250.dp, 420.dp)
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.fillMaxSize(), contentPadding = pagePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { PageTitle(stringResource(R.string.page_mine), onSettings) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HeroSpace(
                    Page.MINE, Modifier.fillMaxWidth().height(room),
                    { seconds ->
                        // On its way to the watch it leans back, and once there it turns away and back for joy.
                        if (sending) Pose(pitch = -0.6f, yaw = 0.4f + 0.3f * sin(seconds * 2), scale = 0.78f)
                        else Pose(pitch = -0.18f, yaw = (if (joy) 0.9f * PI.toFloat() else 0f) + 0.32f * sin(seconds * 0.5f))
                    },
                    alive = true, turnable = false,
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    looks.firstOrNull()?.let { first ->
                        Row(Modifier.padding(start = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                            AnimatedContent(first.title(), Modifier.weight(1f), label = "name") {
                                Text(it, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(onClick = { model.open(first) }) { Text(stringResource(R.string.edit)) }
                            LookMenu(model, first)
                        }
                    }
                    if (looks.isNotEmpty()) SendBox(model)
                    Text(
                        if (looks.isEmpty()) stringResource(R.string.mine_empty) else stringResource(R.string.mine_count, looks.size, FaceSpec.MAX_LOOKS),
                        Modifier.padding(horizontal = 6.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(looks.drop(1), key = { it.id }) { look ->
                Column(Modifier.animateItem()) {
                    val name = look.title()
                    LookTile(null, look.design, model.library.fields, 1f, Modifier.semantics { contentDescription = name }) { model.open(look) }
                    Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LookMenu(model, look)
                    }
                }
            }
            if (!model.isFull) item(key = "new") { NewTile(Modifier.animateItem(), onNew) }
        }
    }
}

@Composable
private fun NewTile(modifier: Modifier, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.outline
    Surface(onClick, modifier.aspectRatio(1f), shape = RoundedCornerShape(34.dp), color = Color.Transparent) {
        Box(
            Modifier.drawBehind {
                val line = 2.dp.toPx()
                drawRoundRect(
                    ink, androidx.compose.ui.geometry.Offset(line, line), androidx.compose.ui.geometry.Size(size.width - 2 * line, size.height - 2 * line), CornerRadius(33.dp.toPx()),
                    Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx()))),
                )
            },
            Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.create_title), Modifier.size(30.dp)) }
    }
}

@Composable
fun SavedLook.title(): String = name ?: stringResource(templateName(template))

@Composable
private fun LookMenu(model: AppModel, look: SavedLook) {
    var open by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true; asked = false }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_for, look.title()))
        }
        DropdownMenu(open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.medium) {
            val copyName = stringResource(R.string.copy_of, look.title())
            DropdownMenuItem(text = { Text(stringResource(R.string.duplicate)) }, enabled = !model.isFull, onClick = { open = false; model.duplicate(look, copyName) })
            DropdownMenuItem(text = { Text(stringResource(R.string.to_front)) }, onClick = { open = false; model.moveToFront(look) })
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(if (asked) R.string.remove_sure else R.string.remove),
                        color = if (asked) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                },
                onClick = { if (asked) { open = false; model.remove(look) } else asked = true },
            )
        }
    }
}
