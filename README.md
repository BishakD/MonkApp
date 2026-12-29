# NekoNap

A **local-first, pure-AMOLED native Android app** (Kotlin + Jetpack Compose) that helps you beat doomscrolling and stay focused — pairing real-time Reels & Shorts counting, timed **Nap Mode**, a **Focus** workspace with 84 ambient sounds and gapless synthesized noise, streak tracking, custom blocking rules, and optional **Friends** Scroll Battles. **Zero ads, zero subscriptions, and no email, phone, or Google login required.**

## Download (APK)

Download the latest signed, R8-minified APK directly from the **Releases** page:

**[Download NekoNap v4.9 APK](https://github.com/BishakD/NekoNap/releases/latest)**

> **Requirements:** Android 8.0+ (API 26–35)

### Installing on Android
1. Download **`NekoNap_v4.9.apk`** from **[Releases](https://github.com/BishakD/NekoNap/releases/latest)** and tap it to install (*allow "Install unknown apps"* if prompted).
2. **Android 13+ note:** If Android greys out NekoNap inside Accessibility settings with *"Restricted setting"*, open **Settings → Apps → NekoNap → ⋮ (top right) → Allow restricted settings**, then return and enable Accessibility.
3. Follow the quick in-app setup to enable **Accessibility**, **Display over other apps**, and **Unrestricted battery**.

## Features

### Today — Companion & Real-Time Counter
- **Interactive Pixel-Art Cat Companion:** Calm tap-only NekoNap mascot that naps with rising pixel Zzz while **Nap Mode** or a **Focus** timer is active.
- **Real-Time Reels & Shorts Counter:** Tracks **Instagram Reels**, **YouTube Shorts**, **Facebook Reels**, **Snapchat Spotlight**, and **TikTok** using a floating, draggable pill counter (persisting your chosen position) with GPU-accelerated morph cards and smooth odometer animations.
- **Full-Exposure Accuracy & Stories Exclusion:** Counts only fully visible reels (ignoring half-swipes, Home-feed scrolling, and Instagram Stories via multi-layer class/ID/UI/progress-bar filtering), keeps up with rapid swipes, supports drag-to-close with hide durations (`1 hour`, `1 day`, or until re-enabled), and expands on tap to show remaining reels plus a one-tap **Lock reels for 1 hour** button.
- **Daily Limit Reminder:** Reaching your daily cap expands the floating pill into a friendly center-screen reminder without hard-locking you out of the app.
- **High-Contrast Control Tiles:** **Nap Mode** and **Focus Mode** tiles invert cleanly to solid white with black ink whenever active.

### Focus — Pomodoro Dial & 84 Ambient Sounds
- **Merged Hero Timer:** Start a Pomodoro session and the dial merges seamlessly onto the atmospheric hero background with a subtle radial contrast scrim behind the ring, translucent controls, a single shared 1-second tick loop, and a scroll-linked morphing clock that collapses into a compact top bar with a **Stop** button as you browse.
- **Left-Edge Draggable Timers Panel:** Drag left-to-right anywhere on the Focus screen (or tap the bottom-left stopwatch icon) to open the full-height Timers drawer with swipe-to-delete tiles and a quick `+` creator orb. Drag right-to-left to close.
- **84-Sound Moodist Ambient Catalog:** Browse 8 categories (Nature, Rain, Animals, Urban, Places, Transport, Things, Noise) with **Favorites** pinned at the top, individual volume sliders, and an expanding top-right **Search** bar with live suggestions.
- **Gapless Offline Noise Synthesis:** **White Noise**, **Pink Noise**, and **Brown Noise** are synthesized live on-device via `AudioTrack` (`48 kHz`) with zero downloads, zero loop seams, and click-free fading. 5 additional starter tracks (Light Rain, Café, Rain on Window, Waves, Campfire) are bundled offline inside the APK; the remaining 76 download once and cache locally on disk for offline playback.
- **Bottom-Right Control Stack:**
  - **Play a Mix:** Circular button opening curated starter mixes and your saved custom presets.
  - **Active Sounds:** Circular button with a centered live count badge listing every playing sound, its volume, individual stop buttons, and a one-tap **Close all** button for a fresh start.
  - **Menu:** Compact 4-item popover for **Your Presets**, **Shuffle Sounds**, **Sleep Timer** (with live fade-out countdown), and **Todo Checklist**.
- **MediaStyle Notification Player:** Native `MediaSession` + `Notification.MediaStyle` foreground service with hero artwork, Previous / Play-Pause / Next / Close controls, and lock-screen support.

### Blocks — Minimal AMOLED Distraction Control
- **Timed Nap Mode (15 min – 2 days):** Solid `#141414` hairline card that inverts to solid `#FFFFFF` with a live `Bitcount Prop Single` dot-matrix countdown when locked. Seals selected apps (and optionally Reels & Shorts) until the timer finishes — you cannot shorten the timer, uncheck locked apps, raise your daily limit, disable active rules, or uninstall NekoNap from Settings while active.
- **Custom Rules:** Create recurring schedule rules or reel-cap reminder rules with clean monochrome toggles and Nothing OS sheets.
- **Sleep Window:** Set a nightly cutoff window with its own separate app list to disconnect before bed.

### Progress, Streak & Widget
- **Weekly & Daily Breakdown:** Clean monochrome bar/range charts, expandable daily rows, solid straight average and labeled daily `CAP` reference lines, per-platform today breakdown (resets at midnight), live midnight rollover updates, and a week switcher.
- **Streak & Monthly Saver System:** Inverted solid yellow **Streak** circle matching the white **Today** circle, backed by a daily calendar derived purely from Room history: **2 monthly streak savers** automatically refilled on the **1st of each calendar month**, untracked days after setup count as `HIT` (0 reels watched), and exceeding the cap with 0 savers left resets the streak immediately with **zero win-back**.
- **Home Screen Widget:** Lightweight plain `AppWidgetProvider` rendering a `320×320` (`400 KiB`) `Bitcount Prop Single` dot-matrix count/limit/streak card with cached typefaces, immediate bitmap recycling after Binder parceling, and `1.5s` refresh coalescing.

### Friends — Optional Scroll Battles ($0 Free Tier)
- Create a **username + password** account (zero email, phone, or Google Sign-In; hidden synthetic `<uuid>@accounts.monkapp.invalid` auth address) with a one-time recovery key.
- Share your 8-character **friend code**, approve requests, and compare daily reel counts side by side (*lower count wins*).
- Real-time updates use private **user-scoped Supabase Realtime Broadcast** topics (`user:<uid>:friends`) paired with `sync_today_stats` and `get_friends_dashboard` RPCs.
- Self-host on a free Supabase project using [`supabase/README.md`](supabase/README.md).

### Design & Feel
- **Nothing OS–Inspired Pure AMOLED UI:** True `#000000` canvas, `#141414` / `#1C1C1C` surfaces, crisp `1.dp` `White@0.10f` hairlines, monochrome inversion for active states, sparse signal red (`#D71921`) and rare yellow (`#FFC700`) accents, flat docked bottom navigation bar, and zero drop shadows — built on **stable Material 3** (no alpha Expressive APIs).
- **Open-Source Typography:** **`Bitcount Prop Single`** dot-matrix (SIL OFL 1.1) for hero counters, widget, and Progress `TODAY` / `STREAK` circles, paired with **`Space Grotesk`** (body/UI), **`Space Mono`** (kickers/counters/metadata), **`Old Standard TT`** (screen headings), and **`Fraunces`** (Focus hero display).
- **Mechanical Motion & Crisp Haptics:** Zero-overshoot `CubicBezierEasing` motion with hardware `VibrationEffect` haptics across every tab, toggle, stepper, slider, and action button.

## Privacy

NekoNap is **local-first by design**:
- All reel tracking, rules, focus sessions, custom presets, todo checklists, and preferences stay locally on your device (Room SQLite + DataStore / SharedPreferences) — no account is required for the core app.
- **Optional `INTERNET` sync:** Only when you sign into **Friends** (username + password, no email/phone/OAuth) are derived daily reel counts, streak count, and mood synced over HTTPS via `sync_today_stats` / `get_friends_dashboard` RPCs to your Supabase backend and visible only to accepted friends (per-app breakdowns are **off by default**).
- Ambient sound downloads fetch only the audio files you tap and cache them locally for offline playback.
- Reel fingerprinting uses in-memory SHA-256 hashes only — screen content, video captions, and messages never leave your device.
- Auth tokens are stored with AndroidKeyStore AES-256-GCM encryption and excluded from Android Auto Backup. You can delete your cloud account and synced data anytime inside **Friends → Account & Privacy**.

## Build From Source

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

To build the R8-minified, resource-shrunk release distribution APK:

```bash
./gradlew assembleDist
```

Distribution APK output: `app/build/outputs/apk/dist/app-dist.apk`.
