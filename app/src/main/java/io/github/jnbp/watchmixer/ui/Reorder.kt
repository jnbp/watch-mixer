package io.github.jnbp.watchmixer.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback

/** An element of a grid that a finger carries to another place. Elements with a number as their key can be moved. */
class Reorder(private val grid: LazyGridState) {
    /** The element under the finger. */
    var held by mutableStateOf<Long?>(null)
        private set

    /** How far it is away from its place in the grid. */
    var offset by mutableStateOf(Offset.Zero)
        private set

    /** The order while an element is on its way, or null. */
    var order by mutableStateOf<List<Long>?>(null)
        private set

    /** Where the element stands once the grid has followed the last change. */
    private var expected: Int? = null

    private val places get() = grid.layoutInfo.visibleItemsInfo.filter { it.key is Long }

    private fun LazyGridItemInfo.contains(point: Offset) =
        point.x >= offset.x && point.x < offset.x + size.width && point.y >= offset.y && point.y < offset.y + size.height

    fun start(at: Offset, ids: List<Long>): Boolean {
        val place = places.firstOrNull { it.contains(at) } ?: return false
        held = place.key as Long
        offset = Offset.Zero
        order = ids
        expected = null
        return true
    }

    /** Moves the element along. True if it has taken the place of another one. */
    fun move(by: Offset): Boolean {
        val id = held ?: return false
        offset += by
        val own = places.firstOrNull { it.key == id } ?: return false
        if (expected != null && own.index != expected) return false
        expected = null
        val center = Offset(own.offset.x + own.size.width / 2f, own.offset.y + own.size.height / 2f) + offset
        val target = places.firstOrNull { it.key != id && it.contains(center) } ?: return false
        val ids = order.orEmpty().toMutableList()
        val to = ids.indexOf(target.key as Long)
        if (to < 0 || !ids.remove(id)) return false
        ids.add(to, id)
        order = ids
        // It stays under the finger, although its place in the grid is another one now.
        offset += Offset((own.offset.x - target.offset.x).toFloat(), (own.offset.y - target.offset.y).toFloat())
        expected = target.index
        return true
    }

    /** Moves the grid as long as the element is held at its upper or lower edge. */
    suspend fun scrollAtTheEdge() {
        while (true) {
            withFrameMillis { }
            val own = places.firstOrNull { it.key == held } ?: continue
            val layout = grid.layoutInfo
            val top = own.offset.y + offset.y
            val bottom = top + own.size.height
            val step = when {
                top < layout.viewportStartOffset + layout.beforeContentPadding -> -STEP
                bottom > layout.viewportEndOffset - layout.afterContentPadding -> STEP
                else -> continue
            }
            // It stays under the finger while the others pass by.
            val way = grid.scrollBy(step)
            if (way != 0f) move(Offset(0f, way))
        }
    }

    private companion object {
        const val STEP = 14f
    }

    fun end(): List<Long>? = order.also {
        held = null
        offset = Offset.Zero
        order = null
    }
}

/** A long press picks an element up. [onOrder] gets the new order of all [ids] when the finger lets go. */
@Composable
fun Modifier.reorder(reorder: Reorder, ids: List<Long>, onOrder: (List<Long>) -> Unit): Modifier {
    val touch = LocalHapticFeedback.current
    val known by rememberUpdatedState(ids)
    val done by rememberUpdatedState(onOrder)
    return pointerInput(reorder) {
        detectDragGesturesAfterLongPress(
            onDragStart = { if (reorder.start(it, known)) touch.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDragEnd = { reorder.end()?.let(done) },
            onDragCancel = { reorder.end() },
        ) { change, step ->
            change.consume()
            if (reorder.move(step)) touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
}
