# Current Failure and Engineering Rules

## User-observed blocker

The owner reports that the current app still displays **two CODM images and two CODM loading screens** after starting frame generation. This is the primary unresolved bug.

Treat the report as a real failure even if CI is green or the native library initializes successfully.

## Likely failure classes to investigate

Do not assume which one is responsible until the source and runtime behavior are inspected.

1. **Two visible presentation layers:** CODM remains visible while a full-screen overlay also displays a captured copy.
2. **Capture recursion:** the capture source includes the app's own overlay, so the overlay is captured and shown again. Full-display capture is especially risky; app-window capture should be selected where supported.
3. **Two output pipelines active:** AFME and Bloodframe paths may both create or submit full-screen output.
4. **Original plus generated output both treated as full-screen game images:** the source image and generated image may be submitted as separate persistent views rather than alternating correctly in one controlled output surface.
5. **Duplicate session / lifecycle bug:** repeated Start actions, service recreation, stale MediaProjection sessions, multiple VirtualDisplays, ImageReaders, SurfaceViews, or overlay windows may remain active.
6. **Incorrect buffer/timing handling:** stale or repeated buffers may make the generated output look like a second game/loading image rather than a temporal intermediate.
7. **Window geometry issue:** incorrect display bounds, rotation, density, scaling, crop, or aspect ratio may make one image appear offset or stretched.

## Required diagnosis sequence

1. Inspect the current code paths for MediaProjection, VirtualDisplay, ImageReader, Accessibility overlay, SurfaceView, AFME, Bloodframe JNI, AHardwareBuffer allocation, and session lifecycle.
2. Map every producer and consumer of game frames. Identify every place a bitmap, texture, HardwareBuffer, or Surface is displayed.
3. Determine whether AFME and Bloodframe can run simultaneously. If so, determine whether both are creating visible output. Establish one explicitly selected backend per session.
4. Confirm the capture target. Ensure the app is not capturing its own output layer. Test with a harmless test app first, then CODM.
5. Confirm there is exactly one active capture session, one intended output window/layer, and one owner for each Surface/BufferQueue. Add lifecycle guards and deterministic teardown where needed.
6. Add diagnostics for session ID, capture source, source timestamps, output timestamps, active backend, overlay count/state, queue depth, dropped frames, interpolation latency, and presentation results.
7. Temporarily disable all output overlays to establish whether CODM itself is being duplicated by the capture/presentation pipeline. Re-enable only one path after isolating the cause.
8. Validate a synthetic moving test pattern before CODM. Two input frames with a moving object should yield one plausible midpoint image. A static or repeated input must not be counted as successful interpolation.
9. Re-test CODM loading, gameplay, pause/resume, orientation changes, stop/restart, and permission revocation.

## Hard rules

- Never show both the raw captured full-screen image and the generated full-screen image as two independent persistent windows.
- Never capture the full display if it includes the output overlay. Prefer app-window capture when the Android version and target app support it; otherwise explicitly prevent feedback and document the limitation.
- Do not stack AFME and Bloodframe overlays. One backend / one presentation path per session unless a deliberate, measured comparison mode is implemented.
- Do not create a new overlay every time Start is pressed. Reuse one owned layer or reject duplicate starts.
- On stop, remove the output layer and release all session-owned resources exactly once.
- Do not use stale frames as if they were fresh generated frames.
- Do not report FPS from capture count, interpolation count, or overlay draw calls. Use actual presentation feedback where available.
- Do not claim the overlay path inserts frames into CODM's internal swapchain.
- Do not merge or release an unverified fix.

## Rollback and safety

Before changing capture or overlay lifecycle, preserve the current branch/commit and inspect uncommitted changes. Avoid destructive resets and force pushes. Keep the app recoverable if an overlay goes black or covers the screen. Provide a reliable stop/disable path and test it before enabling any automatic startup behavior.
