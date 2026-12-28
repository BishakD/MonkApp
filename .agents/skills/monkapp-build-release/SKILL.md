---
name: monkapp-build-release
description: >-
  Use this skill when building, testing, or publishing a GitHub Release APK
  for NekoNap (BishakD/MonkApp) in the remote cloud VM environment.
---

# NekoNap — Build & Release Runbook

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
2. Create and push the next incremental release tag (e.g., `git tag -a v4.1 -m "Release v4.1" && git push origin v4.1`).
3. Let `.github/workflows/release.yml` build and upload `NekoNap_v<X.Y>.apk` using `${{ github.token }}`.
4. Verify with `gh run list --limit 3` and `gh release view v<X.Y> --json assets,tagName,url`.
