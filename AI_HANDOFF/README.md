# FPS The Best — AI Contributor Handoff

This folder is the authoritative working brief for any AI agent or developer connected to this repository. Read these documents before changing code:

1. [Project goal and non-goals](PROJECT_GOAL.md)
2. [Current failure and engineering rules](CURRENT_FAILURE_AND_RULES.md)
3. [Verification and acceptance test plan](ACCEPTANCE_TESTS.md)

## Immediate status

**The app is not fixed.** The owner reports that starting frame generation still shows two CODM images / two CODM loading screens at the same time. This is a user-observed failure, not an acceptable frame-generation result.

The latest known successful CI debug build was produced from branch `feat/bloodframe-vulkan-2x`, commit `6eca9cfbb4d784977cdf7fac876d5a6150f8e034`. A successful compile only proves that the APK builds. It does not prove the generated image is a valid intermediate frame, that the output is correctly presented, or that the game is running at 2x FPS.

The project has an existing architecture/status document at [docs/FRAME_GENERATION_STATUS.md](../docs/FRAME_GENERATION_STATUS.md). Read it too. It contains important Android compositor and privilege-boundary constraints.

## Required working approach

- Inspect the current default branch, active feature branches, open PRs, CI status, and the actual source before editing.
- Preserve a rollback point before risky changes.
- Reproduce and diagnose the duplicate-screen problem. Do not hide it by renaming the overlay, changing labels, or claiming success.
- Keep capture, interpolation, and presentation as separate measurable stages.
- Do not create a second full-screen CODM mirror and call it frame generation.
- Do not claim true in-game frame insertion unless generated buffers are demonstrably presented in CODM's own display layer / presentation stream.
- Make the smallest technically justified changes. Avoid unrelated refactors.
- Build and run relevant tests after each meaningful change. Inspect logs and runtime diagnostics.
- Commit and push verified changes. Do not merge or publish a release while required checks fail or the result remains unverified.
- Be explicit about what was tested on CI versus on the owner's physical device.

## Device target

The owner's reference device is a Xiaomi device using Qualcomm Snapdragon 8s Gen 4 (SM8735), Adreno 825, Android 17. Treat reported capabilities as device-specific evidence only after checking them at runtime. Do not assume a Qualcomm extension or Vulkan feature exists merely because the chipset family supports a similarly named feature.

## What counts as success

The app must produce a single coherent game view. No duplicated CODM image, no second loading screen, no recursive capture of its own output, and no persistent mirrored full-screen layer. Any generated intermediate frame must be temporally between two distinct source frames and must be validated as such. If the platform cannot present it in CODM's actual layer, report that limitation plainly rather than marketing an overlay preview as native game frame generation.
