package com.spatialmathlens.spike.geometry

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfaceGeometryTest {
    private fun vertices(a: Float): ByteBuffer {
        val buffer =
            ByteBuffer.allocateDirect(SurfaceGeometry.VERTEX_COUNT * SurfaceGeometry.STRIDE)
                .order(ByteOrder.nativeOrder())
        SurfaceGeometry.writeVertices(buffer, a)
        return buffer
    }

    private fun position(buffer: ByteBuffer, i: Int, j: Int): FloatArray {
        val base = (j * SurfaceGeometry.GRID + i) * SurfaceGeometry.STRIDE
        return FloatArray(3) { buffer.getFloat(base + it * 4) }
    }

    private fun normal(buffer: ByteBuffer, i: Int, j: Int): FloatArray {
        val base = (j * SurfaceGeometry.GRID + i) * SurfaceGeometry.STRIDE + SurfaceGeometry.OFFSET_NORMAL
        return FloatArray(3) { buffer.getFloat(base + it * 4) }
    }

    @Test
    fun indicesStayInRangeAndFitSixteenBits() {
        val idx = SurfaceGeometry.indices()
        assertEquals(63 * 63 * 6, idx.size)
        idx.forEach { v ->
            val u = v.toInt() and 0xFFFF
            assertTrue(u < SurfaceGeometry.VERTEX_COUNT)
        }
    }

    @Test
    fun writesExactlyTheBufferSize() {
        // Any put past capacity throws, so a full write proves the layout fits.
        vertices(0.7f)
    }

    @Test
    fun cornerHeightMatchesFormula() {
        val a = 0.4f
        val p = position(vertices(a), 63, 63) // x = 1, y = 1
        assertEquals(SurfaceGeometry.XY_SCALE, p[0], 1e-6f)
        assertEquals((a + SurfaceGeometry.B) * SurfaceGeometry.Z_SCALE, p[1], 1e-6f)
        assertEquals(-SurfaceGeometry.XY_SCALE, p[2], 1e-6f)
    }

    @Test
    fun heightIsClippedAndInsideBounds() {
        val buffer = vertices(1f) // corner z = 1.5, clipped to 1
        val he = SurfaceGeometry.halfExtent
        for (j in 0 until SurfaceGeometry.GRID) for (i in 0 until SurfaceGeometry.GRID) {
            val p = position(buffer, i, j)
            assertTrue(kotlin.math.abs(p[0]) <= he[0])
            assertTrue(kotlin.math.abs(p[1]) <= he[1])
            assertTrue(kotlin.math.abs(p[2]) <= he[2])
        }
        assertEquals(SurfaceGeometry.Z_SCALE, position(buffer, 63, 63)[1], 1e-6f)
    }

    @Test
    fun normalsAreUnitAndMatchSlope() {
        val a = 0.6f
        val buffer = vertices(a)
        // Numerical slope along render X at a mid-grid vertex vs. the analytic normal.
        val i = 40
        val j = 20
        val p0 = position(buffer, i, j)
        val p1 = position(buffer, i + 1, j)
        val p_1 = position(buffer, i - 1, j)
        val slopeX = (p1[1] - p_1[1]) / (p1[0] - p_1[0])
        val n = normal(buffer, i, j)
        val len = kotlin.math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
        assertEquals(1f, len, 1e-4f)
        assertEquals(-slopeX, n[0] / n[1], 1e-2f)
        assertTrue(p0[1].isFinite())
    }

    @Test
    fun colorRampEndsAreDistinct() {
        val low = SurfaceGeometry.heightColor(0f)
        val high = SurfaceGeometry.heightColor(1f)
        assertTrue(!low.contentEquals(high))
    }
}
