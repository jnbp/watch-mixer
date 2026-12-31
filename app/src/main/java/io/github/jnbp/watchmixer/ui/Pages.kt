package io.github.jnbp.watchmixer.ui

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Hands
import io.github.jnbp.watchmixer.face.Markers
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Numerals
import io.github.jnbp.watchmixer.face.Seconds
import io.github.jnbp.watchmixer.face.Surface as DialSurface
import kotlin.math.abs

private enum class Screen {
    DISCOVER, MINE, WATCH, MIXER, SETTINGS;

    /** One of the pages of the bar at the bottom. */
    val isPage: Boolean get() = this != MIXER && this != SETTINGS
}

/** One design after the other, each with another part changed. The first page shows another one every day. */
private val mixing: List<Design> = buildList {
    var design = Design(numerals = Numerals.NONE, markers = Markers.LONG, hands = Hands.BATON, surface = DialSurface.SPLIT, colors = ColorSets.ink)
    fun next(change: Design.() -> Design) { design = design.change(); add(design) }
    next { this }
    next { copy(hands = Hands.KITE) }
    next { copy(numerals = Numerals.ROMAN, font = FaceFont.BODONI) }
    next { copy(mode = Mode.DARK, colors = ColorSets.forest, surface = DialSurface.GROOVES) }
    next { copy(hands = Hands.CIRCLE, seconds = Seconds.LOOP) }
    next { copy(numerals = Numerals.NONE, markers = Markers.BLOCK) }
    next { copy(mode = Mode.LIGHT, colors = ColorSets.copper, surface = DialSurface.RAYS) }
    next { copy(hands = Hands.STRAIGHT, seconds = Seconds.HAND) }
    next { copy(numerals = Numerals.ARABIC_QUARTERS, font = FaceFont.DISCO, markers = Markers.DOTS) }
    next { copy(mode = Mode.DARK, colors = ColorSets.lagoon, surface = DialSurface.PLAIN) }
    next { copy(hands = Hands.NEEDLE) }
    next { copy(mode = Mode.DARK, colors = ColorSets.plum, surface = DialSurface.INNER) }
    next { copy(numerals = Numerals.ARABIC, font = FaceFont.FUTURE) }
}

/** Everything on screen: the pages with the one large watch behind them, or the setup guide. */
@Composable
fun Pages(model: AppModel) {
    val guide = model.guide
    CompositionLocalProvider(LocalOwnFiles provides model.ownFilesVersion) {
        val painter = LocalFacePainter.current
        remember(model.ownFilesVersion) { painter.ownFilesChanged() }
        val scope = rememberCoroutineScope()
        val motion = remember { BackMotion(scope) }
        CompositionLocalProvider(LocalBackMotion provides motion) {
            if (guide != null) Box(Modifier.background(Color.Black).pulledBack(motion)) { Guide(model, guide) } else Rooms(model)
        }
    }
}

@Composable
private fun Rooms(model: AppModel) {
    val pages = rememberSaveableStateHolder()
    val phone = LocalPhonePalette.current
    var settings by rememberSaveable { mutableStateOf(false) }
    val draft = model.draft
    // The mixer still needs its draft while it fades out.
    var lastDraft by remember { mutableStateOf(draft) }
    if (draft != null) lastDraft = draft
    val screen = when {
        settings -> Screen.SETTINGS
        draft != null -> Screen.MIXER
        else -> Screen.valueOf(model.page.name)
    }

    val mix = (model.today.toEpochDay() % mixing.size).toInt()
    val first = model.library.looks.firstOrNull()?.design ?: Design()
    val wanted = when (screen) {
        Screen.DISCOVER -> model.beginning((model.picked ?: model.category?.face)?.design ?: mixing[mix])
        Screen.MIXER -> draft?.design ?: first
        Screen.MINE -> model.shown?.design ?: first
        else -> first
    }
    val hero = remember { Hero(wanted) }
    hero.screen = when (screen) {
        Screen.MIXER -> MIXER
        Screen.SETTINGS -> null
        Screen.DISCOVER -> if (model.category != null) CATEGORY else Page.DISCOVER
        else -> model.page
    }
    LaunchedEffect(screen, model.category) {
        // A page that comes back scrolled down has no room for the watch on screen, so nobody claims it.
        repeat(3) { withFrameMillis { } }
        if (hero.page != hero.screen) hero.place = null
    }
    val time by runningTime(wanted.glide && screen == Screen.MIXER)
    val colors = remember(hero.design, phone, time.hour) { hero.design.lookColors(phone, time.hour) }

    // In the mixer everything changes at once, which is quicker to compare.
    val flowing = screen != Screen.MIXER
    LookTheme(colors, flowing) {
        BarIcons(light = colors.dark)
        val scheme = MaterialTheme.colorScheme
        val glow by animateColorAsState(colors.glow, if (flowing) tween(800) else snap(), label = "glow")
        CompositionLocalProvider(LocalHero provides hero) {
            Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) {
                Box(
                    Modifier.fillMaxSize().pulledBack(LocalBackMotion.current).background(scheme.background).drawBehind {
                        drawRect(Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), Offset(size.width / 2, size.height * 0.33f), size.maxDimension * 0.55f))
                    },
                ) {
                    val fields = if (screen == Screen.DISCOVER) Fields() else model.library.fields
                    HeroStage(hero, wanted, fields, time, Modifier.fillMaxSize())
                    GestureBack(enabled = screen == Screen.MINE || screen == Screen.WATCH) { model.page = Page.DISCOVER }
                    GestureBack(enabled = screen == Screen.DISCOVER && model.category != null) { model.category = null }
                    AnimatedContent(
                        screen,
                        Modifier.fillMaxSize().then(if (screen.isPage) Modifier.swipe(model, hero) else Modifier),
                        transitionSpec = { fadeIn(tween(420, delayMillis = 120)) togetherWith fadeOut(tween(200)) },
                        label = "page",
                    ) { shown ->
                        CompositionLocalProvider(LocalPageShown provides (transition.targetState == EnterExitState.Visible)) {
                            // Keeps the scroll position of each page.
                            pages.SaveableStateProvider(shown.name) {
                                when (shown) {
                                    Screen.DISCOVER -> HomePage(model) { model.openNew(hero.design) }
                                    Screen.MINE -> LooksPage(model, onSettings = { settings = true }, onNew = { model.openNew(model.beginning(mixing[mix])) })
                                    Screen.WATCH -> WatchPage(model, onSettings = { settings = true })
                                    Screen.MIXER -> lastDraft?.let { Mixer(model, draft ?: it) }
                                    Screen.SETTINGS -> SettingsPage(model, onBack = { settings = false })
                                }
                            }
                        }
                    }
                }
                if (screen != Screen.MIXER) {
                    // What scrolls up fades before it reaches the clock and the icons of the system.
                    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
                    Box(Modifier.fillMaxWidth().height(top + 22.dp).background(Brush.verticalGradient(0f to scheme.background, 0.45f to scheme.background.copy(alpha = 0.8f), 1f to scheme.background.copy(alpha = 0f))))
                }
                SendHint(model, screen == Screen.WATCH, Modifier.align(Alignment.BottomCenter))
                AnimatedVisibility(
                    screen.isPage,
                    Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200)),
                ) { PageBar(model) { model.openNew(if (screen == Screen.DISCOVER) hero.design else model.beginning(mixing[mix])) } }
            }
        }
    }
}

