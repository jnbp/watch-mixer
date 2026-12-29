package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.ui.Material
import io.github.jnbp.watchmixer.ui.Pose
import io.github.jnbp.watchmixer.ui.Surfaces
import io.github.jnbp.watchmixer.ui.View3d
import io.github.jnbp.watchmixer.ui.WatchBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchBodyTest {
    private val pose = Pose(x = 0.3f, y = -0.2f, z = -1f, pitch = -0.6f, yaw = 0.7f, scale = 0.8f)

    /** The flat drawings and the case have to end up in the same place. */
    @Test
    fun drawingsLieOnTheWatch() {
        val view = View3d(pose, 500f, 400f, 200f)
        val m = view.plane(0.4f, 94f)
        for ((u, v) in listOf(0f to 0f, 94f to 0f, 0f to -94f, -40f to 70f)) {
            val w = m[6] * u + m[7] * v + m[8]
            val x = u / 94
            val y = -v / 94
            val z = view.worldZ(x, y, 0.4f)
            assertEquals(view.screenX(view.worldX(x, 0.4f), z), (m[0] * u + m[1] * v + m[2]) / w, 0.05f)
            assertEquals(view.screenY(view.worldY(x, y, 0.4f), z), (m[3] * u + m[4] * v + m[5]) / w, 0.05f)
        }
    }

    @Test
    fun everySideOfTheWatchIsDrawn() {
        for (yaw in listOf(0f, 0.8f, 1.6f, 2.4f, 3.1f)) {
            var triangles = 0
            val out = object : Surfaces {
                override fun triangles(points: FloatArray, colors: IntArray, indices: ShortArray, count: Int) {
                    assertTrue(points.all { it.isFinite() })
                    triangles += count / 3
                }

                override fun edge(x1: Float, y1: Float, x2: Float, y2: Float, color: Int) = Unit
            }
            val view = View3d(pose.copy(yaw = yaw), 500f, 400f, 200f)
            val material = Material(0x808080, metal = true)
            WatchBody().run {
                behind(view, material, material, out)
                before(view, material, material, out)
            }
            assertTrue("$triangles triangles at $yaw", triangles > 300)
        }
    }
}
