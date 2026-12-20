# NearDrop

Share files, photos and folders between Android and your PC, like AirDrop — over your local Wi-Fi. No account, no cloud, no cable.

[![Android](https://img.shields.io/badge/Android-1.2.0-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-1.2.0-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

NearDrop is available as an **Android 1.2.0** release (`android-v1.2.0`) and a **Linux (PC) 1.2.0** release (`linux-v1.2.0`). A Windows build is not available yet; when it exists it will use its own `pc-windows-v` release.

**New in 1.2.0 — trusted devices and one clean widget:**

- **Trusted replaces paired.** Pairing codes are gone. Each side has an incoming **whitelist** (**Always trust**) and **blacklist** (**Block**). Blocked devices are refused for every incoming transfer; trusted devices send without asking. Old `paired` entries are reset once on upgrade (no migration): the trusted list starts empty and devices ask again.
- **Allow once / Always trust / Block.** An unknown PC or phone asks with a simple card: **Allow once**, **Always trust**, **Block** — in the DMS widget, in the Android Receive tab, and as three actions in the Android background notification. **Always trust** returns a trust token so the next sends go straight through; if a receiver forgets the sender, the sender asks again once automatically.
- **Linux widget rewritten for DMS / Dux 2.x (Material 3 Expressive).** A compact animated pill (icon + short state, width capped and never overflowing the bar) and a single stacked-card popout — no tabs — where everything is done: requests, staged files, nearby phones with Send/Trust/Block, receiving progress and history, Trusted devices, Blocked devices, This PC and Updates.
- **Quick send.** Right-click **Send with NearDrop** in Dolphin, Nautilus or Nemo, or drag & drop files/folders onto the pill or Send card. A single tap sends to a nearby phone.
- **Folders.** Folders are zipped on send and extracted safely into their own folder on the receiver (PC or Android); if extraction fails the zip is kept.
- **Android aligned.** The app uses the same trusted/blocked vocabulary, shows the 3-button request card, has Trusted (whitelist) and Blocked (blacklist) sections, adds Trust/Block from nearby devices, and no longer uses pair codes.

| Platform | Version | Release | Download | Requirements |
| --- | --- | --- | --- | --- |
| **Android** | **1.2.0** | [Android release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.2.0) | [`NearDrop-android-1.2.0.apk`](https://github.com/neroxx08/NearDrop/releases/download/android-v1.2.0/NearDrop-android-1.2.0.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **1.2.0** | [Linux release](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.2.0) | [`NearDrop-linux-1.2.0.tar.gz`](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.2.0/NearDrop-linux-1.2.0.tar.gz) | Python 3, systemd user services, DMS / Dux 2.x |

Both versions speak the same protocol and work together. All releases are on the [Releases](https://github.com/neroxx08/NearDrop/releases) page.

## Overview

- **NearDrop for Android** — a full **Material 3 Expressive** app with three tabs: **Send**, **Receive** and **Settings**. Send to nearby PCs and Android phones over Wi-Fi, trust or block devices, and follow transfers live.
- **NearDrop Lite mode** — a mode of the same Android app with the same features on a lighter interface with fewer animations. Switch in one tap from **Settings → About**; nothing is installed or removed, your devices and settings stay.
- **NearDrop for Linux (PC)** — a background service (`neardropd`), a CLI fallback (`neardropctl`) and a **DMS/Dux 2.x bar widget** that is the whole control surface: a compact animated pill and a single stacked-card popout. No separate PC app, no web UI, no full-screen overlay.

## Features

### Android

- **Send** — pick one or several files; destination via **Known devices**, nearby PCs and nearby Android phones. No pair code: the receiver asks **Allow once / Always trust / Block** on the first send. After **Always trust** the token is saved and later sends start right away.
- **Share menu** — accepts every file type, several files at once, shared text and the text selection menu. Tap-to-share (NFC) remains for phone-to-phone: NFC exchanges the address and session handshake, files travel over Wi-Fi and still ask the receiver unless trusted.
- **Receive** — receives files and folders from PCs and Android phones; a request card with **Allow once**, **Always trust** and **Block** appears for unknown senders. Folder archives are extracted safely into `Download/NearDrop/<folder>` (photos and other files also land in `Pictures/NearDrop` / `Movies/NearDrop` / `Download/NearDrop` depending on type).
- **Trusted / Blocked** — **Settings → Devices** shows This phone, Known devices, **Trusted devices · Whitelist** (Untrust / Block) and **Blocked devices · Blacklist** (Unblock). **Add device** scans nearby PCs/phones (Add / Trust / Block) or accepts a PC address (IP or IP:port), with no pairing code.
- **Background mode** — keeps receiving while the app is away. Ongoing progress notification, arrival notification, and request notifications with **Allow once / Always trust / Block** actions. HyperIsland payload is best-effort with the normal notification as fallback.
- **Material 3 Expressive** — official Compose Material 3 Expressive components, expressive motion, draggable pill tab bar, accent color picker, light/dark theme, Lite mode, built-in updater and What's new page.
- **Reset on upgrade** — the old 1.0 paired device list is cleared once (storage schema 2); the trusted list starts empty.

### Linux (PC)

- **Service and CLI** — UDP discovery, trusted/blocked model, Allow once / Always trust / Block requests, HTTP uploads on port 8787, PC → phone and phone → PC sending, folder zip/extraction, and `neardropctl` fallback (`send`, `trusted`, `blocked`, `trust`, `block`, `requests`, `allow`, `always`, `folder`, `check-update`, …).
- **DMS / Dux 2.x widget** — Material 3 Expressive pill: icon + short state, hard-capped width (128 px horizontal / 58 px vertical), animated state pop, busy rotation, attention halo and drop highlight. Click to open the single stacked-card popout: hero/progress/notice, requests with **Allow once / Always trust / Block**, **Send** (staged files/folder + nearby devices with Send/Trust/Block/Untrust/Unblock), **Receive** (live progress + recent files), **Trusted devices**, **Blocked devices**, **This PC** (name, address, save folder) and **Updates**.
- **Quick actions** — **Send with NearDrop** in Dolphin, Nautilus and Nemo; drag & drop files/folders on the pill or Send card; popout opens automatically when files are staged.
- **In-app updates** — automatic check at service start (cache 24 h), **Check for updates**, **Install vX.Y.Z** downloads the latest stable `linux-v` archive, validates paths, runs `install.sh update` and restarts.

## Install

### Android

**Requirements:** Android 9 (API 28) or newer.

1. Download `NearDrop-android-1.2.0.apk` from the [Android 1.2.0 release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.2.0).
2. Install it (allow installs from this source when Android asks). Coming from 1.0.4, install over the old app; your name/settings are kept, the old paired list is reset once.
3. Update later with **Settings → About → Check for updates** or install the new APK over the old one.
4. Optional: turn on **Background mode** in **Settings → Permissions**, allow notifications and set battery optimization to Unrestricted for best reliability.

### Linux (PC)

**Requirements:** Linux with Python 3, systemd user services, `curl`, and DMS or Dux 2.x with plugins. `firewalld` is optional: `install.sh` opens `8787/tcp` and `8787/udp` when active; open them yourself with other firewalls (e.g. `sudo ufw allow 8787`).

```bash
tar -xzf NearDrop-linux-1.2.0.tar.gz
cd NearDrop-linux-1.2.0
./install.sh
```

With no argument, `./install.sh` opens a menu. Commands: `install`, `update`, `plugin`, `status`, `doctor`, `restart`, `logs`, `firewall`, `uninstall`.

Everything is configured from the **NearDrop DMS/Dux bar widget**: click the pill and use the stacked cards. After installing the plugin: DMS Settings → Plugins → Scan for Plugins, enable **NearDrop**. `neardropctl` remains the CLI fallback. More details are in `pc/README.md`, inside the release archive.

## Trust and send

1. Both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. **Phone → PC:** on the phone pick files, choose the PC in **Known devices** / nearby devices, and send. The PC pill shows `?`; the popout shows **Allow once**, **Always trust**, **Block**.
   - **Allow once**: this request only.
   - **Always trust**: whitelist the device and return a trust token; future sends go directly.
   - **Block**: blacklist the device; its incoming transfers are refused.
3. **PC → phone:** in the widget **Send**, add files/a folder, pick a nearby phone and tap **Send**. The phone shows the 3-button request if the PC is not trusted; after **Always trust** the PC saves the token and sends directly next time.
4. **Quick send on PC:** right-click → **Send with NearDrop** or drag & drop onto the pill/Send card; files are staged, then one tap sends to the selected phone.
5. **Folders:** zipped on send, extracted into their own folder on the receiver (zip-slip safe); the zip is kept if extraction fails.

## How it works

- **Discovery** — UDP broadcast on port 8787 (`NEARDROP_DISCOVER_V1` / `NEARDROP_HELLO_V1`), `kind: "pc"` or `"android"`; Android replies carry a session token. `/v1/info` reports protocol `2`.
- **Requests** — `POST /v1/request` returns blocked (`{ok:false,status:"blocked",error:"blocked"}`), allowed + trust token for trusted devices, or pending with an id. `GET /v1/request?id=…&device=…` returns the decision and token when allowed. Receivers show **Allow once**, **Always trust**, **Block**.
- **Transfers** — `POST /v1/transfer` authenticates with the trust token issued by the receiver, or with `X-NearDrop-Request` for an approved request. Blocked devices get HTTP 403 `blocked`. `X-NearDrop-Archive: folder` marks a zipped folder.
- **Pairing removed** — `POST /v1/pair` and the old admin code endpoint answer HTTP 410 `pairing_removed`.
- **PC widget / admin API** — loopback endpoints under `/v1/admin/` (`status`, `nearby`, `queue`, `send`, `request`, `trust`, `pick_files`, `pick_send_folder`, `pick_folder`, `open`, `name`, `receive_dir`, `update/check`, `update/install`, `pill`, `file`, `hold`). The widget polls status every 650 ms.
- **Android receiver** — local HTTP server on a random port plus NFC HCE for tap-to-share; checks the incoming blacklist first, then trust tokens, then approved requests; extracts folder archives into `Download/NearDrop/<folder>`.
- **Updates** — GitHub `android-v` (Android app) and `linux-v` (PC daemon) releases.

## Privacy

- Everything stays on the local network. No account, no telemetry, no cloud.
- Blocked devices are refused before any upload. Trusted devices use tokens issued by the receiver; unknown devices can only upload after a person chooses **Allow once** or **Always trust**.
- Clipboard is hidden/disabled for now; no clipboard content is stored by the PC service.
- Online requests only for update checks (GitHub), cached 24 h on the PC.
- No Bluetooth or location permission; discovery runs on local Wi-Fi only. Other phones see this phone only on the Receive tab or while Background mode is on.

## Versioning

Versions use `X.Y.Z`; Android `versionCode` increments each release. Releases are split by platform: `android-vX.Y.Z` and `linux-vX.Y.Z` (future Windows: `pc-windows-vX.Y.Z`). The Android updater reads `android-v` tags; the Linux updater reads `linux-v` tags. **1.2.0** is the current release on both platforms.

## Roadmap

- [x] Android app, Linux service and DMS widget
- [x] 1.0.0–1.0.4: clean platform releases, widget-only PC controls, Allow / Deny, Material 3 Expressive Android app, draggable tabs
- [x] 1.2.0: trusted/blocked model (whitelist/blacklist), Allow once / Always trust / Block, reset old paired list, rewritten DMS/Dux 2.x widget with bounded animated pill and stacked-card popout, quick send menus + drag & drop, folder zip/extraction, Android alignment
- [ ] Windows companion (not started)
- [ ] Linux packages for all distros
- [ ] Next platforms (to be decided)

## Credits

- Material 3 Expressive components from Jetpack Compose Material 3 (`androidx.compose.material3`, Apache 2.0) and Dux/DMS QML components.

---

Made by [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
