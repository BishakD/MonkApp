---
description: Project invariants, UI/haptics conventions, detection isolation, and asset rules for Monk App (formerly BrainGuard).
---

# Monk App — Workspace Rules

## Identity & Packaging
- Display name is **Monk App** (`@string/app_name`), mode name is **Monk Mode** (not "Strict Mode").
- **Increment the distributed APK version filename by `0.1` on every new change/release** — current is **`MonkApp_v2.2.apk`**, next change is **`MonkApp_v2.3.apk`**, then `MonkApp_v2.4.apk`, etc. Push releases to **GitHub only** (no Drive upload).
- Keep `applicationId = "com.brainguard.app"` and package namespace `com.brainguard.app` unless the user explicitly asks for a breaking reinstall migration.
- When renaming/updating branding assets, preserve existing drawable resource names (`brain_healthy`, `brain_strict`, `brain_referee`, etc.) unless refactoring references deliberately.

## Reel Detection Isolation
- In `ReelDetector.kt` and `BrainGuardAccessibilityService.kt`, keep **Instagram** and **YouTube Shorts** pipelines strictly isolated (`inspectYouTubeShorts` + separate `youtubeTracker` vs `reelTracker`). Changes to YouTube must not alter Instagram counting or Stories exclusion logic.
- Persist `lastScreenClassName` across non-screen widget events on `TYPE_WINDOW_STATE_CHANGED` so Instagram Stories exclusion stays reliable.

## Compose, Nothing OS UI & Haptics
- Follow the **`nothing-os-compose`** skill (`.agents/skills/nothing-os-compose/SKILL.md`): pure `#000000` AMOLED background, monochrome inversion (`#FFFFFF`/`#141414`/`#1C1C1C`), signal red `#D71921` (`0–2` per screen), rare solid yellow `#FFC700`, open-source `Doto` (weight 400–500) + `Space Grotesk` + `Space Mono` fonts (never proprietary NDot/NType/Lettera), zero drop shadows, mechanical zero-overshoot easing (no bouncy M3E springs), in-place `200ms` tab crossfade, and sliding pill thumbs.
- Always coerce animated corner radii `>= 0.dp` and animated weights `>= 0.01f` when animating shapes/layouts.
- Trigger haptics via `performCrispHaptic(context, strong)` (`VibratorManager` / `Vibrator`) on every interactive control (nav tabs, toggles, steppers, settings icons, Monk Mode buttons). Do **not** use `HapticFeedbackType.TextHandleMove`.
- Keep `BackHandler` + `subScreenBackStack` working so Android Back/edge-swipe pops sub-screens and sheets instead of exiting the app immediately.

## Assets & Patching Guardrails
- Never reuse raw user reference screenshots/video frames verbatim when asked for clean mascot assets. Generate fresh sprites on pure white with zero background glow/shadow, remove **enclosed** interior white pockets (e.g., mudra finger rings) with flood-fill + 2-pass inward matte de-fringe, and visually verify on `#0A0907`.
- Use **pure Pillow** (`PIL.Image`, `load()`, `collections.deque`) — `numpy` is not installed on this VM.
- When patching Kotlin regex literals via Python scripts, always use raw strings (`r"""..."""`) so `\d`, `\s`, `\b` do not compile as invalid Kotlin escape sequences.

## Working Style
- Keep read-only exploration tight and move swiftly to edits/artifacts; give brief status updates when running multi-step work.
