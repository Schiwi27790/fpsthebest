# Implemented Features Inventory

This records what exists in merged `main`. "Implemented in code" does not mean physical-device validation passed. Keep source implementation, CI evidence and device verification separate.

Last source audit: 2026-12-30. Default branch: `main`.

## App shell and navigation
- Kotlin Android app with Jetpack Compose and a dark GameZ-inspired UI.
- Engine, Booster, Metrics and Games bottom tabs; separate Settings screen.
- Shared ViewModel/StateFlow and SharedPreferences.
- Help action opens the repository wiki.

Sources: `MainActivity.kt`, `ui/AppRoot.kt`, `ui/AppViewModel.kt`, `data/AppPrefs.kt`.

## Engine and display controls
- Live measured display refresh-rate readout and supported display-mode enumeration.
- Device model / SoC information.
- Shizuku availability and permission status.
- Shizuku-backed shell requests for Android min/peak refresh-rate settings and Android Game Mode / Game Manager interventions where supported.
- Custom supported-Hz selection and OFF/reset path.
- Shell command result is checked before preferences are saved; active Hz is measured separately.

Limits: these are display-policy requests, not frame generation. OEM policy may ignore them. A high-refresh panel does not prove CODM renders at that FPS. No GPU/CPU clock locking or thermal-throttling prevention exists.

Sources: `data/FrameBoost.kt`, `data/DeviceRepository.kt`, `ui/screens/EngineScreen.kt`.

## Device telemetry and metrics
- CPU load estimate from `/proc/stat` deltas.
- RAM total/available/used from ActivityManager.
- Battery percentage, charging state and reported temperature.
- Current refresh rate, supported display modes, device manufacturer/model, Android version/API, SoC string, core count, RAM and display resolution.
- Network transport label.
- TCP connection-time tests to supplied hosts. UI correctly distinguishes TCP connection timing from ICMP ping.
- Periodic snapshot refresh.

Limits: CPU estimate is not per-game GPU utilization; TCP connect timing is not ICMP ping; no trusted in-game FPS or GPU-clock telemetry.

Sources: `data/DeviceRepository.kt`, `ui/screens/MetricsScreen.kt`, `ui/screens/ToolsScreen.kt`.

## Game discovery and profiles
- Enumerates launchable apps Android categorizes as games, showing labels/icons.
- Launches selected games and stores selected/last package.
- Performance, Balanced and Battery profiles currently control HUD/telemetry refresh cadence, not GPU tuning.
- Per-game automatic-mode preference.
- Optional foreground-game detection through UsageStatsManager / UsageEvents, requiring Usage Access.
- Global automatic game-detection toggle.
- Applies a configured display request before launch when enabled.

Limits: discovery depends on Android package visibility/category metadata; Usage Access is required for detection.

Sources: `data/GameRepository.kt`, `data/Models.kt`, `data/AppPrefs.kt`, `ui/screens/GamesScreen.kt`.

## Floating HUD, beacon and crosshair
- Foreground HUD service, draggable/persisted beacon and HUD positions.
- Floating telemetry for available RAM, CPU, battery, refresh rate and TCP latency.
- Hide/show and quick boost actions.
- Profile-driven HUD refresh cadence.
- Crosshair shapes: Cross, Dot, Ring, Triple.
- Crosshair color, size, gap, thickness, alpha, outline and X/Y offset settings.
- Overlay state persistence, safe view removal and notification Stop action.

Limits: HUD readings are device telemetry, not CODM FPS. Requires Android overlay permission. Crosshair is visual only; it does not change aim/input or game files.

Sources: `overlay/HudService.kt`, `overlay/OverlayViews.kt`, `data/AppPrefs.kt`.

## Quick Boost / cleanup
- Best-effort request to stop recently used third-party processes via `ActivityManager.killBackgroundProcesses`.
- Clears only this app's internal and external cache directories.
- Requests garbage collection for this process.
- Measures available RAM before/after and reports cache bytes cleared and process-stop requests attempted.

Limits: Android may ignore process-stop requests. No guaranteed RAM gain, CPU/GPU boost, thermal prevention or FPS gain.

Sources: `data/Booster.kt`, `ui/AppViewModel.kt`, `ui/screens/BoosterScreen.kt`, `overlay/HudService.kt`.

## Settings and permissions
- Shizuku service and permission status/request.
- Developer Options / wireless debugging settings link.
- Display-over-other-apps, Usage Access, battery optimization and notification settings links.
- Accessibility service for frame output.
- Per-session MediaProjection consent.
- Root is not required by current code.

Sources: `data/PlatformUtils.kt`, `ui/screens/SettingsScreen.kt`, `AndroidManifest.xml`, `res/xml/frame_generation_accessibility_service.xml`.

## CPU interpolation reference
- Bounded CPU block-matching, luma-based motion search and bidirectional warp/blend.
- Configurable interpolation fraction and processing caps.
- Returns processing dimensions, elapsed time, motion block count and average motion estimate.

Limits: reference/correctness code only, not a real-time 120 Hz engine. Artifacts possible with occlusion, cuts, blur, repeated textures and large motion. Not equivalent to displaying an in-game frame.

Source: `data/MotionCompensatedInterpolator.kt`.

