# Security Policy

## Supported versions

Only the latest release receives security fixes. Please always keep **both apps** updated to the
[latest version](https://github.com/Tpskevin13/PocketCloud/releases/latest).

| Version  | Supported |
| -------- | --------- |
| 1.0.7    | ✅        |
| < 1.0.7  | ❌        |

---

## Reporting a vulnerability

If you discover a security vulnerability in PocketCloud, please **do not open a public issue**.

Report it privately through a [GitHub Security Advisory](https://github.com/Tpskevin13/PocketCloud/security/advisories/new). Please include:

- A description of the vulnerability and its potential impact
- Steps to reproduce it (a proof of concept if possible)
- The affected app (Client C1 / Server C2) and version
- Your suggested fix (optional)

**What to expect**

| Step | Time |
| --- | --- |
| First response | within 7 days |
| Confirmation and assessment | as soon as possible |
| Fix released | depending on severity — critical issues first |

Once fixed, you will be credited in the release notes (unless you prefer to stay anonymous).

---

## How PocketCloud protects your data

| Area | Protection |
| --- | --- |
| Authentication | Every API request requires a JWT token that expires after 7 days |
| Passwords | Stored only as BCrypt hashes, never in plain text |
| Brute force | 5 failed logins lock the server for 15 minutes (persists across restarts) |
| Local secrets | Tokens and credentials stored in EncryptedSharedPreferences |
| File access | Path traversal protection — requests cannot escape the shared storage |
| Devices | Per-device permissions (*Full Access* / *Read Only*), trusted devices and IP blocking |
| Client app | PIN and biometric lock, auto-lock after time in background |
| Privacy | No accounts, no analytics, no third-party servers |

---

## Known limitations and safe usage

- **The server uses plain HTTP (no TLS).** Use it only on your home network or over
  [Tailscale](https://tailscale.com), which encrypts all traffic with WireGuard.
- **Never expose the server to the internet with port forwarding.**
- The server shares the whole internal storage of the device it runs on. Use a device
  dedicated to PocketCloud and don't keep sensitive personal data on it.
- Use a strong, unique server password.

---

## Verifying the APKs

Every release lists the SHA-256 checksum of each APK. Compare it with the file you downloaded:

```bash
sha256sum PocketCloud-*.apk
```

VirusTotal scan results are available in [virustotal.md](virustotal.md).
