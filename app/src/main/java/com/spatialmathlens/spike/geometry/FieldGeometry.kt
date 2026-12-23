package com.spatialmathlens.spike.geometry

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin layout for the test vector field F(x, y, z) = (−y, x, 0), drawn as arrows on
 * an 8×8 grid in 3 horizontal layers (192 arrows). No PICO SDK types here.
 *
 * Each arrow is a shaft (unit cylinder, scaled) plus a head (unit cone, scaled). The SDK side
 * turns [ArrowPart] values into GPU instance transforms.
 *
 * Orientation: both primitives are assumed to point along local +Y. Rotation is
 * EulerAngles(pitch = 0, yaw = [yawDegrees], roll = −90). Roll −90° lays +Y onto +X, then the yaw
 * turns +X toward the arrow direction. This assumes the SDK's right-handed convention; the
 * axis-tip cones in the app use the same function, so if they point out along their axis
 * lines, the arrows are right too.
 */
object FieldGeometry {
    const val GRID = 8
    const val LAYERS = 3
    const val ARROW_COUNT = GRID * GRID * LAYERS

    /** Math z of each layer; render height = z · SurfaceGeometry.Z_SCALE. */
    val layerZ = floatArrayOf(-0.8f, 0f, 0.8f)

    const val MAX_LENGTH = 0.05f // meters, whole arrow
    const val MIN_LENGTH_FRACTION = 0.3f
    const val HEAD_LENGTH = 0.014f
    const val HEAD_RADIUS = 0.007f
    const val SHAFT_RADIUS = 0.0025f

    /** A positioned, oriented, scaled instance of a unit primitive. */
    data class ArrowPart(
        val x: Float,
        val y: Float,
        val z: Float,
        val yawDegrees: Float,
        val scaleRadius: Float,
        val scaleLength: Float,
    )

    data class Arrow(val shaft: ArrowPart, val head: ArrowPart)

    /** Grid coordinate for index in [0, GRID): cell centers in [-1, 1], never 0. */
    fun gridCoord(index: Int): Float = -1f + (2f * index + 1f) / GRID

    /** F = (−y, x) rotated by [phase] radians (phase animates the stress test). */
    fun field(x: Float, y: Float, phase: Float = 0f): FloatArray {
        val fx = -y
        val fy = x
        val c = cos(phase)
        val s = sin(phase)
        return floatArrayOf(fx * c - fy * s, fx * s + fy * c)
    }

    /** Yaw in degrees that turns +X toward render direction (dx, 0, dz). */
    fun yawDegrees(dx: Float, dz: Float): Float = (atan2(-dz, dx) * 180.0 / PI).toFloat()

    fun arrows(phase: Float = 0f): List<Arrow> {
        val maxMag = sqrt(2f) * gridCoord(GRID - 1)
        val out = ArrayList<Arrow>(ARROW_COUNT)
        for (layer in 0 until LAYERS) {
            val renderY = layerZ[layer] * SurfaceGeometry.Z_SCALE
            for (j in 0 until GRID) {
                val y = gridCoord(j)
                for (i in 0 until GRID) {
                    val x = gridCoord(i)
                    val f = field(x, y, phase)
                    val mag = sqrt(f[0] * f[0] + f[1] * f[1])
                    // Math (fx, fy, 0) -> render (fx, 0, −fy).
                    val dx = f[0] / mag
                    val dz = -f[1] / mag
                    val length = MAX_LENGTH * max(MIN_LENGTH_FRACTION, mag / maxMag)
                    val shaftLength = max(0.001f, length - HEAD_LENGTH)
                    val yaw = yawDegrees(dx, dz)

                    // Arrow is centered on its grid point.
                    val cx = x * SurfaceGeometry.XY_SCALE
                    val cz = -y * SurfaceGeometry.XY_SCALE
                    val bx = cx - dx * length / 2f
                    val bz = cz - dz * length / 2f

                    val shaft =
                        ArrowPart(
                            x = bx + dx * shaftLength / 2f,
                            y = renderY,
                            z = bz + dz * shaftLength / 2f,
                            yawDegrees = yaw,
                            scaleRadius = SHAFT_RADIUS,
                            scaleLength = shaftLength,
                        )
                    val head =
                        ArrowPart(
                            x = bx + dx * (shaftLength + HEAD_LENGTH / 2f),
                            y = renderY,
                            z = bz + dz * (shaftLength + HEAD_LENGTH / 2f),
                            yawDegrees = yaw,
                            scaleRadius = HEAD_RADIUS,
                            scaleLength = HEAD_LENGTH,
                        )
                    out.add(Arrow(shaft, head))
                }
            }
        }
        return out
    }
}
