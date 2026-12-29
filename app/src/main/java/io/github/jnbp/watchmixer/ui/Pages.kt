package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Hands
import io.github.jnbp.watchmixer.face.Markers
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Numerals
import io.github.jnbp.watchmixer.face.Seconds
import io.github.jnbp.watchmixer.face.Surface as DialSurface
import io.github.jnbp.watchmixer.face.Templates
import kotlinx.coroutines.delay

/** Everything on screen: the three pages with their bar, or the mixer on top of them. */
@Composable
fun Pages(model: AppModel) {
    val pages = rememberSaveableStateHolder()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val draft = model.draft
        val guide = model.guide
        var settings by rememberSaveable { mutableStateOf(false) }
        if (guide != null) {
            Guide(model, guide)
        } else if (settings) {
            SettingsPage(model, onBack = { settings = false })
        } else if (draft != null) {
            Mixer(model, draft)
        } else {
            BackHandler(enabled = model.page != Page.DISCOVER) { model.page = Page.DISCOVER }
            Box {
                // Keeps filter and scroll position of each page.
                pages.SaveableStateProvider(model.page.name) {
                    when (model.page) {
                        Page.DISCOVER -> Discover(model)
                        Page.MINE -> Mine(model, onSettings = { settings = true })
                        Page.WATCH -> WatchPage(model, onSettings = { settings = true })
                    }
                }
                PageBar(model, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** Room for the system bars and, at the bottom, for the page bar. */
@Composable
fun pagePadding(): PaddingValues {
    val system = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = system.calculateStartPadding(direction) + 16.dp, end = system.calculateEndPadding(direction) + 16.dp,
        top = system.calculateTopPadding() + 12.dp, bottom = system.calculateBottomPadding() + 104.dp,
    )
}

/** The name of a page with the way to the settings. */
@Composable
fun PageTitle(title: String, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        IconButton(onSettings) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings)) }
    }
}

@Composable
private fun PageBar(model: AppModel, modifier: Modifier) {
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    Surface(modifier.padding(bottom = bottom + 16.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary, shadowElevation = 6.dp) {
        Row(Modifier.padding(6.dp), Arrangement.spacedBy(4.dp)) {
            PageButton(model, Page.DISCOVER, R.drawable.ic_discover, R.string.page_discover)
            PageButton(model, Page.MINE, R.drawable.ic_looks, R.string.page_mine)
            PageButton(model, Page.WATCH, R.drawable.ic_watch, R.string.page_watch)
        }
    }
}

@Composable
private fun PageButton(model: AppModel, page: Page, @DrawableRes icon: Int, @StringRes title: Int) {
    val selected = model.page == page
    val color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
    val name = stringResource(title)
    Row(
        Modifier.clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected, role = Role.Tab) { model.page = page }
            .semantics { contentDescription = name }
            .height(52.dp).padding(horizontal = 18.dp).animateContentSize(),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = color)
        if (selected) Text(name, color = color, style = MaterialTheme.typography.titleSmall)
    }
}

private enum class Filter(@param:StringRes val title: Int, val fits: (Design) -> Boolean) {
    ALL(R.string.filter_all, { true }),
    LIGHT(R.string.mode_light, { it.mode != Mode.DARK }),
    DARK(R.string.mode_dark, { it.mode != Mode.LIGHT }),
    ROMAN(R.string.numerals_roman, { it.numerals == Numerals.ROMAN || it.numerals == Numerals.ROMAN_QUARTERS }),
    DIGITAL(R.string.display_digital, { it.display != Display.ANALOG }),
}

// ---- discover ----

@Composable
private fun Discover(model: AppModel) {
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    LazyVerticalGrid(
        GridCells.Adaptive(156.dp), Modifier.fillMaxSize(), contentPadding = pagePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(stringResource(R.string.discover_title), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineMedium)
        }
        item(span = { GridItemSpan(maxLineSpan) }) { CreateCard(model) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(stringResource(R.string.templates_title), Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.titleLarge)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Filter.entries) { Pill(stringResource(it.title), it == filter) { filter = it } }
            }
        }
        items(Templates.all.filter { filter.fits(it.design) }, key = { it.id }) { template ->
            LookCard(stringResource(templateName(template.id)), template.design, Fields(), onClick = { model.open(template) })
        }
    }
}

