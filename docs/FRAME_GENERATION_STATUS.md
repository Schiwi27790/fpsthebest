# Frame generation implementation status

## Implemented in this branch

- Bounded CPU reference implementation of block-matching, motion-compensated intermediate bitmap synthesis.
- Input validation, bounded processing resolution, timing, motion-vector statistics, and output metadata.
- Caller-owned input bitmaps are not recycled.

## Not implemented yet

- MediaProjection capture session and frame queue feeding the interpolator.
- Native Vulkan compute backend, FP16 capability validation, AHardwareBuffer import, and external semaphore synchronization.
- Surface presentation and frame pacing against a real display.
- System-wide insertion of generated frames into another application's game surface.

## Platform constraint

A normal Android application cannot take an arbitrary game's rendered Surface and replace its SurfaceFlinger presentation stream using an ordinary application overlay. MediaProjection can capture user-approved screen content, but the captured frames are already downstream of the game's rendering and compositing path. An overlay can display a separate preview; it cannot transparently inject generated frames into the game's original surface.

This CPU implementation is an algorithm reference, not a claim of 2x or 3x in-game FPS. Capture rate, interpolation rate, preview presentation rate, and actual game FPS must be reported separately. A real in-game backend requires supported privileged/system integration or cooperation from the game/rendering engine.

## Known algorithm limitations

The block matcher uses integer-pixel translational motion and a bounded search window. It can ghost or tear at occlusion boundaries, scene cuts, motion blur, and fast or non-translational movement. It is a correctness baseline before replacing the CPU implementation with Vulkan compute shaders and GPU-resident frame buffers.