## MediaProjection capture
- User-consented MediaProjection foreground service and persistent notification Stop action.
- RGBA_8888 ImageReader with three-image queue.
- Dedicated HandlerThread for processing.
- Capture dimension bounded to 1280 px maximum dimension.
- Acquires latest image; drops when processing is busy.
- Handles captured-content resize by replacing ImageReader surface and resizing VirtualDisplay.
- Converts Image planes to Bitmap.
- Tracks source/generated/dropped counters, status and latency.
- Releases projection, VirtualDisplay, ImageReader, worker and output overlay on stop.
- Resets Bloodframe per-session context.

**As-built source fact:** the service calls `createVirtualDisplay(..., VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ...)` using display metrics. It does not currently prove app-window-only CODM capture or provide an implemented app-window target picker. Any README claim that the current code selects the CODM app window is stale.

Source: `capture/CaptureProcessingService.kt`.

## Qualcomm AFME GLES prototype
- JNI bridge in `capture/AdrenoFrameMotion.java` and `app/src/main/cpp/AdrenoFrameMotion.cpp`.
- Runtime check for exact `GL_QCOM_frame_extrapolation` extension and `glExtrapolateTex2DQCOM` entry point.
- GLES 3 renderer with three textures and Qualcomm extrapolation call when supported.
- Unsupported state is reported instead of silently claiming support.
- Transparent initial/error rendering is intended to avoid black-screen lockout.

Limits: depends on OEM driver exposing the exact extension; separate overlay only; not CODM swapchain insertion; requires physical Adreno 825 verification.

## Bloodframe Vulkan / MAKO-FG prototype
Implemented in merged main:
- Bloodframe source pinned as Git submodule `third_party/bloodframe` at `2eff8c871a7dadc59dc42afd2ebaac9b6c4def79`.
- CMake/NDK builds arm64-v8a native library and links it into `libafme.so`.
- JNI exposes API probe, MAKO initialization, generated-frame processing and per-session context reset.
- Creates Vulkan 1.1 host instance; enumerates devices; obtains device/driver UUIDs; prefers Qualcomm when present; supplies host `vkGetInstanceProcAddr`.
- Experimental MAKO backend configured for SDR RGBA8 and one generated frame per source frame (intended 2×).
- MAKO-FG V1.24 assets downloaded externally from immutable Hugging Face revision; every file SHA-256 checked before atomic installation in private app storage.
- Model weights are not bundled in APK.
- Allocates two RGBA8 input AHardwareBuffers and one output AHardwareBuffer using Bloodframe-reported usage flags plus CPU access.
- Copies captured RGBA_8888 bitmaps into alternating input buffers.
- Primes temporal history before expected generated output.
- Calls `bb_lsfg_present`, waits for completion, reads generated output back into a bitmap and submits it to the separate overlay.
- Releases per-session buffers/context on stop; runtime may remain initialized for another session.
- Engine UI exposes model installation/verification, backend state, capture status and counters.

Limits / unproven:
- CPU bitmap↔AHardwareBuffer copies and blocking waits make this a correctness/integration prototype, not a low-latency GPU-resident pipeline.
- CI compilation does not prove runtime initialization on Adreno 825.
- Runtime initialization does not prove visually correct interpolation.
- Generated output is presented in a separate accessibility overlay, not CODM's private Vulkan swapchain/game Surface.
- Counters are not proof of presentation cadence or actual FPS.
- Physical gameplay, latency, thermal and anti-cheat validation remain unrecorded.

### Mandatory MAKO licence
Model assets are CC BY-NC 4.0, non-commercial only. Attribution: “MAKO FG by Eugenio Segala”. Preserve licence/attribution, do not bundle weights in APK and do not use commercially. Bloodframe source licence does not override model licence.

Sources: `third_party/bloodframe`, `app/src/main/cpp/AdrenoFrameMotion.cpp`, `app/src/main/cpp/CMakeLists.txt`, `capture/AdrenoFrameMotion.java`, `capture/MakoModelInstaller.kt`, `capture/CaptureProcessingService.kt`, `capture/FrameGenerationRenderer.kt`, `capture/FrameGenerationOverlayAccessibilityService.kt`.

## Build and delivery pipeline
- GitHub Actions `.github/workflows/android-build.yml`.
- Recursive submodule checkout, glslang-tools, Java 17, Gradle.
- Builds `:app:assembleDebug` and uploads `fpsthebest-debug-apk` artifact for 14 days.
- Android config: package `com.fpsthebest.app`; min SDK 26; target/compile SDK 34; NDK 27.2.12479018; Java 17; arm64-v8a only; versionName 1.1.0 / versionCode 2.

Not implemented in workflow: signed release APK/AAB, GitHub Release publishing, physical-device tests.

## Merged implementation history
PRs #1–#8 are merged into main:
- #1 CPU interpolation reference and truthful engine status.
- #2 navigation, functional help/settings routing, Shizuku/permission setup and GameZ-style UI.
- #3 MediaProjection capture benchmark, foreground service, counters and cleanup.
- #4 truthful controls/feedback, removal of preference-only fake controls, permission checks, bounded capture, auto game detection, profile cycling and cleanup metrics.
- #5 Qualcomm AFME translucent full-screen overlay prototype.
- #6 Bloodframe native Vulkan dependency/submodule and API linkage.
- #7 MAKO installer and Vulkan runtime initialization.
- #8 Bloodframe AHardwareBuffer frame path and generated bitmap submission to overlay.

Merged code scope is not physical-device validation. Inspect current source rather than trusting old PR descriptions.
