# Contributing to PocketCloud

First off, thanks for taking the time to contribute! 🎉

By participating in this project you agree to follow our [Code of Conduct](CODE_OF_CONDUCT.md).

---

## How to contribute

### Reporting bugs

1. Check if the bug is already reported in [Issues](https://github.com/Tpskevin13/PocketCloud/issues)
2. If not, [open a new bug report](https://github.com/Tpskevin13/PocketCloud/issues/new/choose) with:
   - A clear title
   - Steps to reproduce the bug
   - Expected vs actual behavior
   - Which app is affected (Client C1 / Server C2) and its version
   - Your Android version and device model
   - Logcat output if possible

> ⚠️ Security vulnerabilities must **not** be reported in public issues. See [SECURITY.md](SECURITY.md).

### Suggesting features

1. [Open a feature request](https://github.com/Tpskevin13/PocketCloud/issues/new/choose) (it gets the `enhancement` label)
2. Describe the feature and why it would be useful
3. If possible, include mockups or examples

### Contributing code

1. Fork the repository
2. Clone your fork:
   ```bash
   git clone https://github.com/YOUR_USERNAME/PocketCloud.git
   ```
3. Open the project in Android Studio (**File › Open**) and let Gradle sync
4. Create a new branch:
   ```bash
   git checkout -b feature/your-feature-name
   ```
5. Make your changes
6. Test on a real Android device (Android 12 / API 31 or newer)
7. Commit with a clear message:
   ```bash
   git commit -m "Add: your feature description"
   ```
8. Push to your fork:
   ```bash
   git push origin feature/your-feature-name
   ```
9. Open a Pull Request against the `main` branch and fill in the template

---

## Code style

- Follow the official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Use Jetpack Compose for all UI
- Keep clean architecture: data → domain → presentation
- All network and disk I/O must run on `Dispatchers.IO`
- Comment complex logic
- Never commit keystores, `local.properties`, API keys or other secrets

---

## Questions?

Open an [issue](https://github.com/Tpskevin13/PocketCloud/issues) and we'll be happy to help.

Thank you for helping make PocketCloud better ☁️
