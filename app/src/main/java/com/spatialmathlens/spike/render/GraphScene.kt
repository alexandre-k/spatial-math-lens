package com.spatialmathlens.spike.render

import android.util.Log
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Vector3
import com.spatialmathlens.spike.SpikeState
import com.spatialmathlens.spike.geometry.SurfaceGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Owns the graph entities. [SpikeSystem] calls [tick] once per frame; all mesh and instance
 * updates happen there, so they run on the SDK's own update loop.
 */
object GraphScene {
    private const val TAG = "SpikeGraph"

    var root: Entity? = null
        private set

    private var surface: SurfaceMesh? = null
    private var arrows: ArrowField? = null
    private var shape: ShapeResource? = null
    private var physicsMaterial: PhysicsMaterialResource? = null

    private var lastA = Float.NaN
    private var time = 0f
    private var updatesInWindow = 0
    private var windowSeconds = 0f

    fun build(): Entity {
        root?.let { return it }
        val initialA = SpikeState.sliderA
        val newSurface = SurfaceMesh.create(initialA)
        val newArrows = ArrowField.create()
        val graphRoot =
            Entity().apply {
                setName("GraphRoot")
                addChild(newSurface.entity)
                addChild(newArrows.root)
                addChild(Axes.create())
            }

        // A plain Entity may not carry a transform yet; drag and scale need one.
        if (graphRoot.components[TransformComponent::class.java] == null) {
            graphRoot.components.set(TransformComponent())
        }

        // One box collider on the root makes the whole graph a target for drag and scale.
        val he = SurfaceGeometry.halfExtent
        val box = ShapeResource.createBox(Vector3(he[0] * 2.4f, he[1] * 3f, he[2] * 2.4f))
        val material = PhysicsMaterialResource()
        graphRoot.components.set(InteractableComponent())
        graphRoot.components.set(CollisionComponent(collisionShape = listOf(box), physicsMaterial = material))

        surface = newSurface
        arrows = newArrows
        shape = box
        physicsMaterial = material
        root = graphRoot
        lastA = initialA
        SpikeState.currentA = initialA
        return graphRoot
    }

    fun tick(dtSeconds: Float) {
        val s = surface ?: return
        time += dtSeconds

        val a =
            if (SpikeState.animate) {
                // Sweep a through [-1, 1] about every 4 seconds.
                sin(2f * PI.toFloat() * time / 4f)
            } else {
                SpikeState.sliderA
            }

        if (abs(a - lastA) > 1e-4f) {
            val start = java.lang.System.nanoTime()
            val accepted =
                try {
                    s.update(a)
                } catch (e: Throwable) {
                    Log.e(TAG, "surface update failed", e)
                    SpikeState.lastError = "Surface update: ${e.message}"
                    false
                }
            SpikeState.surfaceUpdateMs = (java.lang.System.nanoTime() - start) / 1e6f
            SpikeState.dynamicUpdateAccepted = accepted
            if (!accepted) Log.w(TAG, "updateRawMeshVertexBuffer returned false")
            lastA = a
            SpikeState.currentA = a
            updatesInWindow++
        }

        if (SpikeState.animate) {
            val start = java.lang.System.nanoTime()
            try {
                arrows?.update(phase = time)
            } catch (e: Throwable) {
                Log.e(TAG, "arrow update failed", e)
                SpikeState.lastError = "Arrow update: ${e.message}"
            }
            SpikeState.arrowUpdateMs = (java.lang.System.nanoTime() - start) / 1e6f
        }

        windowSeconds += dtSeconds
        if (windowSeconds >= 1f) {
            SpikeState.surfaceUpdatesPerSecond = updatesInWindow / windowSeconds
            updatesInWindow = 0
            windowSeconds = 0f
        }
    }

    fun release() {
        root?.let { entity ->
            entity.removeFromParent()
            if (entity.valid) entity.destroy()
        }
        shape?.takeIf { it.valid }?.close()
        physicsMaterial?.takeIf { it.valid }?.close()
        root = null
        surface = null
        arrows = null
        shape = null
        physicsMaterial = null
        lastA = Float.NaN
    }
}

/** Counts frames and drives [GraphScene.tick]. Registered while the 3D volume is open. */
class SpikeSystem : System() {
    private var lastNs = 0L
    private var frames = 0
    private var fpsWindowNs = 0L

    override fun update(context: SceneUpdateContext) {
        val now = java.lang.System.nanoTime()
        if (lastNs == 0L) {
            lastNs = now
            return
        }
        val dtNs = now - lastNs
        lastNs = now

        frames++
        fpsWindowNs += dtNs
        if (fpsWindowNs >= 500_000_000L) {
            SpikeState.fps = frames * 1e9f / fpsWindowNs
            frames = 0
            fpsWindowNs = 0L
        }

        GraphScene.tick(dtNs / 1e9f)
    }
}
