# NearDrop

Share files and photos between your phone and your PC, like AirDrop — over your local Wi-Fi. No account, no cloud, no cable.

[![Latest release](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=release)](https://github.com/neroxx08/NearDrop/releases)
[![Android](https://img.shields.io/badge/Android-1.0.0-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-1.0.0-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

NearDrop 1.0.0 starts releases on a clean base: **one release for Android** (`android-v1.0.0`) and **one release for Linux (PC)** (`linux-v1.0.0`), both at version **1.0.0**. A Windows build is not available yet; when it exists it will use its own `pc-windows-v` release.

| Platform | Version | Release | Download | Requirements |
| --- | --- | --- | --- | --- |
| **Android** | **1.0.0** | [Android release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.0.0) | [`NearDrop-android-1.0.0.apk`](https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.0/NearDrop-android-1.0.0.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **1.0.0** | [Linux release](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.0.0) | [`NearDrop-linux-1.0.0.tar.gz`](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.0/NearDrop-linux-1.0.0.tar.gz) | Python 3, systemd user services, GTK3 + PyGObject |

Both versions speak the same protocol and work together. All releases and preview images are on the [Releases](https://github.com/neroxx08/NearDrop/releases) page.

## Overview

- **NearDrop for Android** — a Liquid Glass app with three tabs: **Send**, **Receive** and **Settings**. Pair devices, send over NFC or Wi-Fi, and follow transfers live.
- **NearDrop Lite mode** — a mode of the same Android app with the same features on a flat, lightweight interface with no liquid glass and no animations, made for low-end phones. Switch the whole app in one tap from **Settings → About**; nothing is installed or removed, and your devices and settings stay.
- **NearDrop for Linux (PC)** — a small background service, a command line tool, a **native GTK3 settings window** (PC name, pair code, paired phones, save folder), a **borderless full-screen receive overlay** that dims the desktop and animates at 60 fps, and a **DMS/Dux bar widget** that is the main control surface (live transfer, recent files, pairing code, paired phones). There is **no web UI, no browser window, no desktop notification and no clipboard** for now.

> NearDrop was called **SimpleDrop** before 0.4.0. The release list was cleaned at 1.0.0: only the Android and Linux 1.0.0 releases remain (older 0.x releases, tags and SimpleDrop archives were removed).

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.0/preview-android-ready.png" width="170" alt="Android Send tab, Ready to send"><br><sub><b>Android · Ready to send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.0/preview-android-sent.png" width="170" alt="Android Sent screen"><br><sub><b>Android · Sent</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.0/preview-linux-settings.png" width="260" alt="Linux PC settings window"><br><sub><b>Linux · Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.0/preview-linux-updates.png" width="260" alt="Linux PC settings updates card"><br><sub><b>Linux · In-app updates</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.0/preview-linux-overlay.png" width="260" alt="Linux receive overlay"><br><sub><b>Linux · Receive overlay</b></sub></td>
  </tr>
</table>

## Linux compatibility check

| Distro | Service + CLI | Installer | Status |
| --- | --- | --- | --- |
| **Fedora Workstation** | Works | Works | Main target |
| **Ubuntu 24.04** | Tested: discovery, pairing, transfer, receive, overlay launch | Tested: files copied, GTK dependencies checked | Service and installer work |
| **Debian, Arch, openSUSE, others** | Not tested | Not tested | Expected to work; not officially tested |

- **PC settings window (1.0.0)** — a native GTK3 window (`neardrop-app`, Python 3 + PyGObject) that only holds the configuration: PC name, pair code, paired phones, the **save folder** (chosen with a folder picker) and an **Updates** card (**Check for updates**, **Install update**, **Restart settings**). No clipboard, no tabs, no browser. Started by `neardrop-ui`, `neardropctl ui` or `./install.sh ui`.
- **Receive overlay (1.0.0)** — a separate process (`neardrop-overlay`), started by `neardropd` when a batch begins. It is not a normal window: on Wayland it uses the layer-shell protocol (gtk-layer-shell) to cover the screen on the overlay layer, with a transparent background so the desktop is merely dimmed; it never appears in the task bar. Without gtk-layer-shell it falls back to an undecorated fullscreen window. The animation runs on the GTK frame clock (60 fps measured under Xvfb), stars rise across the full bottom edge, and files land one by one. No text hint at the bottom: Escape or a click closes it. Checked under Xvfb; the layer-shell path was not run inside a real Wayland session during this check.
- **DMS / Dux widget (1.0.0)** — rewritten cleanly: the bar pill and popout are the main control surface (Receive: live ring, speed/size, recent files; Devices: pair code, rename, unpair; Settings: open the PC settings window and service info). The status poll writes each value only when it changes, so bindings and delegates are not rebuilt on every poll; rings use GPU-drawn Qt Quick Shapes instead of Canvas, and percent animates locally between polls. Actions update the widget immediately. QML checked with `qmllint`; not loaded in a live DMS/Dux session here.
- The service and CLI use only the Python 3 standard library; the PC windows need GTK3 and PyGObject (the installer installs them with `apt`, `dnf`, `pacman` or `zypper` when missing). `gtk-layer-shell` is optional and installed best-effort for the borderless overlay on Wayland. No browser, Chromium, `notify-send` or clipboard tool is needed.
- On Ubuntu 24.04, the installer copies the service, CLI and native app. The firewall step only handles `firewalld`; if `ufw` is active, open ports `8787/tcp` and `8787/udp` yourself (`sudo ufw allow 8787`).
- Ubuntu 24.04 was tested with the service, installer, PC settings window and overlay (under Xvfb); it was not tested with the Android app over a real Wi-Fi network.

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
- **Update size** — an available update shows its download size, for example `Update available: V1.0.1 (Download: 3.0 MB)`.
- **NearDrop Lite mode** — every feature (send, receive, PC pairing, NFC tap, background mode, share sheet, updates) on a flat Material interface with no glass and no animations. While Lite mode is on, the launcher name becomes NearDrop Lite and the icon shows the same white halo with a lightning badge.
- **Switching modes** — one tap and confirmation. The whole app switches between the full interface and Lite mode at once; no download, no install and no uninstall, and your phone name, paired PCs and settings stay as they are. The switch lives in **Settings → About**.
- **Pairing and settings** — pairing a PC uses a pulsing radar, glass PC cards, a fold-out manual address field and six code boxes.

### Updates and permissions

- **Built-in updates** — check GitHub releases, download the APK with a progress bar, then read What's new after the update. A glass toast slides in at the top when a newer release is out.
- **Update options** — in **Settings → About**, turn on **Receive Beta Version** (may be unstable or crash) and **Update Automatically** (downloads in the background and installs the next time you open NearDrop).
- **Accent color picker** — drag to preview, then tap **Apply** to change the app.
- **Permissions page** — live status of background mode, notifications, battery optimization, NFC, install updates, clipboard sync, Wi-Fi and vibration, with a shortcut to the right Android settings screen for each one you can change.

### PC side

- **Service and CLI** — UDP discovery, 6-digit pairing, HTTP uploads on port 8787, overlay launch at the start of each batch, and `neardropctl` for status, pair code, rename, unpair, save folder (`neardropctl folder [path]`) and opening the PC settings window. No notifications.
- **PC settings window** — native GTK3 window with dark-glass styling: pair code (**Copy code** / **New code**), PC rename, save location with **Change folder…** (folder picker) and **Open folder**, paired phones with **Unpair**, service info and version footer. Configuration only: no clipboard, no recent files, no receive tabs.
- **In-app updates (Linux)** — the **UPDATES** card in the PC settings window checks GitHub for the latest stable `linux-v` release, shows the new version and download size, then **Install update** downloads the `.tar.gz`, checks every archive path, runs its `install.sh update` (settings and received files kept) and offers **Restart settings**. **Check for updates** is the only online request on the PC side and runs only when you click it.
- **Borderless receive overlay** — launched automatically when files start arriving: the screen dims without opening a normal window, stars rise across the full bottom edge, each file lands one by one as a card with a live pill. 60 fps on the frame clock. Closes by itself after the batch, or with Escape / a click. No text hint at the bottom.
- **DMS / Dux widget** — bar pill with live ring, percent and `Received` check; popout with Receive / Devices / Settings tabs (animated ring, speed/size, recent files, pair code, rename, unpair, open settings, service info). Polls the local service with `XMLHttpRequest` (160 ms while receiving, 1200 ms idle) and updates only changed values. Port configurable in the plugin settings.
- **Clipboard** — removed for now from the PC app, the daemon and the widget. Android's Clipboard tab stays hidden.

## Install

### Android

**Requirements:** Android 9 (API 28) or newer.

1. Download the APK from the [Android 1.0.0 release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.0.0): `NearDrop-android-1.0.0.apk`. One app includes both the full interface and **NearDrop Lite mode**.
   - Coming from 0.9.3 or older: install the 1.0.0 APK once by hand. The old updater could not read the new `android-v` tag, so it does not detect 1.0.0 by itself. After 1.0.0, in-app updates work again.
2. Open it and allow installs from this source when Android asks.
3. To update later, use **Settings → About → Check for updates**, or install the new APK over the old one. Your data is kept.
4. To switch to Lite mode, use **Settings → About → Switch to NearDrop Lite** (or **Settings → About → Switch to NearDrop** in Lite). The app switches at once; your data stays. If you installed the separate NearDrop Lite 0.8.6 app, uninstall it: Lite mode is built in since 0.8.7.

- SimpleDrop 0.3.3-rev5 and older are a separate app: uninstall SimpleDrop after the move, then pair your PC again in NearDrop.
- Optional: turn on **Background mode** in **Settings → Permissions**; allow notifications and set battery optimization to Unrestricted for the best reliability.

### Linux (PC)

**Requirements:** Linux with Python 3 and systemd user services, `curl` (installer checks), and GTK3 + PyGObject (`python3-gobject`) for the native PC windows; the installer installs the GTK packages with `apt`, `dnf`, `pacman` or `zypper` if they are missing. Optional: `gtk-layer-shell` for the borderless dimmed overlay on Wayland (installed best-effort by the installer). No browser, Chromium or clipboard tool is needed. `firewalld` is optional: the installer opens ports `8787/tcp` and `8787/udp` when it is active; on other firewalls (for example `ufw`), open those ports yourself.

```bash
tar -xzf NearDrop-linux-1.0.0.tar.gz
cd NearDrop-linux-1.0.0
./install.sh
```

With no argument, `./install.sh` opens a menu: install or update, status, full check, restart, logs, open the PC settings window, reinstall the DMS plugin, open the firewall, uninstall. The same actions work as commands:

```bash
./install.sh install      # install or update everything (programs, PC settings, overlay, plugin, service)
./install.sh update       # update and restart the service
./install.sh ui           # open the NearDrop PC settings window
./install.sh plugin       # reinstall the DMS plugin only
./install.sh status       # versions: folder, installed files, running service, PC settings, overlay, plugin
./install.sh doctor       # full check: versions, service, PC settings, overlay, plugin, firewall
./install.sh uninstall    # remove NearDrop (keeps settings and files)
```

Open the settings window with `neardrop-ui`, `neardropctl ui`, `./install.sh ui` or the **NearDrop** entry in your application menu. After installing the plugin, open DMS Settings → Plugins → Scan for Plugins and enable **NearDrop**.

To update later, open the PC settings window and use **UPDATES → Check for updates → Install update**, then **Restart settings**; or download a new `linux-v` archive and run `./install.sh update` (settings and received files are kept). Coming from 0.9.3 or older: install 1.0.0 once by hand from the archive; from 1.0.0 on, the in-app updater handles later Linux releases. Upgrading from SimpleDrop or old 0.9.x versions removes the old binaries and web UI folder, installs `neardrop-overlay` and updates the DMS widget.

- **Received files** — in the save folder (`~/Pictures/NearDrop` by default; change it in the PC settings window or with `neardropctl folder <path>`; `neardropctl status` shows the exact path).
- **Config and paired phones** — `~/.config/neardrop/config.json` (mode 600).
- **Pair code** — the PC settings window, the DMS popout, `neardropctl code` or `neardropctl status`.
- **Service logs** — `journalctl --user -u neardropd -f`.

More PC details are in `pc/README.md`, inside the release archive.

## Pair and send

1. Put both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. On the PC, get the 6-digit code from the PC settings window, the DMS popout (**Devices**), or `neardropctl code` / `neardropctl status`.
3. On the phone: **Settings → Devices → Pair a PC**, pick your PC in the list (or open **Enter the PC address manually** and type its IP address), and enter the code.
4. On the phone: open **Send**, tap **Pick Files**, choose one or several files. With **Local** selected, the tab shows **Ready to send**; tap the liquid **Send** button. The files are sucked up into the top light with stars, then sent to your PC. You can change the PC with **To <PC> · Change**.
5. Files arrive on the PC: the receive overlay dims the screen and shows stars across the bottom with the files landing one by one, the DMS pill animates the transfer live, and `neardropctl status` shows the recent files. No desktop notification is sent.

**Phone to phone over Wi-Fi (no NFC):** open **Receive** on the receiving phone. On the sending phone, open **Send**, pick the files and use **To <PC> · Change** to choose an Android phone (or use Tap-to-share/Local). The receiver shows up while its Receive tab is open, or all the time while **Background mode** is on.

If the PC does not show up on the phone, check that both devices are on the same Wi-Fi, then type the PC's IP address (shown by `neardropctl status`).

## How it works

- **Discovery** — UDP broadcast on port 8787. The phone sends `NEARDROP_DISCOVER_V1`; the PC answers with its name, id and port. An Android phone on the Receive tab (or in Background mode) answers with `kind: "android"` and a one-time session token. You can also type the PC's IP address.
- **Pairing** — `POST /v1/pair` with the 6-digit code. The PC returns a secret token for that phone and picks a new code.
- **Transfers** — HTTP uploads to port 8787, one file at a time (`POST /v1/transfer`), with optional batch headers. The PC saves each file in its receive folder, launches `neardrop-overlay` at the start of the batch and sends no notification.
- **Phone to phone** — while NearDrop is running, the phone serves a small HTTP server on a random port and answers NFC readers through host card emulation (custom AID `NEARDROP-ANDROID`). The sender reads the receiver's name, Wi-Fi address, port and one-time session token from the NFC payload, then uploads each file with that token.
- **PC windows and admin API** — the daemon does not serve `/ui`; the settings window is the native GTK3 process `neardrop-app`, the receive animation is `neardrop-overlay`, and both talk over loopback to the admin API (`/v1/admin/status`, `/file`, `/open`, `/code`, `/unpair`, `/name`, `/receive_dir`). The DMS widget and `neardropctl` use the same API. Clipboard endpoints were removed in 0.9.3.

## Privacy

- Everything stays on your local network. NearDrop has no account, no telemetry and no cloud.
- Only paired phones with a valid token can send files to the PC. Phone to phone, only a phone that read the receiver's one-time session key over NFC, or got it in the discovery reply while the receiver's Receive tab or Background mode is active, can upload.
- The PC keeps no clipboard content in memory since 0.9.3 (clipboard removed for now).
- The only online requests are update checks: from the Android app to GitHub, and from the PC settings window to GitHub only when you click **Check for updates**.
- NearDrop asks for no Bluetooth or location permission: discovery runs only on your local Wi-Fi network. Other NearDrop phones on the same Wi-Fi see this phone only while you stay on the Receive tab or while Background mode is on.

## Versioning

Versions use the form `X.Y.Z`. Android's `versionCode` goes up by one at every release. Releases are split by platform with their own tags: `android-vX.Y.Z` (example `android-v1.0.0`) and `linux-vX.Y.Z` (example `linux-v1.0.0`). A future Windows build will use `pc-windows-vX.Y.Z`. The Android updater reads `android-v` tags and ignores the Linux releases; the Linux updater reads `linux-v` tags. After each Android update, the app shows **What's new** with the real changes; the same notes are on the release page.

## Roadmap

- [x] Android app and Linux companion (Fedora)
- [x] DMS / Dux bar plugin and full PC app (0.7.0)
- [x] Native GTK3 PC app and full-screen receive overlay (0.9.2)
- [x] PC settings-only app, borderless 60 fps overlay, rewritten DMS widget, separate PC and Android releases (0.9.3)
- [x] 1.0.0: clean releases (`android-v`, `linux-v`), Linux in-app updates, fixed Android update tag parsing
- [ ] Windows companion (not started)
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
