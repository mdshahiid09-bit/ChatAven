# ChatAven (`com.chataven.android`)

Open-source (MIT) Android AI coding workspace powered by a local `agy` CLI bridge (`127.0.0.1:18797`), built-in ARM64 PRoot Linux runtime, persistent background GitHub Actions Cloud Android APK Builder, and the **10 Nebula Synth** Material 3 Jetpack Compose design system.

## Key Capabilities

- **Local `agy` CLI Bridge + Multiplexed WebSocket**: Zero-dependency Node.js loopback server (`chataven_agy_bridge.mjs`) with CSPRNG bearer-token authentication, strict workspace path allowlist, zero wildcard CORS, and multiplexed chat + native Linux PTY streams.
- **Persistent Background Cloud Android APK Builder**: Trigger GitHub Actions Debug APK builds from your phone; builds continue on GitHub servers even when ChatAven is closed, tracked by `WorkManager` + Room DB (`CloudBuildEntity`) with live notifications and offline/disconnect error handling.
- **10 Nebula Synth UI (Dark + Matched Light)**: Velvet Void (`#080510`), Nebula Glass (`#181228`), Violet Core (`#8B5CF6`), Nova Rose (`#EC4899`), and Sky Glow (`#38BDF8`), with 100% vector SVG icons and zero emojis.
- **4-Slide Mandatory Onboarding**: Welcome, Full Environment Bootstrap (`libproot.so` ARM64), Cloud APK Build overview, and safe `POST_NOTIFICATIONS` permission step.
- **Pre-Auth Glass Gate**: Centered sign-in card via Chrome Custom Tabs + local `agy` CLI PTY Authorize code verification; app header and chrome unlock only after authentication.
- **Full Tooling Suite**: GitHub Repositories sheet + Create New Repository sheet, Menu-only Native Linux PTY Terminal with Termux-style extra-keys bar, Built-in GitHub & Local Filesystem MCP + custom `stdio`/`SSE`/`HTTP` MCPs, Permissions (`Ask` / `Auto-Edit` / `Full Access` + mandatory destructive-action confirmation), and Gemini-style `/image` generation saved to `Pictures/ChatAven/`.
- **Zero-Tamper Lock Guard**: Every verified module is recorded with its SHA-256 hash in `LOCKED_MANIFEST.json` and enforced in CI (`locked-manifest-guard.yml`).

## Quick Start (Termux -> GitHub Actions Debug APK)

```bash
unzip ChatAven-android.zip
cd ChatAven
git init
git add .
git commit -m "Initial ChatAven open-source release"
git branch -M main
git remote add origin https://github.com/<your-username>/ChatAven.git
git push -u origin main
```

Once pushed, GitHub Actions automatically runs `.github/workflows/android-debug.yml`:
1. Verifies `LOCKED_MANIFEST.json` integrity and zero-emoji compliance.
2. Bundles ARM64 `libproot.so` and `libproot_loader.so` into `app/src/main/jniLibs/arm64-v8a/`.
3. Runs unit tests (`testDebugUnitTest`) and builds `app-debug.apk` with Gradle caching (target 3-5 minutes).
4. Uploads the downloadable `ChatAven-debug-apk` artifact.

## Documentation Index

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Clean MVVM, Hilt DI, Room DB, DataStore, Keystore, and PRoot runtime architecture.
- [`docs/UI_DESIGN_SYSTEM.md`](docs/UI_DESIGN_SYSTEM.md) — 10 Nebula Synth palette, typography, radii, and SVG icon library.
- [`docs/AUTH_AND_BRIDGE.md`](docs/AUTH_AND_BRIDGE.md) — Pre-auth Google flow, `127.0.0.1:18797` WebSocket protocol, and secret masking.
- [`docs/CLOUD_BUILD_AND_CI.md`](docs/CLOUD_BUILD_AND_CI.md) — Persistent GitHub Actions Cloud Builder, `WorkManager` tracking, and `libproot.so` bundling.
- [`docs/SCREENS_AND_INTERACTIONS.md`](docs/SCREENS_AND_INTERACTIONS.md) — Every screen, bottom sheet, popup, press-and-hold menu, and button contract.
- [`docs/LOCKED_MANIFEST_GUIDE.md`](docs/LOCKED_MANIFEST_GUIDE.md) — How `LOCKED_MANIFEST.json` prevents accidental regressions and how to unlock a zone with `[unlock:<zone_id>]`.

## License

MIT License. See [`LICENSE`](LICENSE).
