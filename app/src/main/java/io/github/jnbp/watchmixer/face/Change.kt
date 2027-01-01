package io.github.jnbp.watchmixer.face

import java.util.Locale

/** How a movement gains and loses speed, under the names of the watch face format. */
enum class Ease {
    LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, OVERSHOOT;

    /** So far is the movement at [u], both from 0 to 1. */
    fun at(u: Float): Float = when (this) {
        LINEAR -> u
        EASE_IN -> u * u * u
        EASE_OUT -> 1 - (1 - u) * (1 - u) * (1 - u)
        EASE_IN_OUT -> u * u * (3 - 2 * u)
        OVERSHOOT -> 1 + 2.4f * (u - 1) * (u - 1) * (u - 1) + 1.4f * (u - 1) * (u - 1)
    }

    /** The same as an expression for the watch. */
    fun term(u: String): String = when (this) {
        LINEAR -> u
        EASE_IN -> "$u * $u * $u"
        EASE_OUT -> "1 - (1 - $u) * (1 - $u) * (1 - $u)"
        EASE_IN_OUT -> "$u * $u * (3 - 2 * $u)"
        OVERSHOOT -> "1 + 2.4 * ($u - 1) * ($u - 1) * ($u - 1) + 1.4 * ($u - 1) * ($u - 1)"
    }
}

/** The layers of a watch that move by themselves, from the lowest to the highest. */
enum class Sheet { GROUND, MARKS, HANDS }

/** What moves. [X] and [Y] count in dials, [ALPHA] and the scales from 0 to 1, and [ANGLE] in degrees. */
enum class Target(val key: String) { X("x"), Y("y"), SCALE_X("scaleX"), SCALE_Y("scaleY"), ANGLE("angle"), ALPHA("alpha") }

/** One [target] goes [from] one value [to] another, between [start] and [end] of the whole change, which count from 0 to 1. */
data class Move(val target: Target, val from: Float, val to: Float, val start: Float = 0f, val end: Float = 1f, val ease: Ease = Ease.EASE_IN_OUT) {
    fun at(t: Float): Float = from + (to - from) * ease.at(((t - start) / (end - start)).coerceIn(0f, 1f))

    /** The value as the watch works it out while the change runs, [seconds] long from the full minute on. */
    fun term(seconds: Float, unit: Float): String {
        fun n(value: Float) = String.format(Locale.ROOT, "%.4f", value)
        val u = "clamp(([SECOND_MILLISECOND] - ${n(start * seconds)}) / ${n((end - start) * seconds)}, 0, 1)"
        return "${n(from * unit)} + (${n((to - from) * unit)}) * (${ease.term(u)})"
    }
}

/** A hole through which the new look is seen. Together they uncover all of it. All lengths count in dials. */
sealed interface Hole {
    val move: List<Move>

    /** A disc around the centre. */
    data class Round(override val move: List<Move>) : Hole

    /** A ring around the centre, [width] wide. */
    data class Hoop(val r: Float, val width: Float, override val move: List<Move>) : Hole

    /** A slice from the centre, in degrees from the top. */
    data class Wedge(val from: Float, val to: Float, override val move: List<Move>) : Hole

    /** A strip across the whole dial, [height] high. */
    data class Strip(val y: Float, val height: Float, override val move: List<Move>) : Hole
}

/**
 * How one look gives way to the next when the watch changes it by itself. Every kind is made only of movements the
 * watch face format knows, so that the phone shows just what the watch does.
 */
