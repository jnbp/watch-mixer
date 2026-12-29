package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Palette
import io.github.jnbp.watchmixer.face.Scene
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

/** Draws whole watches: case and strap from [WatchBody], and the face in layers between them. */
class WatchPainter(private val faces: FacePainter) {
    private val body = WatchBody()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeWidth = 2.4f }
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    // Not named matrix, because that is also a property of Canvas.
    private val plane = Matrix()
    private val circle = Path().apply { addCircle(0f, 0f, Scene.RADIUS, Path.Direction.CW) }

    private class CanvasSurfaces(private val canvas: Canvas, private val fill: Paint, private val line: Paint) : Surfaces {
        override fun triangles(points: FloatArray, colors: IntArray, indices: ShortArray, count: Int) {
            canvas.drawVertices(Canvas.VertexMode.TRIANGLES, points.size, points, 0, null, 0, colors, 0, indices, 0, count, fill)
        }

        override fun edge(x1: Float, y1: Float, x2: Float, y2: Float, color: Int) {
            line.color = color
            canvas.drawLine(x1, y1, x2, y2, line)
        }
    }

    /** [message] is what the screen shows instead of the face while [Pose.screen] is above 0. */
    fun draw(canvas: Canvas, view: View3d, pose: Pose, colors: WatchColors, scene: Scene, time: FaceTime, fields: Fields, message: ((Canvas) -> Unit)? = null) {
        fill.color = 0xffffffff.toInt()
        val surfaces = CanvasSurfaces(canvas, fill, line)
        val apart = pose.open
        // The back of a watch hides its face.
        if (view.front) {
            body.behind(view, colors.metal, colors.strap, surfaces)
            if (apart) body.before(view, colors.metal, colors.strap, surfaces)
            face(canvas, view, pose, scene, time, fields, message)
            if (!apart) body.before(view, colors.metal, colors.strap, surfaces)
            glass(canvas, view, pose)
        } else {
            body.before(view, colors.metal, colors.strap, surfaces)
        }
    }

    private fun face(canvas: Canvas, view: View3d, pose: Pose, scene: Scene, time: FaceTime, fields: Fields, message: ((Canvas) -> Unit)?) {
        if (pose.screen < 1f || message == null) {
            on(canvas, view, pose.height(Part3d.GROUND)) {
                drawColor(scene.background.toColorInt())
                scene.dial.take(scene.ground).forEach { faces.layer(this, it, time) }
            }
            on(canvas, view, pose.height(Part3d.DIAL)) { scene.dial.drop(scene.ground).forEach { faces.layer(this, it, time) } }
            if (fields.sources.isNotEmpty()) on(canvas, view, pose.height(Part3d.FIELDS)) { faces.fields(this, fields) }
            // The shadow fades while the hands lift off.
            val shadow = ((1 - pose.explode) * 0x38).toInt().coerceIn(0, 255) shl 24
            if (shadow != 0) {
                on(canvas, view, pose.height(Part3d.DIAL)) {
                    translate(1.6f, 2.6f)
                    scene.hands.forEach { faces.layer(this, it, time, shadow) }
                }
            }
            scene.hands.forEachIndexed { index, layer ->
                on(canvas, view, 0.02f + index * 0.012f + pose.height(Part3d.HANDS) + pose.explode * index * 0.14f) { faces.layer(this, layer, time) }
            }
        }
        if (message != null && pose.screen > 0.01f) {
            on(canvas, view, 0.07f) {
                val layer = saveLayerAlpha(-Scene.RADIUS, -Scene.RADIUS, Scene.RADIUS, Scene.RADIUS, (pose.screen * 255).toInt().coerceIn(0, 255))
                drawColor(0xff000000.toInt())
                message(this)
                restoreToCount(layer)
            }
        }
    }

    /** A wide reflection that wanders over the glass when the watch turns. */
    private fun glass(canvas: Canvas, view: View3d, pose: Pose) = on(canvas, view, 0.1f + pose.explode * Part3d.GLASS.height) {
        val shift = (pose.yaw * 70 + pose.pitch * 40).coerceIn(-90f, 90f)
        sheen.style = Paint.Style.FILL
        sheen.color = 0xffffffff.toInt()
        sheen.shader = LinearGradient(
            -80f + shift, -90f, 40f + shift, 60f, intArrayOf(0x00ffffff, 0x2effffff, 0x14ffffff, 0x00ffffff), floatArrayOf(0f, 0.42f, 0.5f, 0.52f), Shader.TileMode.CLAMP,
        )
        drawPaint(sheen)
        sheen.shader = null
        if (pose.explode > 0.02f) {
            sheen.color = ((pose.explode * 0x26).toInt() shl 24) or 0xcfe0ff
            drawPaint(sheen)
            sheen.style = Paint.Style.STROKE
            sheen.strokeWidth = 2.6f
            sheen.color = ((pose.explode * 0xb0).toInt() shl 24) or 0xffffff
            drawCircle(0f, 0f, Scene.RADIUS - 1.3f, sheen)
        }
    }

    /** Shows once the watch is open. */
    fun label(canvas: Canvas, view: View3d, pose: Pose, label: StageLabel, size: Float) {
        val visible = ((pose.explode - 0.5f) / 0.2f).coerceIn(0f, 1f)
        if (visible == 0f || !view.front) return
        val height = pose.explode * label.part.height
        val z = view.worldZ(label.x, label.y, height)
        val x = view.screenX(view.worldX(label.x, height), z)
        val y = view.screenY(view.worldY(label.x, label.y, height), z)
        words.textSize = size
        val left = x.coerceIn(size, (canvas.width - words.measureText(label.text) - size * 1.6f).coerceAtLeast(size))
        words.color = ((visible * 0xd0).toInt() shl 24) or 0x0a1220
        canvas.drawRoundRect(left, y - size, left + words.measureText(label.text) + size * 1.2f, y + size * 0.8f, size * 0.7f, size * 0.7f, words)
        words.color = ((visible * 255).toInt() shl 24) or 0xffffff
        canvas.drawText(label.text, left + size * 0.6f, y + size * 0.24f, words)
    }

    private inline fun on(canvas: Canvas, view: View3d, height: Float, draw: Canvas.() -> Unit) = canvas.withSave {
        plane.setValues(view.plane(height, Scene.RADIUS))
        concat(plane)
        withClip(circle) { draw() }
    }
}

