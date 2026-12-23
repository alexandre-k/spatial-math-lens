package com.spatialmathlens.spike.geometry

import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldGeometryTest {
    /**
     * Applies EulerAngles(pitch = 0, yaw, roll = −90) to +Y the way the SDK docs describe it:
     * extrinsic roll about Z, then yaw about Y, right-handed.
     */
    private fun rotateUp(yawDegrees: Float): FloatArray {
        val roll = Math.toRadians(-90.0)
        // Roll about Z applied to (0, 1, 0)
        val x1 = -sin(roll)
        val y1 = cos(roll)
        val z1 = 0.0
        val yaw = Math.toRadians(yawDegrees.toDouble())
        // Yaw about Y: x' = x cos + z sin, z' = −x sin + z cos
        val x2 = x1 * cos(yaw) + z1 * sin(yaw)
        val z2 = -x1 * sin(yaw) + z1 * cos(yaw)
        return floatArrayOf(x2.toFloat(), y1.toFloat(), z2.toFloat())
    }

    @Test
    fun countIsAboutTwoHundred() {
        assertEquals(192, FieldGeometry.arrows().size)
        assertEquals(FieldGeometry.ARROW_COUNT, FieldGeometry.arrows().size)
    }

    @Test
    fun yawTurnsUpVectorOntoArrowDirection() {
        val dirs = listOf(1f to 0f, 0f to -1f, -1f to 0f, 0f to 1f, 0.6f to 0.8f)
        for ((dx, dz) in dirs) {
            val v = rotateUp(FieldGeometry.yawDegrees(dx, dz))
            assertEquals(dx, v[0], 1e-5f)
            assertEquals(0f, v[1], 1e-5f)
            assertEquals(dz, v[2], 1e-5f)
        }
    }

    @Test
    fun fieldIsCounterClockwiseRotation() {
        val f = FieldGeometry.field(1f, 0f)
        assertEquals(0f, f[0], 1e-6f)
        assertEquals(1f, f[1], 1e-6f)
    }

    @Test
    fun headSitsAheadOfShaft() {
        FieldGeometry.arrows().forEach { arrow ->
            val v = rotateUp(arrow.shaft.yawDegrees)
            val dx = arrow.head.x - arrow.shaft.x
            val dz = arrow.head.z - arrow.shaft.z
            assertTrue(dx * v[0] + dz * v[2] > 0f)
            assertTrue(arrow.shaft.scaleLength > 0f)
        }
    }

    @Test
    fun arrowsStayInsideTheGraph() {
        val limit = SurfaceGeometry.XY_SCALE * 1.2f
        FieldGeometry.arrows(phase = 1.3f).forEach { a ->
            assertTrue(kotlin.math.abs(a.head.x) < limit && kotlin.math.abs(a.head.z) < limit)
        }
    }
}
