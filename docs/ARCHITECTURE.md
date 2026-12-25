# ChatAven Architecture Specification

## Stack & SDK Targets
- **Application ID:** `com.chataven.android`
- **Language & UI:** Kotlin 2.0 + Jetpack Compose + Material 3
- **SDK:** `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`
- **Architecture:** Clean MVVM + Hilt DI + `StateFlow` + Compose Navigation
- **Storage:**
  - **Room DB (`ChatAvenDatabase.kt`):** `ChatSessionEntity`, `ChatMessageEntity`, `CloudBuildEntity`, `McpServerEntity`
  - **DataStore (`PreferencesRepository.kt`):** Onboarding status, selected model, effort level, active repo, permission mode, Dark/Light theme mode
  - **Android Keystore (`EncryptedTokenStore.kt`):** AES256-GCM encrypted Google auth state, GitHub PAT, bridge CSPRNG bearer token, and Image API key

## Package Layout
```text
com.chataven.android
├── ChatAvenApplication.kt      # Hilt + WorkManager + NotificationChannels init
├── MainActivity.kt             # Edge-to-edge Compose host + Onboarding gate + NavHost
├── core/
│   ├── NetworkMonitor.kt       # ConnectivityManager reactive online/offline flow
│   └── SecretMasker.kt         # Auto-masks PATs, Bearer tokens, OAuth codes
├── data/
│   ├── local/                  # Room DB, EncryptedTokenStore, PreferencesRepository
│   └── remote/                 # BridgeWebSocketClient, GitHubApiClient, ImageGenerationClient
├── di/AppModule.kt             # Hilt singletons
├── domain/Models.kt            # EffortLevel, PermissionMode, AppThemeMode, AgyModel, GitHubRepo
├── runtime/ProotRuntimeManager.kt # ARM64 libproot.so bootstrap & workspace management
├── service/                    # ForegroundService, CloudBuildWorker, NotificationChannels
└── ui/
    ├── ChatAvenViewModel.kt    # Single source of truth for all screens and sheets
    ├── icons/ChatAvenIcons.kt  # 100% Compose ImageVector SVG library + Ribbon brand mark
    ├── theme/NebulaSynthTheme.kt # 10 Nebula Synth Dark + Light color schemes & backdrop
    ├── sheets/ChatAvenSheets.kt  # All 6 modal bottom sheets + destructive confirm dialog
    └── screens/                # OnboardingScreen, HomeAndChatScreen, DedicatedScreens
```

## Security Invariants
- Zero plaintext secrets in Room, DataStore, or logs.
- `SecretMasker.mask(...)` runs on user-visible errors and bridge traces.
- `network_security_config.xml` permits cleartext strictly on `127.0.0.1` and `localhost`; all external traffic requires HTTPS.
