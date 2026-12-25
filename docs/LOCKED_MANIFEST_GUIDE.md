# Locked Manifest Guide (`LOCKED_MANIFEST.json`)

## Purpose
`LOCKED_MANIFEST.json` records every verified zone and file in ChatAven along with its `status` (`PASS_LOCKED`) and exact `sha256` digest. This prevents accidental edits or regressions during future feature updates.

## Zones Tracked
1. `architecture_core`: Build config, Manifest, Room DB, EncryptedTokenStore, SecretMasker, NetworkMonitor, DI.
2. `auth_and_bridge`: `chataven_agy_bridge.mjs`, `BridgeWebSocketClient.kt`, `ProotRuntimeManager.kt`.
3. `cloud_build_and_services`: `GitHubApiClient.kt`, `CloudBuildWorker.kt`, `ChatAvenForegroundService.kt`, `NotificationChannels.kt`.
4. `ui_design_and_icons`: `NebulaSynthTheme.kt`, `ChatAvenIcons.kt`, `themes.xml`, adaptive launcher SVGs.
5. `screens_and_sheets`: `OnboardingScreen.kt`, `HomeAndChatScreen.kt`, `DedicatedScreens.kt`, `ChatAvenSheets.kt`, `ChatAvenViewModel.kt`, `MainActivity.kt`.
6. `ci_and_guards`: `.github/workflows/android-debug.yml`, `.github/workflows/locked-manifest-guard.yml`, `scripts/verify_lock_manifest.py`, `scripts/verify_no_emojis.py`, `scripts/fetch_proot_arm64.sh`.

## How to Verify Locally
```bash
python3 scripts/verify_lock_manifest.py
python3 scripts/verify_no_emojis.py
```

## How to Intentionally Update a Locked Zone
1. Include `[unlock:<zone_id>]` in your commit message (or PR title), for example:
   ```bash
   git commit -m "Refine composer spacing [unlock:screens_and_sheets]"
   ```
2. Refresh the manifest hashes after verifying your change:
   ```bash
   python3 scripts/verify_lock_manifest.py --update
   ```
3. Commit the updated `LOCKED_MANIFEST.json`.
