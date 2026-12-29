package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Draft
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.PhoneColors
import kotlin.math.hypot
import kotlinx.coroutines.delay

/** The live watch above, its parts as reels below. */
@Composable
fun Mixer(model: AppModel, draft: Draft) {
    var full by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var solid by rememberSaveable { mutableStateOf(false) }
    if (solid) return Preview3d(model, draft) { solid = false }
    fun save(then: () -> Unit) = if (model.save()) then() else full = true
    val leave = { if (model.changed) leaving = true else model.close() }
    val keep = { save { model.close(); model.page = Page.MINE } }
    BackHandler(onBack = leave)
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val send = { save { model.close(); model.page = Page.MINE; model.send() } }
        if (maxWidth > maxHeight) {
            Row {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    MixerTop(model, draft, leave, keep)
                    LiveFace(model, draft.design, Modifier.weight(1f).fillMaxWidth().padding(12.dp)) { solid = true }
                }
                Column(Modifier.weight(1.2f)) {
                    Tabs(model)
                    Panel(model, draft.design, Modifier.weight(1f), send)
                }
            }
        } else {
            val face = minOf(340.dp, maxHeight * 0.42f)
            Column {
                MixerTop(model, draft, leave, keep)
                LiveFace(model, draft.design, Modifier.fillMaxWidth().height(face)) { solid = true }
                Tabs(model)
                Panel(model, draft.design, Modifier.weight(1f), send)
            }
        }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            confirmButton = { TextButton(onClick = { leaving = false; keep() }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { leaving = false; model.close() }) { Text(stringResource(R.string.discard)) } },
            title = { Text(stringResource(R.string.leave_title)) },
        )
    }
    if (full) {
        AlertDialog(
            onDismissRequest = { full = false },
            confirmButton = { TextButton(onClick = { full = false }) { Text(stringResource(android.R.string.ok)) } },
            title = { Text(stringResource(R.string.full_title)) },
            text = { Text(stringResource(R.string.full_text)) },
        )
    }
}

@Composable
private fun Tabs(model: AppModel) =
    LazyRow(Modifier.padding(vertical = 10.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Tab.entries) { Pill(stringResource(it.title), it == model.tab) { model.tab = it } }
    }

