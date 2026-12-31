package io.github.jnbp.watchmixer.ui

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.SendState
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.FaceSpec
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The layers hang apart for at least this long after the watch has answered. */
private const val SHOW = 1_900L

/** The own looks: one of them large, and below all of them in the order of the watch. */
@Composable
fun LooksPage(model: AppModel, onSettings: () -> Unit, onNew: () -> Unit) {
    val looks = model.library.looks
    val sending = model.sending
    val arrived = model.sendState == SendState.DONE || model.sendState == SendState.INSTALLED
    // The watch comes apart for every transfer, also if that is over at once, and then its layers snap together.
    var open by remember { mutableStateOf(sending) }
    var joy by remember { mutableStateOf(false) }
    LaunchedEffect(sending) {
        if (sending) {
            joy = false
            open = true
        } else if (open) {
            delay(SHOW)
            open = false
            joy = arrived
            delay(420)
            joy = false
        }
    }
    val grid = rememberLazyGridState()
    ToTop(model) { grid.animateScrollToItem(0) }
    val moving = remember(grid) { Reorder(grid) }
    if (moving.held != null) LaunchedEffect(moving) { moving.scrollAtTheEdge() }
    // While one is on its way, the page has its own order.
    val order = moving.order?.mapNotNull { id -> looks.firstOrNull { it.id == id } } ?: looks
    BoxWithConstraints {
        val room = (maxHeight * 0.42f).coerceIn(250.dp, 420.dp)
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.fillMaxSize().reorder(moving, looks.map { it.id }, model::order), grid, contentPadding = pagePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { PageTitle(stringResource(R.string.page_mine), onSettings) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HeroSpace(
                    Page.MINE, Modifier.fillMaxWidth().height(room),
                    { seconds ->
                        // Its layers swing from one side to the other while they hang apart.
                        if (open) apart(0.62f * sin(seconds * 1.5f)).copy(x = -0.14f * sin(seconds * 1.5f), pitch = -0.6f + 0.1f * sin(seconds * 1.1f), explode = 0.86f + 0.1f * sin(seconds * 2.2f))
                        else if (joy) Pose(pitch = -0.04f, scale = 1.09f)
                        else Pose(pitch = -0.18f, yaw = 0.32f * sin(seconds * 0.5f))
                    },
                    alive = true, turnable = false,
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    model.shown?.let { shown ->
                        Row(Modifier.padding(start = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                            AnimatedContent(shown.title(), Modifier.weight(1f), label = "name") {
                                Text(it, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(onClick = { model.open(shown) }) { Text(stringResource(R.string.edit)) }
                            LookMenu(model, shown)
                        }
                    }
                    if (looks.isNotEmpty()) SendBox(model)
                    Text(
                        if (looks.isEmpty()) stringResource(R.string.mine_empty) else stringResource(R.string.mine_count, looks.size, FaceSpec.MAX_LOOKS),
                        Modifier.padding(horizontal = 6.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(order, key = { it.id }) { look ->
                val held = moving.held == look.id
                val lift by animateFloatAsState(if (held) 1.08f else 1f, label = "lift")
                val chosen = look.id == model.shown?.id
                val ring by animateDpAsState(if (chosen) 3.dp else 0.dp, label = "ring")
                Column(
                    if (held) {
                        Modifier.zIndex(1f).graphicsLayer { translationX = moving.offset.x; translationY = moving.offset.y; scaleX = lift; scaleY = lift }
                    } else {
                        Modifier.animateItem()
                    },
                ) {
                    val name = look.title()
                    Box {
                        LookTile(null, look.design, model.library.fields, 1f, Modifier.semantics { contentDescription = name; selected = chosen }) { model.show(look) }
                        if (ring > 0.dp) Box(Modifier.matchParentSize().border(ring, MaterialTheme.colorScheme.primary, RoundedCornerShape(34.dp)))
                        if (look.id == order.first().id) {
                            Text(
                                stringResource(R.string.starts),
                                Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    Text(name, Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!model.isFull) {
                item(key = "new") { NewTile(R.drawable.ic_plus, R.string.create_title, Modifier.animateItem(), onNew) }
                item(key = "scan") {
                    val context = LocalContext.current
                    NewTile(R.drawable.ic_scan, R.string.scan, Modifier.animateItem()) {
                        scanLook(context) { look ->
                            val problem = if (look == null) R.string.scan_nothing else if (!model.openShared(look)) R.string.full_title else null
                            problem?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewTile(@DrawableRes icon: Int, @StringRes title: Int, modifier: Modifier, onClick: () -> Unit) {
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
        ) { Icon(painterResource(icon), stringResource(title), Modifier.size(30.dp)) }
    }
}

@Composable
fun SavedLook.title(): String = name ?: stringResource(templateName(template))

@Composable
private fun LookMenu(model: AppModel, look: SavedLook) {
    var open by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    if (sharing) ShareLook(look) { sharing = false }
    Box {
        IconButton(onClick = { open = true; asked = false }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_for, look.title()))
        }
        DropdownMenu(open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.medium) {
            val copyName = stringResource(R.string.copy_of, look.title())
            DropdownMenuItem(text = { Text(stringResource(R.string.duplicate)) }, enabled = !model.isFull, onClick = { open = false; model.duplicate(look, copyName) })
            DropdownMenuItem(text = { Text(stringResource(R.string.share)) }, onClick = { open = false; sharing = true })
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