/** Case and strap in colours that go with the face. */
class WatchColors(val metal: Material, val strap: Material)

fun Palette.watchColors(): WatchColors {
    fun mix(a: Int, b: Int, part: Float): Int {
        fun channel(shift: Int) = ((a shr shift and 255) * (1 - part) + (b shr shift and 255) * part).toInt() shl shift
        return channel(16) or channel(8) or channel(0)
    }
    val dial = dial.toColorInt()
    val accent = accent.toColorInt()
    val ink = ink.toColorInt()
    fun light(color: Int) = (0.3f * (color shr 16 and 255) + 0.59f * (color shr 8 and 255) + 0.11f * (color and 255)) / 255
    val dark = light(dial) < 0.5f
    val steel = if (dark) 0x6c757e else 0xc9ccd0
    // A little of the accent warms or cools the metal, and the strap takes the darker of the two main colours.
    return WatchColors(Material(mix(steel, accent, if (dark) 0.18f else 0.05f), metal = true), Material(mix(if (dark) dial else ink, accent, 0.07f), metal = false))
}

/** Names a part of an opened watch, at a place on its layer. The dial has the radius 1, y points up. */
class StageLabel(val text: String, val part: Part3d, val x: Float, val y: Float)

/** One watch on a [Stage]. */
class StageWatch(val design: Design, val fields: Fields = Fields(), val labels: List<StageLabel> = emptyList(), val message: ((Canvas) -> Unit)? = null)

/**
 * Draws watches in space. [pose] says where the watch with this index should be [seconds] after the
 * start, and the stage moves it there smoothly. Without [alive] it rests as soon as all have arrived, and if
 * animations are off in Android, nothing moves by itself.
 */
