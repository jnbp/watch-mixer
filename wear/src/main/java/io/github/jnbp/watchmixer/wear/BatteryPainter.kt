package io.github.jnbp.watchmixer.wear

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap

/** A disc with two half rings that fill from the bottom: the watch on the left, the phone on the right. */
object BatteryPainter {
    private const val SIZE = 264
    private const val CENTER = SIZE / 2f
    private const val INSET = 21f

    /** The gap between the two arcs, in degrees on each side. */
    private const val GAP = 9f
    private const val HALF = 180f - 2 * GAP

    fun draw(context: Context, watch: Int, phone: Int?): Bitmap {
        val bitmap = createBitmap(SIZE, SIZE)
        val canvas = Canvas(bitmap)
        canvas.drawCircle(CENTER, CENTER, CENTER, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xff15191c.toInt() })
        half(context, canvas, left = true, percent = watch, icon = R.drawable.ic_watch)
        half(context, canvas, left = false, percent = phone, icon = R.drawable.ic_phone)
        return bitmap
    }

    private fun half(context: Context, canvas: Canvas, left: Boolean, percent: Int?, icon: Int) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 12f
            strokeCap = Paint.Cap.ROUND
        }
        // Canvas angles start at three o'clock and run clockwise; 90 is the bottom.
        val start = if (left) 90f + GAP else 90f - GAP
        val direction = if (left) 1f else -1f
        stroke.color = 0x40ffffff
        canvas.drawArc(INSET, INSET, SIZE - INSET, SIZE - INSET, start, direction * HALF, false, stroke)
        if (percent != null && percent > 0) {
            stroke.color = 0xffffffff.toInt()
            canvas.drawArc(INSET, INSET, SIZE - INSET, SIZE - INSET, start, direction * HALF * percent / 100f, false, stroke)
        }
        val x = if (left) CENTER - 40f else CENTER + 40f
        context.getDrawable(icon)?.apply {
            setBounds((x - 24).toInt(), 70, (x + 24).toInt(), 118)
            draw(canvas)
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xffffffff.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            textSize = if (percent == 100) 36f else 54f
        }
        canvas.drawText(percent?.toString() ?: "–", x, 178f, text)
    }
}
