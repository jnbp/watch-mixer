package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.GuideStep
import io.github.jnbp.watchmixer.Opened
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.SendState
import io.github.jnbp.watchmixer.WatchApp
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Templates
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val background = StageColors.background
private val glow = StageColors.glow
private val soft = StageColors.soft
private val button = StageColors.button
private val onButton = StageColors.onButton

/** The looks to start with, very different from each other. */
private val starters = listOf("plain_text", "panorama", "dome", "ink", "small_time").mapNotNull { Templates.byId(it) }

/** The way from the first start to an own face on the watch, with watches in space. */
@Composable
fun Guide(model: AppModel, step: GuideStep) = WatchMixerTheme(darkTheme = true) {
    LightBars()
    // A look that was sent is the first of the library, so the guide finds it at 0 after a restart.
    val looks = remember { model.guideLooks(starters) }
    var look by remember { mutableIntStateOf(0) }
    // For another look the watch comes apart, changes its parts and goes together again.
    var shown by remember { mutableIntStateOf(0) }
    var apart by remember { mutableStateOf(false) }
    LaunchedEffect(look) {
        if (look == shown) return@LaunchedEffect
        apart = true
        delay(560)
        shown = look
        delay(380)
        apart = false
    }
    // On the first page the watch goes together and comes apart again as the next look, on and on.
    var together by remember { mutableStateOf(false) }
    if (step == GuideStep.START) {
        LaunchedEffect(Unit) {
            if (!ValueAnimator.areAnimatorsEnabled()) return@LaunchedEffect
            delay(1800)
            while (true) {
                withFrameMillis { }
                together = true
                delay(3200)
                together = false
                delay(1300)
                shown = (shown + 1) % looks.size
                look = shown
                delay(700)
            }
        }
    }
    var turn by remember { mutableStateOf(Offset.Zero) }
    val time by runningTime(glide = false)
    val scope = rememberCoroutineScope()
    val watchApp = model.watchApp

    val back = {
        when (step) {
            GuideStep.START -> model.closeGuide(Page.DISCOVER)
            GuideStep.CONNECT -> model.guideTo(GuideStep.START)
            // With the watch app in place, the step before would lead right back here.
            GuideStep.LOOK -> model.guideTo(if (watchApp == WatchApp.READY) GuideStep.START else GuideStep.CONNECT)
            GuideStep.ACTIVATE -> model.guideTo(GuideStep.LOOK)
            GuideStep.DONE -> model.closeGuide(Page.DISCOVER)
        }
    }
    BackHandler(onBack = back)

    if (step == GuideStep.CONNECT) {
        LaunchedEffect(Unit) {
            while (true) {
                // Waits while the app is not on screen.
                withFrameMillis { }
                model.findWatch()
                delay(3000)
            }
        }
        LaunchedEffect(watchApp) {
            if (watchApp == WatchApp.READY) {
                delay(1200)
                model.guideTo(GuideStep.LOOK)
            }
        }
    }
    LaunchedEffect(step, model.sendState) {
        if (step != GuideStep.LOOK) return@LaunchedEffect
        if (model.sendState == SendState.DONE) model.guideTo(GuideStep.DONE)
        if (model.sendState == SendState.INSTALLED) model.guideTo(GuideStep.ACTIVATE)
    }

    val lost = watchApp == WatchApp.NO_WATCH || watchApp == WatchApp.UNKNOWN
    val watch = watch(looks[shown], model.library.fields, step, lost)
    val name = stringResource(R.string.preview)
    val stage: @Composable (Modifier) -> Unit = { modifier ->
        Stage(
            watch,
            modifier.semantics { contentDescription = name }.turnable(
                step,
                onEnd = {
                    if (step == GuideStep.LOOK && abs(turn.x) > 0.12f && !model.sending) look = (look + (if (turn.x < 0) 1 else looks.size - 1)) % looks.size
                    turn = Offset.Zero
                },
            ) { turn = Offset(turn.x + it.x, (turn.y + it.y).coerceIn(-0.3f, 0.3f)) },
            time,
            alive = true,
            speed = if (turn != Offset.Zero) 14f else 4.5f,
        ) { _, seconds -> pose(step, if (step == GuideStep.START) !together else apart, lost, turn, seconds) }
    }
    val sheet: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 28.dp, bottom = 12.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            if (step != GuideStep.START) Progress(minOf(step.ordinal, 3))
            when (step) {
                GuideStep.START -> {
                    Words(R.string.guide_start_title, R.string.guide_start_text)
                    Go(R.string.guide_start) { model.guideTo(GuideStep.CONNECT) }
                    Ways(null, R.string.guide_skip) { model.closeGuide(Page.DISCOVER) }
                }
                GuideStep.CONNECT -> Connect(model, back) { scope.launch { model.findWatch() } }
                GuideStep.LOOK -> ChooseLook(model, looks, look, back) { look = it }
                GuideStep.ACTIVATE -> {
                    Words(R.string.guide_on_title, R.string.guide_on_text)
                    OpenedText(model.opened, R.string.open_failed)
                    Go(R.string.open_on_watch) { model.openOnWatch(store = false) }
                    Ways(back, R.string.guide_is_on) { model.guideTo(GuideStep.DONE) }
                }
                GuideStep.DONE -> {
                    Words(R.string.guide_done_title, R.string.guide_done_text)
                    Go(R.string.guide_more) { model.closeGuide(Page.DISCOVER) }
                    Ways(null, R.string.page_mine) { model.closeGuide(Page.MINE) }
                }
            }
        }
    }
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        BoxWithConstraints(Modifier.fillMaxSize().background(background).drawBehind {
            drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width / 2, size.height * 0.3f), size.maxDimension * 0.55f))
        }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            val tallest = maxHeight * 0.66f
            if (maxWidth > maxHeight) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    stage(Modifier.weight(1f).fillMaxHeight())
                    sheet(Modifier.weight(1f))
                }
            } else {
                Column {
                    stage(Modifier.weight(1f).fillMaxWidth())
                    // The strap fades out behind the text.
                    sheet(Modifier.fillMaxWidth().heightIn(max = tallest).background(Brush.verticalGradient(0f to Color.Transparent, 0.12f to background, 1f to background)))
                }
            }
        }
    }
}

