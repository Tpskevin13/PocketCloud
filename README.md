<div align="center">

# PocketCloud ☁️

**Turn your old Android phone into a private personal cloud.**

Free · Open source · No subscriptions · Your files never leave your devices

[![Latest release](https://img.shields.io/github/v/release/Tpskevin13/PocketCloud?label=release)](https://github.com/Tpskevin13/PocketCloud/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Tpskevin13/PocketCloud/total)](https://github.com/Tpskevin13/PocketCloud/releases)
[![Android CI](https://github.com/Tpskevin13/PocketCloud/actions/workflows/android.yml/badge.svg)](https://github.com/Tpskevin13/PocketCloud/actions/workflows/android.yml)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%2012%2B-green)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF)

[**⬇️ Download**](https://github.com/Tpskevin13/PocketCloud/releases/latest) ·
[Features](#-features) ·
[Setup](#-quick-setup) ·
[Build from source](#-building-from-source) ·
[Changelog](changelog.md) ·
[Support](support.md)

<br>

<img src="screenshots/a3.png" width="320" alt="PocketCloud screenshot">
&nbsp;&nbsp;&nbsp;
<img src="screenshots/a4.png" width="320" alt="PocketCloud screenshot">

</div>

---

## 📖 What is PocketCloud?

That old phone in your drawer still has storage, Wi-Fi and a battery that works as a built-in UPS.
PocketCloud turns it into a **file server** you can reach from your main phone — at home over Wi-Fi,
or from anywhere in the world through [Tailscale](https://tailscale.com).

It is made of two companion apps:

| App | Install it on | What it does |
| --- | --- | --- |
| **PocketCloud Server (C2)** | Your old phone | Runs an HTTP server (Ktor) in a foreground service and exposes its storage through an authenticated REST API. Starts on boot and keeps running in the background. |
| **PocketCloud Client (C1)** | Your main phone | A full file manager for the server: browse, upload, download, play media, view PDFs, edit text files and more. |

```mermaid
flowchart LR
    C1["📱 PocketCloud Client (C1)<br/>your main phone"]
    C2["📦 PocketCloud Server (C2)<br/>your old phone"]
    S[("💾 Storage of<br/>the old phone")]
    C1 -- "Home Wi-Fi<br/>or Tailscale VPN" --> C2
    C2 --> S
```

---

## ✨ Features

### 📦 Server (C2)
- 🔒 **Secure login** — JWT tokens (7 days) and BCrypt-hashed password
- 🛡️ **Brute-force protection** — 5 failed attempts lock logins for 15 minutes
- 📡 **Always on** — foreground service with WakeLock and WifiLock, auto-start on boot
- 📱 **QR pairing** — the client scans a QR code to connect instantly
- 👥 **Connected devices** — name, IP, activity log and per-device permissions (*Full Access* / *Read Only*)
- ✅ **Trusted devices** and 🚫 **IP blocker**
- 📊 **Dashboard** — storage usage, file statistics, uptime and active connections
- 📋 **Connection log**, exportable as CSV
- ⚡ **Streaming uploads** — large files (600 MB+) are written to disk in chunks, never loaded into RAM

### 📱 Client (C1)
- 📁 **File explorer** — list/grid view, search, sorting, breadcrumbs, pull to refresh
- 📤📥 **Uploads and downloads** with progress, running in a background service with notifications
- 🖼️ **Image gallery** with swipe, 🎬 **video & audio player**, 📄 **PDF viewer**
- 🗜️ **ZIP** — compress selected files or extract a ZIP directly on the server
- ✏️ **Manage files** — rename, move, share, delete, multi-select
- 📝 **Text editor** for `.txt`, `.md`, `.json`, `.kt`, `.py`, `.html`, `.csv`, `.log` and more
- 🔐 **App lock** — PIN and biometrics (fingerprint / face), auto-lock in background
- 💾 **Multiple saved servers** with one-tap connect
- 🏠 **Home screen widget** — server status, uptime and active connections
- 📴 **Offline cache** — browse the last loaded folders without connection
- 🎨 **Material Design 3** — light, dark and system theme

---

## 🚀 Quick setup

1. **Download** both APKs from the [latest release](https://github.com/Tpskevin13/PocketCloud/releases/latest) ([details](download.md)).
2. On the **old phone**, install **PocketCloud Server**, create a password and grant *All files access*.
3. Tap **Start Server** — the IP address and port (default `8080`) appear on screen.
4. On your **main phone**, install **PocketCloud Client**.
5. Tap **Scan QR Code** and scan the QR shown by the server — or type the IP, port and password — and tap **Connect**.

That's it! 🎉 For the best experience see the [recommendations](recommendations.md).

### 🌍 Access from anywhere

Install [Tailscale](https://tailscale.com/download/android) on both phones, sign in with the same account,
and use the server's Tailscale IP (`100.x.x.x`) in the client.
No port forwarding, no exposed router — all traffic travels through an encrypted WireGuard tunnel.

---

## 🛠️ Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose + Material Design 3 |
| Server | Ktor (Netty engine) embedded in an Android foreground service |
| Client networking | Ktor HTTP Client (OkHttp engine) |
| Media | AndroidX Media3 / ExoPlayer, Coil, PdfRenderer |
| Security | JWT, BCrypt, EncryptedSharedPreferences, AndroidX Biometric |
| Background work | Foreground services, WorkManager, Glance (widget) |
| Min / target SDK | 31 (Android 12) / 35 |

---

## 🧑‍💻 Building from source

### Requirements

- [Android Studio](https://developer.android.com/studio) (latest stable)
- JDK 17 (bundled with Android Studio)
- A device or emulator running Android 12 (API 31) or newer

### Project structure

```
PocketCloud/
├── client/      ← PocketCloud Client (C1) — Android Studio project
├── server/      ← PocketCloud Server (C2) — Android Studio project
├── screenshots/
└── *.md         ← documentation
```

Each app is an independent Gradle project.

### Steps

```bash
git clone https://github.com/Tpskevin13/PocketCloud.git
```

1. In Android Studio choose **File › Open** and select the `client` **or** the `server` folder.
2. Wait for the Gradle sync to finish.
3. Press **Run ▶** to install the app on your device.

Or from the command line:

```bash
cd PocketCloud/client && ./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

> 🔑 Never commit keystores, `local.properties` or passwords. They are already excluded by `.gitignore`.

---

## 🔐 Security

- Passwords are stored as BCrypt hashes; tokens and credentials in EncryptedSharedPreferences.
- Every API call requires a valid JWT. Path traversal outside the shared storage is blocked.
- The server uses plain HTTP: keep it on your home network or use Tailscale. **Never expose it with port forwarding.**

Read the full [security policy](security.md) and the [VirusTotal reports](virustotal.md).
Found a vulnerability? Please [report it privately](https://github.com/Tpskevin13/PocketCloud/security/advisories/new).

---

## ❓ FAQ

<details>
<summary><b>Does PocketCloud upload my files to any external server?</b></summary>

No. Files go directly from one of your phones to the other. There are no accounts, no analytics and no third-party cloud.
</details>

<details>
<summary><b>Why does the server need "All files access"?</b></summary>

The server shares the internal storage of the old phone, so it needs permission to read and write all of its files.
Install the server only on a device you dedicate to PocketCloud.
</details>

<details>
<summary><b>Which Android version do I need?</b></summary>

Android 12 (API 31) or newer on both phones.
</details>

<details>
<summary><b>The server stops after a while. What can I do?</b></summary>

Disable battery optimization for PocketCloud Server, keep its notification visible and keep the phone plugged in.
See [recommendations](recommendations.md) for more tips.
</details>

<details>
<summary><b>Can I use it outside my home?</b></summary>

Yes, with [Tailscale](https://tailscale.com) installed on both devices. See [Access from anywhere](#-access-from-anywhere).
</details>

---

## 🤝 Contributing

Bug reports, ideas and pull requests are welcome!
Read the [contributing guide](contributing.md) and the [code of conduct](code_of_conduct.md) to get started.

## 💖 Support

If PocketCloud saved you money on cloud storage, consider buying me a coffee:

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/kevindibella)

Or [star the repo](https://github.com/Tpskevin13/PocketCloud) ⭐ — see [support](support.md) for more ways to help.

## 📄 License

PocketCloud is free software licensed under the [GNU General Public License v3.0](LICENSE).
You can use, study, modify and share it, as long as derivative works remain open source under the same license.
