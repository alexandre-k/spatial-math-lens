package com.spatialmathlens.spike.render

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MeshInstancesResource
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Transform
import com.pico.spatial.core.math.Vector3
import com.spatialmathlens.spike.geometry.FieldGeometry

/**
 * 192 arrows drawn with GPU instancing: one cylinder entity for all shafts and one cone
 * entity for all heads, each carrying a MeshInstancesResource (ModelComponent.meshInstances).
 */
class ArrowField private constructor(
    val root: Entity,
    private val shafts: MeshInstancesResource,
    private val heads: MeshInstancesResource,
) {
    /** Re-poses every instance. Used by the animate stress test. */
    fun update(phase: Float) {
        FieldGeometry.arrows(phase).forEachIndexed { n, arrow ->
            shafts.update(shaftId(n), arrow.shaft.toTransform())
            heads.update(headId(n), arrow.head.toTransform())
        }
    }

    companion object {
        private fun shaftId(n: Int) = "shaft_$n"

        private fun headId(n: Int) = "head_$n"

        fun create(): ArrowField {
            val arrows = FieldGeometry.arrows()
            val shafts =
                MeshInstancesResource.create(
                    name = "arrow_shafts",
                    list =
                        arrows.mapIndexed { n, a ->
                            MeshInstancesResource.Instance(shaftId(n), a.shaft.toTransform())
                        },
                )
            val heads =
                MeshInstancesResource.create(
                    name = "arrow_heads",
                    list =
                        arrows.mapIndexed { n, a ->
                            MeshInstancesResource.Instance(headId(n), a.head.toTransform())
                        },
                )

            val color = Color4(0.95f, 0.45f, 0.2f, 1f)
            // Unit primitives: the instance scale sets the real radius and length.
            val shaftEntity =
                ModelEntity(MeshResource.createCylinder(height = 1f, radius = 1f), unlit(color)).apply {
                    setName("ArrowShafts")
                    components[ModelComponent::class.java]?.meshInstances = shafts
                }
            val headEntity =
                ModelEntity(MeshResource.createCone(height = 1f, radius = 1f), unlit(color)).apply {
                    setName("ArrowHeads")
                    components[ModelComponent::class.java]?.meshInstances = heads
                }
            val root =
                Entity().apply {
                    setName("ArrowField")
                    addChild(shaftEntity)
                    addChild(headEntity)
                }
            return ArrowField(root, shafts, heads)
        }

        fun unlit(color: Color4): UnlitMaterial =
            UnlitMaterial.create().apply { setBaseColor(color) }
    }
}

/** Rotation shared by arrows and axis tips: roll −90° lays +Y onto +X, then yaw. */
fun arrowRotation(yawDegrees: Float): EulerAngles =
    EulerAngles(pitch = 0f, yaw = yawDegrees, roll = -90f)

fun FieldGeometry.ArrowPart.toTransform(): Transform =
    Transform(
        Vector3(x, y, z),
        arrowRotation(yawDegrees),
        Vector3(scaleRadius, scaleLength, scaleRadius),
    )
