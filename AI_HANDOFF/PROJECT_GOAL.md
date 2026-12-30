# Project Goal

## Primary objective

Investigate and, where Android's supported platform interfaces permit it, implement genuine real-time frame interpolation / frame generation for Call of Duty: Mobile (CODM) on the owner's Snapdragon 8s Gen 4 / Adreno 825 device.

The intended user experience is:

1. Open FPS The Best.
2. Explicitly start a frame-generation session.
3. Launch or return to CODM.
4. See **one** normal, correctly aligned CODM image — not two copies, not two loading screens, not a stretched duplicate.
5. If frame generation is genuinely working, motion should be smoother because valid intermediate frames are produced and presented at the appropriate cadence.
6. Stop the session and restore the display cleanly.

The desired target is 2x frame generation (one synthesized intermediate frame between successive source frames). Do not promise 2x, 3x, or a specific FPS until measured.

## Definition: real frame generation

A generated frame is a newly synthesized temporal intermediate image derived from at least two distinct source frames and motion/temporal information. It is not:

- a second copy of CODM;
- a scaled, stretched, cropped, or offset copy;
- a second app window or duplicate loading screen;
- a screenshot repeatedly displayed;
- a frame counter increment;
- a simple alternation of original frames that is described as interpolation;
- an overlay that merely mirrors CODM.

The generated image must be checked for temporal correctness, geometry, aspect ratio, visual artifacts, and presentation timing.

## Three independent engineering stages

1. **Capture:** obtain consecutive source frames from a user-authorized capture path. Record source timestamps and ensure the capture does not include FPS The Best's own output layer.
2. **Interpolation:** synthesize an intermediate frame from temporally adjacent source frames. Verify the output differs meaningfully from both inputs where motion exists, and resembles a plausible point in between.
3. **Presentation:** present the original and synthesized frames at the intended cadence without creating a second persistent game image or recursive overlay.

A successful capture or interpolation stage does not prove presentation works. A successful APK build does not prove any of these runtime stages work.

## Platform reality and constraints

A regular third-party Android app using MediaProjection and an app-owned overlay can capture user-approved content and display its own output layer. It does not thereby gain permission to replace CODM's private Vulkan swapchain, BufferQueue, or SurfaceFlinger layer. An overlay preview is a separate compositor layer and can look like a second copy of the game.

True insertion into an unrelated game's presentation stream may require game-engine integration, OEM/vendor cooperation, a platform-signed system component, or a custom Android system build. Do not use hidden APIs, guessed SurfaceControl transaction codes, root assumptions, or Shizuku shell privileges as if they grant ownership of CODM's private surface.

If true in-game insertion is not technically possible through supported interfaces on this device, state that clearly. A reliable single-view interpolation demo may still be useful, but it must be labelled as a preview/demo and not as CODM in-game FPS doubling.

## Non-goals

- Showing two CODM screens simultaneously.
- Displaying a second loading screen.
- Making a duplicate or stretched image appear to be a generated frame.
- Reporting generated-frame counts as actual displayed FPS.
- Hiding unsupported hardware/driver capability behind a software fallback.
- Claiming compatibility based only on Snapdragon branding or Vulkan version.
- Disabling CODM security/anti-cheat or bypassing its protections.

## Reference architecture notes

Read [the existing architecture status](../docs/FRAME_GENERATION_STATUS.md). It documents the AFME overlay prototype, Bloodframe/MAKO integration, AHardwareBuffer path, licensing, and the fact that game-surface insertion remains unimplemented / unverified.

The MAKO-FG model assets are licensed CC BY-NC 4.0. Preserve the license and attribution, do not bundle restricted weights into the APK, and do not use them commercially.
