# NearDrop

Share files, photos and clipboard text between your phone and your PC, like AirDrop — over your local Wi-Fi. No account, no cloud, no cable.

[![Latest release](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=release)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Android](https://img.shields.io/badge/Android-0.9.0-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-0.7.0-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

| Platform | Version | Download | Requirements |
| --- | --- | --- | --- |
| **Android** | **0.9.0** | [`NearDrop-android-0.9.0.apk`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-android-0.9.0.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **0.7.0** | [`NearDrop-pc-0.7.0.tar.gz`](https://github.com/neroxx08/NearDrop/releases/download/0.7.0/NearDrop-pc-0.7.0.tar.gz) | Python 3 and systemd user services |

All files and preview images are on the [Releases](https://github.com/neroxx08/NearDrop/releases/latest) page. Release **0.7.0** (PC) is marked pre-release so Android 0.9.0 stays the latest release for the in-app Android updater; the PC download link above points directly to the 0.7.0 archive.

## Overview

- **NearDrop for Android** — a Liquid Glass app with three tabs: **Send**, **Receive** and **Settings**. Pair devices, send over NFC or Wi-Fi, and follow transfers live.
- **NearDrop Lite mode** — a mode of the same Android app with the same features on a flat, lightweight interface with no liquid glass and no animations, made for low-end phones. Switch the whole app in one tap from **Settings → Performance**; nothing is installed or removed, and your devices and settings stay.
- **NearDrop for PC** — a small background service, a command line tool, a full dark-glass PC app with transfer animations (Receive, Clipboard, Devices, Settings) and a DMS/Dux bar plugin with a live progress pill and control popout. It receives files over Wi-Fi, pairs phones with a 6-digit code and exposes the PC clipboard.

> NearDrop was called **SimpleDrop** before 0.4.0. Old SimpleDrop releases stay on the [Releases](https://github.com/neroxx08/NearDrop/releases) page with an `Archive` title prefix.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-share.png" width="180" alt="Send screen"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-receive.png" width="180" alt="Receive screen"><br><sub><b>Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-settings.png" width="180" alt="Settings screen"><br><sub><b>Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-animation.png" width="180" alt="NFC send animation"><br><sub><b>NFC tap</b></sub></td>
  </tr>
</table>

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/0.7.0/preview-pc-receive.png" width="300" alt="PC app receive screen"><br><sub><b>PC app · Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/0.7.0/preview-pc-receiving.png" width="300" alt="PC app live transfer"><br><sub><b>PC app · Live transfer</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/0.7.0/preview-pc-devices.png" width="300" alt="PC app devices"><br><sub><b>PC app · Devices</b></sub></td>
  </tr>
</table>

## Linux compatibility check

| Distro | Service + CLI | Installer | Status |
| --- | --- | --- | --- |
| **Fedora Workstation** | Works | Works | Main target |
| **Ubuntu 24.04** | Tested: discovery, pairing, transfer, receive | Tested: files copied | Service and installer work |
| **Debian, Arch, openSUSE, others** | Not tested | Not tested | Expected to work; not officially tested |

- **PC app (0.7.0)** — web UI served locally by `neardropd` on `http://127.0.0.1:8787/ui` (loopback only) and opened by `neardrop-ui` in a Chromium app window (or the default browser). Dark glass style, animated transfer ring, recent files, clipboard, pairing and devices, settings. Its glass is CSS blur/translucency, not real liquid-glass refraction. Checked in headless Chromium (desktop and narrow widths, idle/receiving/done states, clipboard, rename) on Ubuntu 24.04.
- **DMS / Dux plugin (0.7.0)** — rewritten for DMS 2 / Dux Shell (`~/.config/dms/plugins/NearDrop`) and DMS 1 (`~/.config/DankMaterialShell/plugins/NearDrop`): always-visible bar pill with a live progress ring, check on completion, and a 3-tab popout (Receive, Devices, Settings) plus a port setting. The QML passed `qmllint` and follows the DMS plugin API, but it was not loaded in a live DMS/Dux session during this check; report any API mismatch if your DMS build differs.
- The service and UI use only the Python 3 standard library and plain HTML/CSS/JS. Desktop notifications use DMS or `notify-send`.
- On Ubuntu 24.04, the installer copies the service, CLI and systemd unit. The firewall step only handles `firewalld`; if `ufw` is active, open ports `8787/tcp` and `8787/udp` yourself (`sudo ufw allow 8787`).
- Ubuntu 24.04 was tested with the service, installer and PC app (headless Chromium); it was not tested with the Android app over a real Wi-Fi network.

## Features

### Sending

- **Send tab** — pick one or several files; thumbnails stay centred (up to 3, with a `+N` tile beyond that). Liquid tabs switch between **Tap-to-share** (NFC) and **Local** (Wi-Fi or a paired PC).
- **Choose the destination** — in Local mode, the send flow lists your devices: pick **PC** or **Android**, choose the exact device, and the Send button shows its name. Android phones appear while NearDrop is open on their Receive tab or while Background mode is on.
- **Share menu** — NearDrop accepts every file type, several files at once, shared text and the text selection menu.
- **Phone to phone over NFC** — open Receive on the receiving phone, share from the sending phone and hold both phones together. A tap burst and top-light flash play, then the photos fly into the light and land on the other phone. NFC only exchanges the address and one-time session key; files travel over Wi-Fi.
- **Live transfer** — percentage, speed, file counter, success screen and history.

### Receiving

- **Receive tab** — receives over NFC or Wi-Fi, with a slide-in card and preview for each new file.
- **File locations** — photos go to `Pictures/NearDrop`, videos to `Movies/NearDrop`, other files to `Download/NearDrop`.
- **Background mode** — keep receiving while the app is in the background. Nearby phones on the same Wi-Fi still see this phone. An ongoing notification shows NearDrop is ready, and a notification tells you when a file arrives.

### Interface

- **Liquid Glass** — blur, vibrancy and lens refraction, a tint menu (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) and a tint strength slider.
- **Top light and stars** — a soft light glows from the top edge. Stars fall into the light on Receive, stream out of it when you tap Share, and follow your drag on swipe-to-send with soft haptic pulses.
- **Photo fan** — up to 6 photos in a tilting fan; a `+X` badge counts the rest, and cards are pulled into the light one by one while sending.
- **Themes and accents** — dark, light or system; accent colors Ocean, Violet, Emerald and Sunset; a Background slider in dark mode goes from pure AMOLED black to soft dark grey. The launcher icon follows the accent color.
- **Auto setup** — at first start NearDrop checks RAM, GPU, CPU cores and screen refresh rate (no benchmark), then applies a High, Balanced or Low-end profile on its own. The setup screen shows what it detected and applied, with **Continue** and **Change Settings**. On low-end phones it also suggests **NearDrop Lite**.
- **Lag warning** — NearDrop asks before you change Liquid glass, the Send animation sliders or 120 Hz, and before opening settings from setup. Screen detection reads display modes and system peak refresh rate settings, so high refresh screens such as 144 Hz on a Xiaomi 13T are reported correctly.
- **Settings categories** — **Personalization** (liquid tabs **Animations** and **Appearance**), **Performance**, **Motion**, **Permissions** (with Devices) and **About**.
- **Performance section** — **Settings → Performance** shows the detected hardware, the applied profile, **Auto-configure again**, **Profiles** (High performance, Balanced, Low-end), the **Liquid glass** slider from Off to Strong, **120 Hz** and **Switch to NearDrop Lite**.
- **Motion section** — **Settings → Motion** has the Haptics switch, a strength slider shown only when the phone's vibrator supports amplitude control, a test vibration and a **Vibrator capabilities** card read from the hardware (motor type, strength, precise haptics, primitives and effects).
- **Update size** — an available update shows its download size, for example `Update available: V0.9.0 (Download: 2.9 MB)`.
- **NearDrop Lite mode** — every feature (send, receive, PC pairing, NFC tap, background mode, share sheet, updates) on a flat Material interface with no glass and no animations. While Lite mode is on, the launcher name becomes NearDrop Lite and the icon shows the same white halo with a lightning badge.
- **Switching modes** — one tap and confirmation. The whole app switches between the full interface and Lite mode at once; no download, no install and no uninstall, and your phone name, paired PCs and settings stay as they are.
- **Pairing and settings** — pairing a PC uses a pulsing radar, glass PC cards, a fold-out manual address field and six code boxes. Settings home has five categories: Personalization (Animations, Appearance), Performance, Motion, Permissions and About (version and updates together).

### Updates and permissions

- **Built-in updates** — check GitHub releases, download the APK with a progress bar, then read What's new after the update. A glass toast slides in at the top when a newer release is out.
- **Update options** — in **Settings → About**, turn on **Receive Beta Version** (may be unstable or crash) and **Update Automatically** (downloads in the background and installs the next time you open NearDrop).
- **Accent color picker** — drag to preview, then tap **Apply** to change the app.
- **Permissions page** — live status of background mode, notifications, battery optimization, NFC, install updates, clipboard sync, Wi-Fi and vibration, with a shortcut to the right Android settings screen for each one you can change.

### PC side

- **Service and CLI** — UDP discovery, 6-digit pairing, HTTP uploads on port 8787, one desktop notification per batch, and `neardropctl` for status, pair code, rename, unpair and opening the PC app.
- **PC app** — dark-glass interface with a star field, a hero ring with live percentage/speed/file counter, particles and flying file cards, a green burst when a batch finishes, recent files with image thumbnails, a preview animation button, clipboard editor and history, six-box pairing code, PC rename, paired phones, notifier test and folder shortcuts. Opened with `neardrop-ui` (Chromium `--app` window) or in the browser; respects reduced motion.
- **DMS / Dux plugin** — bar pill with live ring and `Received` check, plus a popout with Receive / Devices / Settings tabs, polling the local service with `XMLHttpRequest` (320 ms while receiving, 1500 ms idle). Port configurable in the plugin settings.
- **Shared clipboard** — PC app and plugin show the shared clipboard (`wl-clipboard`, with a fallback to `dms cl copy`; the last 20 clips stay in memory). The Android Clipboard tab is hidden for now.

## Install

### Android

**Requirements:** Android 9 (API 28) or newer.

1. Download the latest APK from [Releases](https://github.com/neroxx08/NearDrop/releases/latest): `NearDrop-android-0.9.0.apk`. One app includes both the full interface and **NearDrop Lite mode**.
2. Open it and allow installs from this source when Android asks.
3. To update later, use **Settings → Updates → Check for updates**, or install the new APK over the old one. Your data is kept.
4. To switch to Lite mode, use **Settings → Performance → Switch to NearDrop Lite** (or **Settings → About → Switch to NearDrop** in Lite). The app switches at once; your data stays. If you installed the separate NearDrop Lite 0.8.6 app, uninstall it: 0.8.7 has Lite mode built in.

- SimpleDrop 0.3.3-rev5 and older are a separate app: uninstall SimpleDrop after the move, then pair your PC again in NearDrop.
- Optional: enable **NearDrop clipboard sync** in Android's accessibility settings to sync the clipboard in the background while the screen is on.
- Optional: turn on **Background mode** in **Settings → Permissions**; allow notifications and set battery optimization to Unrestricted for the best reliability.

### Linux (PC)

**Requirements:** Linux with Python 3 and systemd user services, and `curl` (installer checks). Optional: Chromium/Brave/Chrome/Edge for the dedicated PC app window (else the default browser opens), `wl-clipboard` for the shared clipboard (`sudo dnf install wl-clipboard` on Fedora, `sudo apt install wl-clipboard` on Ubuntu), `notify-send` when DMS is not available. `firewalld` is optional: the installer opens ports `8787/tcp` and `8787/udp` when it is active; on other firewalls (for example `ufw`), open those ports yourself.

```bash
tar -xzf NearDrop-pc-0.7.0.tar.gz
cd NearDrop-pc-0.7.0
./install.sh
```

With no argument, `./install.sh` opens a menu: install or update, status, full check, restart, logs, open the PC app, reinstall the DMS plugin, open the firewall, uninstall. The same actions work as commands:

```bash
./install.sh install      # install or update everything (programs, PC app, plugin, service)
./install.sh update       # update and restart the service
./install.sh ui           # open the NearDrop PC app
./install.sh plugin       # reinstall the DMS plugin only
./install.sh status       # versions: folder, installed files, running service, PC app, plugin
./install.sh doctor       # full check: versions, service, PC app, plugin, firewall
./install.sh uninstall    # remove NearDrop (keeps settings and files)
```

Open the PC app with `neardrop-ui`, `neardropctl ui`, `./install.sh ui`, the **NearDrop** entry in your application menu, or `http://127.0.0.1:8787/ui` in a browser. After installing the plugin, open DMS Settings → Plugins → Scan for Plugins and enable **NearDrop**.

Upgrading from SimpleDrop: `./install.sh install` removes the old SimpleDrop service and binaries. Old config and received files are kept.

- **Received files** — in your Pictures folder under `NearDrop` (`neardropctl status` shows the exact path).
- **Config and paired phones** — `~/.config/neardrop/config.json` (mode 600).
- **Pair code** — the PC app (**Devices**), the DMS popout, `neardropctl code` or `neardropctl status`.
- **Service logs** — `journalctl --user -u neardropd -f`.

More PC details are in `pc/README.md`, inside the release archive.

## Pair and send

1. Put both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. On the PC, get the 6-digit code from the PC app (**Devices**), the DMS pill popout (**Devices**), or `neardropctl code` / `neardropctl status`.
3. On the phone: **Settings → Devices → Pair a PC**, pick your PC in the list (or open **Enter the PC address manually** and type its IP address), and enter the code.
4. Share files from any app to NearDrop and swipe up, or open **Send**, tap **Pick one or multiple files**, keep **Local** selected and tap **Share**. In the send flow, choose PC or Android, pick the exact device and tap **Send to <device>**.
5. Files arrive on the PC: the PC app and DMS pill animate the transfer live, `neardropctl status` shows the recent files, and one notification appears for the whole batch.

**Phone to phone over Wi-Fi (no NFC):** open **Receive** on the receiving phone. On the sending phone, open **Send**, pick the files, keep **Local**, tap **Share**, choose **Android** and pick the phone. The receiver shows up while its Receive tab is open, or all the time while **Background mode** is on.

If the PC does not show up on the phone, check that both devices are on the same Wi-Fi, then type the PC's IP address (shown by `neardropctl status`).

## How it works

- **Discovery** — UDP broadcast on port 8787. The phone sends `NEARDROP_DISCOVER_V1`; the PC answers with its name, id and port. An Android phone on the Receive tab (or in Background mode) answers with `kind: "android"` and a one-time session token. You can also type the PC's IP address.
- **Pairing** — `POST /v1/pair` with the 6-digit code. The PC returns a secret token for that phone and picks a new code.
- **Transfers** — HTTP uploads to port 8787, one file at a time (`POST /v1/transfer`), with optional batch headers. The PC saves each file in its receive folder and sends one notification for the batch.
- **Phone to phone** — while NearDrop is running, the phone serves a small HTTP server on a random port and answers NFC readers through host card emulation (custom AID `NEARDROP-ANDROID`). The sender reads the receiver's name, Wi-Fi address, port and one-time session token from the NFC payload, then uploads each file with that token.
- **Clipboard** — `GET /v1/clip` and `POST /v1/clip`, authenticated with the phone token. The PC uses `wl-clipboard`, with a fallback to `dms cl copy` to write. The last 20 clips stay in memory.
- **PC app and admin API** — the daemon serves the local PC app on `/ui` and a loopback-only admin API (`/v1/admin/status`, `/file`, `/clipboard`, `/open`, `/code`, `/unpair`, `/name`, `/test-notify`) used by the PC app, the DMS plugin and `neardropctl`.

## Privacy

- Everything stays on your local network. NearDrop has no account, no telemetry and no cloud.
- Only paired phones with a valid token can send files or use the clipboard on the PC. Phone to phone, only a phone that read the receiver's one-time session key over NFC, or got it in the discovery reply while the receiver's Receive tab or Background mode is active, can upload.
- The PC keeps the shared clipboard in memory only (latest 20 clips); it is cleared when the service restarts.
- The only online request is the update check from the Android app to GitHub.
- NearDrop asks for no Bluetooth or location permission: discovery runs only on your local Wi-Fi network. Other NearDrop phones on the same Wi-Fi see this phone only while you stay on the Receive tab or while Background mode is on.

## Versioning

Versions use the form `0.X.Y-revZ`. Small updates bump the revision (`rev1`, `rev2`, ...), and the Android `versionCode` goes up by one at every release. After each update, the app shows **What's new** with the real changes; the same notes are on the release page.

## Roadmap

- [x] Android app and Linux companion (Fedora)
- [x] DMS / Dux bar plugin and full PC app (0.7.0)
- [x] Rename to NearDrop (0.4.0)
- [x] Linux service checked on Ubuntu 24.04
- [ ] Linux for all distros: portable PC side and official packages
- [ ] Android: deeper optimization and polish
- [ ] Windows
- [ ] Next platforms (iOS and others): to be decided

## Credits

- Liquid Glass components adapted from AndroidLiquidGlass (`com.kyant.backdrop` and shapes).

---

Made by [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
