# Monk App

A **100% offline native Android app** (Kotlin + Jetpack Compose + Material 3 Expressive) that helps you cut back on doomscrolling with real-time Reels/Shorts counting, streak tracking, full app blocking, and an unbypassable timed **Monk Mode** — with **zero ads, zero accounts, zero subscriptions, and zero `INTERNET` permission**.

<p align="center">
  <img src="assets/mascot_lineup.png" alt="Monk App Mascot Lineup" width="100%" />
</p>

## Download (APK)

Download the ready-to-install Android APK directly from the **Releases** page:

**[Download Monk App v1.0 APK](https://github.com/BishakD/MonkApp/releases/latest)**

> **Requirements:** Android 8.0+ (API 26–35)

### Installing on Android
1. Download **`MonkApp_v1.0.apk`** from **[Releases](https://github.com/BishakD/MonkApp/releases/latest)** and tap it to install (*allow "Install unknown apps"* if prompted).
2. **Android 13+ note:** If Android greys out Monk App inside Accessibility settings with *"Restricted setting"*, open **Settings → Apps → Monk App → ⋮ (top right) → Allow restricted settings**, then return and enable Accessibility.
3. Follow the quick in-app setup to enable **Accessibility**, **Display over other apps**, and **Unrestricted battery**.

## What It Does

- **Real-Time Reels & Shorts Counter:** Tracks Instagram Reels, YouTube Shorts, Facebook Reels, Snapchat Spotlight, and TikTok using a floating, draggable pill counter with vertical odometer animations that stays safely below the Notification Shade and Control Center.
- **Full-Exposure Accuracy & Stories Exclusion:** Counts only fully visible reels (ignoring half-swipes, Home-feed scrolling, and **Instagram Stories** with multi-layer class/ID/UI/progress-bar filtering), keeps up with rapid swipes, lets you drag-to-close with hide durations (`1 hour`, `1 day`, or until re-enabled), and expands on tap to show reels remaining plus a one-tap **Lock reels for 1 hour** button.
- **Daily Limit Reminder:** Reaching your daily reel limit smoothly expands the floating pill into a friendly center-screen reminder without locking you out of the app.
- **Timed Monk Mode (15 min – 2 days):** Praying monk companion greets you on entry and switches to a floating meditating monk while Monk Mode is active. Lock selected distracting apps and optionally Reels & Shorts with a live countdown and study motivation messages. While active, you cannot shorten the timer, uncheck locked apps, raise your daily limit, disable rules, reset stats, or uninstall Monk App from Settings.
- **Sleep Window (Nightly Cutoff):** Set a recurring nightly schedule with its own separate app list to disconnect before bed.
- **Custom Rules & Progress:** Create custom schedule or cap rules, review weekly bar charts and per-app breakdowns, and track your mood across 8 custom transparent monk mascot poses.
- **Streak & Freeze System:** Daily flame streak calendar with automatic blue freeze tokens (`2 per week`, refilled every Monday) and a 3-day half-limit win-back rule.
- **Home Screen Widget:** Rounded cream widget showing your live monk mood, daily reel count, and current streak flame with smooth Android launcher expand/retract animations.
- **Material 3 Expressive UI, Haptics & Back Navigation:** Spring-driven physics, wavy progress indicators, segmented tonal groups, floating pill navigation dock, crisp hardware haptics (`VibrationEffect`) across every toggle, icon, stepper, and navigation action, proper Android Back/edge-swipe navigation stack, optional Android 12+ **Dynamic Color (Material You)**, and a **Calmer motion** toggle.

## Privacy

Monk App is **100% offline by design**:
- **No `android.permission.INTERNET` permission** in the manifest.
- All reel counts, rules, and preferences stay locally on your device (Room SQLite + DataStore).
- Reel fingerprinting uses in-memory SHA-256 hashes only — captions and usernames are never stored or sent anywhere.

## Build From Source

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
