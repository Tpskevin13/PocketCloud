# VirusTotal reports

The PocketCloud APKs were uploaded to [VirusTotal](https://www.virustotal.com) and scanned by its antivirus engines with no detections.

> These reports correspond to a previous release. Every release on GitHub includes the
> SHA-256 checksums of its APKs, so you can verify your download (see below) or upload it to VirusTotal yourself.

## 📱 PocketCloud Client (C1)

[View the VirusTotal report →](https://www.virustotal.com/gui/file/a76f1b145a0239cb9de8d72a7ee96ba7f34417fcfe11a87aeca22db4c9ab5f4a/detection)

<img src="screenshots/a1.png" width="900" alt="VirusTotal report for PocketCloud Client">

## 📦 PocketCloud Server (C2)

[View the VirusTotal report →](https://www.virustotal.com/gui/file/95ac86e4f574aacc5251b403fe143d513aca04717715f7ed46e5c0151be90fe2/detection)

<img src="screenshots/a2.png" width="900" alt="VirusTotal report for PocketCloud Server">

---

## Verify a downloaded APK

```bash
sha256sum PocketCloud-Client-*.apk PocketCloud-Server-*.apk
```

Compare the result with the checksums in the release notes or search the hash on
[virustotal.com](https://www.virustotal.com). Because PocketCloud is open source, you can also
[build the APKs yourself](README.md#-building-from-source).
