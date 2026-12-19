# NearDrop

Share files and photos between your phone and your PC, like AirDrop — over your local Wi-Fi. No account, no cloud, no cable.

[![Android](https://img.shields.io/badge/Android-1.0.4-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-1.0.3-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

NearDrop is available as an **Android 1.0.4** release (`android-v1.0.4`) and a **Linux (PC) 1.0.3** release (`linux-v1.0.3`). A Windows build is not available yet; when it exists it will use its own `pc-windows-v` release.

**New in Android 1.0.4 — draggable tabs:** the Tap-to-share / Local tabs and the bottom bar are now a draggable Material 3 Expressive pill selector. The pill follows your finger, stretches slightly while held, then springs and snaps to the nearest tab, with haptic ticks at drag start and each tab crossed. Tapping a tab still selects it. It is used on Send, in the share screen, and in the main and Lite bottom bars.

**Android 1.0.3 — HUGE STYLE UPDATE:** NearDrop is now a full **Material 3 Expressive** app built with the official Jetpack Compose Material 3 components: `MaterialExpressiveTheme`, `MotionScheme.expressive()`, expressive typography and shapes, `ShortNavigationBar`, `ButtonGroup` + `ToggleButton`, `SplitButtonLayout`, `MaterialShapes`, `LinearWavyProgressIndicator`, `LoadingIndicator`, `ModalBottomSheet`, `ListItem` and Material color roles. All blur, lens and refraction effects are completely removed from the app, its settings and its dependencies (no backdrop or shapes libraries), and the old third-party credit is gone. All 1.0.2 features are kept: unpaired Allow / Deny (also in background), live Receive card, HyperIsland best-effort payload.

**Linux 1.0.3:** the full-screen PC overlay is removed, the DMS capsule is fixed (no more overlap with the clock) and shows **Receiving… %, speed** and **`?`** for transfer requests; unpaired devices can transfer after **Allow / Deny**; the receive animation plays in the widget with a dark Android-like UI. See the [linux-v1.0.3 release notes](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.0.3) and [android-v1.0.4 release notes](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.0.4).

| Platform | Version | Release | Download | Requirements |
| --- | --- | --- | --- | --- |
| **Android** | **1.0.4** | [Android release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.0.4) | [`NearDrop-android-1.0.4.apk`](https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.4/NearDrop-android-1.0.4.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **1.0.3** | [Linux release](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.0.3) | [`NearDrop-linux-1.0.3.tar.gz`](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.3/NearDrop-linux-1.0.3.tar.gz) | Python 3, systemd user services, DMS / Dux Shell |

Both versions speak the same protocol and work together. All releases and preview images are on the [Releases](https://github.com/neroxx08/NearDrop/releases) page.

## Overview

- **NearDrop for Android** — a full **Material 3 Expressive** app with three tabs: **Send**, **Receive** and **Settings**. Pair devices, send over NFC or Wi-Fi, and follow transfers live.
- **NearDrop Lite mode** — a mode of the same Android app with the same features on a lighter Material 3 Expressive interface with fewer animations, made for low-end phones. Switch the whole app in one tap from **Settings → About**; nothing is installed or removed, and your devices and settings stay.
- **NearDrop for Linux (PC)** — a small background service, a command line fallback (`neardropctl`), and a **DMS/Dux bar widget** that is the whole control surface and the receive display: capsule with live ring, **Receiving… %**, speed and **`?`** for pending transfer requests; popout with **Receive** (dark rounded cards, receive star animation, Allow / Deny request banner), **Send** (nearby Android phones, file picker or drag & drop, starry send animation, waiting `?` for unpaired phones), **Devices** and **Settings** (PC name, pair code, save folder, paired phones, in-app updates and appearance). There is **no full-screen overlay, no separate PC app, no web UI, no browser window, no desktop notification and no clipboard** for now.

> NearDrop was called **SimpleDrop** before 0.4.0. The release list was cleaned: only the Android and Linux releases remain (older 0.x releases, tags and SimpleDrop archives were removed).

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.4/preview-android-send.png" width="200" alt="Android Send tab with draggable pill tabs"><br><sub><b>Android · Send (draggable tabs)</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.4/preview-android-receive.png" width="200" alt="Android Receive tab with draggable bottom bar"><br><sub><b>Android · Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.4/preview-android-whatsnew.png" width="200" alt="Android What's new 1.0.4 draggable tabs"><br><sub><b>Android · What's new 1.0.4</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.3/preview-linux-request.png" width="200" alt="Linux widget transfer request"><br><sub><b>Linux · Allow / Deny request</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/linux-v1.0.3/preview-linux-receiving.png" width="200" alt="Linux widget receiving animation"><br><sub><b>Linux · Receiving…</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/download/android-v1.0.4/preview-android-settings.png" width="200" alt="Android Settings with draggable bottom bar"><br><sub><b>Android · Settings</b></sub></td>
  </tr>
</table>

## Linux compatibility check

| Distro | Service + CLI | Installer | Status |
| --- | --- | --- | --- |
| **Fedora Workstation** | Works | Works | Main target |
| **Ubuntu 24.04** | Tested: discovery, pairing, transfer, receive, Allow / Deny | Tested: files copied, service unit installed | Service and installer work |
| **Debian, Arch, openSUSE, others** | Not tested | Not tested | Expected to work; not officially tested |

- **DMS / Dux widget (1.0.3)** — QML/Qt Quick popout with a dark Android-like look: **Receive** (Allow / Deny request banner for unpaired phones, rings/stars receive animation, speed/size, recent files), **Send** (nearby Android phones tagged Paired / Not paired, file picker or drag & drop, starry send animation, `?` while waiting for approval), **Devices** (pair code, rename, unpair) and **Settings** (rename, pair code, save folder, paired phones, in-app updates with a red dot, appearance: theme, accent, animation speed, star density). The bar capsule reserves its own implicit size (no overlap with the clock/date) and shows **Receiving… % + speed**, **`?`** for pending requests, or the green Received check. The status poll writes each value only when it changes. Tested offscreen in Qt Quick with DMS API stubs and the real daemon (four tabs, capsule states, Allow/Deny, receive animation, drag & drop, appearance, update check, pairing/unpair); not loaded in a live DMS/Dux session on this machine.
- **Allow / Deny for unpaired devices** — paired PCs/phones exchange files with no prompt. Unpaired devices ask through `/v1/request`: the PC shows a request card and `?` capsule in the widget; Android shows a request card/notification with **Allow** / **Deny** (including in background) and asks on the phone when sending to an unpaired PC.
- The service and CLI use only the Python 3 standard library. No GTK3, PyGObject, gtk-layer-shell, browser, Chromium or clipboard tool is needed.
- On Ubuntu 24.04, the installer copies the service, CLI and DMS plugin. The firewall step only handles `firewalld`; if `ufw` is active, open ports `8787/tcp` and `8787/udp` yourself (`sudo ufw allow 8787`).

## Features

### Sending

- **Send tab** — pick one or several files; thumbnails stay centred (up to 3, with a `+N` tile beyond that). A draggable Material 3 Expressive pill selector switches between **Tap-to-share** (NFC) and **Local** (Wi-Fi or a paired PC): drag the pill or tap a tab.
- **Ready to send (Send → Local)** — after picking files, the tab shows **Ready to send**, a star-lit top bar, your chosen PC and an expressive Material 3 **Send** button. Tapping **Send** plays the suction animation: the file tiles are pulled up into the top light with stars, then the transfer starts automatically to the PC.
- **Choose the destination** — tap **To <PC> · Change** to pick another paired PC, or use the Tap-to-share (NFC) / Local Android picker. Android phones appear while NearDrop is open on their Receive tab or while Background mode is on.
- **Share menu** — NearDrop accepts every file type, several files at once, shared text and the text selection menu.
- **Phone to phone over NFC** — open Receive on the receiving phone, share from the sending phone and hold both phones together. A tap burst and top-light flash play, then the photos fly into the light and land on the other phone. NFC only exchanges the address and one-time session key; files travel over Wi-Fi.
- **Live transfer** — percentage, speed, file counter, success screen and history.

### Receiving

- **Receive tab** — receives over NFC or Wi-Fi, with a slide-in card and preview for each new file.
- **File locations** — photos go to `Pictures/NearDrop`, videos to `Movies/NearDrop`, other files to `Download/NearDrop`.
- **Background mode** — keep receiving while the app is in the background. Nearby phones on the same Wi-Fi still see this phone. An ongoing notification shows NearDrop is ready (with “Receiving… %”, file, size and live speed while a transfer runs), and a notification tells you when a file arrives. **Transfer requests from unpaired PCs** appear as a high-priority notification with **Allow** and **Deny** actions in the background, or as a card on the Receive tab when the app is open; paired PCs still send without asking.
- **HyperIsland (best effort)** — the ongoing/request notifications also carry a Xiaomi HyperOS focus-island payload (`miui.focus.param`, `param_v2`); on devices that ignore it, the normal Android notification is shown.

### Interface

- **Material 3 Expressive** — the whole app uses the official Material 3 Expressive design system: `MaterialExpressiveTheme` with `MotionScheme.expressive()`, expressive typography and the extended shape scale, a draggable Material 3 Expressive pill tab bar (drag or tap), shape-morphing `ToggleButton` / `ButtonGroup`, `SplitButtonLayout`, `MaterialShapes`, wavy progress indicators, `LoadingIndicator`, `Card` / `ListItem` / `ModalBottomSheet` and tonal Material color roles built from your accent color. No blur, lens or refraction effects.
- **Top light and stars** — a soft light glows from the top edge. Stars fall into the light on Receive, stream out of it when you tap Share or Send, and follow your drag on swipe-to-send with soft haptic pulses.
- **Photo fan** — up to 6 photos in a tilting fan; a `+X` badge counts the rest, and cards are pulled into the light one by one while sending.
- **Themes and accents** — a Material 3 dark theme with tonal color roles; pick any accent color in the spectrum picker and tap **Apply**. A Background slider in dark mode goes from AMOLED black to soft charcoal. The launcher icon follows the accent color.
- **Automatic setup** — no first-start setup screen: NearDrop detects the phone and applies the best profile on its own, keeping any existing refresh rate choice.
- **Lag warning** — NearDrop asks before you change the Send animation sliders or high refresh, and before opening settings. Screen detection reads display modes and system peak refresh rate settings, so high refresh screens such as 144 Hz on a Xiaomi 13T are reported correctly.
- **Settings categories** — **Personalization** (expressive tabs **Animations** and **Appearance**), **Performance**, **Motion**, **Permissions** (with Devices) and **About**.
- **Performance section** — **Settings → Performance** shows the detected hardware, the applied profile, **Profiles** as expressive toggle buttons (High performance, Balanced, Low-end) that apply a preset in one tap, and a refresh rate picker with every rate the screen reports (for example 60, 90 and 120 Hz).
- **Preview animation** — in **Settings**, a **Send** button plays the suction animation on the sample photo and shows **Sent**.
- **Motion section** — **Settings → Motion** has the Haptics switch, a strength slider shown only when the phone's vibrator supports amplitude control, a test vibration and a **Vibrator capabilities** card read from the hardware (motor type, strength, precise haptics, primitives and effects).
- **Update size** — an available update shows its download size, for example `Update available: V1.0.4 (Download: 3.0 MB)`.
- **NearDrop Lite mode** — every feature (send, receive, PC pairing, NFC tap, background mode, share sheet, updates) on a lighter Material 3 Expressive interface with fewer animations. While Lite mode is on, the launcher name becomes NearDrop Lite and the icon shows the same white halo with a lightning badge.
- **Switching modes** — one tap and confirmation. The whole app switches between the full interface and Lite mode at once; no download, no install and no uninstall, and your phone name, paired PCs and settings stay as they are. The switch lives in **Settings → About**.
- **Pairing and settings** — pairing a PC uses a pulsing radar, Material 3 cards, a fold-out manual address field and six code boxes.

### Updates and permissions

- **Built-in updates** — check GitHub releases, download the APK with a wavy progress bar, then read What's new after the update (version 1.0.4 shows the **draggable tabs** page).
- **Update options** — in **Settings → About**, turn on **Receive Beta Version** (may be unstable or crash) and **Update Automatically** (downloads in the background and installs the next time you open NearDrop).
- **Accent color picker** — drag to preview, then tap **Apply** to change the app.
- **Permissions page** — live status of background mode, notifications, battery optimization, NFC, install updates, clipboard sync, Wi-Fi and vibration, with a shortcut to the right Android settings screen for each one you can change.

### PC side

- **Service and CLI** — UDP discovery, 6-digit pairing, unpaired transfer requests (Allow / Deny), HTTP uploads on port 8787, PC → phone sending to nearby Android phones, and `neardropctl` as the fallback CLI (status, pair code, rename, unpair, save folder, `check-update`). No notifications and no full-screen overlay.
- **DMS / Dux widget** — bar capsule showing idle, **Receiving… % + speed**, **`?`** for pending requests, `Received` check and a red dot when an update is available; popout with four tabs:
  - **Receive**: Allow / Deny request banner, animated ring with stars, speed/size, recent files, **Show in folder**, **Send files**.
  - **Send**: nearby Android phones list with **Scan** and Paired / Not paired tags, selected target, **Add files** or drag & drop on the starry card, remove/clear files, starry upload animation with live progress, `?` while waiting for phone approval, and a **Files sent** state.
  - **Devices**: pair code in six boxes, **Copy code** / **New code**, PC info, inline rename, paired phones with **Unpair**.
  - **Settings**: **Updates** (**Check now**, red dot, **Install update**), **This PC** (rename, pair code, save folder with **Change** picker and **Open**, address, port), **Appearance** (theme Dark/Light/System, accent Ocean/Violet/Emerald/Sunset, speed Slow/Normal/Fast, stars Few/Normal/Many), **Paired phones** with **Unpair**.
  Polls the local service with `XMLHttpRequest` (160 ms while receiving/sending/waiting, 900 ms on Devices, 1200 ms idle) and updates only changed values.
- **In-app updates (Linux)** — handled by the daemon: automatic check when the service starts (cache 24 h), **Check now** in the widget, red dot on the Settings tab and capsule, **Install update** downloads the latest stable `linux-v` `.tar.gz`, checks every archive path, runs `install.sh update` (settings and received files kept) and restarts the service.
- **Clipboard** — removed for now from the PC daemon and the widget. Android's Clipboard tab stays hidden.

## Install

### Android

**Requirements:** Android 9 (API 28) or newer.

1. Download the APK from the [Android 1.0.4 release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.0.4): `NearDrop-android-1.0.4.apk`. One app includes both the full interface and **NearDrop Lite mode**.
   - Coming from Android 1.0.3: use **Settings → About → Check for updates**, or install the APK over the old one. Your data stays.
2. Open it and allow installs from this source when Android asks.
3. To update later, use **Settings → About → Check for updates**, or install the new APK over the old one. Your data is kept.
4. To switch to Lite mode, use **Settings → About → Switch to NearDrop Lite** (or **Settings → About → Switch to NearDrop** in Lite). The app switches at once; your data stays. If you installed the separate NearDrop Lite 0.8.6 app, uninstall it: Lite mode is built in since 0.8.7.

- SimpleDrop 0.3.3-rev5 and older are a separate app: uninstall SimpleDrop after the move, then pair your PC again in NearDrop.
- Optional: turn on **Background mode** in **Settings → Permissions**; allow notifications and set battery optimization to Unrestricted for the best reliability.

### Linux (PC)

**Requirements:** Linux with Python 3 and systemd user services, `curl` (installer checks), and DMS / Dux Shell with the NearDrop plugin for the widget. No GTK3, PyGObject, layer-shell, browser, Chromium or clipboard tool is needed. `firewalld` is optional: the installer opens ports `8787/tcp` and `8787/udp` when it is active; on other firewalls (for example `ufw`), open those ports yourself.

```bash
tar -xzf NearDrop-linux-1.0.3.tar.gz
cd NearDrop-linux-1.0.3
./install.sh
```

With no argument, `./install.sh` opens a menu: install or update, status, full check, restart, logs, reinstall the DMS plugin, open the firewall, uninstall. The same actions work as commands:

```bash
./install.sh install      # install or update everything (programs, plugin, service)
./install.sh update       # update and restart the service
./install.sh plugin       # reinstall the DMS plugin only
./install.sh status       # versions: folder, installed files, running service, plugin
./install.sh doctor       # full check: versions, service, plugin, firewall
./install.sh uninstall    # remove NearDrop (keeps settings and files)
```

Everything is configured from the **NearDrop DMS/Dux bar widget**: click the pill and use Receive, Send, Devices and Settings (PC name, pair code, save folder, paired phones, updates and appearance). After installing the plugin, open DMS Settings → Plugins → Scan for Plugins and enable **NearDrop**. There is no separate settings window; `neardropctl` stays as the CLI fallback.

To update later, open the widget → **Settings → Check now → Install update** (settings and received files are kept; the service resets). You can also download a new `linux-v` archive and run `./install.sh update`. Upgrading removes any old `neardrop-overlay`, `neardrop-app` and `neardrop-ui` binaries and the old menu entry/icon, keeps your config and files, and updates the DMS widget.

- **Received files** — in the save folder (`~/Pictures/NearDrop` by default; change it in the widget **Settings → Save folder → Change** or with `neardropctl folder <path>`; `neardropctl status` shows the exact path).
- **Config and paired phones** — `~/.config/neardrop/config.json` (mode 600; also holds the appearance settings).
- **Pair code** — the widget **Devices** / **Settings**, `neardropctl code` or `neardropctl status`.
- **Service logs** — `journalctl --user -u neardropd -f`.

More PC details are in `pc/README.md`, inside the release archive.

## Pair and send

1. Put both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. On the PC, get the 6-digit code from the DMS popout (**Devices** or **Settings**), or `neardropctl code` / `neardropctl status`.
3. On the phone: **Settings → Devices → Pair a PC**, pick your PC in the list (or open **Enter the PC address manually** and type its IP address), and enter the code.
4. On the phone: open **Send**, tap **Pick Files**, choose one or several files. With **Local** selected, pick your PC in the device list: the PC widget shows **Ready to receive…**. The tab shows **Ready to send**; tap the expressive Material 3 **Send** button. Paired PCs receive directly; an unpaired PC shows an **Allow / Deny** request in the widget and the capsule shows **`?`** until you answer. You can change the PC with **To <PC> · Change**.
5. Files arrive on the PC: the widget Receive tab shows the stars/ring animation with **Receiving… %** and speed, the capsule shows **Receiving… % + speed**, and `neardropctl status` lists recent files. No desktop overlay or notification opens.
6. **PC → phone:** in the DMS widget open **Send**, select your Android phone (tap **Scan** if needed), add files, then tap **Send**. A paired phone receives directly; an unpaired phone shows **`?` / Waiting for the phone…** until you tap **Allow** on Android (in the Receive tab or the background notification). The phone receives the files like any other NearDrop transfer.

**Phone to phone over Wi-Fi (no NFC):** open **Receive** on the receiving phone. On the sending phone, open **Send**, pick the files and use **To <PC> · Change** to choose an Android phone (or use Tap-to-share/Local). The receiver shows up while its Receive tab is open, or all the time while **Background mode** is on.

If the PC does not show up on the phone, check that both devices are on the same Wi-Fi, then type the PC's IP address (shown by `neardropctl status`).

## How it works

- **Discovery** — UDP broadcast on port 8787. The phone sends `NEARDROP_DISCOVER_V1`; the PC answers with its name, id and port. An Android phone on the Receive tab (or in Background mode) answers with `kind: "android"` and a one-time session token. You can also type the PC's IP address.
- **Pairing** — `POST /v1/pair` with the 6-digit code. The PC returns a secret token for that phone and picks a new code.
- **Unpaired requests (Allow / Deny)** — an unpaired device calls `POST /v1/request` and gets `{ok, id, status}`. Paired devices get `allowed` immediately and never see a prompt. Otherwise the receiver shows Allow / Deny (widget banner/`?` capsule on PC; request card or notification actions on Android), and `GET /v1/request?id=…` reports the decision for up to 60 s. After approval the upload uses `X-NearDrop-Request: <id>` (PC → phone also sends `X-NearDrop-Kind: pc`). Requests expire after 60 s; approval allows uploads for 180 s.
- **Transfers** — HTTP uploads to port 8787, one file at a time (`POST /v1/transfer`), with optional batch headers. Paired devices authenticate with `X-NearDrop-Token`; unpaired devices use an approved `X-NearDrop-Request`. The PC saves each file in its receive folder and keeps the receive animation in the DMS widget. PC → phone uploads use the same endpoint on the phone's receiver with the discovery session token and request id when needed.
- **Ready to receive signal** — while a paired Android phone has this PC selected in **Send → Local**, it sends `POST /v1/prepare {"active": true}` every 2 s; the PC widget shows **Ready to receive…** and drops it after 6 s without a heartbeat or immediately on `active: false`.
- **Phone to phone** — while NearDrop is running, the phone serves a small HTTP server on a random port and answers NFC readers through host card emulation (custom AID `NEARDROP-ANDROID`). The sender reads the receiver's name, Wi-Fi address, port and one-time session token from the NFC payload, then uploads each file with that token.
- **PC widget and admin API** — the daemon does not serve `/ui` and there is no separate PC app; the whole interface and receive animation live in the DMS widget. The widget and `neardropctl` use the loopback admin API (`/v1/admin/status`, `/request`, `/file`, `/open`, `/code`, `/unpair`, `/name`, `/receive_dir`, `/appearance`, `/pick_files`, `/pick_folder`, `/nearby`, `/send`, `/update/check`, `/update/install`). Clipboard endpoints were removed in 0.9.3.

## Privacy

- Everything stays on your local network. NearDrop has no account, no telemetry and no cloud.
- Paired phones need a valid token; unpaired phones can only upload after a person presses **Allow** for that request within 180 s. Phone to phone, only a phone that read the receiver's one-time session key over NFC, or got it in the discovery reply while the receiver's Receive tab or Background mode is active, can upload.
- The PC keeps no clipboard content in memory since 0.9.3 (clipboard removed for now).
- The only online requests are update checks: from the Android app to GitHub, and from the PC daemon to GitHub (automatic when the service starts, cached for 24 h, and when you press **Check now** in the widget).
- NearDrop asks for no Bluetooth or location permission: discovery runs only on your local Wi-Fi network. Other NearDrop phones on the same Wi-Fi see this phone only while you stay on the Receive tab or while Background mode is on.

## Versioning

Versions use the form `X.Y.Z`. Android's `versionCode` goes up by one at every release. Releases are split by platform with their own tags: `android-vX.Y.Z` (example `android-v1.0.4`) and `linux-vX.Y.Z` (example `linux-v1.0.3`). A future Windows build will use `pc-windows-vX.Y.Z`. The Android updater reads `android-v` tags and ignores the Linux releases; the Linux updater reads `linux-v` tags. After each Android update, the app shows **What's new** with the real changes; the same notes are on the release page.

## Roadmap

- [x] Android app and Linux companion (Fedora)
- [x] DMS / Dux bar plugin and full PC app (0.7.0)
- [x] Native GTK3 PC app and full-screen receive overlay (0.9.2)
- [x] PC settings-only app, borderless 60 fps overlay, rewritten DMS widget, separate PC and Android releases (0.9.3)
- [x] 1.0.0: clean releases (`android-v`, `linux-v`), Linux in-app updates, fixed Android update tag parsing
- [x] 1.0.1: everything in the DMS widget (no separate PC app), Ready to receive… state, PC → phone sending, appearance in the widget, in-app updates in the widget
- [x] Linux 1.0.3 / Android 1.0.2: overlay removed, fixed capsule with Receiving…/speed/`?`, unpaired Allow / Deny on both sides (also Android background), widget receive animation, Android-like UI, best-effort HyperIsland payload
- [x] Android 1.0.3: HUGE STYLE UPDATE — full Material 3 Expressive app with official components, all blur/lens effects and their libraries removed
- [x] Android 1.0.4: draggable Material 3 Expressive pill tab selector for Tap-to-share / Local, the share screen and the main and Lite bottom bars, with snap, haptics and click
- [ ] Windows companion (not started)
- [x] Rename to NearDrop (0.4.0)
- [x] Linux service checked on Ubuntu 24.04
- [ ] Linux for all distros: portable PC side and official packages
- [ ] Android: deeper optimization and polish
- [ ] Windows
- [ ] Next platforms (iOS and others): to be decided

## Credits

- Material 3 Expressive components from Jetpack Compose Material 3 (`androidx.compose.material3`, Apache 2.0).

---

Made by [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
