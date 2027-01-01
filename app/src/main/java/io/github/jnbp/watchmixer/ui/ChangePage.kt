package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.Change
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Hole
import io.github.jnbp.watchmixer.face.Move
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.Sheet
import io.github.jnbp.watchmixer.face.Target
import io.github.jnbp.watchmixer.face.Templates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@get:StringRes
val Change.title: Int
    get() = when (this) {
        Change.IRIS -> R.string.change_iris
        Change.SWEEP -> R.string.change_sweep
        Change.CURTAIN -> R.string.change_curtain
        Change.BLINDS -> R.string.change_blinds
        Change.RINGS -> R.string.change_rings
        Change.APART -> R.string.change_apart
        Change.TURN -> R.string.change_turn
        Change.DIVE -> R.string.change_dive
        Change.FLIP -> R.string.change_flip
        Change.SLIDE -> R.string.change_slide
        Change.NONE -> R.string.change_none
    }

/** A look drawn on three sheets, which move by themselves while it changes. */
private class Sheets(private val pictures: Map<Sheet, Bitmap>) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun draw(canvas: Canvas, size: Float, t: Float, moves: (Sheet) -> List<Move>) {
        for (sheet in Sheet.entries) canvas.withSave {
            val at = moves(sheet).associate { it.target to it.at(t) }
            paint.alpha = ((at[Target.ALPHA] ?: 1f) * 255).toInt().coerceIn(0, 255)
            translate((at[Target.X] ?: 0f) * size, (at[Target.Y] ?: 0f) * size)
            rotate(at[Target.ANGLE] ?: 0f, size / 2, size / 2)
            scale(at[Target.SCALE_X] ?: 1f, at[Target.SCALE_Y] ?: 1f, size / 2, size / 2)
            drawBitmap(pictures.getValue(sheet), null, RectF(0f, 0f, size, size), paint)
        }
    }

    companion object {
        fun of(context: Context, design: Design, phone: PhonePalette, size: Int): Sheets {
            val painter = FacePainter(context)
            val time = sampleTime(context)
            val scene = design.scene(phone, io.github.jnbp.watchmixer.face.Fields(), time.hour)
            fun picture(sheet: Sheet) = createBitmap(size, size).also { bitmap ->
                Canvas(bitmap).apply {
                    if (sheet == Sheet.GROUND) drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scene.background.toColorInt() })
                    clipPath(Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) })
                    translate(size / 2f, size / 2f)
                    scale(size / 2 / Scene.RADIUS, size / 2 / Scene.RADIUS)
                    val layers = when (sheet) {
                        Sheet.GROUND -> scene.dial.take(scene.ground)
                        Sheet.MARKS -> scene.dial.drop(scene.ground)
                        Sheet.HANDS -> scene.hands
                    }
                    layers.forEach { painter.layer(this, it, time) }
                }
            }
            return Sheets(Sheet.entries.associateWith(::picture))
        }
    }
}

/** Plays a [Change] with the same movements the watch gets. */
private class ChangePainter {
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1 }
    private val cut = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val dial = Path()

    fun draw(canvas: Canvas, size: Float, change: Change, old: Sheets, new: Sheets, t: Float) {
        dial.rewind()
        dial.addCircle(size / 2, size / 2, size / 2, Path.Direction.CW)
        canvas.withClip(dial) {
            if (t >= 1f || change == Change.NONE) return@withClip (if (t >= 0.5f) new else old).draw(this, size, 1f) { emptyList() }
            drawColor((if (change.backdrop) Change.BACKDROP else "#000000").toColorInt())
            old.draw(this, size, t, change::old)
            val holes = change.holes()
            if (holes.isEmpty()) return@withClip new.draw(this, size, t, change::new)
            val layer = saveLayer(0f, 0f, size, size, null)
            new.draw(this, size, t, change::new)
            saveLayer(0f, 0f, size, size, cut)
            holes.forEach { hole(this, size, it, t) }
            restoreToCount(layer)
        }
    }

    private fun hole(canvas: Canvas, size: Float, hole: Hole, t: Float) = canvas.withSave {
        val at = hole.move.associate { it.target to it.at(t) }
        white.alpha = ((at[Target.ALPHA] ?: 1f) * 255).toInt().coerceIn(0, 255)
        white.style = Paint.Style.FILL
        val middle = if (hole is Hole.Strip) (hole.y + hole.height / 2) * size else size / 2
        scale(at[Target.SCALE_X] ?: 1f, at[Target.SCALE_Y] ?: 1f, size / 2, middle)
        when (hole) {
            is Hole.Round -> drawCircle(size / 2, size / 2, size / 2, white)
            is Hole.Strip -> drawRect(0f, hole.y * size, size, (hole.y + hole.height) * size, white)
            is Hole.Wedge -> drawArc(RectF(0f, 0f, size, size), hole.from - 90, hole.to - hole.from, true, white)
            is Hole.Hoop -> {
                white.style = Paint.Style.STROKE
                white.strokeWidth = hole.width * size
                drawCircle(size / 2, size / 2, hole.r * size, white)
            }
        }
    }
}

