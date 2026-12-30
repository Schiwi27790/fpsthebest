# FPS The Best

An Android gaming utility and frame-interpolation research project.

## Current state

- Kotlin and Jetpack Compose Android application.
- Shizuku-backed display refresh-rate and Android Game Mode requests.
- Device, battery, memory, display-mode, game-list and overlay utilities.
- Consent-based MediaProjection capture benchmark using an app-owned ImageReader.
- CPU reference implementation of block-matching motion-compensated intermediate bitmap synthesis. The benchmark processes consecutive captured frames and discards generated bitmaps after measurement.

## Important: frame generation is not an in-game feature

The capture benchmark is connected to live screen capture and the CPU reference interpolator, but it does not present generated frames. It is not a Vulkan compute pipeline and cannot insert frames into another game's display surface. Display refresh-rate requests are separate and do not generate additional game frames.


A standard Android overlay cannot replace another application's SurfaceFlinger presentation stream. Do not describe this project as delivering 2x/3x in-game frame generation until capture, GPU interpolation, frame pacing, and actual presentation have all been implemented and measured.

See docs/FRAME_GENERATION_STATUS.md for the implementation boundary and next engineering milestones.
