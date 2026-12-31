package io.github.jnbp.watchmixer.ui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The layers a watch comes apart into, with their height above the case when it is fully open. */
enum class Part3d(val height: Float) { GROUND(0.35f), DIAL(0.85f), FIELDS(1.1f), HANDS(1.4f), GLASS(2.3f) }

/**
 * Where a drawn watch is and how it is turned. Its dial has the radius 1, x points right, y up and z
 * to the viewer. [explode] pulls the layers of the watch apart, from 0 to 1.
 */
data class Pose(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val pitch: Float = 0f,
    val yaw: Float = 0f,
    val scale: Float = 1f,
    val explode: Float = 0f,
    /** How much the screen of the watch covers the face, for the steps that show a message there. */
    val screen: Float = 0f,
    /** Lifts [liftFrom] and the layers above it, from 0 to 1. */
    val lift: Float = 0f,
    val liftFrom: Part3d = Part3d.HANDS,
) {
    fun height(part: Part3d): Float {
        val above = part.ordinal - liftFrom.ordinal
        // The lower layers land first, and the glass closes the watch.
        val late = part.ordinal.toFloat() / Part3d.entries.lastIndex
        return explode.pow(1 + 0.7f * (1 - late)) * part.height + if (above >= 0) lift * (0.4f + 0.22f * above) else 0f
    }

    /** The layers are clear of the case. */
    val open: Boolean get() = explode > 0.02f || lift > 0.08f
}

/** A [Pose] on a canvas: [unit] pixels are 1 at the place of the watch. */
class View3d(private val pose: Pose, private val centerX: Float, private val centerY: Float, private val unit: Float) {
    private val sinPitch = sin(pose.pitch)
    private val cosPitch = cos(pose.pitch)
    private val sinYaw = sin(pose.yaw)
    private val cosYaw = cos(pose.yaw)

    /** The dial shows its front. */
    val front: Boolean get() = turnedZ(0f, 0f, 1f) > 0f

    fun turnedX(x: Float, z: Float) = cosYaw * x + sinYaw * z
    fun turnedY(x: Float, y: Float, z: Float) = cosPitch * y - sinPitch * (cosYaw * z - sinYaw * x)
    fun turnedZ(x: Float, y: Float, z: Float) = sinPitch * y + cosPitch * (cosYaw * z - sinYaw * x)

    fun worldX(x: Float, z: Float) = turnedX(x, z) * pose.scale + pose.x
    fun worldY(x: Float, y: Float, z: Float) = turnedY(x, y, z) * pose.scale + pose.y
    fun worldZ(x: Float, y: Float, z: Float) = turnedZ(x, y, z) * pose.scale + pose.z

    fun screenX(worldX: Float, worldZ: Float) = centerX + unit * DISTANCE * worldX / (DISTANCE - worldZ)
    fun screenY(worldY: Float, worldZ: Float) = centerY - unit * DISTANCE * worldY / (DISTANCE - worldZ)

    /**
     * Lays a drawing onto the watch, [height] above the dial. The drawing has its centre at 0,0 and y
     * points down, [radius] is the edge of the dial. The nine values are those of an Android matrix.
     */
    fun plane(height: Float, radius: Float): FloatArray {
        val s = pose.scale / radius
        val ax = turnedX(1f, 0f) * s
        val ay = turnedY(1f, 0f, 0f) * s
        val az = turnedZ(1f, 0f, 0f) * s
        val by = -turnedY(0f, 1f, 0f) * s
        val bz = -turnedZ(0f, 1f, 0f) * s
        val cx = worldX(0f, height)
        val cy = worldY(0f, 0f, height)
        val depth = DISTANCE - worldZ(0f, 0f, height)
        val f = unit * DISTANCE
        return floatArrayOf(
            f * ax - centerX * az, -centerX * bz, f * cx + centerX * depth,
            -f * ay - centerY * az, -f * by - centerY * bz, -f * cy + centerY * depth,
            -az, -bz, depth,
        )
    }

    companion object {
        /** From the eye to the watch. */
        const val DISTANCE = 7.5f
    }
}

