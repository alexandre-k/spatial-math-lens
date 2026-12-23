package com.spatialmathlens.spike.render

import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshIndexSizeType
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.MeshVertexAttribute
import com.pico.spatial.core.ecs.resource.MeshVertexAttributeType
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.RawMesh
import com.pico.spatial.core.ecs.resource.RawMeshDescriptorBuilder
import com.pico.spatial.core.ecs.resource.RawMeshStreamAttribute
import com.pico.spatial.core.ecs.resource.RawMeshStreamLayout
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.spatialmathlens.spike.geometry.SurfaceGeometry

/**
 * The 64×64 surface as one dynamic RawMesh (SDK 6.3.4 API reference: RawMeshDescriptorBuilder
 * with isDynamic(true), then MeshResource.updateRawMeshVertexBuffer for in-place rewrites).
 */
class SurfaceMesh private constructor(val mesh: MeshResource, val entity: ModelEntity) {

    /** Rewrites every vertex for coefficient [a]. Returns false if the SDK refused the update. */
    fun update(a: Float): Boolean =
        mesh.updateRawMeshVertexBuffer(bufferSlot = 0) { buffer ->
            SurfaceGeometry.writeVertices(buffer, a)
            true
        }

    companion object {
        fun create(initialA: Float): SurfaceMesh {
            val he = SurfaceGeometry.halfExtent
            val mesh =
                RawMeshDescriptorBuilder().use { builder ->
                    builder
                        .streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = SurfaceGeometry.STRIDE))
                        .streamAttribute(
                            RawMeshStreamAttribute(
                                MeshVertexAttribute.POSITION,
                                MeshVertexAttributeType.FLOAT3,
                                recordByteOffset = SurfaceGeometry.OFFSET_POSITION,
                            )
                        )
                        .streamAttribute(
                            RawMeshStreamAttribute(
                                MeshVertexAttribute.NORMAL,
                                MeshVertexAttributeType.FLOAT3,
                                recordByteOffset = SurfaceGeometry.OFFSET_NORMAL,
                            )
                        )
                        .streamAttribute(
                            RawMeshStreamAttribute(
                                MeshVertexAttribute.COLOR,
                                MeshVertexAttributeType.UBYTE4,
                                isNormalized = true,
                                recordByteOffset = SurfaceGeometry.OFFSET_COLOR,
                            )
                        )
                        .vertexCount(SurfaceGeometry.VERTEX_COUNT)
                        .indexCount(SurfaceGeometry.INDEX_COUNT)
                        .indexType(MeshIndexSizeType.UNSIGNED_SHORT)
                        .isDynamic(true)
                        // Must enclose every vertex the slider can produce, or culling clips it.
                        .boundingBox(BoundingBox(Vector3.ZERO, Vector3(he[0], he[1], he[2])))
                        .addSubMesh(
                            indexStart = 0,
                            indexCount = SurfaceGeometry.INDEX_COUNT,
                            materialIndex = 0,
                            name = "surface",
                        )
                        .build()
                        .use { descriptor ->
                            RawMesh.create(descriptor).use { raw ->
                                raw.populateVertexBuffer(bufferSlot = 0) { buffer ->
                                    SurfaceGeometry.writeVertices(buffer, initialA)
                                    true
                                }
                                raw.populateIndicesBuffer { buffer ->
                                    SurfaceGeometry.writeIndices(buffer)
                                    true
                                }
                                MeshResource.createWithRawMesh(raw, "surface")
                            }
                        }
                }

            // White base color so the per-vertex COLOR attribute shows unchanged, if the
            // material multiplies by it (not stated in the docs: check this first).
            val material =
                PhysicallyBasedMaterial.create().apply {
                    setBaseColor(Color4(1f, 1f, 1f, 1f))
                    setRoughness(0.6f)
                    setMetallic(0f)
                    // Show both sides, so a saddle (a < 0) stays visible from below.
                    setCullingMode(MaterialCullingMode.NONE)
                }
            val entity = ModelEntity(mesh, material).apply { setName("Surface") }
            return SurfaceMesh(mesh, entity)
        }
    }
}
