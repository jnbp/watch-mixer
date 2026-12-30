package io.github.jnbp.watchmixer.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far a finger has pulled the page aside to go back. */
@Stable
class BackMotion(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    var side by mutableFloatStateOf(1f)
        private set
    private var release: Job? = null

    fun follow(event: BackEventCompat) {
        release?.cancel()
        progress = event.progress
        side = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
    }

    fun release() {
        release?.cancel()
        release = scope.launch { animate(progress, 0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)) { value, _ -> progress = value } }
    }
}

val LocalBackMotion = staticCompositionLocalOf<BackMotion> { error("No back motion") }

/** Like BackHandler, but the page follows the finger. Let go early, it springs back. */
@Composable
fun GestureBack(enabled: Boolean = true, onBack: () -> Unit) {
    val motion = LocalBackMotion.current
    val back by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect(motion::follow)
            back()
        } catch (e: CancellationException) {
            throw e
        } finally {
            motion.release()
        }
    }
}

/** The page becomes a card that moves away from the edge where the finger came from. */
fun Modifier.pulledBack(motion: BackMotion): Modifier = graphicsLayer {
    val part = motion.progress.coerceIn(0f, 1f)
    if (part == 0f) return@graphicsLayer
    scaleX = 1 - 0.1f * part
    scaleY = scaleX
    translationX = motion.side * part * (size.width * 0.05f - 8.dp.toPx())
    shape = RoundedCornerShape(36.dp)
    clip = true
}
