package io.github.jnbp.watchmixer.wear

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor

/** The moon as it looks from the northern half of the earth. */
object MoonPainter {
    private const val SIZE = FieldValues.SIZE
    private const val CENTER = SIZE / 2f
    private const val RADIUS = 84f

    /** Steps from one new moon to the next. */
    private const val STEPS = 28

    /** From 0, the new moon, over 14, the full moon. Counts the moons since the one of 6 January 2000. */
    fun phase(millis: Long): Int {
        val moons = (millis - 947_182_440_000) / 86_400_000.0 / 29.530588853
        return ((moons - floor(moons)) * STEPS + 0.5).toInt() % STEPS
    }

    fun draw(phase: Int): Bitmap {
        val bitmap = createBitmap(SIZE, SIZE)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xff15191c.toInt()
        canvas.drawCircle(CENTER, CENTER, CENTER, paint)
        paint.color = 0xff3a4147.toInt()
        canvas.drawCircle(CENTER, CENTER, RADIUS, paint)
        if (phase == 0) return bitmap
        // Half the disc is bright, and its inner edge is an ellipse that bends one way or the other.
        val waxing = phase <= STEPS / 2
        val bend = cos(2 * PI * phase / STEPS).toFloat() * RADIUS
        val disc = RectF(CENTER - RADIUS, CENTER - RADIUS, CENTER + RADIUS, CENTER + RADIUS)
        val edge = RectF(CENTER - abs(bend), CENTER - RADIUS, CENTER + abs(bend), CENTER + RADIUS)
        val bright = Path().apply {
            arcTo(disc, -90f, if (waxing) 180f else -180f, true)
            // Back from the bottom to the top, along the side the shadow leaves free.
            val right = (bend > 0) == waxing
            arcTo(edge, 90f, if (right) -180f else 180f, false)
            close()
        }
        paint.color = 0xfff2f1ea.toInt()
        canvas.drawPath(bright, paint)
        return bitmap
    }
}