/** One watch on a dark stage, seen from another side in every step. */
private fun pose(step: GuideStep, apart: Boolean, lost: Boolean, turn: Offset, seconds: Float): Pose {
    val sway = sin(seconds * 0.6f)
    val yaw = turn.x * 3.5f
    val pitch = turn.y * 2.5f
    return when (step) {
        GuideStep.START ->
            if (!apart) Pose(pitch = -0.28f + pitch, yaw = 0.75f * sin(seconds * 0.9f) + yaw, scale = 1.05f)
            else Pose(x = -0.42f, y = -0.28f, pitch = -0.6f + pitch, yaw = 0.6f + 0.22f * sin(seconds * 0.9f) + yaw, scale = 0.72f, explode = 0.8f + 0.07f * sin(seconds * 0.8f))
        GuideStep.CONNECT ->
            if (lost) Pose(z = -1.2f, pitch = -0.7f + pitch, yaw = -0.45f + sway * 0.2f + yaw, scale = 0.95f, screen = 1f)
            else Pose(pitch = -0.12f + pitch, yaw = -0.6f + sway * 0.12f + yaw, scale = 1.05f, screen = 1f)
        GuideStep.LOOK ->
            if (apart) Pose(x = -0.3f, y = -0.2f, pitch = -0.6f, yaw = 0.7f, scale = 0.76f, explode = 0.75f)
            else Pose(pitch = -0.4f + pitch, yaw = 0.5f + sway * 0.12f + yaw, scale = 1.08f)
        GuideStep.ACTIVATE -> Pose(pitch = 0.05f + pitch, yaw = 0.12f + sway * 0.08f + yaw, scale = 1.12f, screen = 1f)
        GuideStep.DONE -> Pose(pitch = -0.22f + pitch, yaw = sway * 0.6f + yaw, scale = 1.08f)
    }
}

/** The watch of the guide. What its screen says fits the step. */
@Composable
private fun watch(look: SavedLook, fields: Fields, step: GuideStep, lost: Boolean): List<StageWatch> {
    val labels = partLabels()
    val app = stringResource(R.string.app_name)
    val turnOn = stringResource(R.string.guide_on)
    val message: (Canvas) -> Unit = remember(step, lost, app, turnOn) {
        val screen = WatchScreen(app, turnOn)
        when {
            step == GuideStep.CONNECT && lost -> { _ -> }
            step == GuideStep.CONNECT || step == GuideStep.START -> screen::install
            else -> screen::activate
        }
    }
    return remember(look, fields, labels, message, step) { listOf(StageWatch(look.design, fields, if (step == GuideStep.START) labels else emptyList(), message)) }
}

/** Draws what the real watch shows in a step, in the measures of a face with the radius 94. */
private class WatchScreen(private val app: String, private val turnOn: String) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun install(canvas: Canvas) = with(canvas) {
        line(0xff33475c, 6f)
        drawCircle(0f, -14f, 33f, paint)
        line(0xffd5e2f3, 6f)
        drawArc(-33f, -47f, 33f, 19f, -90f, 200f, false, paint)
        drawLine(0f, -29f, 0f, -1f, paint)
        drawLine(-11f, -11f, 0f, 0f, paint)
        drawLine(11f, -11f, 0f, 0f, paint)
        text(app, 47f, 14f, 0xffffffff)
    }

    fun activate(canvas: Canvas) = with(canvas) {
        text(app, -26f, 16f, 0xffffffff)
        paint.style = Paint.Style.FILL
        paint.color = 0xffd5e2f3.toInt()
        val half = (paint.measureText(turnOn) / 2 + 18f).coerceIn(40f, 72f)
        drawRoundRect(-half, 2f, half, 38f, 18f, 18f, paint)
        text(turnOn, 25f, minOf(15f, 15f * 108 / paint.measureText(turnOn).coerceAtLeast(108f)), 0xff0c1e3e)
    }

    private fun line(color: Long, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color.toInt()
    }

    private fun Canvas.text(text: String, y: Float, size: Float, color: Long) {
        paint.style = Paint.Style.FILL
        paint.textSize = size
        paint.color = color.toInt()
        drawText(text, 0f, y, paint)
    }
}

