# Frame generation architecture and implementation status

## Executive finding

There are three separate engineering problems:

1. Capture source frames from a game.
2. Estimate motion and synthesize intermediate images.
3. Present those images in the game's actual display layer at display cadence.

Solving (1) and (2) does not solve (3). An ordinary Android application with MediaProjection and an application overlay can capture and process user-approved screen content, then show a separate preview/overlay. It cannot transparently replace the buffer stream of an unrelated game's Surface.

## Platform evidence and design consequences

### MediaProjection

Use the documented user-consent flow and a dedicated foreground service with the `mediaProjection` service type. On Android 14+, request consent for every session and use the granted token for one `createVirtualDisplay()` call. The virtual display writes to an app-owned Surface such as an ImageReader surface. Register MediaProjection.Callback and release the virtual display, reader, surface and projection on stop.

This is suitable for a capture/interpolation demonstrator, not for feeding generated frames into the game's own swapchain.

### Vulkan / AHardwareBuffer

The Vulkan path can import supported Android HardwareBuffers with `VK_ANDROID_external_memory_android_hardware_buffer` and synchronize external producers/consumers with supported external semaphore/fence mechanisms. Capability must be queried at runtime; never assume that a Vulkan version string implies every extension, format, queue family, or FP16 storage feature is supported.

Recommended native backend:
- Enumerate physical devices, queue families, extensions, formats and FP16 arithmetic/storage separately.
- Import only buffers with compatible usage/format/tiling properties.
- Keep source and intermediate frames GPU-resident.
- Use explicit acquire/release synchronization; never CPU-wait on every frame.
- Bound in-flight frames and drop stale captures rather than accumulating latency.
- Start with a fused compute pipeline for luma conversion, block matching/flow estimation, warp and blend.
- Keep a CPU reference path for correctness comparisons.

### Presentation and privilege boundary

Public SurfaceControl APIs describe and submit buffers for a SurfaceControl owned by the caller. SurfaceControl transactions can set buffers and frame timelines for that layer; they do not grant permission to replace another app's private game surface or its swapchain. A normal overlay creates a separate compositor layer and is not frame insertion into the game.

Shizuku commonly grants shell-level operations, not system-server or SurfaceFlinger ownership. A daemon running as shell UID must not be assumed to have permission to modify arbitrary app layers. Hidden API reflection or guessed transaction codes are not a reliable production integration.

A true system-wide solution therefore needs one of:
- Integration into the game/rendering engine (the cleanest supported path).
- OEM/vendor cooperation or a platform-signed system component with an explicit compositor integration.
- A custom Android build/system image where SurfaceFlinger/HWC integration can be developed and tested.

Do not market an overlay preview as system-wide game frame generation.

## Interpolation algorithm roadmap

The current CPU block-matching implementation is a bounded correctness reference only. The new MediaProjection test captures the user-selected app/screen and runs this CPU reference on consecutive frames; it is a benchmark, not a presentation pipeline. It is not suitable for full-resolution 120 Hz processing.

Recommended staged algorithm:
1. Scene-cut and duplicate-frame detection.
2. Multi-scale luma motion estimation (coarse-to-fine).
3. Forward/backward consistency and occlusion confidence.
4. Edge-aware motion-vector smoothing.
5. Bidirectional sub-pixel warping.
6. Occlusion-aware blending and fallback to frame duplication near disocclusions.
7. Optional temporal sharpening, disabled by default.
8. Vulkan compute implementation with FP16 only after numerical validation.

A simple fixed block translation search can ghost, tear and choose incorrect vectors in repetitive textures. Report its limitations and never use its generated bitmap count as display FPS.

## Scheduling and telemetry

On Android 17/API 37, query and use `VK_EXT_present_timing` only when the device exposes it and the swapchain supports it. `VK_GOOGLE_display_timing` remains a possible vendor-supported path. For Android app-owned surfaces, use Choreographer/FrameTimeline and SurfaceControl frame timeline APIs where applicable. These APIs schedule the app's own layer; they do not grant control over the game's layer.

Track separate counters:
- captured source frames and capture timestamps
- interpolation attempts, successes and processing latency
- frames dropped before processing and after processing
- preview/overlay submissions
- confirmed presentation timestamps, where exposed
- thermal state and sustained performance

Never infer displayed FPS from generated-frame count.

## Reference device: Xiaomi 25053RT47C / Adreno 825

The supplied diagnostic report shows Vulkan 1.3 and FP16 arithmetic support, but FP16 storage is reported false. It lists AHardwareBuffer and external semaphore FD extensions. It does not establish that the app can import the exact MediaProjection ImageReader format, access a game-owned swapchain, or present generated frames into that game's layer. The report also showed `fgGenerating=false` and a passthrough scheduler state. Treat these as probe data, not proof of active frame generation.

## Current repository implementation

- CPU block-matching interpolation reference: implemented.
- Existing display refresh/Game Mode controller: requests Android settings only; it does not generate frames.
- MediaProjection capture + CPU interpolation benchmark: implemented as a consent-based foreground service; generated frames are measured and discarded.
- Vulkan compute backend: not implemented.
- Game-surface presentation integration: not implemented.
- Actual in-game 2x/3x result: not implemented or verified.

## Capture test limitations

The in-app Capture Test requests Android MediaProjection consent, reads frames through an app-owned ImageReader, and reports captured, interpolated, dropped and processing-latency counters. It deliberately discards generated bitmaps after measurement. It does not render a replacement frame, does not change the selected app's SurfaceFlinger layer, and does not create an in-game FPS multiplier. Android may allow the user to select a single app during the consent flow; capture availability and dimensions remain device/OS dependent.

## Acceptance criteria before claiming frame generation

1. Build and test the app on an actual device.
2. Capture consecutive frames from a consented test app.
3. Compare generated intermediate frames against a known synthetic ground truth.
4. Measure p50/p95 capture-to-output latency and processing time.
5. Prove stable queue depth and bounded memory.
6. Present a preview surface at a measured cadence and verify presentation feedback.
7. For any claim of in-game generation, demonstrate that generated buffers are presented in the target game's actual display layer, not a separate overlay.
8. Test thermal soak and verify the engine degrades gracefully.

## Sources

- Android MediaProjection: https://developer.android.com/media/grow/media-projection
- MediaProjection API: https://developer.android.com/reference/android/media/projection/MediaProjection
- MediaProjectionManager API: https://developer.android.com/reference/android/media/projection/MediaProjectionManager
- Android SurfaceFlinger and WindowManager: https://source.android.com/docs/core/graphics/surfaceflinger-windowmanager
- SurfaceControl API: https://developer.android.com/reference/android/view/SurfaceControl
- SurfaceControl.Transaction API: https://developer.android.com/reference/android/view/SurfaceControl.Transaction
- Vulkan Android Hardware Buffer external memory: https://docs.vulkan.org/guide/latest/external.html
- Android Vulkan frame pacing: https://developer.android.com/games/develop/vulkan/frame-pacing-extensions
- Qualcomm Adreno mobile best practices: https://docs.qualcomm.com/nav/home/mobile_best_practices.html?product=1601111740035277
