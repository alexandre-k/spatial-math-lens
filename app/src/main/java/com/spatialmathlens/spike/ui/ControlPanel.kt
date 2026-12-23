package com.spatialmathlens.spike.ui

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.spatialmathlens.spike.GRAPH_WINDOW_ID
import com.spatialmathlens.spike.GRAPH_WINDOW_TAG
import com.spatialmathlens.spike.SpikeState
import com.spatialmathlens.spike.geometry.FieldGeometry
import com.spatialmathlens.spike.geometry.SurfaceGeometry
import kotlinx.coroutines.delay

/** Flat control window: the slider for a, the stress-test switch and live measurements. */
@Composable
fun ControlPanel(modifier: Modifier = Modifier) {
    val navigator = LocalSpatialNavigator.current

    // Open the 3D volume once at start.
    LaunchedEffect(Unit) { navigator.openWindowContainer(GRAPH_WINDOW_ID, GRAPH_WINDOW_TAG, Bundle()) }

    // Poll the render-side measurements (plain volatile fields) four times a second.
    var stats by remember { mutableStateOf(Stats.read()) }
    LaunchedEffect(Unit) {
        while (true) {
            stats = Stats.read()
            delay(250)
        }
    }

    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Spatial SDK graph test", style = PicoTheme.typography.headlineLarge)
        Text(
            "z = a·x² + ${SurfaceGeometry.B}·y² on a ${SurfaceGeometry.GRID}×${SurfaceGeometry.GRID} grid, " +
                "${FieldGeometry.ARROW_COUNT} instanced arrows for F = (−y, x, 0)",
            style = PicoTheme.typography.bodyMedium,
        )

        val range = SpikeState.A_MAX - SpikeState.A_MIN
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("a = ${"%.2f".format(SpikeState.sliderA)}", style = PicoTheme.typography.bodyLarge)
            Spacer(Modifier.width(16.dp))
            // The design-system Slider works on 0..1; map it to [A_MIN, A_MAX].
            Slider(
                value = (SpikeState.sliderA - SpikeState.A_MIN) / range,
                onValueChange = { v -> SpikeState.sliderA = SpikeState.A_MIN + v * range },
                modifier = Modifier.weight(1f),
                sliderSpec = SliderDefaults.Small,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stress test (sweep a and spin arrows every frame)", style = PicoTheme.typography.bodyLarge)
            Spacer(Modifier.width(16.dp))
            Switch(checked = SpikeState.animate, onCheckedChange = { SpikeState.animate = it })
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Frame rate: ${"%.0f".format(stats.fps)} fps", style = PicoTheme.typography.bodyLarge)
            Text(
                "Surface rewrite: ${"%.2f".format(stats.surfaceMs)} ms, " +
                    "${"%.0f".format(stats.surfaceRate)} per second (a = ${"%.2f".format(stats.a)})",
                style = PicoTheme.typography.bodyMedium,
            )
            Text(
                "Arrow update (stress test): ${"%.2f".format(stats.arrowMs)} ms",
                style = PicoTheme.typography.bodyMedium,
            )
            if (!stats.accepted) {
                Text(
                    "The SDK refused the in-place vertex update: the mesh is not dynamic.",
                    style = PicoTheme.typography.bodyMedium,
                )
            }
            stats.error?.let { Text("Error: $it", style = PicoTheme.typography.bodyMedium) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { SpikeState.resetCount++ }) { Text("Reset view") }
            Button(
                onClick = { navigator.openWindowContainer(GRAPH_WINDOW_ID, GRAPH_WINDOW_TAG, Bundle()) }
            ) {
                Text("Reopen 3D graph")
            }
        }
    }
}

private data class Stats(
    val fps: Float,
    val surfaceMs: Float,
    val surfaceRate: Float,
    val arrowMs: Float,
    val a: Float,
    val accepted: Boolean,
    val error: String?,
) {
    companion object {
        fun read() =
            Stats(
                fps = SpikeState.fps,
                surfaceMs = SpikeState.surfaceUpdateMs,
                surfaceRate = SpikeState.surfaceUpdatesPerSecond,
                arrowMs = SpikeState.arrowUpdateMs,
                a = SpikeState.currentA,
                accepted = SpikeState.dynamicUpdateAccepted,
                error = SpikeState.lastError,
            )
    }
}
