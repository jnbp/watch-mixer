package io.github.jnbp.watchmixer.face

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Calculates with colours as "#rrggbb", without Android. */
object Colors {
    /** How clearly two colours differ in brightness, from 1 to 21, as the accessibility guidelines define it. */
    fun contrast(first: String, second: String): Float {
        val (a, b) = light(first) to light(second)
        return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
    }

    /** Black or white, whichever is easier to read on [color]. */
    fun readable(color: String): String = if (contrast(color, "#ffffff") > contrast(color, "#000000")) "#ffffff" else "#000000"

    /** Hue from 0 to 360, saturation and brightness from 0 to 1. */
    fun toHsv(color: String): FloatArray = hsv(color.substring(1, 3).toInt(16), color.substring(3, 5).toInt(16), color.substring(5, 7).toInt(16))

    fun fromHsv(hue: Float, saturation: Float, brightness: Float): String {
        fun channel(offset: Float): Int {
            val k = (offset + hue / 60) % 6
            return ((brightness - brightness * saturation * max(0f, min(min(k, 4 - k), 1f))) * 255 + 0.5f).toInt().coerceIn(0, 255)
        }
        return hex(channel(5f), channel(3f), channel(1f))
    }

    /**
     * The colours of a photo, given as [points] of 0xrrggbb: the most frequent one for the dial, a
     * clear counterpart for everything on it, and the most vivid other one as the accent.
     */
    fun ofPhoto(points: IntArray): Palette {
        class Heap(var red: Int = 0, var green: Int = 0, var blue: Int = 0, var count: Int = 0) {
            val color get() = hex(red / count, green / count, blue / count)
        }

        val heaps = mutableMapOf<Int, Heap>()
        for (point in points) {
            val (red, green, blue) = Triple(point shr 16 and 255, point shr 8 and 255, point and 255)
            heaps.getOrPut((red shr 5 shl 6) or (green shr 5 shl 3) or (blue shr 5)) { Heap() }.also { it.red += red; it.green += green; it.blue += blue; it.count++ }
        }
        val sorted = heaps.values.sortedByDescending { it.count }
        // A dial of medium brightness leaves no room for contrast, so it moves to one of the two sides.
        val (hue, saturation, brightness) = toHsv(sorted.first().color)
        val dark = light(sorted.first().color) < 0.3f
        val dial = if (dark) fromHsv(hue, min(saturation, 0.7f), min(brightness, 0.24f)) else fromHsv(hue, min(saturation, 0.16f), max(brightness, 0.92f))
        // Grey stays grey.
        fun tinted(saturation: Float, from: Float, to: Float) = if (saturation < 0.06f) 0f else saturation.coerceIn(from, to)
        val ink = if (dark) fromHsv(hue, tinted(saturation, 0.08f, 0.08f), 0.96f) else fromHsv(hue, tinted(saturation, 0.3f, 0.6f), 0.18f)
        val vivid = sorted.filter { it.count >= points.size / 200 }.maxByOrNull { heap ->
            val (h, s, v) = toHsv(heap.color)
            val apart = abs(h - hue).let { min(it, 360 - it) } / 180
            s * v * (0.4f + apart)
        } ?: sorted.first()
        val (accentHue, accentSaturation, _) = toHsv(vivid.color)
        val accent = listOf(0.85f, 0.7f, 0.55f, 0.95f, 0.4f).map { fromHsv(accentHue, tinted(accentSaturation, 0.35f, 0.75f), it) }
        return Palette(dial, ink, accent.firstOrNull { contrast(it, dial) >= 3f } ?: accent.maxBy { contrast(it, dial) })
    }

    private fun light(color: String): Float {
        fun channel(at: Int): Float {
            val value = color.substring(at, at + 2).toInt(16) / 255f
            return if (value <= 0.04045f) value / 12.92f else ((value + 0.055f) / 1.055f).pow(2.4f)
        }
        return 0.2126f * channel(1) + 0.7152f * channel(3) + 0.0722f * channel(5)
    }

    private fun hsv(red: Int, green: Int, blue: Int): FloatArray {
        val top = maxOf(red, green, blue)
        val range = (top - minOf(red, green, blue)).toFloat()
        val hue = when {
            range == 0f -> 0f
            top == red -> 60 * (((green - blue) / range + 6) % 6)
            top == green -> 60 * ((blue - red) / range + 2)
            else -> 60 * ((red - green) / range + 4)
        }
        return floatArrayOf(hue, if (top == 0) 0f else range / top, top / 255f)
    }

    private fun hex(red: Int, green: Int, blue: Int) = "#%02x%02x%02x".format(Locale.ROOT, red, green, blue)
}
