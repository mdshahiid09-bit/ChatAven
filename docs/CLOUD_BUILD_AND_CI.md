# Background Cloud Android App Builder & CI Pipeline

## Persistent Background Builds (App-Close Safe)
Users trigger Android APK builds directly from **My Projects -> Build APK**.
1. `GitHubApiClient.triggerAndroidDebugWorkflow(...)` dispatches `.github/workflows/android-debug.yml` on GitHub's servers.
2. The workflow run is saved immediately in Room (`CloudBuildEntity`).
3. `CloudBuildWorker.enqueue(...)` schedules a `WorkManager` `OneTimeWorkRequest` with `NetworkType.CONNECTED` constraints.
4. Even if the user swipes away or closes ChatAven:
   - The Gradle build continues uninterrupted on GitHub Actions servers.
   - `CloudBuildWorker` polls status in the background and posts notifications on the `CI Build Status` channel when the APK is ready or fails.
   - On app reopen, `ChatAvenViewModel.resumeTrackedCloudBuilds()` automatically resumes tracking any active runs.
5. **Offline & Disconnect Handling:**
   - If internet is disabled, `NetworkMonitor` displays a clean offline banner without crashing, disables new build triggers, and `WorkManager` automatically retries once connectivity returns.
   - API/server disconnect errors are surfaced cleanly on the build card (`errorMessage`) and via masked toasts.

## ARM64 `libproot.so` Bundling (User's Exact Setup)
Bundled automatically during CI via `scripts/fetch_proot_arm64.sh` and `.github/workflows/android-debug.yml`:
- Primary: `https://github.com/ahmed-alnassif/proot/releases/latest/download/proot-aarch64.zip` -> extracts `proot` as `app/src/main/jniLibs/arm64-v8a/libproot.so` and `loader` as `app/src/main/jniLibs/arm64-v8a/libproot_loader.so`.
- Fallback: `https://sourceforge.net/projects/proot.mirror/files/v5.3.0/proot-v5.3.0-aarch64-static/download` -> `app/src/main/jniLibs/arm64-v8a/libproot.so`.

## Fast Cached Debug APK Workflow (`.github/workflows/android-debug.yml`)
- Runs `verify_lock_manifest.py` and `verify_no_emojis.py` first.
- Uses `gradle/actions/setup-gradle@v4` with dependency & build caching.
- Executes `./gradlew testDebugUnitTest assembleDebug` and uploads `ChatAven-debug-apk`.
