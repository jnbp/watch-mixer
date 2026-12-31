package io.github.jnbp.watchmixer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.Trial
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.tried
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The first page: the own watch comes first, and below it all subjects of ready-made looks are in sight at once. */
@Composable
fun HomePage(model: AppModel, onNew: () -> Unit) {
    val category = model.category
    if (category != null) CategoryPage(model, category) else Overview(model, onNew)
}

@Composable
private fun Overview(model: AppModel, onNew: () -> Unit) = BoxWithConstraints {
    val columns = ((maxWidth - 18.dp) / 170.dp).toInt().coerceIn(2, 4)
    val subjects = Mood.entries - Mood.ALL
    val rows = (subjects.size + columns - 1) / columns
    val padding = pagePadding(14)
    val room = maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding()
    // Large letters need higher tiles.
    val large = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val hero = (room * 0.38f).coerceIn(230.dp, 340.dp).coerceAtLeast(200.dp * large)
    val tile = ((room - hero - TINT_HEIGHT - ALL_HEIGHT - 8.dp * (rows + 2)) / rows).coerceIn(98.dp * large, 150.dp * large)
    val scroll = rememberScrollState()
    ToTop(model) { scroll.animateScrollTo(0) }
    Column(Modifier.verticalScroll(scroll).padding(padding), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.height(hero)) {
            Column(Modifier.weight(0.92f).fillMaxHeight().padding(start = 8.dp, top = 8.dp, bottom = 12.dp), Arrangement.SpaceBetween) {
                Text(stringResource(R.string.create_title), style = MaterialTheme.typography.headlineLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onNew, Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(32.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text(stringResource(R.string.create_short), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                    }
                    DiceButton(stringResource(R.string.random), onClick = model::openRandom)
                }
            }
            Openable(Page.DISCOVER, Modifier.weight(1f).fillMaxHeight(), Pose(pitch = -0.22f, yaw = 0.2f))
        }
        Tint(model)
        fun enter(mood: Mood) {
            model.picked = mood.face
            model.category = mood
        }
        for (some in subjects.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (mood in some) MoodTile(model, mood, Modifier.weight(1f).height(tile)) { enter(mood) }
                repeat(columns - some.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Surface({ enter(Mood.ALL) }, Modifier.fillMaxWidth().heightIn(min = ALL_HEIGHT), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.padding(horizontal = 22.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(stringResource(Mood.ALL.title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.watches, Mood.ALL.templates.size), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private val ALL_HEIGHT = 56.dp
private val TINT_HEIGHT = 56.dp

/** The colours of all watches: their own ones, black, or one set for all. It applies until it is changed here again. */
@Composable
private fun Tint(model: AppModel) {
    val trial = model.trial
    val colors = MaterialTheme.colorScheme
    val options = listOf(R.string.trial_none to null, R.string.black to Trial(null), R.string.trial to Trial(model.trialColors))
    val at = if (trial == null) 0 else if (trial.colors == null) 1 else 2
    val mark by animateFloatAsState(at.toFloat(), spring(dampingRatio = 0.8f, stiffness = 420f), label = "mark")
    val touch = LocalHapticFeedback.current
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val roomy = LocalDensity.current.fontScale < 1.25f
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TINT_HEIGHT / 2)).background(colors.surfaceVariant)) {
        Row(
            Modifier.fillMaxWidth().padding(4.dp).selectableGroup().drawBehind {
                val wide = size.width / options.size
                drawRoundRect(colors.primary, Offset((if (ltr) mark else options.size - 1 - mark) * wide, 0f), Size(wide, size.height), CornerRadius(24.dp.toPx()))
            },
        ) {
            options.forEachIndexed { index, (name, option) ->
                val ink by animateColorAsState(if (index == at) colors.onPrimary else colors.onSurface, label = "ink")
                CompositionLocalProvider(LocalContentColor provides ink) {
                    Row(
                        Modifier.weight(1f).clip(CircleShape).selectable(index == at, role = Role.RadioButton) {
                            touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            model.trial = option
                        }.heightIn(min = TINT_HEIGHT - 8.dp).padding(horizontal = 6.dp),
                        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
                    ) {
                        // Large letters need the room.
                        if (roomy) Box(Modifier.size(20.dp)) { TrialSwatch(option) }
                        Text(stringResource(name), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        AnimatedVisibility(at == 2) {
            val phone = LocalPhonePalette.current
            val hour = sampleTime().hour
            val hero = LocalHero.current
            Row(Modifier.padding(start = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ model.mixTrial(hero.design.asOwnColors(phone, hour)) }, Modifier.size(52.dp)) { Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.colors_mix)) }
                Trials(trial, remember(model.library.colors) { (model.library.colors + ColorSets.all).map(::Trial) }, Modifier.weight(1f)) { model.trial = it }
            }
        }
    }
}

/** The large watch. A tap opens it for a moment, so that its layers can be seen. */
@Composable
private fun Openable(page: Any, modifier: Modifier, rest: Pose) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) {
            delay(2_200)
            open = false
        }
    }
    val name = stringResource(R.string.preview)
    HeroSpace(
        page, modifier.semantics { contentDescription = name }.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.solid_open)) { open = !open },
        { if (open) apart() else rest },
    )
}

/** A subject in the colours of the look that stands for it. */
@Composable
private fun MoodTile(model: AppModel, mood: Mood, modifier: Modifier, onClick: () -> Unit) {
    val phone = LocalPhonePalette.current
    val time = sampleTime()
    val design = remember(mood, model.trial) { mood.face.design.tried(model.trial) }
    val colors = remember(design, phone) { design.lookColors(phone, time.hour) }
    Surface(onClick, modifier, shape = RoundedCornerShape(28.dp), color = colors.card, contentColor = colors.ink) {
        Box {
            StillWatch(design, Modifier.align(Alignment.BottomEnd).offset(30.dp, 26.dp).size(154.dp), fill = 0.34f)
            Column(Modifier.fillMaxHeight().padding(start = 18.dp, top = 14.dp, bottom = 13.dp).fillMaxWidth(0.6f), Arrangement.SpaceBetween) {
                Text(stringResource(mood.title), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.watches, mood.templates.size), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** The looks of one subject. The chosen one stays in sight above, and the app takes its colours. */
@Composable
private fun CategoryPage(model: AppModel, mood: Mood) {
    var full by remember { mutableStateOf(false) }
    var trying by rememberSaveable(mood) { mutableStateOf(false) }
    val filters = rememberSaveable(mood, saver = listSaver<SnapshotStateList<Filter>, Int>({ list -> list.map { it.ordinal } }, { list -> list.map { Filter.entries[it] }.toMutableStateList() })) { mutableStateListOf<Filter>() }
    val templates = mood.templates.filter { template -> filters.all { it.fits(template.design) } }
    val picked = model.picked ?: mood.face
    val system = WindowInsets.safeDrawing.asPaddingValues()
    val grid = rememberLazyGridState()
    ToTop(model) { grid.animateScrollToItem(0) }
    val scope = rememberCoroutineScope()

    /** The next or the previous watch, and its card below. */
    fun turn(step: Int) {
        val next = templates.indexOfFirst { it.id == picked.id } + step
        if (next !in templates.indices) return
        model.picked = templates[next]
        scope.launch { grid.animateScrollToItem(next + if (mood == Mood.ALL) 1 else 0) }
    }
    val stage: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Row(Modifier.padding(start = 4.dp, end = 14.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                IconButton({ model.category = null }) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                Text(stringResource(mood.title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TrialButton(model.trial, trying) { trying = !trying }
            }
            AnimatedVisibility(trying) { Trials(model.trial, remember(model.library.colors) { listOf(null, Trial(null)) + (model.library.colors + ColorSets.all).map(::Trial) }, Modifier.padding(top = 8.dp)) { model.trial = it } }
            Openable(CATEGORY, Modifier.weight(1f).fillMaxWidth().leaf(::turn), Pose(pitch = -0.18f, yaw = 0.14f))
            val at = templates.indexOfFirst { it.id == picked.id }
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(templateName(picked.id)), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (at >= 0) Text(stringResource(R.string.place_of, at + 1, templates.size), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            }
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ model.open(picked, model.trial) }, Modifier.weight(1f).height(56.dp)) { Text(stringResource(R.string.adapt), style = MaterialTheme.typography.titleMedium) }
                Button({ if (!model.take(picked)) full = true }, Modifier.weight(1.3f).height(56.dp)) { Text(stringResource(R.string.to_watch), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
    val choices: @Composable (Modifier) -> Unit = { modifier ->
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp), modifier, grid, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = system.calculateBottomPadding() + 112.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (mood == Mood.ALL) item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Filter.entries) { filter -> Pill(stringResource(filter.title), filter in filters) { if (!filters.remove(filter)) { filters.removeAll(filter.against()); filters.add(filter) } } }
                }
            }
            if (templates.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.filter_nothing), Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            gridItems(templates, key = { it.id }) { template ->
                val chosen = template.id == picked.id
                val name = stringResource(templateName(template.id))
                val ring by animateDpAsState(if (chosen) 3.dp else 0.dp, label = "ring")
                Box(Modifier.animateItem().border(ring, if (ring > 0.dp) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(34.dp))) {
                    LookTile(name, remember(template, model.trial) { template.design.tried(model.trial) }, Fields(), 0.98f, Modifier.semantics { selected = chosen }) { model.picked = template }
                }
            }
        }
    }
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(Modifier.padding(start = system.calculateStartPadding(direction), top = system.calculateTopPadding(), end = system.calculateEndPadding(direction))) {
        val high = (maxHeight * 0.5f).coerceAtLeast(300.dp)
        if (maxWidth > maxHeight || maxHeight < 520.dp) Row { stage(Modifier.weight(1f).padding(bottom = system.calculateBottomPadding() + 90.dp)); choices(Modifier.weight(1f)) }
        else Column { stage(Modifier.height(high)); choices(Modifier.weight(1f)) }
    }
    if (full) AlertDialog(
        onDismissRequest = { full = false },
        confirmButton = { TextButton(onClick = { full = false }) { Text(stringResource(android.R.string.ok)) } },
        title = { Text(stringResource(R.string.full_title)) },
        text = { Text(stringResource(R.string.full_text)) },
    )
}

/** A swipe over the large watch leads to the next one. It turns along with the finger. */
@Composable
private fun Modifier.leaf(turn: (Int) -> Unit): Modifier {
    val hero = LocalHero.current
    val enough = with(LocalDensity.current) { 56.dp.toPx() }
    val left = LocalLayoutDirection.current == LayoutDirection.Ltr
    val go by rememberUpdatedState(turn)
    var way by remember { mutableFloatStateOf(0f) }
    return draggable(
        rememberDraggableState { step ->
            way += step
            hero.held = Offset(way / (enough * 6), 0f)
        },
        Orientation.Horizontal,
        onDragStarted = { way = 0f },
        onDragStopped = { speed ->
            hero.held = null
            if (abs(way) > enough || abs(speed) > enough * 8) go(if ((way + speed / 10 < 0) == left) 1 else -1)
        },
    )
}

/** What cannot be true at the same time. A watch with both hands and digits is found under either. */
private fun Filter.against(): Set<Filter> = when (this) {
    Filter.BRIGHT -> setOf(Filter.DARK)
    Filter.DARK -> setOf(Filter.BRIGHT)
    else -> emptySet()
}

/** Shows the colours all watches are tried on in, and opens the choice of them. */
@Composable
private fun TrialButton(trial: Trial?, open: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (open) colors.primary else colors.surfaceVariant, label = "back")
    val ink by animateColorAsState(if (open) colors.onPrimary else colors.onSurface, label = "ink")
    Row(
        Modifier.clip(CircleShape).background(back).toggleable(open, role = Role.Button) { onClick() }.height(48.dp).padding(start = 12.dp, end = 16.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).border(1.5.dp, ink, CircleShape).padding(2.dp)) { TrialSwatch(trial) }
        Text(stringResource(R.string.trial), color = ink, style = MaterialTheme.typography.titleSmall)
    }
}

/** One row of colours. */
@Composable
private fun Trials(chosen: Trial?, offered: List<Trial?>, modifier: Modifier, onPick: (Trial?) -> Unit) {
    val named = remember { parts.first { it.id == "colors" }.choices }
    val touch = LocalHapticFeedback.current
    // The chosen colours are in sight from the start.
    val state = rememberLazyListState(maxOf(0, offered.indexOf(chosen) - 2))
    // A new one stands in front of the others.
    LaunchedEffect(offered.size) {
        val at = offered.indexOf(chosen)
        if (at >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == at }) state.scrollToItem(maxOf(0, at - 2))
    }
    val kept = offered.mapNotNull { it?.colors }.filter { it.isOwn }
    LazyRow(modifier.fillMaxWidth().selectableGroup(), state, contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(offered) { trial ->
            val set = trial?.colors
            val name = if (set != null && set.isOwn) "${stringResource(R.string.colors_kept)} ${kept.indexOf(set) + 1}" else stringResource(if (trial == null) R.string.trial_none else if (set == null) R.string.black_dial else named.first { it.isIn(Design(colors = set)) }.label)
            val ring by animateDpAsState(if (trial == chosen) 3.dp else 0.dp, label = "ring")
            val scale by animateFloatAsState(if (trial == chosen) 1f else 0.84f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "size")
            Box(
                Modifier.size(52.dp).graphicsLayer { scaleX = scale; scaleY = scale }.border(ring, if (ring > 0.dp) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape).clip(CircleShape)
                    .selectable(trial == chosen, role = Role.RadioButton) { touch.performHapticFeedback(HapticFeedbackType.SegmentTick); onPick(trial) }.semantics { contentDescription = name }.padding(6.dp),
            ) { TrialSwatch(trial) }
        }
    }
}

@Composable
private fun TrialSwatch(trial: Trial?) {
    val ink = LocalContentColor.current
    val set = trial?.colors
    if (set != null) return Swatch(set)
    Canvas(Modifier.fillMaxSize()) {
        if (trial != null) {
            drawCircle(Color.Black)
            drawCircle(Color.White.copy(alpha = 0.5f), size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
        } else {
            // The colours of all kinds of watches.
            listOf(ColorSets.petrol, ColorSets.sunset, ColorSets.champagne, ColorSets.plum).forEachIndexed { index, some ->
                drawArc(Color((if (index == 2) some.light.dial else some.dark.dial).toColorInt()), index * 90f - 90, 90f, true)
            }
            drawCircle(ink.copy(alpha = 0.4f), size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
        }
    }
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
