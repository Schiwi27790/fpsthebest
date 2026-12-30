# Repository Map and Technical Ownership

## Build / project configuration
- `settings.gradle.kts`, root `build.gradle.kts`: Gradle setup.
- `app/build.gradle.kts`: Android app config, Compose, Shizuku, NDK and ABI.
- `gradle/wrapper/`, `gradlew`: Gradle wrapper.
- `.github/workflows/android-build.yml`: debug APK CI build/artifact.
- `.gitmodules`, `third_party/bloodframe`: pinned Bloodframe submodule.

## Entry and navigation
- `MainActivity.kt`: Compose entry, MediaProjection consent launcher, capture service start/stop.
- `FpsTheBestApp.kt`: Application class.
- `ui/AppRoot.kt`: bottom navigation and Settings routing.
- `ui/AppViewModel.kt`: shared state, device refresh, game selection, Shizuku, MAKO install/init, boost and TCP checks.
- `ui/theme/`: colors, theme and typography.
- `ui/components/Shared.kt`: shared cards, buttons, labels and metric components.

## Screens
- `ui/screens/EngineScreen.kt`: backend/model status, Start/Stop capture, display refresh controls.
- `ui/screens/BoosterScreen.kt`: quick cleanup and HUD controls.
- `ui/screens/MetricsScreen.kt`: device telemetry and capture counters.
- `ui/screens/GamesScreen.kt`: installed games, launch, profiles and auto settings.
- `ui/screens/SettingsScreen.kt`: Shizuku and Android permission setup.
- `ui/screens/ToolsScreen.kt`: device information, TCP checks and quick actions.

## Data and device operations
- `data/AppPrefs.kt`: SharedPreferences settings and capture counters/status.
- `data/Models.kt`: data models, GameProfile and Crosshair enums.
- `data/DeviceRepository.kt`: CPU/RAM/battery/network/display/device readings and TCP timing.
- `data/GameRepository.kt`: installed games, launcher intents and UsageStats foreground detection.
- `data/FrameBoost.kt`: Shizuku shell requests for display refresh and Android Game Mode; not interpolation.
- `data/Booster.kt`: best-effort background-process cleanup and app-cache clearing.
- `data/MotionCompensatedInterpolator.kt`: CPU interpolation reference.
- `data/PlatformUtils.kt`: Android Settings intents and permission helpers.

## HUD / frame output
- `overlay/HudService.kt`: foreground service, beacon, HUD, crosshair, profile cadence and game detection.
- `overlay/OverlayViews.kt`: HUD and crosshair drawing.
- `capture/FrameGenerationOverlayAccessibilityService.kt`: trusted non-touchable full-screen output layer; source of known 50%-alpha mirror defect.
- `capture/FrameGenerationRenderer.kt`: GLES textures, drawing, Qualcomm AFME extrapolation and Bloodframe bitmap display.
- `capture/CaptureProcessingService.kt`: MediaProjection, VirtualDisplay, ImageReader, worker, frame conversion, backend selection and teardown.
- `capture/AdrenoFrameMotion.java`: JNI declarations.
- `capture/MakoModelInstaller.kt`: pinned model download and SHA-256 verification.

## Native backend
- `app/src/main/cpp/AdrenoFrameMotion.cpp`: AFME JNI and Bloodframe Vulkan/MAKO JNI, AHardwareBuffer transfer, present and cleanup.
- `app/src/main/cpp/CMakeLists.txt`: Bloodframe and Android/Vulkan/GLES/JNI native linking.
- `third_party/bloodframe`: upstream native Vulkan frame-generation library.

## Documentation
- `README.md`: project overview and handoff links.
- `docs/FRAME_GENERATION_STATUS.md`: architecture and platform constraints.
- `AI_HANDOFF/README.md`: mandatory starting point.
- `AI_HANDOFF/IMPLEMENTED_FEATURES.md`: source-level feature inventory.
- `AI_HANDOFF/MASTER_BACKLOG.md`: defects and remaining implementation tasks.
- `AI_HANDOFF/REPO_MAP.md`: this source map.
- `AI_HANDOFF/PROJECT_GOAL.md`: goal and definitions.
- `AI_HANDOFF/CURRENT_FAILURE_AND_RULES.md`: current defect and engineering rules.
- `AI_HANDOFF/ACCEPTANCE_TESTS.md`: test gates.
