# FPS The Best

An Android gaming utility and frame-interpolation research project.

## Current state

- Kotlin and Jetpack Compose Android application.
- Shizuku-backed display refresh-rate and Android Game Mode requests.
- Device, battery, memory, display-mode, game-list and overlay utilities.
- CPU reference implementation of block-matching motion-compensated intermediate bitmap synthesis in MotionCompensatedInterpolator.

## Important: frame generation is not yet an in-game feature

The interpolation class can synthesize an intermediate bitmap from two supplied frames. It is not connected to live screen capture, a Vulkan compute pipeline, or presentation into another game's surface. The existing 2x/3x choices request display/Game Mode settings only; they do not generate additional game frames.

A standard Android overlay cannot replace another application's SurfaceFlinger presentation stream. Do not describe this project as delivering 2x/3x in-game frame generation until capture, GPU interpolation, frame pacing, and actual presentation have all been implemented and measured.

See docs/FRAME_GENERATION_STATUS.md for the implementation boundary and next engineering milestones.
