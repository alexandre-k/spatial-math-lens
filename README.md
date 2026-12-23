# Spatial Math Lens

A spatial computing app for the PICO Space Program Hackathon that turns a math textbook page
into interactive 3D graphs and multi-level explanations.

This branch (`spike/spatial-sdk-graph-test`) holds only a **throwaway test app** that checks the
riskiest part of the plan before the real build: can the native PICO Spatial SDK (Kotlin) draw
math graphs from code and update them live, smoothly, on the PICO emulator?

> **Status: not compiled yet.** The code was written against the PICO Spatial SDK 6.3.4 API
> reference and the official samples, in an environment that could not reach the SDK's Maven
> server (`artifact.bytedance.com`) or Google's Maven. The pure geometry code
> (`app/src/main/java/.../geometry/`) does compile and its 11 unit tests pass on a plain JVM.
> Expect a few compile fixes in the SDK-facing files on the first build; see
> [What to check first](#what-to-check-first).

## What the test app shows

Two windows open at launch:

1. **Control panel** (flat window): a slider for `a`, a stress-test switch, and live numbers
   (frame rate, time to rewrite the surface, time to re-pose the arrows).
2. **3D graph** (volumetric window), about 0.6 m wide:
   - **Surface** `z = a·x² + 0.5·y²` on a 64×64 vertex grid, colored by height, rebuilt in
     place whenever `a` changes (one dynamic `RawMesh`, `MeshResource.updateRawMeshVertexBuffer`).
     `a < 0` gives a saddle, `a > 0` a bowl.
   - **192 arrows** for the rotational field `F = (−y, x, 0)` in three layers, drawn with GPU
     instancing (`MeshInstancesResource` on a cylinder for shafts and a cone for heads).
   - **Axes** as one `RawMesh` with `PrimitiveType.LINES` and three sub-meshes (red x, green y,
     blue z), with a cone at the positive end of each.
   - **Drag** rotates the graph and the **two-hand scale** gesture resizes it, with the same
     gesture API as the official WelcomeSpace sample.

The stress-test switch sweeps `a` every frame and re-poses all 384 arrow instances every frame,
which is the worst case the real app's sliders would cause.

## Build and run

**Step-by-step guide:** [docs/HOWTO.md](docs/HOWTO.md) covers building on Fedora Atomic,
running on the PICO emulator or a headset with PICO CLI, and connecting Claude Code to PICO's
official plugin and MCP servers. Note that PICO lists its emulator for Windows and macOS only.

Requirements: JDK 21 and the Android SDK (or Android Studio), the PICO emulator on a Windows or
Mac machine (or a PICO headset), and network access to
`https://artifact.bytedance.com/repository/Volcengine` (where the Spatial SDK is published).

```bash
git checkout spike/spatial-sdk-graph-test
./gradlew :app:assembleDebug        # or open the folder in Android Studio
./gradlew :app:testDebugUnitTest    # geometry unit tests (no headset needed)
```

1. Start the PICO emulator and wait until it shows the home space.
2. Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
   (or press Run in Android Studio with the emulator selected).
3. Launch **Spatial Math Lens (SDK test)**. The control panel opens, then the 3D graph.
   If the graph window doesn't appear, press **Reopen 3D graph**.

Logs: `adb logcat -s SpikeGraph` shows any surface or arrow update failure.

## How to judge it

The test passes if all of these hold on the emulator:

| Check | Pass |
|---|---|
| Surface visible, colored from purple (low) to yellow (high) | yes |
| Dragging the slider reshapes the surface with no visible lag | yes |
| Frame rate with the stress test **off** | steady, close to the emulator's normal rate |
| Frame rate with the stress test **on** | drops by less than about 10% |
| Surface rewrite time | a few ms or less (64×64 = 4,096 vertices) |
| Arrow update time (stress test) | a few ms or less for 384 instances |
| All 192 arrows visible, circling counter-clockwise seen from above | yes |
| Axis lines visible, each tip cone pointing outward along its line | yes |
| Drag rotates the graph, scale gesture resizes it | yes |

If the surface rewrite or the arrow update takes more than about 5 ms, or the frame rate drops
sharply, note the numbers: the real app would then rebuild only when a slider stops, or lower
the grid resolution while dragging.

If it still can't be made to work after 2 or 3 days, the fallback in the plan is Unity.

## What to check first

1. **Does it compile against SDK 6.3.4?** All calls follow the API reference and the official
   samples, but nothing has gone through the compiler. Likely spots: named arguments on SDK
   functions, `SpatialView(attachments = {})`, `Slider` taking a 0..1 value, and
   `openWindowContainer(id, tag, bundle)`.
2. **Do vertex colors show?** The docs don't say whether `PhysicallyBasedMaterial` uses the
   mesh's `COLOR` attribute. If the surface is plain white, try `UnlitMaterial` in
   `render/SurfaceMesh.kt`. If neither shows vertex colors, the height coloring needs a texture
   or a shader graph material instead.
3. **Are the arrows and tips oriented right?** Both assume the SDK's cylinder and cone point
   along +Y and that `EulerAngles` rotations are right-handed. If the red and green tip cones
   point sideways or inward, flip the sign of `roll` in `arrowRotation()` or of the yaw in
   `FieldGeometry.yawDegrees()`.

Other unknowns worth noting from the run: whether an entity with `meshInstances` also draws its
base mesh at the origin, how wide `LINES` render (the docs give no line width), and whether
`1000.dp` is a good volume size.

## Layout

```
app/src/main/java/com/spatialmathlens/spike/
  Main.kt                 two windows: control panel + volumetric graph
  SpikeState.kt           state shared by both windows
  geometry/               pure Kotlin, unit-tested: surface vertices, arrow layout
  render/SurfaceMesh.kt   dynamic RawMesh surface
  render/ArrowField.kt    GPU-instanced arrows
  render/Axes.kt          LINES axes + tip cones
  render/GraphScene.kt    owns the entities; per-frame System with fps timing
  ui/ControlPanel.kt      slider, stress test switch, live numbers
  ui/GraphVolume.kt       SpatialView with drag and scale
app/src/test/...          geometry unit tests
```

The Gradle setup, window declarations and gesture code are based on PICO's official
[WelcomeSpace sample](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-WelcomeSpace)
(Apache 2.0); the Gradle wrapper is copied from it.