/** Takes the shaded parts of the watch, in the order in which they cover each other. */
interface Surfaces {
    /** Points as x, y pairs, a colour for each, and three indices for each triangle. */
    fun triangles(points: FloatArray, colors: IntArray, indices: ShortArray, count: Int)

    /** A line along the outline of a part. It smooths the edge, which plain triangles leave jagged. */
    fun edge(x1: Float, y1: Float, x2: Float, y2: Float, color: Int)
}

/** Lets the strap run out: nothing above [top] and below [bottom], all of it [length] further in. */
class Fade(private val top: Float, private val bottom: Float, private val length: Float) {
    fun at(y: Float): Float = min((y - top) / length, (bottom - y) / length).coerceIn(0f, 1f)
}

/** What a part of the watch is made of, as red, green and blue from 0 to 1. */
class Material(val red: Float, val green: Float, val blue: Float, val metal: Boolean) {
    constructor(color: Int, metal: Boolean) : this((color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f, metal)
}

/** The case and the strap of the drawn watch. The dial between them is drawn with [View3d.plane]. */
class WatchBody {
    private val case = lathe(OUTSIDE + INSIDE)
    private val lip = lathe(LIP)
    private val crown = crown()
    private val straps = listOf(strap(1f), strap(-1f))

    /** Everything that lies behind the dial. */
    fun behind(view: View3d, metal: Material, strap: Material, out: Surfaces, fade: Fade? = null) {
        if (!view.front) return
        straps.forEach { it.draw(view, strap, out, fade) }
        crown.draw(view, metal, out)
        case.draw(view, metal, out)
    }

    /** What covers the edge of the dial. Seen from behind, that is the whole watch. */
    fun before(view: View3d, metal: Material, strap: Material, out: Surfaces, fade: Fade? = null) {
        if (view.front) {
            lip.draw(view, metal, out)
        } else {
            lip.draw(view, metal, out)
            crown.draw(view, metal, out)
            case.draw(view, metal, out)
            straps.forEach { it.draw(view, strap, out, fade) }
        }
    }

