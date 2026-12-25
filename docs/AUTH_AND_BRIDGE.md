# Authentication Workflow & Local `agy` Bridge

## Pre-Auth Google Sign-In Gate
1. Before authentication, `HomeAndChatScreen` renders **only** the centered Nebula Glass card (`PreAuthScreen`). No top header, menu drawer, profile avatar, or composer is shown.
2. Tapping **Continue with Google** opens a confirmation `AlertDialog` explaining the Chrome Custom Tabs flow.
3. Confirming calls `POST http://127.0.0.1:18797/auth/google/start` with the app's CSPRNG bearer token, launches the returned official Google OAuth URL in Chrome Custom Tabs, and reveals the **Authorize code** field.
4. User copies the Authorize code, pastes it into ChatAven, and taps **Verify**.
5. `POST http://127.0.0.1:18797/auth/google/verify` pipes the code into the live `agy` CLI PTY stdin. On success, `EncryptedTokenStore.isGoogleAuthenticated = true`, live account models and quota are fetched, and the full post-auth workspace unlocks.

## Local Multiplexed Bridge (`app/src/main/assets/chataven_agy_bridge.mjs`)
- **Bind Address:** Strictly `127.0.0.1:18797` (loopback only, never exposed on LAN).
- **Authentication:** Requires `Authorization: Bearer <CSPRNG_TOKEN>` header (HTTP) or `?token=<CSPRNG_TOKEN>` (WebSocket).
- **CORS:** Zero wildcard CORS headers.
- **Workspace Allowlist:** All file and shell paths are verified against `CHATAVEN_WORKSPACE_DIR` to prevent path traversal.
- **WebSocket Frame Protocol (RFC-6455):**
  - Client -> Bridge: `chat.send`, `chat.stop`, `pty.start`, `pty.input`, `pty.resize`
  - Bridge -> Client: `chat.token`, `chat.trace`, `chat.done`, `chat.error`, `pty.output`, `pty.exit`
- **HTTP Endpoints:** `/health`, `/auth/google/start`, `/auth/google/verify`, `/models`, `/usage`.
