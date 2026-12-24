---
name: monkapp-build-release
description: >-
  Use this skill when building, testing, publishing a GitHub Release APK, or updating
  the Google Drive APK for Monk App (BishakD/MonkApp) in the remote cloud VM environment.
---

# Monk App — Build, Release & Drive Update Runbook

## 1. Gradle Build & Unit Tests (Maven Central HTTP 429 Workaround)
On this VM, `repo.maven.apache.org` may return `HTTP/2 429` causing KSP/plugin resolution failures.
Do **not** modify `settings.gradle.kts` to hardcode mirrors. Instead, create a temporary init script in the conversation's `scratch/` directory (`mirror.init.gradle.kts`) redirecting Maven Central and Gradle Plugin Portal to Google's mirror:

```kotlin
gradle.settingsEvaluated {
    pluginManagement {
        repositories {
            maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
            google()
            gradlePluginPortal()
        }
    }
    dependencyResolutionManagement {
        repositories {
            maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
            google()
        }
    }
}
```
Run:
```bash
./gradlew --init-script "<scratch>/mirror.init.gradle.kts" testDebugUnitTest assembleDebug --no-daemon
```
Confirm unit tests pass and APK exists at `app/build/outputs/apk/debug/app-debug.apk`.

## 2. Publishing GitHub Release APK (`uploads.github.com` HTTP 401 Workaround)
Direct `gh release upload` fails with `HTTP 401: Bad credentials` on `uploads.github.com` via the plugin proxy.
Instead:
1. Commit and push changes to `main` (`git push origin main`).
2. Move/create and push the next incremental release tag (`v1.1` → `v1.2` → `v1.3`, etc. — e.g., `git tag -fa v1.1 -m "Monk App v1.1" && git push origin v1.1 --force`).
3. Let `.github/workflows/release.yml` build and upload `MonkApp_v<X.Y>.apk` using `${{ github.token }}`.
4. Verify with `gh run list --limit 3` and `gh release view v<X.Y> --json assets,tagName,url`.

## 3. Updating Google Drive APK
- Rename/copy built APK to `MonkApp_v<X.Y>.apk` in `scratch/` before updating.
- Use `gdrive mutate update` against the existing Drive file ID (preserving the shared link), and `gdrive mutate rename` it to match the new version (`MonkApp_v<X.Y>.apk`) so Drive/Android caches always pick up the fresh APK.
- If Google Drive returns transient `403 RATE_LIMIT_EXCEEDED`, wait ~20 seconds and retry once before failing.