    private companion object {
        const val AROUND = 72

        // Radius and height of the outline of the case, from the middle of its back to the front.
        val OUTSIDE = listOf(0f to -0.36f, 0.8f to -0.36f, 0.95f to -0.34f, 1.05f to -0.29f, 1.12f to -0.22f, 1.16f to -0.14f, 1.18f to -0.05f)
        val LIP = listOf(1.18f to -0.05f, 1.178f to 0f, 1.165f to 0.045f, 1.14f to 0.08f, 1.11f to 0.103f, 1.08f to 0.115f, 1.05f to 0.115f, 1.025f to 0.1f, 1.012f to 0.07f)
        val INSIDE = listOf(1.012f to 0.07f, 1.008f to -0.03f, 0f to -0.03f)

        fun lathe(outline: List<Pair<Float, Float>>): Grid {
            val grid = Grid(outline.size, AROUND + 1)
            outline.forEachIndexed { row, (r, z) ->
                val (r1, z1) = outline[max(row - 1, 0)]
                val (r2, z2) = outline[min(row + 1, outline.lastIndex)]
                val length = sqrt((r2 - r1).pow(2) + (z2 - z1).pow(2)).coerceAtLeast(1e-4f)
                for (column in 0..AROUND) {
                    val angle = column * 2 * PI.toFloat() / AROUND
                    grid.set(row, column, r * cos(angle), r * sin(angle), z, (z2 - z1) / length * cos(angle), (z2 - z1) / length * sin(angle), -(r2 - r1) / length)
                }
            }
            return grid.finish()
        }

        fun crown(): Grid {
            val outline = listOf(1.1f to 0.1f, 1.19f to 0.1f, 1.2f to 0.128f, 1.31f to 0.128f, 1.325f to 0.115f, 1.33f to 0.09f, 1.33f to 0f)
            val grid = Grid(outline.size, 37)
            outline.forEachIndexed { row, (x, r) ->
                val end = if (row >= 4) (row - 3) / 3f else 0f
                for (column in 0..36) {
                    val angle = column * 2 * PI.toFloat() / 36
                    val ridge = if (row in 2..3 && column % 2 == 1) 0.008f else 0f
                    grid.set(row, column, x, (r - ridge) * cos(angle), (r - ridge) * sin(angle) - 0.12f, end, (1 - end) * cos(angle), (1 - end) * sin(angle))
                }
            }
            return grid.finish()
        }

        /** One half of the strap, bent around a wrist. [side] is 1 for the upper half and -1 for the lower one. */
        fun strap(side: Float): Grid {
            // The outline across the strap as x, z and the direction it faces.
            val across = listOf(
                floatArrayOf(-1f, 0f, -1f, 0f), floatArrayOf(-0.97f, 0.7f, -0.7f, 0.7f), floatArrayOf(-0.88f, 1f, 0f, 1f), floatArrayOf(0.88f, 1f, 0f, 1f),
                floatArrayOf(0.97f, 0.7f, 0.7f, 0.7f), floatArrayOf(1f, 0f, 1f, 0f), floatArrayOf(0.97f, -0.7f, 0.7f, -0.7f), floatArrayOf(0.88f, -1f, 0f, -1f),
                floatArrayOf(-0.88f, -1f, 0f, -1f), floatArrayOf(-0.97f, -0.7f, -0.7f, -0.7f), floatArrayOf(-1f, 0f, -1f, 0f),
            )
            val along = 26
            val grid = Grid(along, across.size)
            for (row in 0 until along) {
                // The far end comes first, so what is nearer covers it.
                val length = 2.9f * (along - 1 - row) / (along - 1)
                val bend = length * 0.52f
                val radius = 1 / 0.52f
                val width = 0.72f * (1 - 0.24f * min(1f, length / 2.2f))
                across.forEachIndexed { column, (x, z, nx, nz) ->
                    val r = radius + z * 0.06f
                    grid.set(row, column, x * width, side * (0.93f + sin(bend) * r), -0.2f - radius + cos(bend) * r, nx, side * sin(bend) * nz, cos(bend) * nz)
                }
            }
            return grid.finish()
        }

        operator fun FloatArray.component4() = this[3]
    }
}

/** A bent net of points. Neighbouring points form its small faces. */
private class Grid(private val rows: Int, private val columns: Int) {
    private val places = FloatArray(rows * columns * 3)
    private val normals = FloatArray(rows * columns * 3)
    private val points = FloatArray(rows * columns * 2)
    private val colors = IntArray(rows * columns)
    private val facing = BooleanArray((rows - 1) * (columns - 1))
    private val indices = ShortArray((rows - 1) * (columns - 1) * 6)

    /** 1 or -1: which way round the points of a face go when it faces the viewer. */
    private var winding = 1f

    fun set(row: Int, column: Int, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
        val i = (row * columns + column) * 3
        places[i] = x; places[i + 1] = y; places[i + 2] = z
        val length = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
        normals[i] = nx / length; normals[i + 1] = ny / length; normals[i + 2] = nz / length
    }

    fun finish(): Grid {
        var sum = 0f
        for (row in 0 until rows - 1) for (column in 0 until columns - 1) {
            val a = (row * columns + column) * 3
            val b = a + 3
            val c = a + columns * 3
            val ux = places[b] - places[a]; val uy = places[b + 1] - places[a + 1]; val uz = places[b + 2] - places[a + 2]
            val vx = places[c] - places[a]; val vy = places[c + 1] - places[a + 1]; val vz = places[c + 2] - places[a + 2]
            sum += (uy * vz - uz * vy) * normals[a] + (uz * vx - ux * vz) * normals[a + 1] + (ux * vy - uy * vx) * normals[a + 2]
        }
        winding = if (sum >= 0) 1f else -1f
        return this
    }

