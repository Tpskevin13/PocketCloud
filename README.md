![License](https://img.shields.io/badge/license-GPL--3.0-blue)
![Platform](https://img.shields.io/badge/platform-Android-green)
![Min SDK](https://img.shields.io/badge/minSdk-31-orange)
[![Latest release](https://img.shields.io/github/v/release/Tpskevin13/PocketCloud)](https://github.com/Tpskevin13/PocketCloud/releases/latest)

# PocketCloud ☁️

**Turn your old Android phone into a personal cloud server.**

PocketCloud is a free, open-source solution that lets you use an old Android device as a private file server, accessible from your main phone over Wi-Fi or the internet — no subscriptions, no third-party cloud, no data leaving your hands.

---

## Screenshots

<p>
  <img src="screenshots/a3.png" width="400" alt="PocketCloud screenshot">
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="screenshots/a4.png" width="400" alt="PocketCloud screenshot">
</p>

---

## How it works

PocketCloud consists of two companion apps:

- **PocketCloud Server (C2)** — installed on your old device. It runs a lightweight HTTP server in the background, exposing your files through a secure REST API. It stays alive using a foreground service and can auto-start on boot.

- **PocketCloud Client (C1)** — installed on your main device. It connects to the server and lets you browse, upload, download, move, rename, and preview all your files remotely.

---

## Features

### Server (C2)
- 🔒 JWT authentication with BCrypt password hashing
- 🛡️ Brute-force protection (5 failed attempts = 15 min lockout)
- 📡 Runs in background with WakeLock and WifiLock
- 🔄 Auto-start on device boot
- 📱 QR code for one-tap pairing with the client
- 👥 Connected devices panel with per-device permissions (Full Access / Read Only)
- ✅ Trusted devices and 🚫 IP blocker
- 📊 Storage usage donut chart and file statistics
- 🕐 Live server uptime
- 📋 Connection log

### Client (C1)
- 📁 Full file system browser with search, sorting and breadcrumbs
- 🖼️ Image thumbnails and full-screen gallery
- 🎵 Built-in video and audio player (streaming, no download needed)
- 📤 Upload files with progress bar
- 📥 Download files with progress bar (including multi-select)
- ✏️ Rename, move, share and delete files
- 📝 Built-in text file editor
- 🔐 Biometric lock
- 💾 Multiple saved servers and QR code login
- 🔄 Auto-reconnect with saved credentials

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3
- **Server:** Ktor (Netty engine) embedded in Android
- **Client:** Ktor HTTP Client, Media3 ExoPlayer
- **Security:** JWT, BCrypt, EncryptedSharedPreferences
- **Min SDK:** 31 (Android 12)

---

## Download

Get the latest APKs from the [Releases page](https://github.com/Tpskevin13/PocketCloud/releases/latest).
See [download.md](download.md) for details on which APK goes on which device.

---

## Setup

1. Install **PocketCloud Server** on your old device
2. Open the app and create a password
3. Tap **Start Server** — your IP and port will appear
4. Install **PocketCloud Client** on your main device
5. Enter the server IP, port and password (or scan the server's QR code) and tap **Connect**

See [recommendations.md](recommendations.md) for tips on choosing and configuring the server device.

---

## Remote Access

To access your files from outside your home network, install [Tailscale](https://tailscale.com/download/android) on both devices and use your Tailscale IP as the server address.

---

## Building from source

Requirements:

- [Android Studio](https://developer.android.com/studio) (latest stable)
- JDK 17 (bundled with Android Studio)
- An Android device or emulator running Android 12 (API 31) or newer

Steps:

1. Clone the repository:
   ```bash
   git clone https://github.com/Tpskevin13/PocketCloud.git
   ```
2. In Android Studio choose **File › Open** and select the project folder.
3. Wait for the Gradle sync to finish.
4. Select the app you want (Client or Server) in the run configuration menu and press **Run ▶**.

Release APKs are built with **Build › Generate Signed App Bundle / APK** using your own signing key.
Never commit keystores, `local.properties` or other secrets to the repository.

---

## Security

PocketCloud is built with security in mind. See the [Security Policy](security.md) for details, including how to report vulnerabilities and the [VirusTotal reports](virustotal.md).

---

## Support

If you find PocketCloud useful, consider supporting the project:

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/kevindibella)

See [support.md](support.md) for more ways to help.

---

## Contributing

Contributions are welcome! See [contributing.md](contributing.md) for guidelines and the [Code of Conduct](code_of_conduct.md).
A full history of changes is available in the [CHANGELOG](changelog.md).

---

## License

PocketCloud is licensed under the [GNU General Public License v3.0](LICENSE) — free to use, modify, and distribute, as long as derivative works stay open source under the same license.
