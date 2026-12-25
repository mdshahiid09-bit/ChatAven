# Screens, Bottom Sheets, Popups & Interaction Contracts

## 1. Mandatory 4-Slide Onboarding (`OnboardingScreen.kt`)
- **Rule:** NO Skip button.
- Slide 1: Welcome to ChatAven (`Continue`).
- Slide 2: Download & Extract Full Environment (`Download Environment` -> `Continue` once ready).
- Slide 3: GitHub Actions Cloud APK Build overview (`Continue`).
- Slide 4: Turn On Notifications (`Allow Notifications` via `POST_NOTIFICATIONS` on Android 13+, then completes onboarding).

## 2. Post-Auth Home & Chat (`HomeAndChatScreen.kt`)
- **Top Header (strictly post-auth):**
  - Left: Square-card `Menu` button (opens swipeable drawer).
  - Center: Active GitHub repository selector pill (opens `GitHubProjectsBottomSheet`).
  - Right: Conditional `Pencil` (New Chat) button shown **ONLY** when `activeMessages.isNotEmpty()`, plus circular `Profile` avatar (opens `ProfileUsageBottomSheet`).
- **2-Row Nebula Glass Composer:**
  - Row 1: Multiline prompt input + optional attachment chips.
  - Row 2: Frameless `+` (`AttachBottomSheet`), Ribbon + Live Model & Effort pill (`ModelPickerBottomSheet`), circular `SendArrow` / soft-red `StopSquare` cancel button.
- **Press-and-Hold Popups:**
  - **Sent User Message:** **Edit** and **Copy** ONLY (NO Delete, no extra options).
  - **Recent History / Full History Item:** **Open**, **Rename** (dialog), **Pin / Unpin**, **Delete** (confirmation dialog).

## 3. Swipeable Menu Drawer
- Header: Ribbon mark + `ChatAven` + `Close`.
- Primary Links: **Plugins**, **Permissions**, **My Projects**, **Linux Terminal** (Terminal is accessible from Menu Drawer ONLY).
- History: Latest 8 conversations + **View all** (`HistoryScreen`).

## 4. Bottom Sheets (`ChatAvenSheets.kt`)
1. `AttachBottomSheet`: 3 CardViews — **Photos**, **Camera**, **Files**.
2. `ModelPickerBottomSheet`: Live account models + `Refresh` + **Efforts** button.
3. `EffortsBottomSheet`: `Low`, `Medium`, `High`, `XHigh`.
4. `GitHubProjectsBottomSheet`: Searchable GitHub repositories list only + `Refresh` + `Create New Repository`.
5. `CreateRepoBottomSheet`: Repo name regex validation, Private switch, README.md toggle, optional `.gitignore` & License.
6. `ProfileUsageBottomSheet`: Account info, Switch / Sign Out, live `agy` quota progress bar, **Manage Subscriptions** (official URL in Chrome Custom Tab), Settings button.

## 5. Dedicated Screens (`DedicatedScreens.kt`)
- `HistoryScreen`, `TerminalScreen` (with full Termux extra-keys bar: `ESC`, `CTRL`, `ALT`, `TAB`, `/`, `-`, `UP`, `DOWN`, `LEFT`, `RIGHT`, `PASTE`), `PluginsScreen`, `PermissionsScreen`, `MyProjectsScreen`, `DiffReviewScreen`, `SettingsScreen`.
