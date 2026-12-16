# Security Policy

## Supported Versions

Only the latest release receives security fixes. Please always update to the
[latest version](https://github.com/Tpskevin13/PocketCloud/releases/latest) of both apps.

| Version  | Supported |
| -------- | --------- |
| 1.0.6    | ✅        |
| < 1.0.6  | ❌        |

---

## Reporting a Vulnerability

If you discover a security vulnerability in PocketCloud, please **do NOT open a public issue**.

Instead, report it privately by opening a [GitHub Security Advisory](https://github.com/Tpskevin13/PocketCloud/security/advisories/new).

Please include:
- A description of the vulnerability
- Steps to reproduce it
- Affected app (Client C1 / Server C2) and version
- Potential impact
- Your suggested fix (optional)

You can expect a response within **7 days**. If the vulnerability is confirmed, a fix will be released as soon as possible and you will be credited in the release notes.

---

## Security Features

PocketCloud was built with security in mind:

- 🔒 JWT authentication (tokens expire after 7 days)
- 🔑 BCrypt password hashing
- 🛡️ Brute-force protection (5 attempts = 15 min lockout, persisted across restarts)
- 🔐 Credentials stored in EncryptedSharedPreferences
- 🚫 Path traversal attack protection
- 👥 Per-device permissions (Full Access / Read Only) and IP blocking
- 🧬 Biometric lock in the client app
- 📡 Designed for use on your local network or over the Tailscale VPN

> ℹ️ The server speaks plain HTTP. Do not expose it directly to the internet with port forwarding —
> use [Tailscale](https://tailscale.com) (encrypted WireGuard tunnel) for remote access.

---

## VirusTotal Reports

Both APKs have been scanned and verified clean — see [virustotal.md](virustotal.md).
