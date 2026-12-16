# Changelog

All notable changes to PocketCloud are documented in this file.
APKs and full release notes are available on the [Releases page](https://github.com/Tpskevin13/PocketCloud/releases).

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
Always install the **same version** of the Client (C1) and the Server (C2).

| Version | Client (C1) versionCode | Server (C2) versionCode |
| ------- | ----------------------- | ----------------------- |
| 1.0.7   | 8                       | 7                       |
| 1.0.6   | 7                       | 6                       |
| 1.0.5   | 6                       | 5                       |
| 1.0.4   | 5                       | 4                       |
| 1.0.3   | 4                       | 3                       |
| 1.0.2   | 3                       | 3                       |

---

## [1.0.7](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.7) — Open source release

PocketCloud is now fully open source: the complete code of both apps is available in this repository under the GPL-3.0 license.

### ✨ New — Client (C1)
- **PIN lock** — protect the app with a PIN (Settings › Security), with biometrics as an alternative.
- **Home screen widget** — shows if the server is online, its address, uptime and active connections. Refreshes every 15 minutes.
- **PDF viewer** — open PDF files directly in the app.
- **ZIP support** — compress selected files into a ZIP on the server, or extract a ZIP archive in place.
- **Background transfers** — uploads and downloads run in a foreground service with a progress notification, so Android no longer kills large transfers.
- **Offline cache** — the last loaded folders can be browsed when the server is unreachable.

### ✨ New — Server (C2)
- **Streaming uploads** — new raw upload endpoint that writes files to disk chunk by chunk; files of 600 MB+ upload without running out of memory.
- **Export connection log** as a CSV file.

### 🔧 Changes
- The client now uses the Ktor **OkHttp** engine for real streaming without buffering whole files in RAM (fast path for files under 50 MB, streaming path for larger files).
- PIN screen: safer default (a missing verification callback no longer accepts any PIN) and a smoother shake animation on wrong PIN.

### 🏗️ Repository
- Source code of both apps published in `client/` and `server/`.
- Continuous integration builds both apps on every push, and a release workflow publishes signed APKs.
- New and improved documentation, issue templates and pull request template.

## [1.0.6](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.6) — Bug fix release

### Client (C1)
- Fixed crash when uploading large files — uploads now stream from the URI in 64 KB chunks with real-time progress.
- Fixed the transfer history **Clear** button.
- Fixed media playback authentication — ExoPlayer now sends the `Authorization: Bearer` header.
- Fixed an infinite `recreate()` loop when returning from background.
- Fixed the saved password not being updated when changing the server in Settings.
- Fixed breadcrumb navigation leaving the explorer in a broken state.
- Removed dead code and the unnecessary `&token=` query parameter from stream URLs.
- Migrated to `kotlinx.io`, fixing a compile error on Ktor 3.x.

### Server (C2)
- JWT token lifetime extended from 24 hours to 7 days.

## [1.0.5](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.5) — Multimedia & device management

### Client (C1)
- Built-in video and audio player (Media3 ExoPlayer).
- Full-screen image gallery with swipe.
- Multiple saved servers on the login screen.
- Scrollable Settings with separate IP and port fields.
- Notifications when downloads and uploads complete.

### Server (C2)
- **Connected Devices** panel with per-device permissions (Full Access / Read Only), rename, block/unblock and activity log.
- **Trusted Devices** with two-way sync to Connected Devices.
- **IP Blocker** in Settings and block button in the connection log.
- File statistics card and reorganized, scrollable Settings.

## [1.0.4](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.4) — Onboarding, navigation & security

### Client (C1)
- Saved session card with **Quick Connect**.
- Separate IP, port and password fields.
- QR code scanner for instant pairing.
- Biometric authentication and background timeout.
- Breadcrumb navigation, real download progress and multi-select download.
- Transfer history and haptic feedback.

### Server (C2)
- QR code with the connection details.
- File statistics card and improved main screen.

### Fixes
- Fixed `BiometricPrompt` crash and QR generation crash when no password was set.

## [1.0.3](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.3) — Explorer quality of life

### Client (C1)
- Pull to refresh, sorting (name / date / size) and real-time search.
- Multi-select mode with select all and delete.
- Share files through the Android share sheet.
- Human-readable file sizes, connectivity banner and empty-folder indicator.
- Auto-logout after 30 minutes of inactivity.

### Both apps
- Theme selector (System / Light / Dark).

## [1.0.2](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.2) — Bug fixes & polish

### Fixes
- Fixed a silent crash on launch in C1 (downgraded `security-crypto` to stable `1.0.0` and added recovery for corrupted preferences).
- Fixed the subfolder back button never appearing.
- Fixed file uploads failing silently.
- Fixed writing text files always failing (wrong `Content-Type`).
- C2: separate visibility toggles for the password fields and validation before saving.
- C1: fixed a release build error caused by a missing icon.

### New
- C1: built-in text file editor and **New file** option.
- Slide transitions and animations in both apps.
- C2: server password shown on the main screen with a show/hide toggle.

### Build
- ProGuard rules updated so release APKs build successfully with Netty.

## [1.0.1](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.1) — Bug fixes

### Fixes
- Fixed subfolder navigation always returning 403.
- Fixed storage information never being displayed in the client.
- C2: brute-force lockout now persists across restarts; restart prompt after changing the port; confirm password field.
- C1: fixed upload progress, media playback, renaming files at the root and stale token after changing server.

## [1.0.0](https://github.com/Tpskevin13/PocketCloud/releases/tag/v1.0.0) — Initial release

- First public release of PocketCloud Client (C1) and PocketCloud Server (C2).
