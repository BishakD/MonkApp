---
description: Project invariants, UI/haptics conventions, detection isolation, and asset rules for Monk App (formerly BrainGuard).
---

# Monk App — Workspace Rules

## Identity & Packaging
- Display name is **Monk App** (`@string/app_name`), mode name is **Monk Mode** (not "Strict Mode").
- **Increment the distributed APK version filename by `0.1` on every new change/release** — current is **`MonkApp_v1.7.apk`**, next change is **`MonkApp_v1.8.apk`**, then `MonkApp_v1.9.apk`, etc. (rename the Drive file and update release tag/asset name accordingly so phones never install a stale cached copy).
- Keep `applicationId = "com.brainguard.app"` and package namespace `com.brainguard.app` unless the user explicitly asks for a breaking reinstall migration.
- When renaming/updating branding assets, preserve existing drawable resource names (`brain_healthy`, `brain_strict`, `brain_referee`, etc.) unless refactoring references deliberately.

## Reel Detection Isolation
- In `ReelDetector.kt` and `BrainGuardAccessibilityService.kt`, keep **Instagram** and **YouTube Shorts** pipelines strictly isolated (`inspectYouTubeShorts` + separate `youtubeTracker` vs `reelTracker`). Changes to YouTube must not alter Instagram counting or Stories exclusion logic.
- Persist `lastScreenClassName` across non-screen widget events on `TYPE_WINDOW_STATE_CHANGED` so Instagram Stories exclusion stays reliable.

## Compose, Material 3 Expressive & Haptics
- **Never animate `999.dp` with bouncy `MotionScheme.expressive().fastSpatialSpec()`.** Overshoot produces negative corner radii and crashes `RoundedCornerShape`. Use true pill radii (`21.dp`–`24.dp`) and always coerce animated corner radii `>= 0.dp` and animated weights `>= 0.01f`.
- Trigger haptics via `performCrispHaptic(context, strong)` (`VibratorManager` / `Vibrator`) on every interactive control (nav tabs, toggles, steppers, settings icons, Monk Mode buttons). Do **not** use `HapticFeedbackType.TextHandleMove`.
- Keep `BackHandler` + `subScreenBackStack` working so Android Back/edge-swipe pops sub-screens and sheets instead of exiting the app immediately.

## Assets & Patching Guardrails
- Never reuse raw user reference screenshots/video frames verbatim when asked for clean mascot assets. Generate fresh sprites on pure white with zero background glow/shadow, remove **enclosed** interior white pockets (e.g., mudra finger rings) with flood-fill + 2-pass inward matte de-fringe, and visually verify on `#0A0907`.
- Use **pure Pillow** (`PIL.Image`, `load()`, `collections.deque`) — `numpy` is not installed on this VM.
- When patching Kotlin regex literals via Python scripts, always use raw strings (`r"""..."""`) so `\d`, `\s`, `\b` do not compile as invalid Kotlin escape sequences.

## Working Style
- Keep read-only exploration tight and move swiftly to edits/artifacts; give brief status updates when running multi-step work.
