package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlinx.coroutines.channels.Channel

/** Where the large watch lies on the screen, in pixels. The strap runs out at [top] and [bottom]. */
data class Place(val x: Float, val y: Float, val radius: Float, val top: Float, val bottom: Float)

/**
 * The one large watch that goes with the user through all pages. A page keeps room for it with
 * [HeroSpace], and the watch flies there.
 */
@Stable
class Hero(first: Design) {
    /** What the watch shows. */
    var design by mutableStateOf(first)
        internal set

    /** The page on screen. Set before the pages are composed. */
    internal var screen: Any? = null

    /** The page the watch belongs to, and its place there. */
    internal var page by mutableStateOf<Any?>(null)
    internal var place by mutableStateOf<Place?>(null)
    internal var rest by mutableStateOf<(Float) -> Pose>({ Pose() })
    /** Where the large watch is drawn. Places are measured in it, also while the whole page moves aside. */
    internal var stage: LayoutCoordinates? = null
    internal var alive by mutableStateOf(false)
    internal var message by mutableStateOf<((Canvas) -> Unit)?>(null)

    /** How far a finger has turned the watch, or null. */
    internal var held by mutableStateOf<Offset?>(null)
}

val LocalHero = staticCompositionLocalOf<Hero> { error("No hero") }

/** Whether the surrounding page is the one on screen, and not just fading out. */
val LocalPageShown = staticCompositionLocalOf { true }

/** The name of a page with the looks of one subject, as a place of the large watch. */
const val CATEGORY = "category"

/** The layers of the watch hang apart. They come together by themselves as soon as another pose is asked for. */
fun apart(yaw: Float = 0.55f) = Pose(x = -0.28f, y = -0.2f, pitch = -0.52f, yaw = yaw, scale = 0.68f, explode = 0.7f)

/** With depth digits, marks and hands float above the surface, each a little higher. */
const val DEEP = 0.24f

fun Pose.deep(on: Boolean) = if (on) copy(lift = DEEP, liftFrom = Part3d.DIAL) else this

/** The dial takes this part of the height, so that case and strap fit around it. */
const val HERO_FILL = 0.365f

/** The part of the width the dial takes at most. */
const val HERO_WIDTH = 0.36f

/**
 * Room for the large watch on a page. [rest] is how it lies there, some seconds after the start, and with
 * [alive] it moves on and on. With [turnable] a finger turns it.
 */