    fun draw(view: View3d, material: Material, out: Surfaces, fade: Fade? = null) {
        for (i in 0 until rows * columns) {
            val x = places[i * 3]; val y = places[i * 3 + 1]; val z = places[i * 3 + 2]
            val wx = view.worldX(x, z); val wy = view.worldY(x, y, z); val wz = view.worldZ(x, y, z)
            points[i * 2] = view.screenX(wx, wz)
            points[i * 2 + 1] = view.screenY(wy, wz)
            val nx = normals[i * 3]; val ny = normals[i * 3 + 1]; val nz = normals[i * 3 + 2]
            colors[i] = shade(material, view.turnedX(nx, nz), view.turnedY(nx, ny, nz), view.turnedZ(nx, ny, nz), wx, wy, View3d.DISTANCE - wz)
            if (fade != null) colors[i] = (colors[i] and 0xffffff) or ((fade.at(points[i * 2 + 1]) * 255).toInt() shl 24)
        }
        var count = 0
        for (row in 0 until rows - 1) for (column in 0 until columns - 1) {
            val a = row * columns + column
            val d = a + columns + 1
            // The two diagonals tell the direction even where a face narrows to a triangle.
            val cross = (points[d * 2] - points[a * 2]) * (points[(d - 1) * 2 + 1] - points[(a + 1) * 2 + 1]) -
                (points[d * 2 + 1] - points[a * 2 + 1]) * (points[(d - 1) * 2] - points[(a + 1) * 2])
            val visible = -cross * winding > 0
            facing[row * (columns - 1) + column] = visible
            if (!visible) continue
            indices[count++] = a.toShort(); indices[count++] = (a + 1).toShort(); indices[count++] = d.toShort()
            indices[count++] = a.toShort(); indices[count++] = d.toShort(); indices[count++] = (d - 1).toShort()
        }
        if (count == 0) return
        // The faces cover the inner half of the lines.
        outline(out)
        out.triangles(points, colors, indices, count)
    }

    /** Lines where a visible face meets a hidden one or the end of the net. */
    private fun outline(out: Surfaces) {
        fun visible(row: Int, column: Int) = row in 0 until rows - 1 && facing[row * (columns - 1) + column]
        for (row in 0 until rows) for (column in 0 until columns - 1) {
            if (visible(row - 1, column) != visible(row, column)) line(row * columns + column, row * columns + column + 1, out)
        }
        for (row in 0 until rows - 1) for (column in 0 until columns - 1) {
            // The net is closed around, so the last column borders on the first.
            if (visible(row, column) != visible(row, (column + columns - 2) % (columns - 1))) line(row * columns + column, (row + 1) * columns + column, out)
        }
    }

    private fun line(a: Int, b: Int, out: Surfaces) = out.edge(points[a * 2], points[a * 2 + 1], points[b * 2], points[b * 2 + 1], colors[a])

    private fun shade(material: Material, nx: Float, ny: Float, nz: Float, x: Float, y: Float, distance: Float): Int {
        val length = sqrt(x * x + y * y + distance * distance)
        val vx = -x / length; val vy = -y / length; val vz = distance / length
        val facing = nx * vx + ny * vy + nz * vz
        var light: Float
        var shine: Float
        if (material.metal) {
            // A studio in the mirror: a large light above on the left, a narrow one on the right and a dark floor.
            val rx = 2 * facing * nx - vx; val ry = 2 * facing * ny - vy; val rz = 2 * facing * nz - vz
            val above = smooth(0.35f, 0.9f, -0.5f * rx + 0.72f * ry + 0.48f * rz)
            val beside = smooth(0.72f, 0.95f, 0.88f * rx - 0.1f * ry + 0.46f * rz)
            light = 0.2f + 0.24f * smooth(-0.9f, 0.9f, ry) + 0.72f * above + 0.45f * beside
            shine = 0.5f * above * above + 0.18f * beside
        } else {
            val sun = max(0f, -0.4f * nx + 0.52f * ny + 0.75f * nz)
            light = 0.46f + 0.86f * sun
            shine = 0.05f * (1 - abs(facing)).pow(3)
        }
        fun channel(value: Float) = ((value * light + shine).coerceIn(0f, 1f) * 255).toInt()
        return (255 shl 24) or (channel(material.red) shl 16) or (channel(material.green) shl 8) or channel(material.blue)
    }

    private fun smooth(from: Float, to: Float, value: Float): Float {
        val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }
}
