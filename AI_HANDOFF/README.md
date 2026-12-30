# FPS The Best — AI Contributor Handoff

This folder is the authoritative project brief for any AI agent or developer connected to this repository. Read the documents in this order before changing code.

1. [Project goal and non-goals](PROJECT_GOAL.md)
2. [Implemented features inventory](IMPLEMENTED_FEATURES.md)
3. [Current failure and engineering rules](CURRENT_FAILURE_AND_RULES.md)
4. [Master backlog — all known work remaining](MASTER_BACKLOG.md)
5. [Repository source map](REPO_MAP.md)
6. [Verification and acceptance tests](ACCEPTANCE_TESTS.md)

Also read the existing [frame-generation architecture/status document](../docs/FRAME_GENERATION_STATUS.md).

## Current status — 2026-12-30

**The app is not fixed.** The owner reports that starting frame generation still displays two CODM images / two CODM loading screens. This is the primary unresolved defect.

A source audit of the merged `main` branch found the direct cause of the intended visual layering:
- `FrameGenerationOverlayAccessibilityService.kt` explicitly describes blending a captured game mirror over the still-running game.
- Its output `WindowManager.LayoutParams.alpha` is set to `0.50f`.
- `CaptureProcessingService.kt` creates a VirtualDisplay using `VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR` and display metrics. It does not currently implement a verified user-selected CODM app-window capture target.

This implementation creates a second game image. It violates the current requirement and must be treated as a defect, not a desired feature. Do not preserve the 50% mirror effect as the default output.

## What is already implemented

The feature inventory describes the current code in detail. At a high level, the app already contains:
- Kotlin / Jetpack Compose app with Engine, Booster, Metrics, Games and Settings screens.
- Device telemetry, supported display-mode detection and TCP connection-time tests.
- Shizuku-backed Android refresh-rate / Game Mode requests.
- Installed game discovery, game launch, per-game profiles and optional UsageStats-based foreground detection.
- Floating HUD, beacon, configurable crosshair and quick cleanup.
- Consent-based MediaProjection capture service with ImageReader, bounded capture dimensions, frame-drop handling, resize handling, notifications and teardown.
- CPU block-matching interpolation reference.
- Qualcomm GLES AFME extension probe / extrapolation prototype.
- Pinned Bloodframe Vulkan native dependency and experimental MAKO-FG runtime integration.
- SHA-256-verified external MAKO model installer.
- Experimental AHardwareBuffer input/output path and separate overlay renderer.
- GitHub Actions arm64 debug APK build and artifact upload.

**These are source-level implementation facts, not claims that every feature has passed physical-device validation.** See [IMPLEMENTED_FEATURES.md](IMPLEMENTED_FEATURES.md).

## Highest-priority work

1. Remove the duplicate/mirrored CODM layer and deliver one coherent game view.
2. Correct the capture source: current code uses AUTO_MIRROR; app-window selection is not implemented/verified.
3. Enforce one idempotent capture session and one output layer, with safe teardown and emergency stop.
4. Validate actual synthesized intermediate frames using a deterministic moving test pattern.
5. Test MAKO/Bloodframe runtime and output on the owner's Snapdragon 8s Gen 4 / Adreno 825 / Android 17 device.
6. Establish whether actual CODM game-layer insertion is possible with supported privileges. An ordinary overlay does not equal in-game frame insertion.
7. Optimize GPU transport/synchronization and latency only after correctness is demonstrated.

See [MASTER_BACKLOG.md](MASTER_BACKLOG.md) for the complete task list.

## Repository history

The feature groups in PRs #1–#8 have been merged into `main`. PR #8 is confirmed merged at merge commit `bf7cdd04566c89dc1edded4f44f3e09cef0be2df`. The merged PRs added the CPU reference, app/UI controls, capture benchmark, truthful control behavior, AFME overlay prototype, Bloodframe build/runtime integration, MAKO model installation, and AHardwareBuffer processing path.

Do not assume old PR descriptions reflect current source behavior. Inspect the checked-out `main` code before modifying it.

## Mandatory engineering rules

- Preserve a rollback point before risky native, capture, overlay, or compositor changes.
- Reproduce the duplicate screen before and after the fix; use CODM loading and gameplay.
- Never show raw captured CODM as a persistent second full-screen view.
- Never stack AFME and Bloodframe output paths in the same session.
- Never capture the app's own output layer.
- Keep one owner for every MediaProjection, VirtualDisplay, ImageReader, worker thread, AHardwareBuffer set, native context and overlay.
- Use supported public Android APIs; do not assume Shizuku shell access grants SurfaceFlinger or CODM surface ownership.
- Do not report generated frames as displayed FPS.
- Run tests and build after changes. Review CI logs.
- Device-specific claims require tests on the owner's actual device.
- Commit and push verified changes. Do not merge/release an unverified fix.
- Preserve MAKO model CC BY-NC 4.0 restriction and attribution. Do not distribute its model weights in the APK or use them commercially.

## Device target

Reference device: Xiaomi model reported as `25053RT47C`, Qualcomm Snapdragon 8s Gen 4 / SM8735, Adreno 825, Android 17. Re-check runtime diagnostics rather than assuming capabilities from the chipset name.

## Current product claim

The repository contains experimental capture/interpolation/overlay components. It does **not** currently prove true 2×/3× CODM in-game frame generation. CODM's own game surface / Vulkan swapchain insertion remains unimplemented and unverified.
