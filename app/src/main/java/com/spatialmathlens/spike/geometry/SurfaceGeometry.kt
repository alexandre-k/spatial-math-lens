package com.spatialmathlens.spike.geometry

import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin geometry for the test surface z = a·x² + b·y² on a [GRID]×[GRID] vertex grid.
 *
 * No PICO SDK types here, so this file is covered by plain JVM unit tests.
 *
 * Coordinates: math (x, y, z) maps to render space (X, Y, Z) = (x·s, z·t, −y·s), so the
 * math z axis points up (render +Y) and the frame stays right-handed.
 *
 * Vertex record, interleaved in one stream, [STRIDE] = 28 bytes:
 * - offset 0: POSITION, FLOAT3
 * - offset 12: NORMAL, FLOAT3
 * - offset 24: COLOR, UBYTE4 normalized (RGBA)
 */
object SurfaceGeometry {
    const val GRID = 64
    const val VERTEX_COUNT = GRID * GRID
    const val INDEX_COUNT = (GRID - 1) * (GRID - 1) * 6

    const val STRIDE = 28
    const val OFFSET_POSITION = 0
    const val OFFSET_NORMAL = 12
    const val OFFSET_COLOR = 24

    /** Math domain is x, y in [-DOMAIN, DOMAIN]. */
    const val DOMAIN = 1f

    /** Values of z are clipped to [-Z_CLIP, Z_CLIP]. */
    const val Z_CLIP = 1f

    /** Meters per math unit horizontally (s) and vertically (t). */
    const val XY_SCALE = 0.25f
    const val Z_SCALE = 0.15f

    /** Fixed coefficient b for this test; the slider drives a. */
    const val B = 0.5f

    /** Half-size of a box that holds every vertex for any a, b (used as the mesh bounds). */
    val halfExtent: FloatArray = floatArrayOf(XY_SCALE * 1.05f, Z_SCALE * 1.05f, XY_SCALE * 1.05f)

    fun indices(): ShortArray {
        require(VERTEX_COUNT <= 65535) { "grid too large for 16-bit indices" }
        val out = ShortArray(INDEX_COUNT)
        var k = 0
        for (j in 0 until GRID - 1) {
            for (i in 0 until GRID - 1) {
                val v00 = j * GRID + i
                val v10 = v00 + 1
                val v01 = v00 + GRID
                val v11 = v01 + 1
                out[k++] = v00.toShort()
                out[k++] = v10.toShort()
                out[k++] = v11.toShort()
                out[k++] = v00.toShort()
                out[k++] = v11.toShort()
                out[k++] = v01.toShort()
            }
        }
        return out
    }

    fun writeIndices(buffer: ByteBuffer, indices: ShortArray = indices()) {
        for (n in indices.indices) buffer.putShort(n * 2, indices[n])
    }

    fun mathCoord(index: Int): Float = -DOMAIN + 2f * DOMAIN * index / (GRID - 1)

    fun height(a: Float, b: Float, x: Float, y: Float): Float = a * x * x + b * y * y

    /**
     * Writes all [VERTEX_COUNT] records with absolute puts, as the SDK recommends.
     * The buffer must already be in native byte order (the SDK sets this).
     */
    fun writeVertices(buffer: ByteBuffer, a: Float, b: Float = B) {
        val s = XY_SCALE
        val t = Z_SCALE
        for (j in 0 until GRID) {
            val y = mathCoord(j)
            for (i in 0 until GRID) {
                val x = mathCoord(i)
                val z = height(a, b, x, y)
                val clipped = z > Z_CLIP || z < -Z_CLIP
                val zc = min(Z_CLIP, max(-Z_CLIP, z))

                val base = (j * GRID + i) * STRIDE
                // Position
                buffer.putFloat(base + OFFSET_POSITION, x * s)
                buffer.putFloat(base + OFFSET_POSITION + 4, zc * t)
                buffer.putFloat(base + OFFSET_POSITION + 8, -y * s)

                // Normal of Y = t·f(X/s, −Z/s) in render space: (−dY/dX, 1, −dY/dZ).
                var nx = 0f
                var ny = 1f
                var nz = 0f
                if (!clipped) {
                    nx = -2f * t * a * x / s
                    nz = 2f * t * b * y / s
                    val len = sqrt(nx * nx + ny * ny + nz * nz)
                    nx /= len
                    ny /= len
                    nz /= len
                }
                buffer.putFloat(base + OFFSET_NORMAL, nx)
                buffer.putFloat(base + OFFSET_NORMAL + 4, ny)
                buffer.putFloat(base + OFFSET_NORMAL + 8, nz)

                // Height color
                val rgb = heightColor((zc + Z_CLIP) / (2f * Z_CLIP))
                buffer.put(base + OFFSET_COLOR, rgb[0])
                buffer.put(base + OFFSET_COLOR + 1, rgb[1])
                buffer.put(base + OFFSET_COLOR + 2, rgb[2])
                buffer.put(base + OFFSET_COLOR + 3, 0xFF.toByte())
            }
        }
    }

    // Three-stop ramp (dark purple, teal, yellow), close to viridis.
    private val LOW = floatArrayOf(0.27f, 0.00f, 0.33f)
    private val MID = floatArrayOf(0.13f, 0.57f, 0.55f)
    private val HIGH = floatArrayOf(0.99f, 0.91f, 0.14f)

    /** Maps u in [0, 1] to RGB bytes. */
    fun heightColor(u: Float): ByteArray {
        val v = min(1f, max(0f, u))
        val (from, to, f) = if (v < 0.5f) Triple(LOW, MID, v * 2f) else Triple(MID, HIGH, (v - 0.5f) * 2f)
        return ByteArray(3) { c -> ((from[c] + (to[c] - from[c]) * f) * 255f + 0.5f).toInt().toByte() }
    }
}