@Composable
fun HeroSpace(
    page: Any,
    modifier: Modifier,
    rest: (Float) -> Pose = { Pose() },
    alive: Boolean = false,
    turnable: Boolean = false,
    message: ((Canvas) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val hero = LocalHero.current
    val shown = LocalPageShown.current
    if (shown) {
        SideEffect {
            hero.rest = rest
            hero.alive = alive
            hero.message = message
        }
        // Scrolled away, a page does not show the watch any more. To another page it flies on.
        DisposableEffect(page) { onDispose { if (hero.page == page && hero.screen == page) hero.place = null } }
    }
    Box(
        modifier.onGloballyPositioned { space ->
            if (!shown) return@onGloballyPositioned
            val corner = hero.stage?.takeIf { it.isAttached }?.localPositionOf(space) ?: space.positionInRoot()
            val size = space.size
            hero.page = page
            hero.place = Place(
                corner.x + size.width / 2f, corner.y + size.height / 2f, min(size.width * HERO_WIDTH, size.height * HERO_FILL),
                corner.y, corner.y + size.height,
            )
        }.then(
            if (turnable) Modifier.turnable(Unit, onEnd = { hero.held = null }) { hero.held = (hero.held ?: Offset.Zero) + it } else Modifier,
        ),
        Alignment.Center,
        content = content,
    )
}

/** Draws the large watch over the whole screen, behind the pages. */
@Composable
fun HeroStage(hero: Hero, wanted: Design, fields: Fields, time: FaceTime, modifier: Modifier) {
    LaunchedEffect(wanted) { hero.design = wanted }
    val faces = LocalFacePainter.current
    val phone = LocalPhonePalette.current
    val painter = remember(faces) { WatchPainter(faces) }
    val design = hero.design
    val scene = remember(design, fields, phone, time.hour) { design.scene(phone, fields, time.hour) }
    val colors = remember(design, phone, time.hour) { design.colorsWith(phone).let { if (design.isDark(time.hour)) it.dark else it.light }.watchColors() }
    val deep by rememberUpdatedState(wanted.depth)

    fun goal(seconds: Float): Pose {
        val rest = hero.rest(seconds)
        return hero.held?.let {
            // With depth the hands float above the dial.
            rest.copy(
                pitch = (rest.pitch + it.y * 3).coerceIn(-1.2f, 1.2f), yaw = rest.yaw + (it.x * 3.5f).coerceIn(-1.2f, 1.2f), lift = if (deep) DEEP else 0f, liftFrom = Part3d.DIAL,
            )
        } ?: rest
    }

    var frame by remember { mutableLongStateOf(0L) }
    val flight = remember { Flight() }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }
    LaunchedEffect(Unit) { snapshotFlow { listOf(goal(0f), hero.page, hero.place == null, hero.alive) }.collect { wake.trySend(Unit) } }
    LaunchedEffect(Unit) {
        var last = 0L
        var seconds = 0f
        while (true) {
            // Android pauses the frames while the app is not on screen.
            val now = withFrameNanos { it }
            val animated = ValueAnimator.areAnimatorsEnabled()
            val step = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            if (animated) seconds += step
            // Under a finger the watch follows at once, by itself it moves calmly.
            val part = if (animated) 1 - exp(-(if (hero.held != null) 14f else 4.5f) * step) else 1f
            val moving = flight.move(hero, goal(seconds), part, if (animated) exp(-6f * step) else 0f)
            frame++
            if (!moving && !(hero.alive && animated && hero.place != null)) {
                wake.receive()
                last = 0L
            }
        }
    }
    val font = LocalOwnFiles.current
    androidx.compose.foundation.Canvas(modifier.onPlaced { hero.stage = it }) {
        frame
        font
        // Read here, so the watch keeps up with a page that scrolls.
        val place = hero.place ?: return@Canvas
        val at = flight.at(hero, place)
        if (at.y + at.radius * 3 < 0) return@Canvas
        val view = View3d(flight.pose, at.x, at.y, at.radius)
        drawIntoCanvas {
            painter.draw(it.nativeCanvas, view, flight.pose, colors, scene, time, fields, hero.message, Fade(at.top - 8.dp.toPx(), at.bottom + 4.dp.toPx(), 44.dp.toPx()))
        }
    }
}

/** The way of the watch from page to page. What is left of it fades, while the page itself may scroll. */
private class Flight {
    var pose = Pose(scale = 0.6f)
        private set
    private var page: Any? = null
    private var last: Place? = null
    private var left = Place(0f, 0f, 0f, 0f, 0f)

    /** Notices a new page the moment the watch is drawn there. */
    private fun turnTo(hero: Hero) {
        val place = hero.place ?: return
        if (hero.page != page) {
            val from = last
            left = if (from == null) Place(0f, 0f, 0f, 0f, 0f) else from - place
            page = hero.page
        }
    }

    fun move(hero: Hero, goal: Pose, part: Float, stays: Float): Boolean {
        turnTo(hero)
        left = Place(left.x * stays, left.y * stays, left.radius * stays, left.top * stays, left.bottom * stays)
        val far = abs(left.x) + abs(left.y) + abs(left.radius) + abs(left.top) + abs(left.bottom) > 1f
        if (!far) left = Place(0f, 0f, 0f, 0f, 0f)
        val next = pose.towards(goal, part)
        val there = next.near(goal)
        pose = if (there) goal else next
        return far || !there
    }

    fun at(hero: Hero, place: Place): Place {
        turnTo(hero)
        return (place + left).also { last = it }
    }

    private operator fun Place.plus(other: Place) = Place(x + other.x, y + other.y, radius + other.radius, top + other.top, bottom + other.bottom)
    private operator fun Place.minus(other: Place) = Place(x - other.x, y - other.y, radius - other.radius, top - other.top, bottom - other.bottom)
}
