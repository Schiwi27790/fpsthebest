# FPS The Best

An Android gaming utility and experimental frame-generation research project.

## Implemented app features

- Kotlin / Jetpack Compose Android app with Engine, Booster, Metrics, Games and Settings screens.
- Shizuku-backed Android display refresh-rate and Game Mode requests (not frame interpolation).
- Device telemetry, game discovery/launch, per-game profiles and optional UsageStats-based game detection.
- Floating HUD, beacon, configurable crosshair and best-effort cleanup tools.
- Consent-based MediaProjection capture and an experimental Qualcomm GLES AFME / Bloodframe Vulkan MAKO-FG processing pipeline.
- GitHub Actions arm64 debug APK build and artifact upload.

See [AI_HANDOFF/IMPLEMENTED_FEATURES.md](AI_HANDOFF/IMPLEMENTED_FEATURES.md) for the complete source-level feature inventory and limitations.

## Frame generation: critical status

**True CODM in-game 2×/3× frame generation is not implemented or verified.**

The repository contains experimental capture, interpolation and output-overlay code. The Bloodframe/MAKO path initializes a Vulkan backend, copies frames through AHardwareBuffers, submits processing, reads generated output back to a bitmap and sends it to a separate Android overlay. The Qualcomm AFME path is a separate GLES prototype dependent on the exact driver extension.

Neither path inserts generated buffers into CODM's private Vulkan swapchain or game-owned Surface. A separate overlay is not native in-game frame generation.

**Known visible defect:** current source creates a full-screen overlay at 50% opacity over the still-running game and uses a VirtualDisplay with `VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR`. This duplicates the CODM image/loading screen. It is a bug against the required single-view experience and is tracked in [AI_HANDOFF/MASTER_BACKLOG.md](AI_HANDOFF/MASTER_BACKLOG.md).

The capture implementation currently uses display metrics and AUTO_MIRROR. It does not yet implement/verify the user-selected CODM app-window capture flow previously described in older documentation. Do not assume the capture source excludes the output overlay.

## Platform boundary

MediaProjection plus an app-owned overlay does not grant permission to replace another app's SurfaceFlinger layer or Vulkan swapchain. Shizuku shell privileges do not imply compositor ownership. True insertion may require game-engine integration, OEM/vendor cooperation, a platform-signed system component or a custom Android build. Do not promise app-only in-game insertion without proving a supported path.

## Device target and testing

Reference target: Xiaomi device reported as model `25053RT47C`, Snapdragon 8s Gen 4 / SM8735, Adreno 825, Android 17. Runtime capabilities must be probed on the actual device.

A successful GitHub Actions build proves compilation only. It does not prove model initialization, valid interpolation, correct single-view output, presentation cadence, latency or in-game FPS.

## AI contributor handoff — mandatory

Any AI agent or developer must read [AI_HANDOFF/README.md](AI_HANDOFF/README.md) before changing code. It links the project goal, implemented feature inventory, duplicate-screen defect and engineering rules, complete backlog, source map, and verification tests.

The handoff is maintained on `main`. Do not mark the project complete or publish a release while blocking acceptance tests fail.
