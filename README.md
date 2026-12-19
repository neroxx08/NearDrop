# NearDrop

Share files, photos and clipboard text between your phone and your PC, like AirDrop — over your local Wi-Fi. No account, no cloud, no cable.

[![Latest release](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=release)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Android](https://img.shields.io/badge/Android-0.9.2-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-0.9.2-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

| Platform | Version | Download | Requirements |
| --- | --- | --- | --- |
| **Android** | **0.9.2** | [`NearDrop-android-0.9.2.apk`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-android-0.9.2.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **0.9.2** | [`NearDrop-pc-0.9.2.tar.gz`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-pc-0.9.2.tar.gz) | Python 3, systemd user services, GTK3 + PyGObject |

Both platforms share version **0.9.2** in one latest release. All files and preview images are on the [Releases](https://github.com/neroxx08/NearDrop/releases/latest) page.

## Overview

- **NearDrop for Android** — a Liquid Glass app with three tabs: **Send**, **Receive** and **Settings**. Pair devices, send over NFC or Wi-Fi, and follow transfers live.
- **NearDrop Lite mode** — a mode of the same Android app with the same features on a flat, lightweight interface with no liquid glass and no animations, made for low-end phones. Switch the whole app in one tap from **Settings → About**; nothing is installed or removed, and your devices and settings stay.
- **NearDrop for PC** — a small background service, a command line tool, a **native GTK3 PC app** (Receive, Clipboard, Devices, Settings) with a **full-screen receive overlay** (dimmed screen, stars across the bottom edge, files arriving one by one) and a DMS/Dux bar plugin with a live progress pill and control popout. It receives files over Wi-Fi, pairs phones with a 6-digit code and exposes the PC clipboard. There is **no web UI, no browser window and no desktop notification** — the overlay animation is the only receive alert.

> NearDrop was called **SimpleDrop** before 0.4.0. Old SimpleDrop releases stay on the [Releases](https://github.com/neroxx08/NearDrop/releases) page with an `Archive` title prefix.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-android-ready.png" width="180" alt="Android Send tab, Ready to send"><br><sub><b>Android · Ready to send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-android-sent.png" width="180" alt="Android Sent screen"><br><sub><b>Android · Sent</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-pc-app.png" width="300" alt="PC app main window"><br><sub><b>PC app · Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-pc-overlay.png" width="300" alt="PC full-screen receive overlay"><br><sub><b>PC · Receive overlay</b></sub></td>
  </tr>
</table>

## Linux compatibility check

| Distro | Service + CLI | Installer | Status |
| --- | --- | --- | --- |
| **Fedora Workstation** | Works | Works | Main target |
| **Ubuntu 24.04** | Tested: discovery, pairing, transfer, receive, overlay launch | Tested: files copied, GTK dependencies checked | Service and installer work |
| **Debian, Arch, openSUSE, others** | Not tested | Not tested | Expected to work; not officially tested |

- **PC app (0.9.2)** — native GTK3 / Cairo app (`neardrop-app`, Python 3 + PyGObject), started by `neardrop-ui`, `neardropctl ui` or `./install.sh ui`. It has no browser, no Chromium and no web server: the daemon no longer serves `/ui`. The main window has the dark-glass tabs Receive, Clipboard, Devices and Settings, a Cairo-drawn animated hero, live transfer stats and recent files with thumbnails. When files arrive, the daemon launches a separate full-screen overlay (`neardrop-app --overlay`): the screen dims, stars glow across the full bottom edge, and files land one by one with a live progress pill. There are no notifications at all. Checked under Xvfb on Ubuntu 24.04 (window tabs, live daemon data, overlay during a real HTTP upload), not on a physical Wayland desktop with a GPU.
- **DMS / Dux plugin (0.9.2)** — for DMS 2 / Dux Shell (`~/.config/dms/plugins/NearDrop`) and DMS 1 (`~/.config/DankMaterialShell/plugins/NearDrop`): always-visible bar pill with a live progress ring, check on completion, and a 3-tab popout (Receive, Devices, Settings) plus a port setting. The notifier row and test notification button were removed. The QML passed `qmllint` and follows the DMS plugin API, but it was not loaded in a live DMS/Dux session during this check; report any API mismatch if your DMS build differs.
- The service and CLI use only the Python 3 standard library; the PC app needs GTK3 and PyGObject (the installer installs them with `apt`, `dnf`, `pacman` or `zypper` when missing). No browser, Chromium or `notify-send` is needed. The optional shared clipboard uses `wl-clipboard` (with `dms cl copy` as write fallback).
- On Ubuntu 24.04, the installer copies the service, CLI and native app. The firewall step only handles `firewalld`; if `ufw` is active, open ports `8787/tcp` and `8787/udp` yourself (`sudo ufw allow 8787`).
- Ubuntu 24.04 was tested with the service, installer and native PC app (under Xvfb); it was not tested with the Android app over a real Wi-Fi network.

## Features

### Sending

- **Send tab** — pick one or several files; thumbnails stay centred (up to 3, with a `+N` tile beyond that). Liquid tabs switch between **Tap-to-share** (NFC) and **Local** (Wi-Fi or a paired PC).
- **Ready to send (Send → Local)** — after picking files, the tab shows **Ready to send**, a star-lit top bar, your chosen PC and a liquid **Send** button. Tapping **Send** plays the suction animation: the file tiles are pulled up into the top light with stars, then the transfer starts automatically to the PC.
- **Choose the destination** — tap **To <PC> · Change** to pick another paired PC, or use the Tap-to-share (NFC) / Local Android picker. Android phones appear while NearDrop is open on their Receive tab or while Background mode is on.
- **Share menu** — NearDrop accepts every file type, several files at once, shared text and the text selection menu.
- **Phone to phone over NFC** — open Receive on the receiving phone, share from the sending phone and hold both phones together. A tap burst and top-light flash play, then the photos fly into the light and land on the other phone. NFC only exchanges the address and one-time session key; files travel over Wi-Fi.
- **Live transfer** — percentage, speed, file counter, success screen and history.

### Receiving

- **Receive tab** — receives over NFC or Wi-Fi, with a slide-in card and preview for each new file.
- **File locations** — photos go to `Pictures/NearDrop`, videos to `Movies/NearDrop`, other files to `Download/NearDrop`.
- **Background mode** — keep receiving while the app is in the background. Nearby phones on the same Wi-Fi still see this phone. An ongoing notification shows NearDrop is ready, and a notification tells you when a file arrives.

### Interface

- **Liquid Glass** — blur, vibrancy and lens refraction, a tint menu (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) and a tint strength slider.
- **Top light and stars** — a soft light glows from the top edge. Stars fall into the light on Receive, stream out of it when you tap Share or Send, and follow your drag on swipe-to-send with soft haptic pulses.
- **Photo fan** — up to 6 photos in a tilting fan; a `+X` badge counts the rest, and cards are pulled into the light one by one while sending.
- **Themes and accents** — dark, light or system; accent colors Ocean, Violet, Emerald and Sunset; a Background slider in dark mode goes from pure AMOLED black to soft dark grey. The launcher icon follows the accent color.
- **Automatic setup** — no first-start setup screen: NearDrop detects the phone and applies the best profile on its own, keeping any existing refresh rate choice.
- **Lag warning** — NearDrop asks before you change Liquid glass, the Send animation sliders or high refresh, and before opening settings. Screen detection reads display modes and system peak refresh rate settings, so high refresh screens such as 144 Hz on a Xiaomi 13T are reported correctly.
- **Settings categories** — **Personalization** (liquid tabs **Animations** and **Appearance**), **Performance**, **Motion**, **Permissions** (with Devices) and **About**.
- **Performance section** — **Settings → Performance** shows the detected hardware, the applied profile, **Profiles** as liquid tabs (High performance, Balanced, Low-end) that apply a preset in one tap, the **Liquid glass** slider from Off to Strong, and a refresh rate picker with every rate the screen reports (for example 60, 90 and 120 Hz).
- **Preview animation** — in **Settings**, a **Send** button plays the suction animation on the sample photo and shows **Sent**.
- **Motion section** — **Settings → Motion** has the Haptics switch, a strength slider shown only when the phone's vibrator supports amplitude control, a test vibration and a **Vibrator capabilities** card read from the hardware (motor type, strength, precise haptics, primitives and effects).
- **Update size** — an available update shows its download size, for example `Update available: V0.9.2 (Download: 2.9 MB)`.
- **NearDrop Lite mode** — every feature (send, receive, PC pairing, NFC tap, background mode, share sheet, updates) on a flat Material interface with no glass and no animations. While Lite mode is on, the launcher name becomes NearDrop Lite and the icon shows the same white halo with a lightning badge.
- **Switching modes** — one tap and confirmation. The whole app switches between the full interface and Lite mode at once; no download, no install and no uninstall, and your phone name, paired PCs and settings stay as they are. The switch lives in **Settings → About**.
- **Pairing and settings** — pairing a PC uses a pulsing radar, glass PC cards, a fold-out manual address field and six code boxes.

### Updates and permissions

- **Built-in updates** — check GitHub releases, download the APK with a progress bar, then read What's new after the update. A glass toast slides in at the top when a newer release is out.
- **Update options** — in **Settings → About**, turn on **Receive Beta Version** (may be unstable or crash) and **Update Automatically** (downloads in the background and installs the next time you open NearDrop).
- **Accent color picker** — drag to preview, then tap **Apply** to change the app.
- **Permissions page** — live status of background mode, notifications, battery optimization, NFC, install updates, clipboard sync, Wi-Fi and vibration, with a shortcut to the right Android settings screen for each one you can change.

### PC side

- **Service and CLI** — UDP discovery, 6-digit pairing, HTTP uploads on port 8787, overlay launch at the start of each batch, and `neardropctl` for status, pair code, rename, unpair and opening the PC app. No notifications.
- **PC app** — native GTK3/Cairo app with dark-glass styling, a star field, an animated hero with live percentage/speed/file counter, recent files with image thumbnails, a preview animation button, clipboard editor and history, six-box pairing code, PC rename, paired phones with Unpair and folder shortcuts. Opened with `neardrop-ui`, `neardropctl ui`, `./install.sh ui` or the application menu; no browser.
- **Full-screen receive overlay** — launched automatically when files start arriving: dimmed screen, stars glowing across the full bottom edge, each file landing one by one as a card with a live pill. Closes by itself after the batch or with Escape / a click.
- **DMS / Dux plugin** — bar pill with live ring and `Received` check, plus a popout with Receive / Devices / Settings tabs, polling the local service with `XMLHttpRequest` (320 ms while receiving, 1500 ms idle). Port configurable in the plugin settings.
- **Shared clipboard** — PC app and plugin show the shared clipboard (`wl-clipboard`, with a fallback to `dms cl copy`; the last 20 clips stay in memory). The Android Clipboard tab is hidden for now.

## Install

### Android

**Requirements:** Android 9 (API 28) or newer.

1. Download the latest APK from [Releases](https://github.com/neroxx08/NearDrop/releases/latest): `NearDrop-android-0.9.2.apk`. One app includes both the full interface and **NearDrop Lite mode**.
2. Open it and allow installs from this source when Android asks.
3. To update later, use **Settings → About → Check for updates**, or install the new APK over the old one. Your data is kept.
4. To switch to Lite mode, use **Settings → About → Switch to NearDrop Lite** (or **Settings → About → Switch to NearDrop** in Lite). The app switches at once; your data stays. If you installed the separate NearDrop Lite 0.8.6 app, uninstall it: Lite mode is built in since 0.8.7.

- SimpleDrop 0.3.3-rev5 and older are a separate app: uninstall SimpleDrop after the move, then pair your PC again in NearDrop.
- Optional: enable **NearDrop clipboard sync** in Android's accessibility settings to sync the clipboard in the background while the screen is on.
- Optional: turn on **Background mode** in **Settings → Permissions**; allow notifications and set battery optimization to Unrestricted for the best reliability.

### Linux (PC)

**Requirements:** Linux with Python 3 and systemd user services, `curl` (installer checks), and GTK3 + PyGObject (`python3-gobject`) for the native PC app; the installer installs the GTK packages with `apt`, `dnf`, `pacman` or `zypper` if they are missing. Optional: `wl-clipboard` for the shared clipboard (`sudo dnf install wl-clipboard` on Fedora, `sudo apt install wl-clipboard` on Ubuntu). No browser or Chromium is needed. `firewalld` is optional: the installer opens ports `8787/tcp` and `8787/udp` when it is active; on other firewalls (for example `ufw`), open those ports yourself.

```bash
tar -xzf NearDrop-pc-0.9.2.tar.gz
cd NearDrop-pc-0.9.2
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

Open the PC app with `neardrop-ui`, `neardropctl ui`, `./install.sh ui` or the **NearDrop** entry in your application menu (native GTK3 window, no browser). After installing the plugin, open DMS Settings → Plugins → Scan for Plugins and enable **NearDrop**.

Upgrading from SimpleDrop: `./install.sh install` removes the old SimpleDrop service and binaries. Old config and received files are kept. Upgrading from NearDrop PC 0.7.0 or older removes the old web UI folder (`~/.local/share/neardrop/ui/`) and installs `neardrop-app` instead.

- **Received files** — in your Pictures folder under `NearDrop` (`neardropctl status` shows the exact path).
- **Config and paired phones** — `~/.config/neardrop/config.json` (mode 600).
- **Pair code** — the PC app (**Devices**), the DMS popout, `neardropctl code` or `neardropctl status`.
- **Service logs** — `journalctl --user -u neardropd -f`.

More PC details are in `pc/README.md`, inside the release archive.

## Pair and send

1. Put both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. On the PC, get the 6-digit code from the PC app (**Devices**), the DMS pill popout (**Devices**), or `neardropctl code` / `neardropctl status`.
3. On the phone: **Settings → Devices → Pair a PC**, pick your PC in the list (or open **Enter the PC address manually** and type its IP address), and enter the code.
4. On the phone: open **Send**, tap **Pick Files**, choose one or several files. With **Local** selected, the tab shows **Ready to send**; tap the liquid **Send** button. The files are sucked up into the top light with stars, then sent to your PC. You can change the PC with **To <PC> · Change**.
5. Files arrive on the PC: the full-screen overlay shows stars across the bottom and the files landing one by one, the main app and DMS pill animate the transfer live, and `neardropctl status` shows the recent files. No desktop notification is sent.

**Phone to phone over Wi-Fi (no NFC):** open **Receive** on the receiving phone. On the sending phone, open **Send**, pick the files and use **To <PC> · Change** to choose an Android phone (or use Tap-to-share/Local). The receiver shows up while its Receive tab is open, or all the time while **Background mode** is on.

If the PC does not show up on the phone, check that both devices are on the same Wi-Fi, then type the PC's IP address (shown by `neardropctl status`).

## How it works

- **Discovery** — UDP broadcast on port 8787. The phone sends `NEARDROP_DISCOVER_V1`; the PC answers with its name, id and port. An Android phone on the Receive tab (or in Background mode) answers with `kind: "android"` and a one-time session token. You can also type the PC's IP address.
- **Pairing** — `POST /v1/pair` with the 6-digit code. The PC returns a secret token for that phone and picks a new code.
- **Transfers** — HTTP uploads to port 8787, one file at a time (`POST /v1/transfer`), with optional batch headers. The PC saves each file in its receive folder, launches the receive overlay at the start of the batch and sends no notification.
- **Phone to phone** — while NearDrop is running, the phone serves a small HTTP server on a random port and answers NFC readers through host card emulation (custom AID `NEARDROP-ANDROID`). The sender reads the receiver's name, Wi-Fi address, port and one-time session token from the NFC payload, then uploads each file with that token.
- **Clipboard** — `GET /v1/clip` and `POST /v1/clip`, authenticated with the phone token. The PC uses `wl-clipboard`, with a fallback to `dms cl copy` to write. The last 20 clips stay in memory.
- **PC app and admin API** — the daemon no longer serves `/ui`; the PC app is the native GTK3 process `neardrop-app`, which talks over loopback to the admin API (`/v1/admin/status`, `/file`, `/clipboard`, `/open`, `/code`, `/unpair`, `/name`). The DMS plugin and `neardropctl` use the same API. The PC overlay is a separate `neardrop-app --overlay` process launched by the daemon for each new batch.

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
- [x] Native GTK3 PC app and full-screen receive overlay, shared 0.9.2 release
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
