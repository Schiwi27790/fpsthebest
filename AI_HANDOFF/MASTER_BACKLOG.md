# Master Backlog — All Known Work Remaining

This is the actionable implementation list. Update status and attach evidence when a task changes. Never mark a task complete because it compiles.

Status: **DONE IN SOURCE** = code exists; **VERIFY** = runtime/device evidence missing; **DEFECT** = known failure; **NOT IMPLEMENTED** = missing capability.

## P0 — Blocking frame-generation usability

### P0.1 Remove duplicate CODM image / loading screen — DEFECT
- [ ] Remove the default translucent full-screen mirror from `FrameGenerationOverlayAccessibilityService.attachOutput()`.
- [ ] Remove `WindowManager.LayoutParams.alpha = 0.50f` mirror composition over live CODM. Do not replace it with a differently opaque or shifted duplicate.
- [ ] Ensure only one coherent game image is visible.
- [ ] Verify CODM loading screen and gameplay both show once.
- [ ] Keep any diagnostic preview opt-in and separate from gameplay.

Source-confirmed cause: Accessibility overlay code explicitly says it blends captured game content over the live CODM layer and sets alpha to 0.50. Capture service uses `VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR`. This explains the second game image.

### P0.2 Fix capture source and feedback — DEFECT / VERIFY
- [ ] Replace or explicitly constrain the current display-mirror capture path.
- [ ] Implement Android's supported app-window capture selection where available, or fail closed / document a safe fallback.
- [ ] Prove capture excludes FPS The Best output layer.
- [ ] Detect recursive capture, repeated/stale frames and feedback.
- [ ] Correct README wording: current source does not establish user-selected CODM app-window capture.

### P0.3 Make session lifecycle idempotent — VERIFY
- [ ] Audit repeated Start taps, duplicate service intents, permission callbacks, rotation, process death and stop/restart.
- [ ] Enforce one active MediaProjection, VirtualDisplay, ImageReader, worker, Bloodframe context and output layer per session.
- [ ] Reject a second start or tear down old resources before replacing them.
- [ ] Make stop/revocation/error cleanup idempotent.
- [ ] Ensure all error paths remove output and leave CODM visible.
- [ ] Keep emergency stop in UI and notification.

### P0.4 Validate generated frames — VERIFY
- [ ] Build deterministic synthetic moving-pattern test.
- [ ] Prove output is a plausible temporal midpoint from two distinct timestamped frames.
- [ ] Reject repeated, stale, blank or merely alternated source frames as generated.
- [ ] Test static scenes, cuts, occlusion, UI/text, fast motion and resolution changes.
- [ ] Separate source frames, interpolation attempts, successful generated buffers, overlay submissions and confirmed presentations.
- [ ] Never call generated count displayed FPS.

### P0.5 Verify Bloodframe/MAKO on owner's phone — VERIFY
- [ ] Verify all model SHA-256 values and successful initialization on Snapdragon 8s Gen 4 / Adreno 825.
- [ ] Record Vulkan device/driver UUID, extensions, AHardwareBuffer usage/format support and synchronization diagnostics.
- [ ] Prove allocation, input writes, context creation, history priming, present, wait and output readback work without errors.
- [ ] Visually inspect generated output.
- [ ] Measure p50/p95 capture-to-output latency, processing latency, dropped frames, CPU/memory usage and thermals.
- [ ] Validate long sessions and restart behavior.

### P0.6 Determine achievable product claim — NOT IMPLEMENTED
- [ ] Determine whether CODM game-layer insertion is possible through supported interfaces on this device.
- [ ] Investigate game-engine integration, OEM/vendor support, platform-signed system component or custom system build as applicable.
- [ ] Do not assume Shizuku shell access grants SurfaceFlinger or CODM surface ownership.
- [ ] Do not claim true in-game 2×/3× FPS without proof generated buffers enter CODM's actual presentation stream.
- [ ] If ordinary app privileges cannot achieve insertion, document the limitation and distinguish a preview from native in-game generation.

## P1 — Performance and robustness
- [ ] Replace CPU bitmap↔AHardwareBuffer copies with GPU-resident transport/compute where supported.
- [ ] Replace per-frame blocking waits with correct external semaphore/fence synchronization where safe.
- [ ] Query Vulkan extensions, queue families, image formats, AHardwareBuffer compatibility, storage/transfer usage and FP16 arithmetic/storage independently.
- [ ] Respect diagnostic evidence that FP16 storage was reported unsupported; do not assume it.
- [ ] Bound in-flight frames/queue depth and drop stale work.
- [ ] Add duplicate-frame and scene-cut detection, motion confidence and occlusion-aware fallback.
- [ ] Add thermal monitoring and graceful degradation/stop.
- [ ] Add automated native image-correctness tests and Android lifecycle/instrumentation tests.
- [ ] Test sustained gameplay and memory pressure.

## P2 — Existing app feature validation and UX
- [ ] Audit all UI controls for preference-only behavior; remove or label unsupported controls.
- [ ] Test all Engine, Booster, Metrics, Games and Settings navigation/actions.
- [ ] Test installed-game discovery, launch, Usage Access, foreground detection and per-game profile behavior.
- [ ] Test HUD/beacon/crosshair drawing, drag persistence, visibility, notification and stop.
- [ ] Test Shizuku absent, denied, binder death, grant and shell-command failure.
- [ ] Test display refresh requests on target OEM; always compare actual measured Hz.
- [ ] Keep Quick Boost claims limited to best-effort cleanup and observed cache/RAM data.
- [ ] Add safe diagnostic export without capturing game content or sensitive app data.
- [ ] Update README/wiki/in-app status text when implementation changes.

## P3 — CI, release and repository quality
- [ ] Add Kotlin unit tests, native tests, lint/static analysis and dependency provenance checks to CI.
- [ ] Add instrumentation tests for permissions, projection lifecycle, duplicate starts and overlay cleanup.
- [ ] Add signed release APK/AAB workflow only after owner configures secure signing secrets.
- [ ] Publish GitHub Releases only after device acceptance tests pass.
- [ ] Record APK SHA-256, version, source commit and CI run in release notes.
- [ ] Preserve rollback commit/tag before risky capture/native/compositor changes.
- [ ] Keep model weights out of APK and retain CC BY-NC attribution/licensing.

## Acceptance rule
P0.1–P0.5 must pass before calling the overlay implementation a working interpolation preview. P0.6 must be resolved before claiming actual CODM in-game frame generation. A green CI build is not device verification.
