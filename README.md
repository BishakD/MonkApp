# Monk App

A **native Android app** (Kotlin + Jetpack Compose + Material 3 Expressive) that helps you cut back on doomscrolling with real-time Reels/Shorts counting, streak tracking, full app blocking, an unbypassable timed **Monk Mode**, and optional **Friends** Scroll Battles — with **zero ads, zero subscriptions, and no email/phone/Google login required**.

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
- **Friends & Scroll Battles (Optional, $0 Free Tier):** Create a **username + password** account (no email, phone, or Google Sign-In) with a one-time recovery key, share your 8-character **friend code**, approve requests, and compare daily reel counts side by side (*lower count wins!*). Self-host on a free Supabase project using [`supabase/README.md`](supabase/README.md).
- **Sleep Window (Nightly Cutoff):** Set a recurring nightly schedule with its own separate app list to disconnect before bed.
- **Custom Rules & Progress:** Create custom schedule or cap rules, review weekly bar charts and per-app breakdowns, and track your mood across 8 custom transparent monk mascot poses.
- **Streak & Freeze System:** Daily flame streak calendar with automatic blue freeze tokens (`2 per week`, refilled every Monday) and a 3-day half-limit win-back rule.
- **Home Screen Widget:** Rounded cream widget showing your live monk mood, daily reel count, and current streak flame with smooth Android launcher expand/retract animations.
- **Material 3 Expressive UI, Haptics & Back Navigation:** Spring-driven physics, wavy progress indicators, segmented tonal groups, floating pill navigation dock, crisp hardware haptics (`VibrationEffect`) across every toggle, icon, stepper, and navigation action, proper Android Back/edge-swipe navigation stack, optional Android 12+ **Dynamic Color (Material You)**, and a **Calmer motion** toggle.

## Privacy

Monk App is **local-first by design**:
- All reel tracking, rules, and preferences stay locally on your device (Room SQLite + DataStore) — you can use the entire core app without creating an account.
- **Optional `INTERNET` sync:** Only when you sign into **Friends** (using a distinct username and password — no email/phone/OAuth) are derived daily reel counts, streak count, and monk mood synced over HTTPS to your Supabase backend and visible only to accepted friends (per-app breakdowns are **off by default**).
- Reel fingerprinting uses in-memory SHA-256 hashes only — screen content, video captions, and messages never leave your device.
- Auth tokens are stored with AndroidKeyStore AES-256-GCM encryption and excluded from Android Auto Backup. You can delete your cloud account and synced data anytime inside **Friends → Account & Privacy**.

## Build From Source

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