@Composable
fun Stage(
    watches: List<StageWatch>,
    modifier: Modifier = Modifier,
    time: FaceTime = sampleTime(),
    alive: Boolean = false,
    /** The radius of the dial as a part of the height. */
    fill: Float = 0.36f,
    /** How quickly the watches follow, higher is quicker. */
    speed: Float = 5f,
    pose: (index: Int, seconds: Float) -> Pose,
) {
    val faces = LocalFacePainter.current
    val phone = LocalPhonePalette.current
    val painter = remember(faces) { WatchPainter(faces) }
    val drawn = remember(watches, phone, time.hour) {
        watches.map { watch ->
            val colors = watch.design.colorsWith(phone)
            watch.design.scene(phone, watch.fields, time.hour) to (if (watch.design.isDark(time.hour)) colors.dark else colors.light).watchColors()
        }
    }
    val current = remember(watches.size) { MutableList(watches.size) { pose(it, 0f).copy(scale = 0f) } }
    val target by rememberUpdatedState(pose)
    var frame by remember { mutableLongStateOf(0L) }
    val floating by rememberUpdatedState(alive)
    val pace by rememberUpdatedState(speed)
    // New goals wake a resting stage, whether they come from a finger or from a new composition.
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }
    LaunchedEffect(watches.size) { snapshotFlow { floating to watches.indices.map { target(it, 0f) } }.collect { wake.trySend(Unit) } }
    LaunchedEffect(watches.size) {
        var last = 0L
        var seconds = 0f
        while (true) {
            // Android pauses the frames while the app is not on screen.
            val now = withFrameNanos { it }
            val animated = ValueAnimator.areAnimatorsEnabled()
            val step = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            if (animated) seconds += step
            var moving = false
            val part = if (animated) 1 - exp(-pace * step) else 1f
            current.indices.forEach { index ->
                val goal = target(index, seconds)
                val next = current[index].towards(goal, part)
                if (next.near(goal)) current[index] = goal else { current[index] = next; moving = true }
            }
            frame++
            if (!moving && !(floating && animated)) {
                wake.receive()
                last = 0L
            }
        }
    }
    androidx.compose.foundation.Canvas(modifier) {
        frame
        val unit = min(size.width * 0.37f, size.height * fill)
        drawIntoCanvas { canvas ->
            current.indices.sortedBy { current[it].z }.forEach { index ->
                val place = current[index]
                if (place.scale < 0.03f) return@forEach
                val (scene, colors) = drawn[index]
                val view = View3d(place, size.width / 2, size.height / 2, unit)
                painter.draw(canvas.nativeCanvas, view, place, colors, scene, time, watches[index].fields, watches[index].message)
                watches[index].labels.forEach { painter.label(canvas.nativeCanvas, view, place, it, 14.sp.toPx()) }
            }
        }
    }
}

/**
 * One watch that shows what has changed in its [design]: the part lifts off, is exchanged in the air and
 * settles again. It lies in [rest], and while a finger turns it, in [held].
 */
@Composable
fun ChangingWatch(design: Design, modifier: Modifier, fields: Fields, time: FaceTime, fill: Float, rest: Pose = Pose(), held: Pose? = null) {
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
    val watches = remember(shown, fields) { listOf(StageWatch(shown, fields)) }
    Stage(
        watches,
        modifier,
        time,
        fill = fill,
        // Under a finger the watch follows at once, by itself it moves calmly.
        speed = if (held != null) 14f else 4.5f,
    ) { _, _ ->
        val part = lifted
        held ?: if (part == null) rest else rest.copy(pitch = rest.pitch - 0.3f, yaw = rest.yaw + 0.32f, scale = rest.scale * 0.94f, lift = 0.8f, liftFrom = part)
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

private fun Pose.towards(goal: Pose, part: Float): Pose {
    fun mix(from: Float, to: Float) = from + (to - from) * part
    return Pose(
        mix(x, goal.x), mix(y, goal.y), mix(z, goal.z), mix(pitch, goal.pitch), mix(yaw, goal.yaw),
        mix(scale, goal.scale), mix(explode, goal.explode), mix(screen, goal.screen),
        mix(lift, goal.lift), if (goal.lift > 0) goal.liftFrom else liftFrom,
    )
}

private fun Pose.near(goal: Pose): Boolean =
    abs(x - goal.x) + abs(y - goal.y) + abs(z - goal.z) + abs(pitch - goal.pitch) + abs(yaw - goal.yaw) +
        abs(scale - goal.scale) + abs(explode - goal.explode) + abs(screen - goal.screen) + abs(lift - goal.lift) < 0.002f

/** Reports how far a finger moves, in widths of the element, and when it lets go. A tap stays a tap. */
fun Modifier.turnable(key: Any?, onEnd: () -> Unit = {}, onTurn: (Offset) -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        drag(start.id) { change ->
            onTurn(change.positionChange() / size.width.toFloat())
            change.consume()
        }
        onEnd()
    }
}