@Composable
private fun Connect(model: AppModel, back: () -> Unit, search: () -> Unit) = when (model.watchApp) {
    WatchApp.UNKNOWN -> {
        Words(R.string.guide_search_title, R.string.guide_search_text)
        Go(R.string.guide_again, busy = true) {}
        Ways(back, R.string.guide_without) { model.guideTo(GuideStep.LOOK) }
    }
    WatchApp.NO_WATCH -> {
        Words(R.string.guide_lost_title, R.string.guide_lost_text)
        Hint(stringResource(R.string.guide_lost_check))
        Go(R.string.guide_again, onClick = search)
        Ways(back, R.string.guide_without) { model.guideTo(GuideStep.LOOK) }
    }
    WatchApp.MISSING -> {
        Words(R.string.guide_missing_title, R.string.guide_missing_text)
        OpenedText(model.opened, R.string.install_failed)
        Go(R.string.install_on_watch) { model.openOnWatch(store = true) }
        Ways(back, R.string.guide_installed) { model.guideTo(GuideStep.LOOK) }
    }
    WatchApp.READY -> {
        Words(R.string.guide_ready_title, R.string.guide_ready_text)
        Ways(back, R.string.guide_look_title) { model.guideTo(GuideStep.LOOK) }
    }
}

@Composable
private fun ChooseLook(model: AppModel, looks: List<SavedLook>, look: Int, back: () -> Unit, onLook: (Int) -> Unit) {
    val list = rememberLazyListState()
    LaunchedEffect(look) { list.animateScrollToItem(maxOf(0, look - 1)) }
    Words(R.string.guide_look_title, R.string.guide_look_text)
    LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(looks) { index, saved -> Pill(saved.title(), index == look) { if (!model.sending) onLook(index) } }
    }
    val message = when (model.sendState) {
        SendState.BUSY -> R.string.state_busy
        SendState.WAITING -> R.string.state_waiting
        SendState.NO_WATCH -> R.string.state_no_watch
        SendState.NO_ANSWER -> R.string.state_no_answer
        SendState.FAILED -> R.string.state_failed
        else -> null
    }
    if (message != null) Hint(stringResource(message))
    // Without a watch the look is kept for later.
    val alone = model.watchApp == WatchApp.NO_WATCH
    Go(if (alone) R.string.guide_keep else R.string.guide_send, busy = model.sending) {
        model.use(looks[look])
        if (alone) model.closeGuide(Page.MINE) else model.send()
    }
    Ways(back, R.string.guide_skip) { model.closeGuide(Page.DISCOVER) }
}

@Composable
private fun Progress(done: Int) {
    val text = stringResource(R.string.guide_step, done)
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = text }, Arrangement.spacedBy(6.dp)) {
        for (part in 1..3) Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (part <= done) button else Color.White.copy(alpha = 0.18f)))
    }
}

@Composable
private fun Words(title: Int, text: Int) {
    Text(stringResource(title), Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(text), color = soft, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Hint(text: String) = Text(
    text,
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color.White.copy(alpha = 0.09f)).padding(horizontal = 16.dp, vertical = 12.dp)
        .semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
private fun OpenedText(opened: Opened, failed: Int) = when (opened) {
    Opened.NO -> Unit
    Opened.YES -> Hint(stringResource(R.string.look_at_watch))
    Opened.FAILED -> Hint(stringResource(failed))
}

@Composable
private fun Go(title: Int, busy: Boolean = false, onClick: () -> Unit) = Button(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    enabled = !busy,
    colors = ButtonDefaults.buttonColors(button, onButton, button.copy(alpha = 0.5f), onButton),
) {
    if (busy) CircularProgressIndicator(Modifier.size(22.dp), onButton, 2.5.dp) else Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
}

/** The quiet ways out of a step: back, and past what it asks for. */
@Composable
private fun Ways(back: (() -> Unit)?, next: Int, onNext: () -> Unit) = Row(Modifier.fillMaxWidth(), if (back == null) Arrangement.End else Arrangement.SpaceBetween) {
    val colors = ButtonDefaults.textButtonColors(contentColor = soft)
    if (back != null) TextButton(back, colors = colors) { Text(stringResource(R.string.back)) }
    TextButton(onNext, colors = colors) { Text(stringResource(next)) }
}

/** The guide is dark in every theme, so the icons of the system bars have to be light. */
@Composable
private fun LightBars() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}
