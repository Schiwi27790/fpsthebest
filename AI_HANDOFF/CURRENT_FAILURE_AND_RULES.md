# Current Failure and Engineering Rules

## User-observed blocker

The owner reports that the app still displays **two CODM images and two CODM loading screens** after starting frame generation. This is the primary unresolved bug. The desired result is one normal CODM image with genuine intermediate frames, not two game copies.

## Source-confirmed cause of the duplicate visual

The current `main` source explicitly implements a two-layer mirror:

1. `CaptureProcessingService.startCapture()` creates a MediaProjection VirtualDisplay using `DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR`, display metrics and an ImageReader surface.
2. `FrameGenerationOverlayAccessibilityService.attachOutput()` creates a full-screen `GLSurfaceView` in a trusted Accessibility overlay.
3. The overlay's window alpha is explicitly `0.50f`, with a comment saying it should blend the captured image with the still-running CODM layer underneath.
4. The renderer uploads and displays captured/generated bitmap content in that independent overlay.

This is not a harmless UI bug: it is the current architecture's intentional translucent mirror behavior. It directly causes the second CODM image / second loading screen that the owner rejects.

The capture service also does not currently demonstrate an app-window capture target picker. Its implementation uses display metrics and AUTO_MIRROR. The README's previous statement that the user selects the CODM app window is stale and inconsistent with source.

## Likely additional failure classes to audit

Do not assume these are proven until runtime/source tracing confirms them:
1. AFME and Bloodframe output both active or incorrectly selected in one session.
2. Capture includes the output layer, creating recursive feedback or a delayed mirror.
3. Repeated Start events create overlapping MediaProjection sessions, ImageReaders, VirtualDisplays, worker threads or native contexts.
4. A raw source frame and generated output are both treated as persistent full-screen views rather than one correctly sequenced output.
5. Stale buffers, incorrect timestamps, or output queue behavior create repeated/loading-frame duplication.
6. Rotation, resolution, crop, density, aspect ratio or display bounds mismatch.
7. An overlay persists after stop, permission revocation, service recreation or renderer failure.

## Required diagnosis and correction sequence

1. Preserve the current merged commit and create a rollback point before risky work.
2. Inspect the exact current code in `CaptureProcessingService.kt`, `FrameGenerationOverlayAccessibilityService.kt`, `FrameGenerationRenderer.kt`, JNI and native C++.
3. Trace every visible producer/consumer: original CODM surface, MediaProjection VirtualDisplay, ImageReader, bitmaps, GLES textures, AFME output, Bloodframe output and accessibility overlay.
4. Disable the full-screen mirror output first. Prove CODM displays normally with no second image. Do not merely reduce overlay opacity or shift/scale the duplicate.
5. Decide whether a separate output preview is needed at all. If retained for diagnostics, it must be explicitly opt-in, clearly labelled preview-only, and must not be the default gameplay display.
6. Implement a capture source that excludes the app's own output. Use Android's supported app-window capture chooser where available; otherwise fail closed or use a documented safe alternative. Do not claim app-window selection exists until the code actually implements it.
7. Ensure one backend per session: either AFME or Bloodframe, never two competing overlay renderers.
8. Add a single-session state machine and reject/clean up repeated starts before allocating new resources.
9. Make stop, projection revocation, timeout, renderer failure and resize paths release all resources once and remove the output layer.
10. Use a synthetic moving pattern to verify interpolation before CODM. Associate each generated output with two distinct timestamped source frames.
11. Only after single-view behavior and interpolation correctness pass, benchmark the Adreno 825 path.

## Hard rules

- Do not render a translucent full-screen mirror over CODM as the default.
- Do not use `alpha = 0.50f` as a workaround. Removing opacity does not solve a second full-screen view if it remains visible.
- Never display raw captured CODM and generated CODM as two independent persistent windows.
- Never capture the app's own output layer.
- Never stack AFME and Bloodframe overlays.
- Do not create a second output window or native session on repeated Start.
- Keep an emergency stop path and ensure CODM remains visible if the engine fails.
- Do not count a repeated source frame, history-prime frame, or stale buffer as generated output.
- Do not report capture count, generated bitmap count, texture draws or notification counters as actual displayed FPS.
- Do not claim the overlay path inserts frames into CODM's internal swapchain.
- Do not merge or release an unverified fix.

## Platform boundary

An ordinary Android app can capture user-consented content and display its own compositor layer. That does not grant permission to replace CODM's private Vulkan swapchain or SurfaceFlinger layer. Shizuku shell-level permissions are not equivalent to system-server / SurfaceFlinger privileges. Hidden APIs or guessed transaction codes are not a reliable solution.

True in-game insertion may require game-engine integration, OEM/vendor cooperation, a platform-signed system component, or a custom Android system build. Investigate supported paths; do not promise an impossible app-only route.

## Rollback and safety

Before changing capture/overlay lifecycle, preserve a known-good commit and inspect worktree/branch state. Avoid destructive resets and force pushes. Keep a reliable Stop action in the app and notification. Test permission denial, projection revocation, renderer errors, app switching, rotation and restart so the user cannot be trapped behind a black or duplicated display.