/** One design after the other, each with another part changed. */
private val mixing: List<Design> = buildList {
    var design = Design(markers = Markers.TRACK, hands = Hands.BATON, colors = ColorSets.ink)
    fun next(change: Design.() -> Design) { design = design.change(); add(design) }
    next { this }
    next { copy(hands = Hands.KITE) }
    next { copy(numerals = Numerals.ROMAN, font = FaceFont.BODONI) }
    next { copy(mode = Mode.DARK, colors = ColorSets.forest, surface = DialSurface.GROOVES) }
    next { copy(hands = Hands.CIRCLE, seconds = Seconds.LOOP) }
    next { copy(numerals = Numerals.NONE, markers = Markers.LONG) }
    next { copy(colors = ColorSets.copper, surface = DialSurface.SPLIT) }
    next { copy(hands = Hands.STRAIGHT, seconds = Seconds.HAND) }
    next { copy(numerals = Numerals.ARABIC_QUARTERS, font = FaceFont.OUTFIT, markers = Markers.DOTS) }
    next { copy(mode = Mode.LIGHT, colors = ColorSets.lagoon, surface = DialSurface.PLAIN) }
}

/** The way to an own watch from scratch, with a watch that mixes itself. */
@Composable
private fun CreateCard(model: AppModel) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (ValueAnimator.areAnimatorsEnabled()) {
            // Android pauses the frames while the app is not on screen.
            withFrameMillis { }
            delay(2600)
            index = (index + 1) % mixing.size
        }
    }
    Surface(onClick = model::openNew, shape = MaterialTheme.shapes.extraLarge, color = StageColors.background, contentColor = Color.White) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 232.dp).height(IntrinsicSize.Min).drawBehind {
                drawRect(Brush.radialGradient(listOf(StageColors.glow, Color.Transparent), Offset(size.width * 0.74f, size.height / 2), size.width * 0.6f))
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1.15f).padding(start = 22.dp, top = 22.dp, bottom = 22.dp), Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.create_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.create_text), color = StageColors.soft)
                Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Button(onClick = model::openNew, colors = ButtonDefaults.buttonColors(StageColors.button, StageColors.onButton)) { Text(stringResource(R.string.create_start)) }
                    FilledTonalIconButton(
                        onClick = model::openRandom,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(Color.White.copy(alpha = 0.14f), Color.White),
                    ) { Icon(painterResource(R.drawable.ic_dice), stringResource(R.string.random)) }
                }
            }
            ChangingWatch(mixing[index], Modifier.weight(1f).fillMaxHeight(), Fields(), sampleTime(), fill = 0.36f, rest = Pose(pitch = -0.16f, yaw = -0.38f))
        }
    }
}

@Composable
fun SavedLook.title(): String = name ?: stringResource(templateName(template))

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.clip(MaterialTheme.shapes.small).background(if (selected) colors.primary else colors.surfaceVariant)
            .selectable(selected, role = Role.Tab, onClick = onClick).height(48.dp).padding(horizontal = 18.dp),
        Alignment.Center,
    ) { Text(text, color = if (selected) colors.onPrimary else colors.onSurfaceVariant, style = MaterialTheme.typography.titleSmall) }
}

@Composable
private fun LookCard(title: String, design: Design, fields: Fields, onClick: () -> Unit, more: @Composable () -> Unit = {}) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            FaceView(design, Modifier.fillMaxWidth(), fields)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(36.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                more()
            }
        }
    }
}

// ---- my looks ----

@Composable
private fun Mine(model: AppModel, onSettings: () -> Unit) {
    val looks = model.library.looks
    LazyVerticalGrid(
        GridCells.Adaptive(156.dp), Modifier.fillMaxSize(), contentPadding = pagePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PageTitle(stringResource(R.string.page_mine), onSettings)
                Text(
                    if (looks.isEmpty()) stringResource(R.string.mine_empty) else stringResource(R.string.mine_count, looks.size, FaceSpec.MAX_LOOKS),
                    Modifier.padding(start = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (looks.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Button(onClick = { model.page = Page.DISCOVER }) { Text(stringResource(R.string.page_discover)) }
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) { SendBox(model) }
        }
        items(looks, key = { it.id }) { look ->
            LookCard(look.title(), look.design, model.library.fields, onClick = { model.open(look) }) { LookMenu(model, look) }
        }
    }
}

@Composable
private fun LookMenu(model: AppModel, look: SavedLook) {
    var open by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true; asked = false }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_for, look.title()))
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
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
