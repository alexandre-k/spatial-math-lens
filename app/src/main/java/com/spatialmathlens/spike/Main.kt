package com.spatialmathlens.spike

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import com.spatialmathlens.spike.ui.ControlPanel
import com.spatialmathlens.spike.ui.GraphVolume

/**
 * Two windows, declared the same way as in the official WelcomeSpace sample:
 * - the default planar window: slider, stress-test switch and live measurements;
 * - a volumetric window with the 3D graph (surface, arrows, axes).
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme { ControlPanel(Modifier.windowConstraints(width = 720.dp, height = 560.dp)) }
        }

        WindowContainer(
            id = GRAPH_WINDOW_ID,
            resizeType = ContainerResizeType.ContentSize,
            defaultSize = WindowContainerSize(width = VOLUME_SIZE, height = VOLUME_SIZE, depth = VOLUME_SIZE),
            form = Form.Volumetric,
            worldScale = WorldScale.Fixed,
            enableMaterialBackground = false,
        ) {
            PicoTheme {
                GraphVolume(
                    Modifier.windowConstraints(width = VOLUME_SIZE, height = VOLUME_SIZE, depth = VOLUME_SIZE)
                )
            }
        }
    }

const val GRAPH_WINDOW_ID = "graph_volume"
const val GRAPH_WINDOW_TAG = "graph"

// The graph is about 0.6 m wide. The sample uses 1200.dp for a furniture volume; adjust if the
// graph looks clipped or tiny on the emulator.
private val VOLUME_SIZE = 1000.dp
