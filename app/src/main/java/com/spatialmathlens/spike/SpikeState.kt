package com.spatialmathlens.spike

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * State shared by the control panel and the 3D volume.
 *
 * The panel writes [sliderA] and [animate]. The render system reads them once per frame and
 * writes the measurements back as plain volatile fields, which the panel polls.
 */
object SpikeState {
    /** Slider value for a, in [A_MIN, A_MAX]. Compose state, written on the UI thread. */
    var sliderA by mutableFloatStateOf(0.5f)

    /** When true, the system sweeps a and spins the arrows every frame (stress test). */
    var animate by mutableStateOf(false)

    /** Incremented by the Reset view button; the volume resets rotation and scale on change. */
    var resetCount by mutableIntStateOf(0)

    @Volatile var currentA: Float = 0.5f
    @Volatile var fps: Float = 0f
    @Volatile var surfaceUpdateMs: Float = 0f
    @Volatile var arrowUpdateMs: Float = 0f
    @Volatile var surfaceUpdatesPerSecond: Float = 0f
    /** False if the SDK refused an in-place vertex update (mesh not dynamic). */
    @Volatile var dynamicUpdateAccepted: Boolean = true
    @Volatile var lastError: String? = null

    const val A_MIN = -1f
    const val A_MAX = 1f
}
