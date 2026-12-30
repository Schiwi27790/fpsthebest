# FPS The Best

An Android gaming utility and frame-generation research project.

## Current implementation

- Kotlin and Jetpack Compose Android application.
- Shizuku-backed display refresh-rate and Android Game Mode requests.
- Device, battery, memory, display-mode, game-list and floating HUD utilities.
- Experimental Qualcomm Adreno Frame Motion Extrapolation (AFME) output path:
  - Android MediaProjection captures a user-selected app window.
  - A runtime probe requires the driver's `GL_QCOM_frame_extrapolation` extension and native entry point.
  - Captured frames are uploaded to GLES textures and passed to Qualcomm's GPU extrapolation function.
  - A full-screen trusted Accessibility overlay displays alternating captured and extrapolated images.

## Critical distinction: overlay output is not game-surface insertion

The AFME prototype can create extrapolated frames for a separate full-screen overlay. It does not replace CODM's internal swapchain or SurfaceFlinger layer. The game continues rendering normally underneath, while the overlay displays a captured copy. This can add capture/display latency and may be detected or blocked by game anti-cheat. It is experimental until tested on the actual device and CODM build.

For the capture prompt, select the CODM app window only. Capturing the entire display can include the overlay itself and create recursive feedback.

The public Adreno Neural Fusion SDK is not a fit for the reference SM8735 / Snapdragon 8s Gen 4 device: its current requirements specify Snapdragon 8 Elite Gen 6 and newer. The AFME prototype instead calls Qualcomm's public GLES frame-extrapolation extension if the installed device driver exposes it.

## Runtime requirements

- Snapdragon/Adreno device whose GLES driver exposes `GL_QCOM_frame_extrapolation`.
- Android Accessibility setting enabled for “FPS The Best Frame Output”. This service creates a trusted non-touchable overlay so touches can pass through on Android 12+; it does not read window content or inject gestures.
- User-approved MediaProjection capture of the CODM app window.
- A high-refresh display mode for the overlay output. A 120 Hz panel does not mean CODM itself renders 120 unique frames.

If the runtime extension is missing, the app must report unsupported and stop; it must not silently fall back to fake frame counts.

## Direct game-layer insertion

True insertion into CODM's own presentation stream is still not implemented. That requires integration inside the game's renderer, an OEM/vendor system component, or a custom platform build with compositor integration. Do not describe this overlay prototype as native in-game 2x/3x frame generation.

See `docs/FRAME_GENERATION_STATUS.md` for the architecture, limits and acceptance criteria.

## AI contributor handoff

Before changing frame-generation code, read [`AI_HANDOFF/README.md`](AI_HANDOFF/README.md) and all linked handoff documents. The handoff records the unresolved duplicate-CODM-screen bug, the intended outcome, platform constraints, engineering rules, and device acceptance tests.