enum class Change(val seconds: Float) {
    IRIS(1f) {
        override fun holes() = listOf(Hole.Round(grow(0f, 1f, 0.02f, 1f, Ease.EASE_OUT)))
        override fun old(sheet: Sheet) = grow(1f, 1.12f, ease = Ease.EASE_OUT)
        override fun new(sheet: Sheet) = grow(1.3f, 1f, ease = Ease.EASE_OUT)
    },
    SWEEP(1.5f) {
        override fun holes() = List(SLICES) { index ->
            val step = 360f / SLICES
            val start = index * 0.94f / SLICES
            // They lie over each other a little, so that no seam shows.
            Hole.Wedge(index * step - 0.6f, (index + 1) * step + 0.6f, listOf(Move(Target.ALPHA, 0f, 1f, start, start + 0.06f, Ease.LINEAR)))
        }
    },
    CURTAIN(1f) {
        override fun holes() = listOf(Hole.Strip(0f, 1f, listOf(Move(Target.SCALE_X, 0f, 1f))))
    },
    BLINDS(1.2f) {
        override fun holes() = List(STRIPS) { index ->
            Hole.Strip(index.toFloat() / STRIPS, 1f / STRIPS + 0.004f, listOf(Move(Target.SCALE_Y, 0f, 1f, index * 0.07f, index * 0.07f + 0.5f, Ease.EASE_OUT)))
        }
    },
    RINGS(1.2f) {
        override fun holes() = List(HOOPS) { index ->
            val width = 0.5f / HOOPS
            val start = index * 0.09f
            Hole.Hoop(0.5f - (index + 0.5f) * width, width + 0.006f, listOf(Move(Target.ALPHA, 0f, 1f, start, start + 0.26f, Ease.LINEAR)))
        }
    },
    APART(1.8f) {
        override val backdrop = true
        override fun old(sheet: Sheet) = listOf(
            Move(Target.Y, 0f, height(sheet), 0f, 0.3f), Move(Target.SCALE_X, 1f, 0.7f, 0f, 0.3f), Move(Target.SCALE_Y, 1f, 0.38f, 0f, 0.3f),
            Move(Target.X, 0f, 1.1f, leaves(sheet), leaves(sheet) + 0.17f),
        )

        override fun new(sheet: Sheet) = listOf(
            Move(Target.Y, height(sheet), 0f, 0.68f, 1f), Move(Target.SCALE_X, 0.7f, 1f, 0.68f, 1f), Move(Target.SCALE_Y, 0.38f, 1f, 0.68f, 1f),
            Move(Target.X, -1.1f, 0f, leaves(sheet), leaves(sheet) + 0.17f),
        )

        private fun height(sheet: Sheet) = (1 - sheet.ordinal) * 0.23f
        private fun leaves(sheet: Sheet) = 0.3f + sheet.ordinal * 0.085f
    },
    TURN(1.4f) {
        override fun old(sheet: Sheet) = when (sheet) {
            Sheet.GROUND -> emptyList()
            Sheet.MARKS -> grow(1f, 1.7f, 0f, 0.6f) + Move(Target.ANGLE, 0f, 80f, 0f, 0.6f) + Move(Target.ALPHA, 1f, 0f, 0.25f, 0.55f, Ease.LINEAR)
            Sheet.HANDS -> listOf(Move(Target.ANGLE, 0f, 360f), Move(Target.ALPHA, 1f, 0f, 0.4f, 0.6f, Ease.LINEAR))
        }

        override fun new(sheet: Sheet) = when (sheet) {
            Sheet.GROUND -> listOf(Move(Target.ALPHA, 0f, 1f, 0.25f, 0.65f))
            Sheet.MARKS -> grow(0.45f, 1f, 0.35f, 1f, Ease.OVERSHOOT) + Move(Target.ANGLE, -80f, 0f, 0.35f, 1f, Ease.OVERSHOOT) + Move(Target.ALPHA, 0f, 1f, 0.38f, 0.6f, Ease.LINEAR)
            Sheet.HANDS -> listOf(Move(Target.ANGLE, -360f, 0f), Move(Target.ALPHA, 0f, 1f, 0.4f, 0.6f, Ease.LINEAR))
        }
    },
    DIVE(1.3f) {
        override fun old(sheet: Sheet) = grow(1f, 0.65f, 0f, 0.55f) + Move(Target.ALPHA, 1f, 0f, 0f, 0.55f)
        override fun new(sheet: Sheet): List<Move> {
            val start = 0.22f + sheet.ordinal * 0.16f
            return grow(1.4f, 1f, start, start + 0.44f, Ease.EASE_OUT) + Move(Target.ALPHA, 0f, 1f, start, start + 0.44f, Ease.EASE_OUT)
        }
    },
    FLIP(1.1f) {
        override fun old(sheet: Sheet) = listOf(Move(Target.SCALE_X, 1f, 0f, 0f, 0.5f, Ease.EASE_IN))
        override fun new(sheet: Sheet) = listOf(Move(Target.SCALE_X, 0f, 1f, 0.5f, 1f, Ease.EASE_OUT))
    },
    SLIDE(1f) {
        override fun old(sheet: Sheet) = listOf(Move(Target.X, 0f, -1f))
        override fun new(sheet: Sheet) = listOf(Move(Target.X, 1f, 0f))
    },
    NONE(0f);

    /** How the sheets of the look that leaves move, which lies below. */
    open fun old(sheet: Sheet): List<Move> = emptyList()

    /** How the sheets of the look that comes move. In the end they are all at rest. */
    open fun new(sheet: Sheet): List<Move> = emptyList()

    /** Where the new look shows through, or nothing if it is there as a whole. */
    open fun holes(): List<Hole> = emptyList()

    /** Dark hands would be lost on black once the dials have left. */
    open val backdrop: Boolean = false

    companion object {
        const val BACKDROP = "#5c6660"
        private const val SLICES = 36
        private const val STRIPS = 8
        private const val HOOPS = 9

        private fun grow(from: Float, to: Float, start: Float = 0f, end: Float = 1f, ease: Ease = Ease.EASE_IN_OUT) =
            listOf(Move(Target.SCALE_X, from, to, start, end, ease), Move(Target.SCALE_Y, from, to, start, end, ease))
    }
}

/** At full [hour] on these [days], with 1 for Sunday, the look [before] gives way to another, by day or by [night]. */
data class Switch(val hour: Int, val days: List<Int>, val before: Int, val beforeAtNight: Boolean, val after: Int, val night: Boolean)
