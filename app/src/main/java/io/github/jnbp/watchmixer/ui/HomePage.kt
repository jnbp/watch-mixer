package io.github.jnbp.watchmixer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields

/** The first page: the own watch comes first, and the ready-made looks below are only another way to begin. */
@Composable
fun HomePage(model: AppModel, onNew: () -> Unit) {
    var mood by rememberSaveable { mutableStateOf(Mood.START) }
    BoxWithConstraints {
        val columns = ((maxWidth - 28.dp + 10.dp) / 160.dp).toInt().coerceAtLeast(1)
        val hero = (maxHeight * 0.74f).coerceIn(420.dp, 700.dp)
        val grid = rememberLazyGridState()
        ToTop(model) { grid.animateScrollToItem(0) }
        LazyVerticalGrid(
            GridCells.Fixed(columns), Modifier.fillMaxSize(), grid, contentPadding = pagePadding(14),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.height(hero).padding(horizontal = 10.dp)) {
                    Text(stringResource(R.string.create_title), Modifier.fillMaxWidth(0.8f).padding(top = 8.dp), style = MaterialTheme.typography.displayMedium)
                    HeroSpace(Page.DISCOVER, Modifier.weight(1f).fillMaxWidth(), { Pose(pitch = -0.28f, yaw = 0.16f) })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onNew, Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(32.dp)) {
                            Text(stringResource(R.string.create_start), style = MaterialTheme.typography.titleLarge)
                        }
                        DiceButton(stringResource(R.string.random), onClick = model::openRandom)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 22.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Text(stringResource(R.string.templates_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    BlackSwitch(model.black) { model.black = it }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // The row runs to both edges of the screen.
                LazyRow(Modifier.beyond(14.dp), contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Mood.entries) { Pill(stringResource(it.title), it == mood) { mood = it } }
                }
            }
            val templates = mood.templates
            itemsIndexed(
                templates, key = { _, template -> template.id },
                // The first is wide, and so is a last one that would stand alone.
                span = { index, _ -> GridItemSpan(if (index == 0 || (columns == 2 && index == templates.lastIndex && index % 2 == 1)) maxLineSpan else 1) },
            ) { index, template ->
                val wide = index == 0 || (columns == 2 && index == templates.lastIndex && index % 2 == 1)
                LookTile(stringResource(templateName(template.id)), model.beginning(template.design), Fields(), if (wide) 1.7f else 0.95f, Modifier.animateItem()) { model.open(template) }
            }
        }
    }
}

/** A small dial that is coloured on one half and black on the other. It turns to the side that counts. */
@Composable
private fun BlackSwitch(black: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val name = stringResource(R.string.black_dial)
    val turn by animateFloatAsState(if (black) 180f else 0f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "side")
    Row(
        Modifier.clip(CircleShape).background(if (black) colors.primary else colors.surfaceVariant).toggleable(black, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = name }.height(48.dp).padding(start = 12.dp, end = 16.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        val ink = if (black) colors.onPrimary else colors.onSurface
        Canvas(Modifier.size(24.dp).graphicsLayer { rotationZ = turn }) {
            drawArc(colors.tertiary, 90f, 180f, true)
            drawArc(Color.Black, -90f, 180f, true)
            drawCircle(ink, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
        }
        Text(stringResource(R.string.black), color = ink, style = MaterialTheme.typography.titleSmall)
    }
}

/** Lets something reach over the padding of the page by [extra] on both sides. */
private fun Modifier.beyond(extra: Dp) = layout { measurable, constraints ->
    val more = extra.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * more, maxWidth = constraints.maxWidth + 2 * more))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-more, 0) }
}

/** Runs [scroll] when the user taps on the page that is already open. */
@Composable
fun ToTop(model: AppModel, scroll: suspend () -> Unit) {
    val shown = LocalPageShown.current
    val before = remember { model.toTop }
    LaunchedEffect(model.toTop) { if (shown && model.toTop != before) scroll() }
}

/** Mixes at random. The die rolls with every tap. */
@Composable
fun DiceButton(name: String, onClick: () -> Unit) {
    var rolls by remember { mutableStateOf(0) }
    val angle by animateFloatAsState(rolls * 180f, spring(dampingRatio = 0.5f, stiffness = 180f), label = "die")
    FilledTonalIconButton(onClick = { rolls++; onClick() }, modifier = Modifier.size(64.dp), shape = RoundedCornerShape(24.dp)) {
        Icon(painterResource(R.drawable.ic_dice), name, Modifier.size(28.dp).graphicsLayer { rotationZ = angle })
    }
}

/** A watch on a card in the colours of its look. Under a finger the card gives way. */
@Composable
fun LookTile(title: String?, design: Design, fields: Fields, ratio: Float, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val phone = LocalPhonePalette.current
    val time = sampleTime()
    val colors = remember(design, phone) { design.lookColors(phone, time.hour) }
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "press")
    val corner by animateDpAsState(if (pressed) 52.dp else 34.dp, label = "corner")
    Surface(
        onClick, modifier.graphicsLayer { scaleX = scale; scaleY = scale }, shape = RoundedCornerShape(corner),
        color = colors.card, contentColor = colors.ink, interactionSource = touches,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio)) {
            val wide = ratio > 1.2f
            // The strap runs out where the name stands.
            val fade = if (title == null) Modifier else Modifier.drawWithContent {
                drawContent()
                drawRect(
                    if (wide) Brush.horizontalGradient(0.3f to colors.card, 0.42f to colors.card.copy(alpha = 0f))
                    else Brush.verticalGradient(0.68f to colors.card.copy(alpha = 0f), 0.88f to colors.card),
                )
            }
            Box(fade.fillMaxSize()) {
                if (wide) {
                    StillWatch(design, Modifier.align(Alignment.CenterEnd).fillMaxHeight().aspectRatio(1.05f), fields, fill = 0.38f)
                } else {
                    StillWatch(design, Modifier.fillMaxSize().offset(y = if (title == null) 0.dp else (-10).dp), fields, fill = 0.335f)
                }
            }
            title?.let {
                Text(
                    it, Modifier.align(Alignment.BottomStart).padding(horizontal = if (wide) 24.dp else 20.dp, vertical = if (wide) 20.dp else 15.dp),
                    style = if (wide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (selected) colors.primary else colors.surfaceVariant, label = "back")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, label = "ink")
    val corner by animateDpAsState(if (selected) 16.dp else 24.dp, spring(dampingRatio = 0.6f, stiffness = 400f), label = "corner")
    Box(
        Modifier.clip(RoundedCornerShape(corner)).background(back)
            .selectable(selected, role = Role.Tab, onClick = onClick).height(48.dp).padding(horizontal = 20.dp),
        Alignment.Center,
    ) { Text(text, color = ink, style = MaterialTheme.typography.titleSmall) }
}
