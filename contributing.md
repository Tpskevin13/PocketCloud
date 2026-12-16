# Contributing to PocketCloud

First off, thanks for taking the time to contribute! 🎉
Every contribution helps — bug reports, ideas, translations, documentation and code.

By participating in this project you agree to follow the [code of conduct](code_of_conduct.md).

---

## 🐛 Reporting bugs

1. Make sure you are using the [latest version](https://github.com/Tpskevin13/PocketCloud/releases/latest).
2. Search the [existing issues](https://github.com/Tpskevin13/PocketCloud/issues) to see if it was already reported.
3. If not, [open a bug report](https://github.com/Tpskevin13/PocketCloud/issues/new/choose) and include:
   - Which app is affected (Client C1 / Server C2) and its version
   - Your device model and Android version
   - Steps to reproduce, expected and actual behavior
   - Logcat output if possible (remove passwords, tokens and IP addresses first)

> ⚠️ **Security vulnerabilities must not be reported in public issues.** See [security.md](security.md).

## 💡 Suggesting features

[Open a feature request](https://github.com/Tpskevin13/PocketCloud/issues/new/choose) describing the problem it solves
and how you imagine it. Mockups or examples are very welcome.

---

## 🧑‍💻 Contributing code

### Project structure

| Folder | Content |
| --- | --- |
| `client/` | PocketCloud Client (C1) — package `com.pocketcloud.client` |
| `server/` | PocketCloud Server (C2) — package `com.example.pocketcloud` |

Each folder is an independent Android Studio / Gradle project. Both apps follow a
**data → domain → presentation** structure.

### Getting started

1. Fork the repository and clone your fork:
   ```bash
   git clone https://github.com/YOUR_USERNAME/PocketCloud.git
   ```
2. In Android Studio choose **File › Open** and select `client` or `server`.
3. Create a branch for your change:
   ```bash
   git checkout -b feature/your-feature-name
   ```
4. Make your changes and test them on a real device running Android 12 (API 31) or newer.
   If your change affects the API, test the Client and the Server together.
5. Check that the project builds:
   ```bash
   ./gradlew assembleDebug
   ```
6. Commit with a clear message:
   ```bash
   git commit -m "Add: your feature description"
   ```
7. Push to your fork and open a Pull Request against `main`, filling in the template.

GitHub Actions builds both apps automatically on every pull request.

### Commit messages

Start with a short verb that describes the change:

| Prefix | Use it for |
| --- | --- |
| `Add:` | New features |
| `Fix:` | Bug fixes |
| `Update:` | Changes to existing features |
| `Refactor:` | Code changes without behavior changes |
| `Docs:` | Documentation only |

---

## 📐 Code style

- Follow the official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Use Jetpack Compose and Material 3 for all UI
- Keep the data → domain → presentation separation
- Run all network and disk I/O on `Dispatchers.IO`
- Stream large files — never load a whole file into memory
- Keep the Client and Server API compatible, or update both in the same pull request
- Comment complex logic
- **Never commit** keystores, `local.properties`, passwords or API keys

---

## 🚢 Releases (maintainers)

1. Update `versionCode` and `versionName` in `client/app/build.gradle.kts` and `server/app/build.gradle.kts`.
2. Add a section for the new version at the top of [changelog.md](changelog.md).
3. Merge to `main`, then run **Actions › Release › Run workflow** with the version number.
   The workflow builds the signed APKs and publishes the GitHub release using the changelog as release notes.

---

## ❓ Questions?

Open an [issue](https://github.com/Tpskevin13/PocketCloud/issues) — we're happy to help.

Thank you for helping make PocketCloud better ☁️
