# Verification and Acceptance Tests

A build passing is only the first gate. The project is not complete until all applicable runtime gates pass.

## Gate 1 — source and build integrity

- [ ] Inspect the actual branch and commit being tested.
- [ ] Confirm the APK package ID, version, ABI, and native libraries.
- [ ] Run Kotlin/Gradle unit tests and native tests available in the repository.
- [ ] Build a clean arm64 debug APK.
- [ ] Review CI logs; do not rely only on a green badge.
- [ ] Confirm the app has a working emergency Stop/disable route.

## Gate 2 — capture correctness

Use a simple test app with a moving high-contrast object before testing CODM.

- [ ] Capture exactly one source stream.
- [ ] Record monotonically increasing source timestamps.
- [ ] Confirm the capture excludes FPS The Best's output layer.
- [ ] Confirm the app does not recursively capture its own output.
- [ ] Confirm rotation, resolution, crop, aspect ratio, and density are correct.
- [ ] Confirm only one MediaProjection / VirtualDisplay / ImageReader session exists.
- [ ] Stop and restart repeatedly; no stale sessions or duplicate overlays remain.

## Gate 3 — interpolation correctness

- [ ] Use two distinct frames containing known motion.
- [ ] Generate a midpoint frame and compare it with synthetic ground truth.
- [ ] Confirm the midpoint is not byte-identical to either input when motion exists.
- [ ] Confirm static scenes do not create fake motion.
- [ ] Test scene cuts, occlusion, fast motion, UI/text, and repeated frames.
- [ ] Record interpolation success/failure and p50/p95 processing latency.
- [ ] Distinguish true synthesized frames from duplicated or merely alternated source frames.

## Gate 4 — single-view presentation

- [ ] Only one game view is visible.
- [ ] No second CODM image or second loading screen.
- [ ] No stretched, offset, scaled, or cropped duplicate.
- [ ] No persistent raw-capture mirror behind or above the intended output.
- [ ] No overlay feedback loop.
- [ ] Touches continue to behave correctly and the output can be stopped safely.
- [ ] No black-screen lockout after permission denial, app crash, rotation, or stop.

## Gate 5 — CODM device test

On the owner's actual Snapdragon 8s Gen 4 / Adreno 825 / Android 17 device:

- [ ] Record app version, commit, CODM version, Android build, GPU driver, and runtime capability report.
- [ ] Test CODM launch and loading screens first. There must not be two copies.
- [ ] Test actual gameplay, not only menus.
- [ ] Record source FPS, generated-frame rate, output presentation cadence, dropped frames, and p50/p95 end-to-end latency separately.
- [ ] Verify actual presentation timestamps; do not infer displayed FPS from generated count.
- [ ] Check thermal behavior and sustained performance.
- [ ] Test stop/restart and app switching.
- [ ] Review logcat and app diagnostics for duplicate sessions, surface ownership, failed imports, Vulkan errors, and overlay lifecycle issues.

## Gate 6 — claim boundary

Only claim **interpolation preview** if a separate preview surface works and its output is validated.

Only claim **CODM overlay frame generation** if the generated frames are validated and displayed in a single overlay view with measured cadence. State that the game surface itself is not modified.

Only claim **true in-game frame generation / FPS doubling** if evidence proves generated buffers are presented in CODM's actual presentation stream / display layer at the measured cadence. A second overlay, a duplicated mirror, a successful JNI call, or a green CI build is not sufficient.

## Required report for every attempted fix

Include:

- Commit SHA and branch.
- Exact files changed and why.
- Build/test commands and outcomes.
- Device/runtime tests actually performed.
- Before/after evidence for the duplicate-screen bug.
- Remaining limitations and blockers.
- Whether the fix is safe to merge/release.

Never fabricate device test results. If the physical device was not available to the agent, mark those tests **not run**.