@Composable
private fun Panel(model: AppModel, design: Design, modifier: Modifier, onSend: () -> Unit) =
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.surface) {
        Column {
            key(model.tab) { Reels(model, design, Modifier.weight(1f)) }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(10.dp)) {
                FilledTonalIconButton(onClick = model::shuffleDraft, modifier = Modifier.size(64.dp, 56.dp), shape = MaterialTheme.shapes.medium) {
                    Icon(painterResource(R.drawable.ic_dice), stringResource(R.string.shuffle))
                }
                Button(onClick = onSend, modifier = Modifier.weight(1f).height(56.dp), shape = MaterialTheme.shapes.medium) {
                    Text(stringResource(R.string.to_watch), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

@Composable
private fun MixerTop(model: AppModel, draft: Draft, onBack: () -> Unit, onSave: () -> Unit) {
    var naming by rememberSaveable { mutableStateOf(false) }
    val title = draft.name ?: stringResource(templateName(draft.template))
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TopButton(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
        TextButton(onClick = { naming = true }, Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TopButton(R.drawable.ic_undo, stringResource(R.string.undo), enabled = model.canUndo, onClick = model::undo)
        TopButton(R.drawable.ic_check, stringResource(R.string.save), onClick = onSave)
    }
    if (naming) {
        var text by rememberSaveable { mutableStateOf(draft.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { naming = false },
            confirmButton = { TextButton(onClick = { model.rename(text); naming = false }) { Text(stringResource(R.string.save)) } },
            title = { Text(stringResource(R.string.rename)) },
            text = { OutlinedTextField(text, onValueChange = { text = it.take(30) }, placeholder = { Text(title) }, singleLine = true) },
        )
    }
}

@Composable
private fun TopButton(@DrawableRes icon: Int, name: String, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) { Icon(painterResource(icon), name) }

/** The dial fills this part of the height, so that the case and the beginning of the strap fit around it. */
private const val DIAL = 0.37f

/** The running watch. A tap on a part opens its reels, dragging turns the watch, and a new part drops into its place. */
@Composable
private fun LiveFace(model: AppModel, design: Design, modifier: Modifier, onSolid: () -> Unit) {
    val time by runningTime(design.glide)
    val fields = model.library.fields
    val name = stringResource(R.string.preview)
    Box(modifier, Alignment.Center) {
        val tappable = Modifier.semantics { contentDescription = name }.pointerInput(Unit) {
            detectTapGestures { point ->
                val distance = hypot(point.x - size.width / 2f, point.y - size.height / 2f) / (minOf(size.width, size.height) * DIAL)
                if (distance < 1.2f) model.tab = if (distance < 0.5f) Tab.HANDS else Tab.DIAL
            }
        }
        // The always-on display is about its lit shapes alone, so it stays flat.
        if (model.tab == Tab.ALWAYS_ON) {
            Box(tappable.fillMaxSize(), Alignment.Center) { FaceView(design, Modifier.fillMaxHeight(DIAL * 2), fields, time, ambient = true) }
        } else {
            LiveWatch(design, fields, time, tappable.fillMaxSize())
        }
        FilledTonalIconButton(onSolid, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp).size(48.dp)) {
            Icon(painterResource(R.drawable.ic_solid), stringResource(R.string.solid))
        }
    }
}

@Composable
private fun LiveWatch(design: Design, fields: Fields, time: FaceTime, modifier: Modifier) {
    // What has changed lifts off, is exchanged in the air and settles again.
    var shown by remember { mutableStateOf(design) }
    var lifted by remember { mutableStateOf<Part3d?>(null) }
    LaunchedEffect(design) {
        val part = design.changedFrom(shown)
        if (part != null && ValueAnimator.areAnimatorsEnabled()) {
            lifted = part
            delay(420)
            shown = design
            delay(330)
        }
        shown = design
        lifted = null
    }
    var turn by remember { mutableStateOf<Offset?>(null) }
    val watches = remember(shown, fields) { listOf(StageWatch(shown, fields)) }
    Stage(
        watches,
        modifier.fadedEdges(MaterialTheme.colorScheme.surfaceContainerHigh).turnable(Unit, onEnd = { turn = null }) { turn = (turn ?: Offset.Zero) + it },
        time,
        fill = DIAL,
        // Under a finger the watch follows at once, by itself it moves calmly.
        speed = if (turn != null) 14f else 4.5f,
    ) { _, _ ->
        val part = lifted
        val by = turn
        when {
            by != null -> Pose(
                pitch = (by.y * 3).coerceIn(-1.1f, 1.1f), yaw = (by.x * 3.5f).coerceIn(-1.2f, 1.2f),
                // With depth the hands float above the dial.
                lift = if (design.depth) 0.3f else 0f,
            )
            part != null -> Pose(pitch = -0.3f, yaw = 0.32f, scale = 0.94f, lift = 0.8f, liftFrom = part)
            else -> Pose()
        }
    }
}

/** The lowest layer of the watch that looks different, or null if only settings changed. */
private fun Design.changedFrom(other: Design): Part3d? = when {
    this == other -> null
    colors != other.colors || phoneColors != other.phoneColors || mode != other.mode || surface != other.surface || display != other.display -> Part3d.GROUND
    numerals != other.numerals || markers != other.markers || font != other.font || date != other.date -> Part3d.DIAL
    hands != other.hands || seconds != other.seconds -> Part3d.HANDS
    else -> null
}

/** Lets the strap run out softly into the [background] at the top and the bottom. */
private fun Modifier.fadedEdges(background: Color): Modifier = clipToBounds().drawWithContent {
    drawContent()
    val edge = size.height * 0.06f
    val clear = background.copy(alpha = 0f)
    drawRect(Brush.verticalGradient(listOf(background, clear), 0f, edge), size = Size(size.width, edge))
    drawRect(Brush.verticalGradient(listOf(clear, background), size.height - edge, size.height), Offset(0f, size.height - edge), Size(size.width, edge))
}

@Composable
private fun Reels(model: AppModel, design: Design, modifier: Modifier) {
    val tab = model.tab
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        items(parts.filter { tab == Tab.ALL || it.tab == tab }, key = { it.id }) { part -> Reel(model, part, design) }
        if (tab == Tab.HANDS || tab == Tab.ALL) {
            item { Option(stringResource(R.string.glide), stringResource(R.string.glide_text), design.glide) { model.edit(design.copy(glide = it)) } }
            item { Option(stringResource(R.string.depth), stringResource(R.string.depth_text), design.depth) { model.edit(design.copy(depth = it)) } }
        }
        if (tab == Tab.COLORS) item { Note(stringResource(R.string.phone_colors_note)) }
        if (tab == Tab.DATE) item { Note(stringResource(R.string.date_note)) }
        if (tab == Tab.ALWAYS_ON) item { Note(stringResource(R.string.always_on_note)) }
    }
}

@Composable
private fun Reel(model: AppModel, part: Part, design: Design) {
    val phoneColorsOn = part.id == "colors" && design.phoneColors == PhoneColors.ALL
    val selected = if (phoneColorsOn) -1 else part.choices.indexOfFirst { it.isIn(design) }
    val state = rememberLazyListState(maxOf(0, selected - 1))
    LaunchedEffect(selected) { if (selected >= 0) state.animateScrollToItem(maxOf(0, selected - 1)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(part.title), style = MaterialTheme.typography.titleMedium)
            val locked = part.id in model.locked
            Text(
                listOfNotNull(part.choices.getOrNull(selected)?.let { stringResource(it.label) }, if (locked) stringResource(R.string.locked) else null).joinToString(" · "),
                Modifier.weight(1f).padding(start = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            IconToggleButton(locked, onCheckedChange = { model.locked = if (it) model.locked + part.id else model.locked - part.id }) {
                Icon(
                    painterResource(if (locked) R.drawable.ic_lock else R.drawable.ic_lock_open),
                    stringResource(R.string.lock, stringResource(part.title)),
                    Modifier.size(20.dp),
                    tint = if (locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
        }
        LazyRow(state = state, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(part.choices) { index, choice ->
                val name = stringResource(choice.label)
                val chosen = index == selected
                Box(
                    Modifier.clip(MaterialTheme.shapes.medium)
                        .background(if (chosen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .selectable(chosen, role = Role.RadioButton) { model.edit(choice.apply(design)) }
                        .semantics { contentDescription = name }.padding(7.dp),
                ) { FaceView(choice.apply(design), Modifier.width(76.dp), Fields(), ambient = part.tab == Tab.ALWAYS_ON) }
            }
        }
    }
}

@Composable
fun Option(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 20.dp, vertical = 4.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
fun Note(text: String) =
    Text(text, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
