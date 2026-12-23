package com.spatialmathlens.spike.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialScaleGesture
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.geometry.Offset3D
import com.pico.spatial.ui.platform.containers.WindowContainerScope
import com.spatialmathlens.spike.SpikeState
import com.spatialmathlens.spike.render.GraphScene
import com.spatialmathlens.spike.render.SpikeSystem

/**
 * The volumetric window. Drag rotates the graph, the two-hand scale gesture resizes it.
 * Gesture handling follows ItemDisplayVolume in the official WelcomeSpace sample, with one
 * change: the rotation from each drag is added to the previous one instead of replacing it.
 */
@Composable
fun WindowContainerScope.GraphVolume(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var root by remember { mutableStateOf<Entity?>(null) }

    var dragAmount by remember { mutableStateOf(Offset3D.Zero) }
    var dragBase by remember { mutableStateOf<Quat?>(null) }
    var isScaling by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var appliedResetCount by remember { mutableIntStateOf(SpikeState.resetCount) }

    DisposableEffect(Unit) {
        registerSystem<SpikeSystem>()
        onDispose {
            unregisterSystem<SpikeSystem>()
            GraphScene.release()
            root = null
        }
    }

    SpatialView(
        modifier =
            modifier
                .pointerInput(root) {
                    val target = root ?: return@pointerInput
                    detectSpatialDragGesture(
                        targetedToEntity = TargetEntity.hit(target),
                        context = context,
                        onDragEnd = {
                            dragBase = null
                            dragAmount = Offset3D.Zero
                        },
                        onDrag = { value ->
                            if (isScaling) return@detectSpatialDragGesture
                            if (dragBase == null) {
                                dragBase = target.components[TransformComponent::class.java]?.quaternion
                            }
                            dragAmount += value.dragAmount
                        },
                    )
                }
                .pointerInput(root) {
                    val target = root ?: return@pointerInput
                    detectSpatialScaleGesture(
                        targetedToEntity = TargetEntity.hit(target),
                        context = context,
                        onScaleStart = { isScaling = true },
                        onScaleEnd = { isScaling = false },
                        onScale = { value ->
                            scale = (scale * value.scaleValue).coerceIn(MIN_SCALE, MAX_SCALE)
                        },
                    )
                },
        initial = { content, _ ->
            val graph = GraphScene.build()
            content.addEntity(graph)
            root = graph
        },
        update = { content, _ ->
            val transform = root?.components?.get(TransformComponent::class.java)
            if (transform != null) {
                val resetCount = SpikeState.resetCount
                if (resetCount != appliedResetCount) {
                    appliedResetCount = resetCount
                    scale = 1f
                    transform.setQuaternion(EulerAngles().toQuat())
                }
                val base = dragBase
                if (base != null && dragAmount != Offset3D.Zero) {
                    // Drag is measured in the view's global space; convert to the content's space.
                    val dragRotation =
                        content.convertRotation(
                            rotation = dragAmount.toRotation3D(DRAG_SENSITIVITY).toQuaternion(),
                            from = ViewCoordinateSpace.Global,
                            to = content.localSpatialCoordinateSpace,
                        )
                    transform.setQuaternion(dragRotation * base)
                }
                transform.setScaleVector(Vector3(scale))
            }
        },
        attachments = {},
    )
}

/** Same mapping as the sample's SingleHandRotation.kt. */
private fun Offset3D.toRotation3D(sensitivity: Float): Rotation3D {
    val delta = Vector3(x, y, z)
    val axis = delta.normalize()
    return Rotation3D(
        degree = delta.length() * sensitivity,
        axis = RotationAxis3D(-axis.y, axis.x, axis.z),
        pivot = NormalizedPoint3D.Center,
    )
}

private const val DRAG_SENSITIVITY = 0.05f
private const val MIN_SCALE = 0.4f
private const val MAX_SCALE = 2.5f
