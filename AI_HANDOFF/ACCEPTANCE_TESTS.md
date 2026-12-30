# Verification and Acceptance Tests

A build passing is only the first gate. The project is not complete until all applicable runtime gates pass.

## Gate 1 — source and build integrity

- [ ] Inspect the actual branch, commit, merged PRs and current CI status.
- [ ] Confirm APK package ID, version, ABI and native libraries.
- [ ] Run Kotlin/Gradle unit tests and native tests available in the repository.
- [ ] Build a clean arm64 debug APK.
- [ ] Review CI logs; do not rely only on a green badge.
- [ ] Confirm the app has a working emergency Stop/disable route.
- [ ] Confirm the APK commit matches the source being tested.

## Gate 2 — capture correctness

Use a simple test app with a moving high-contrast object before CODM.

- [ ] Capture exactly one intended source stream.
- [ ] Confirm the Android capture picker/target selection actually selects the test app or CODM window where supported.
- [ ] Confirm the source does not include FPS The Best's output layer.
- [ ] Record monotonically increasing source timestamps.
- [ ] Confirm no recursive capture or overlay feedback.
- [ ] Confirm rotation, resolution, crop, aspect ratio and density are correct.
- [ ] Confirm only one MediaProjection / VirtualDisplay / ImageReader session exists.
- [ ] Stop and restart repeatedly; no stale sessions or duplicate overlays remain.

## Gate 3 — interpolation correctness

- [ ] Use two distinct frames containing known motion.
- [ ] Generate a midpoint frame and compare it with synthetic ground truth.
- [ ] Confirm the midpoint is not byte-identical to either input when motion exists.
- [ ] Confirm static scenes do not create fake motion.
- [ ] Test scene cuts, occlusion, fast motion, UI/text and repeated frames.
- [ ] Record interpolation success/failure and p50/p95 processing latency.
- [ ] Distinguish true synthesized frames from duplicated or merely alternated source frames.
- [ ] Verify history priming is not counted as a generated frame.

## Gate 4 — single-view presentation (mandatory blocker)

- [ ] CODM shows exactly one coherent image at all times.
- [ ] CODM loading screen appears once.
- [ ] No translucent, offset, stretched, scaled or cropped duplicate.
- [ ] No persistent raw-capture mirror behind or above CODM.
- [ ] No overlay feedback loop.
- [ ] If a diagnostic preview is used, it is a separate opt-in mode and is not superimposed on the game by default.
- [ ] Touches continue to behave correctly.
- [ ] Stop removes all frame-output layers.
- [ ] No black-screen lockout after permission denial, app crash, rotation or stop.

## Gate 5 — CODM device test

On the owner's actual Snapdragon 8s Gen 4 / Adreno 825 / Android 17 device:

- [ ] Record app version, commit, CODM version, Android build and GPU driver.
- [ ] Test CODM launch/loading first. There must not be two copies.
- [ ] Test actual gameplay, not only menus.
- [ ] Record source FPS, interpolation rate, output presentation cadence, dropped frames and p50/p95 end-to-end latency separately.
- [ ] Verify actual presentation timestamps; do not infer displayed FPS from generated count.
- [ ] Check thermal behavior and sustained performance.
- [ ] Test stop/restart and app switching.
- [ ] Review logcat and diagnostics for duplicate sessions, surface ownership, failed imports, Vulkan errors and overlay lifecycle issues.

## Gate 6 — claim boundary

Only claim **interpolation preview** if a separate preview surface works and output is validated.

Only claim **overlay frame generation** if generated frames are validated and displayed in a single coherent overlay/preview with measured cadence. State that CODM's own surface is not modified.

Only claim **true in-game frame generation / FPS doubling** if evidence proves generated buffers are presented in CODM's actual presentation stream / game layer at measured cadence. A second overlay, duplicated mirror, successful JNI call, a green CI build or a frame counter is not sufficient.

## Required report for every attempted fix

Include:
- Commit SHA and branch.
- Exact files changed and why.
- Build/test commands and outcomes.
- Device/runtime tests actually performed.
- Before/after evidence for the duplicate-screen bug.
- Source target and active presentation layer.
- Active backend (AFME or Bloodframe) and proof only one is running.
- Capture/interpolation/presentation counters and timing.
- Remaining limitations and blockers.
- Whether the fix is safe to merge/release.

Never fabricate device test results. If the physical device was not available to the agent, mark those tests **not run**.
