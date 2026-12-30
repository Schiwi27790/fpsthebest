# Current source audit — 2026-12-30

> This section supersedes any older statement below that conflicts with the current source code.

- The merged `main` branch includes the CPU interpolation reference, MediaProjection capture service, Qualcomm AFME GLES prototype, Bloodframe Vulkan/MAKO-FG JNI integration, MAKO model installer, AHardwareBuffer frame-processing prototype, HUD/game/device tools and Shizuku display controls.
- The current capture service creates a VirtualDisplay with `VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR` from display metrics. It does not currently implement a verified CODM app-window capture target chooser.
- The current Accessibility output overlay is full-screen and sets `WindowManager.LayoutParams.alpha = 0.50f` so a captured copy is composited over the live game. This is the source-confirmed reason the user sees two CODM images/loading screens. It is now a defect, not desired behavior.
- The Bloodframe/MAKO output is copied to a bitmap and submitted to that separate overlay. It is not presented into CODM's own swapchain or SurfaceFlinger layer.
- The user has reported that the app still shows two CODM views. The duplicate-screen issue is unresolved. No physical-device verification establishes correct interpolation or in-game FPS doubling.

Read the complete contributor docs before editing:
- [AI handoff index](../AI_HANDOFF/README.md)
- [Implemented features](../AI_HANDOFF/IMPLEMENTED_FEATURES.md)
- [Master backlog](../AI_HANDOFF/MASTER_BACKLOG.md)
- [Repository map](../AI_HANDOFF/REPO_MAP.md)
- [Acceptance tests](../AI_HANDOFF/ACCEPTANCE_TESTS.md)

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

## Bloodframe Vulkan backend integration (work in progress)

The repository now pins the upstream Bloodframe source as a git submodule at
`third_party/bloodframe`, at upstream commit
`2eff8c871a7dadc59dc42afd2ebaac9b6c4def79`. Its Android C API supports the
experimental MAKO-FG backend and AHardwareBuffer input/output. The model is
not bundled: it is separately downloaded from the immutable MAKO-FG V1.24
revision and must be SHA-256 verified before use.

The model is licensed CC BY-NC 4.0 and restricted to non-commercial research
and educational use. Keep the original LICENSE with the model and attribute
“MAKO FG by Eugenio Segala”. Bloodframe source code is MIT; that does not
change the model licence. Do not distribute the model in the APK or use it
commercially.

The first integration milestone builds Bloodframe for arm64-v8a using NDK
r27+ and host `glslangValidator`; the app now checks whether the v2 C API symbols
are loadable. This does **not** yet mean the app calls
`bb_lsfg_init_v2`, supplies compatible AHardwareBuffers, presents its
generated outputs, or produces 2× frames. Those host/runtime steps remain
separate acceptance gates and must not be counted as completed.

Upstream's MAKO Android documentation explicitly says AHardwareBuffer
transport and actual Android gameplay performance still require device
verification. Its MAKO results are experimental and were tested on one
Adreno 740 device; they are not evidence of Adreno 825 compatibility.

## Current repository implementation

- CPU block-matching interpolation reference: retained as a reference only.
- Existing display refresh/Game Mode controller: requests Android settings only; it does not generate frames.
- Qualcomm AFME prototype: calls the public `GL_QCOM_frame_extrapolation` entry point from an OpenGL ES 3 context after checking the runtime extension string and function pointer.
- MediaProjection capture: captures the user-selected app into an ImageReader, bounded to a maximum 1280-pixel dimension in this prototype.
- GPU output: a separate full-screen `TYPE_ACCESSIBILITY_OVERLAY` SurfaceView alternates source frames and AFME-extrapolated frames. The accessibility service is deliberately non-inspecting and does not inject touch input.
- Runtime extension absent: report unsupported and stop capture; do not count software blends as hardware AFME.
- Bloodframe Vulkan shared library: pinned and built into the arm64 APK dependency graph; JNI initialization and frame submission APIs are implemented.
- MAKO-FG model installer: implemented in the Android app. It downloads the five pinned V1.24 assets from an immutable Hugging Face revision, verifies each SHA-256 before atomic installation in private app storage, and retains the original CC BY-NC licence. The Engine screen exposes the explicit download/verification action. Model installation alone does not initialize Bloodframe.
- Bloodframe MAKO runtime initialization: implemented through JNI. The app creates a Vulkan 1.1 host instance, selects the Qualcomm physical device when present, obtains the device/driver UUIDs, passes the host `vkGetInstanceProcAddr`, and calls `bb_lsfg_init_v2` with the verified model directory and 2× SDR RGBA8 configuration. Runtime diagnostics and returned AHardwareBuffer usage flags are surfaced to the app.
- Experimental AHardwareBuffer frame pipeline: implemented as a CPU-transfer prototype. It allocates two RGBA8 input AHardwareBuffers and one output AHardwareBuffer using Bloodframe's reported GPU usage flags plus CPU read/write access. It copies captured RGBA_8888 bitmaps into alternating input buffers, primes the temporal history with a zero-output present, submits subsequent frames through `bb_lsfg_present`, waits for GPU completion, reads the generated output buffer, and sends that bitmap to the separate GLES overlay. Contexts and buffers are released on capture-session stop; the MAKO runtime remains initialized for another session.
- This prototype uses CPU bitmap-to-AHardwareBuffer and AHardwareBuffer-to-bitmap copies and a blocking completion wait. It is an integration/correctness stage, not a low-latency production transport. It can cause substantial CPU overhead, memory bandwidth use and capture latency. It does not insert frames into CODM's own Surface or Vulkan swapchain.
- CODM game-surface / swapchain presentation integration: not implemented.
- Actual in-game 2x/3x result: not implemented or verified. The app displays generated frames in a separate overlay, not in CODM's internal swapchain.

## AFME overlay prototype limitations

The prototype requests MediaProjection consent, and the user must choose the CODM app window rather than the entire display to avoid capturing its own output layer. It uploads captured bitmaps to GLES textures, calls `glExtrapolateTex2DQCOM(src0, src1, output, 0.5)`, then draws the result into a separate trusted accessibility overlay. This follows Qualcomm's published AFME sample pattern of alternating traditional and extrapolated frames.

This is not direct insertion into CODM's BufferQueue or SurfaceFlinger layer. It is a delayed mirror overlay. Capture-to-display latency, capture restrictions, anti-cheat behavior, touch pass-through and thermal stability require physical-device testing. The accessibility service is used only to create a trusted non-touchable output layer; it declares no window-content access and does not inject input. Users must explicitly enable it.

The reference chipset is Snapdragon 8s Gen 4 (SM8735 / Adreno 825), whose Qualcomm product brief lists Adreno Frame Motion Engine 2.0. That product feature does not prove the installed OEM driver exposes `GL_QCOM_frame_extrapolation`; the app checks the exact extension and function at runtime. The public Adreno Neural Fusion SDK is not currently compatible with this chipset: its public requirements list Snapdragon 8 Elite Gen 6 and newer.

Android's app-window capture mode should be selected. Full-display capture can include the output overlay and create recursive feedback.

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
