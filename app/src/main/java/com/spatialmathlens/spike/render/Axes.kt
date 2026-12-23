package com.spatialmathlens.spike.render

import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.MeshVertexAttribute
import com.pico.spatial.core.ecs.resource.MeshVertexAttributeType
import com.pico.spatial.core.ecs.resource.PrimitiveType
import com.pico.spatial.core.ecs.resource.RawMesh
import com.pico.spatial.core.ecs.resource.RawMeshDescriptorBuilder
import com.pico.spatial.core.ecs.resource.RawMeshStreamAttribute
import com.pico.spatial.core.ecs.resource.RawMeshStreamLayout
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.spatialmathlens.spike.geometry.FieldGeometry
import com.spatialmathlens.spike.geometry.SurfaceGeometry

/**
 * Three axis lines drawn as one RawMesh with PrimitiveType.LINES, split into three sub-meshes so
 * each axis gets its own material (red x, green y, blue z). This avoids relying on vertex colors.
 *
 * A small cone sits at the positive end of each axis, posed with the same rotation function as
 * the arrows. If the cones point outward along their lines, arrow orientation is correct.
 */
object Axes {
    private val RED = Color4(0.9f, 0.2f, 0.2f, 1f)
    private val GREEN = Color4(0.2f, 0.85f, 0.3f, 1f)
    private val BLUE = Color4(0.25f, 0.45f, 0.95f, 1f)

    fun create(): Entity {
        val lx = SurfaceGeometry.XY_SCALE * 1.15f // math x -> render +X
        val ly = SurfaceGeometry.XY_SCALE * 1.15f // math y -> render −Z
        val lz = SurfaceGeometry.Z_SCALE * 1.4f // math z -> render +Y

        // Vertex pairs: math x, math y, math z axes.
        val positions =
            floatArrayOf(
                -lx, 0f, 0f, lx, 0f, 0f,
                0f, 0f, ly, 0f, 0f, -ly,
                0f, -lz, 0f, 0f, lz, 0f,
            )
        val indices = shortArrayOf(0, 1, 2, 3, 4, 5)

        val mesh =
            RawMeshDescriptorBuilder().use { builder ->
                builder
                    .streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = 12))
                    .streamAttribute(
                        RawMeshStreamAttribute(MeshVertexAttribute.POSITION, MeshVertexAttributeType.FLOAT3)
                    )
                    .vertexCount(6)
                    .indexCount(6)
                    .boundingBox(BoundingBox(Vector3.ZERO, Vector3(lx, lz, ly)))
                    .addSubMesh(0, 2, materialIndex = 0, name = "x", primitiveType = PrimitiveType.LINES)
                    .addSubMesh(2, 2, materialIndex = 1, name = "y", primitiveType = PrimitiveType.LINES)
                    .addSubMesh(4, 2, materialIndex = 2, name = "z", primitiveType = PrimitiveType.LINES)
                    .build()
                    .use { descriptor ->
                        RawMesh.create(descriptor).use { raw ->
                            raw.populateVertexBuffer(bufferSlot = 0) { buffer ->
                                positions.forEachIndexed { i, v -> buffer.putFloat(i * 4, v) }
                                true
                            }
                            raw.populateIndicesBuffer { buffer ->
                                indices.forEachIndexed { i, v -> buffer.putShort(i * 2, v) }
                                true
                            }
                            MeshResource.createWithRawMesh(raw, "axes")
                        }
                    }
            }

        val lines =
            ModelEntity(
                    mesh,
                    arrayOf<Material>(
                        ArrowField.unlit(RED),
                        ArrowField.unlit(GREEN),
                        ArrowField.unlit(BLUE),
                    ),
                )
                .apply { setName("AxisLines") }

        val root =
            Entity().apply {
                setName("Axes")
                addChild(lines)
                // +x tip: direction (1, 0, 0)
                addChild(tip(RED, Vector3(lx, 0f, 0f), arrowRotation(FieldGeometry.yawDegrees(1f, 0f))))
                // +y tip: math +y is render −Z, direction (0, 0, −1)
                addChild(tip(GREEN, Vector3(0f, 0f, -ly), arrowRotation(FieldGeometry.yawDegrees(0f, -1f))))
                // +z tip: render +Y, no rotation needed for a +Y cone
                addChild(tip(BLUE, Vector3(0f, lz, 0f), EulerAngles()))
            }
        return root
    }

    private fun tip(color: Color4, position: Vector3, rotation: EulerAngles): Entity =
        ModelEntity(
                MeshResource.createCone(
                    height = FieldGeometry.HEAD_LENGTH,
                    radius = FieldGeometry.HEAD_RADIUS,
                ),
                ArrowField.unlit(color),
            )
            .apply {
                components[TransformComponent::class.java]?.apply {
                    setPosition(position)
                    setEulerAngles(rotation)
                }
            }
}