/** Two looks to show a change with: the first ones of the user, or ready-made ones until there are two. */
private fun AppModel.pair(): Pair<Design, Design> {
    val own = library.looks.map { it.design }.distinct()
    val made = listOf("dome", "plain_text").mapNotNull { Templates.byId(it)?.design }.filter { it !in own }
    return (own + made).let { it[0] to it[1] }
}

/** How looks give way to each other on the watch. Every kind plays all the time, with the looks of the user. */
@Composable
fun ChangeSettings(model: AppModel) {
    val context = LocalContext.current
    val phone = LocalPhonePalette.current
    val (one, other) = model.pair()
    val files = LocalOwnFiles.current
    val sheets by produceState<Pair<Sheets, Sheets>?>(null, one, other, phone, files) {
        value = withContext(Dispatchers.Default) { Sheets.of(context, one, phone, PICTURE) to Sheets.of(context, other, phone, PICTURE) }
    }
    val chosen = model.library.change
    val moving = remember { ValueAnimator.areAnimatorsEnabled() }
    val shown = LocalPageShown.current
    var now by remember { mutableLongStateOf(0L) }
    var since by remember { mutableLongStateOf(0L) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(shown, moving, seen) {
        if (shown && moving && seen) while (true) withFrameMillis { now = it }
    }

    // Starts with the change itself, so that a tap shows it at once.
    LaunchedEffect(chosen) { since = now }
    // Further down the page nobody sees it, so it rests.
    Column(Modifier.onGloballyPositioned { seen = !it.boundsInWindow().isEmpty }, horizontalAlignment = Alignment.CenterHorizontally) {
        val name = stringResource(R.string.change_again, stringResource(chosen.title))
        Box(
            Modifier.padding(vertical = 10.dp).size(212.dp).clip(CircleShape)
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = name) { since = now }.semantics { contentDescription = name },
        ) { Playing(chosen, sheets, Modifier.fillMaxSize()) { if (moving) now - since else null } }
        Text(stringResource(chosen.title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(if (model.changesByItself || model.library.changeAlways) R.string.change_when else R.string.change_no_plan), Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        )
        val touch = LocalHapticFeedback.current
        BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            val columns = (maxWidth / 96.dp).toInt().coerceIn(2, 6)
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(6.dp)) {
                Change.entries.chunked(columns).forEachIndexed { row, some ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        some.forEachIndexed { column, change ->
                            // One after the other, like a wave.
                            val late = (row * columns + column) * 260L
                            ChangeTile(change, change == chosen, sheets, Modifier.weight(1f), { if (moving) (now - late).coerceAtLeast(0) else null }) {
                                touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                model.change { it.copy(change = change) }
                            }
                        }
                        repeat(columns - some.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (chosen != Change.NONE) Option(stringResource(R.string.change_always), stringResource(R.string.change_always_text), model.library.changeAlways) { on -> model.change { it.copy(changeAlways = on) } }
    }
}

@Composable
private fun ChangeTile(change: Change, chosen: Boolean, sheets: Pair<Sheets, Sheets>?, modifier: Modifier, time: () -> Long?, onClick: () -> Unit) {
    val ring by animateDpAsState(if (chosen) 3.dp else 0.dp, label = "ring")
    val color = MaterialTheme.colorScheme.primary
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).selectable(chosen, role = Role.RadioButton, onClick = onClick).padding(6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).drawBehind { if (ring > 0.dp) drawCircle(color, size.minDimension / 2 - ring.toPx() / 2, style = Stroke(ring.toPx())) }.padding(5.dp)) {
            Playing(change, sheets, Modifier.fillMaxSize(), time)
        }
        Text(stringResource(change.title), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** From one look to the other and back again, with a rest after each change. [time] counts in milliseconds, and without one the watch stands still in the middle of it. */
@Composable
private fun Playing(change: Change, sheets: Pair<Sheets, Sheets>?, modifier: Modifier, time: () -> Long?) {
    val painter = remember { ChangePainter() }
    Canvas(modifier) {
        val (one, other) = sheets ?: return@Canvas
        val length = (change.seconds * 1000).toLong()
        val round = length + HOLD
        val at = time()
        val t = if (change == Change.NONE) 1f else if (at == null) 0.36f else (at % round / length.toFloat()).coerceAtMost(1f)
        val there = at == null || at / round % 2 == 0L
        drawIntoCanvas { painter.draw(it.nativeCanvas, size.minDimension, change, if (there) one else other, if (there) other else one, t) }
    }
}

/** The sheets are drawn once in this size and only moved after that. */
private const val PICTURE = 480
private const val HOLD = 1_500L