/** A swipe to the side leads to the next page. The large watch turns along with the finger. */
@Composable
private fun Modifier.swipe(model: AppModel, hero: Hero): Modifier {
    val enough = with(LocalDensity.current) { 72.dp.toPx() }
    var way by remember { mutableFloatStateOf(0f) }
    val left = LocalLayoutDirection.current == LayoutDirection.Ltr
    return draggable(
        rememberDraggableState { step ->
            way += step
            hero.held = Offset(way / (enough * 6), 0f)
        },
        Orientation.Horizontal,
        onDragStarted = { way = 0f },
        onDragStopped = { speed ->
            hero.held = null
            val side = if (abs(way) > enough || abs(speed) > enough * 8) (if (way + speed / 10 < 0) 1 else -1) else 0
            Page.entries.getOrNull(model.page.ordinal + if (left) side else -side)?.let { model.page = it }
        },
    )
}

/** The icons of the system bars have to stand out from the page behind them. */
@Composable
fun BarIcons(light: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, light) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = !light
        bars.isAppearanceLightNavigationBars = !light
        onDispose { }
    }
}

/** Room for the system bars and, at the bottom, for the page bar. */
@Composable
fun pagePadding(sides: Int = 16): PaddingValues {
    val system = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = system.calculateStartPadding(direction) + sides.dp, end = system.calculateEndPadding(direction) + sides.dp,
        top = system.calculateTopPadding() + 12.dp, bottom = system.calculateBottomPadding() + 112.dp,
    )
}

/** The name of a page with the way to the settings. */
@Composable
fun PageTitle(title: String, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.displayMedium)
        IconButton(onSettings) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings)) }
    }
}

@Composable
private fun PageBar(model: AppModel, onNew: () -> Unit) {
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = bottom + 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        // The round button keeps its size, and the names give way.
        Surface(Modifier.weight(1f, fill = false), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
            // A finger that slides along the bar takes the choice with it, one page for each step.
            val touch = LocalHapticFeedback.current
            val direction = LocalLayoutDirection.current
            val slide = Modifier.pointerInput(direction) {
                var way = 0f
                detectHorizontalDragGestures(onDragStart = { way = 0f }) { change, step ->
                    change.consume()
                    way += if (direction == LayoutDirection.Ltr) step else -step
                    if (abs(way) < 48.dp.toPx()) return@detectHorizontalDragGestures
                    val next = Page.entries.getOrNull(model.page.ordinal + if (way > 0) 1 else -1)
                    way = 0f
                    if (next != null) {
                        touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        model.page = next
                    }
                }
            }
            Row(slide.padding(6.dp), Arrangement.spacedBy(4.dp)) {
                for ((page, icon, title) in listOf(
                    Triple(Page.DISCOVER, R.drawable.ic_discover, R.string.page_discover),
                    Triple(Page.MINE, R.drawable.ic_looks, R.string.page_mine),
                    Triple(Page.WATCH, R.drawable.ic_watch, R.string.page_watch),
                )) {
                    PageButton(model, page, icon, title, if (model.page == page) Modifier.weight(1f, fill = false) else Modifier)
                }
            }
        }
        FilledIconButton(onNew, Modifier.size(66.dp), shape = RoundedCornerShape(24.dp)) {
            Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.create_title), Modifier.size(28.dp))
        }
    }
}

@Composable
private fun PageButton(model: AppModel, page: Page, @DrawableRes icon: Int, @StringRes title: Int, modifier: Modifier) {
    val selected = model.page == page
    val name = stringResource(title)
    val back by animateColorAsState(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, label = "back")
    Row(
        modifier.clip(CircleShape).background(back)
            .selectable(selected, role = Role.Tab) { if (!selected) model.page = page else if (page == Page.DISCOVER && model.category != null) model.category = null else model.toTop++ }
            .semantics { contentDescription = name }
            .height(54.dp).padding(horizontal = 16.dp).animateContentSize(spring(dampingRatio = 0.75f, stiffness = 400f)),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp))
        if (selected) Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
