package io.github.jnbp.watchmixer.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.createBitmap
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Fields
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything a picture of a watch depends on. */
private data class Still(val design: Design, val fields: Fields, val phone: PhonePalette, val time: FaceTime, val fill: Float, val width: Int, val height: Int, val font: Int)

/**
 * Draws the small watches into pictures, one after the other and off the main thread. Lists can scroll
 * past dozens of them, and a picture costs nothing to move.
 */
private object StillPictures {
    private val turn = Dispatchers.Default.limitedParallelism(1)
    private val pictures = object : LruCache<Still, Bitmap>(48 * 1024) {
        override fun sizeOf(key: Still, value: Bitmap) = value.byteCount / 1024
    }
    private var painters: Triple<Int, FacePainter, WatchPainter>? = null
    private val pose = Pose(pitch = -0.1f, yaw = -0.16f)

    fun ready(still: Still): Bitmap? = pictures.get(still)

    suspend fun draw(context: Context, still: Still): Bitmap = withContext(turn) {
        pictures.get(still) ?: createBitmap(still.width, still.height).also { picture ->
            // The painters keep their tools between two pictures, so these belong to this thread alone.
            val (_, _, painter) = painters?.takeIf { it.first == still.font }
                ?: FacePainter(context.applicationContext).let { Triple(still.font, it, WatchPainter(it)) }.also { painters = it }
            val colors = still.design.colorsWith(still.phone).let { if (still.design.isDark(still.time.hour)) it.dark else it.light }.watchColors()
            val view = View3d(pose, still.width / 2f, still.height / 2f, minOf(still.width, still.height) * still.fill)
            painter.draw(Canvas(picture), view, pose, colors, still.design.scene(still.phone, still.fields, still.time.hour), still.time, still.fields)
            pictures.put(still, picture)
        }
    }
}

/** A watch at rest, for the small ones in lists. The strap runs past the edges. */
@Composable
fun StillWatch(design: Design, modifier: Modifier, fields: Fields = Fields(), fill: Float = 0.36f) = BoxWithConstraints(modifier) {
    val context = LocalContext.current
    val still = Still(design, fields, LocalPhonePalette.current, sampleTime(), fill, constraints.maxWidth, constraints.maxHeight, LocalOwnFiles.current)
    var picture by remember { mutableStateOf(StillPictures.ready(still)) }
    val shown by animateFloatAsState(if (picture == null) 0f else 1f, tween(220), label = "picture")
    LaunchedEffect(still) { if (still.width > 0 && still.height > 0) picture = StillPictures.draw(context, still) }
    Canvas(Modifier.fillMaxSize()) { picture?.let { drawImage(it.asImageBitmap(), alpha = shown) } }
}
