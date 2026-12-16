# Recommendations

Get the most out of PocketCloud with these tips.
**C2** = the old phone running PocketCloud Server · **C1** = your phone running PocketCloud Client.

---

## 📱 Choosing the server phone (C2)

| | Recommendation |
| --- | --- |
| **Android version** | Android 12 (API 31) or newer — required by both apps |
| **RAM** | 2 GB or more for stable background operation |
| **Storage** | The more the better — this is your personal cloud! |
| **Wi-Fi** | 5 GHz support recommended for faster transfers |
| **Power** | Keep it plugged in at all times — the server runs 24/7 |

Older mid-range phones work great: Motorola G series, Xiaomi Redmi, Samsung Galaxy A series…

> 💡 Use a phone dedicated to PocketCloud. The server shares its whole internal storage, so it
> shouldn't contain your personal accounts or sensitive data.

---

## ⚙️ Keeping the server running

Android aggressively closes background apps to save battery. On C2:

1. **Disable battery optimization** for PocketCloud Server:
   *Settings › Apps › PocketCloud Server › Battery › Unrestricted*.
2. **Keep the server notification visible** — dismissing it may stop the server on some devices.
3. Enable **Start on Boot** in the server settings, so it comes back after a restart or power cut.
4. Some brands (Xiaomi, Huawei, Oppo, Samsung…) add extra restrictions such as *Autostart* or
   *Sleeping apps*. Check [dontkillmyapp.com](https://dontkillmyapp.com) for your brand.

---

## 🔒 Security

- Use a strong server password (at least 12 characters, mixing letters, numbers and symbols)
- Never share your server IP, password or QR code publicly
- Use **Tailscale** for remote access — never open ports on your router
- Enable the **PIN lock** in PocketCloud Client
- Mark devices that only need to read files as **Read Only** in *Connected Devices*
- Keep both apps updated to the latest version, and always use the same version on C1 and C2
- If you suspect unauthorized access, change the password in the server settings and block unknown IPs

---

## 🌐 Network

- Place C2 close to your Wi-Fi router for the best signal
- Use a 5 GHz network for faster transfers
- Assign a **static IP** (DHCP reservation) to C2 in your router so its address never changes
- For large transfers, stay on the same Wi-Fi network instead of going through Tailscale

### Tailscale setup (remote access)

1. Create a free account at [tailscale.com](https://tailscale.com)
2. Install Tailscale on both C1 and C2 and sign in with the same account
3. In PocketCloud Client, use the Tailscale IP of C2 (it looks like `100.x.x.x`) as the server address
4. Done — you can now reach your files from anywhere, through an encrypted tunnel

---

## ⚡ Performance

- Close unused apps on C2 to free up RAM for the server
- Enable *Do Not Disturb* on C2 to avoid interruptions
- If transfers are slow, switch to 5 GHz Wi-Fi or move C2 closer to the router

### Freeing up space and RAM on C2 with Shizuku + Canta (Android 11+)

If C2 has a lot of pre-installed apps (bloatware), you can remove them safely without root or a PC:

- **[Shizuku](https://github.com/RikkaApps/Shizuku)** — lets apps use Android's ADB shell without a computer ([Google Play](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api))
- **[Canta](https://github.com/samolego/Canta)** — open-source uninstaller that uses Shizuku to remove system apps

**Setup**

1. Install **Shizuku** on C2 and start it with **Wireless debugging**
2. Install **Canta** and grant it permission in Shizuku
3. Browse the app list and uninstall what you don't need

**Good candidates to remove:** unused Google apps (Maps, YouTube, Gmail…), manufacturer games and
duplicate apps, assistants and voice apps that run in the background.

> ⚠️ **Do not remove core system apps** (Phone, Settings, Wi-Fi, system UI…). Canta labels apps as
> *Recommended*, *Advanced*, *Expert* or *Unsafe* — check before uninstalling. If something breaks,
> you can reinstall apps from the Play Store or via ADB.

---

## 🔋 Battery and longevity

- Use a good-quality charger
- If your phone supports it, enable **battery protection / charge limit** (often 80–85 %)
- Otherwise, a smart plug with a schedule can keep the battery between 20 % and 80 %
- Remove the case and keep C2 in a cool, ventilated spot — heat is the main enemy of batteries
- If the battery ever looks swollen, unplug the phone and stop using it

---

## 💡 Using the client

- Use the 🔍 search bar to quickly find files in the current folder
- **Long-press** a file to open its actions: rename, move, share, extract ZIP, delete…
- Select several files to download them together or compress them into a ZIP
- **Pull down** to refresh the file list
- Add the **PocketCloud widget** to your home screen to see the server status at a glance
- Save several servers and switch between them from the login screen
