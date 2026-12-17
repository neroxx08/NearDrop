# NearDrop

**English** · [Français](README.fr.md)

[![Latest release](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=release)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Platforms](https://img.shields.io/badge/platform-Android%20%7C%20Linux%20%C2%B7%20Fedora%20%C2%B7%20DMS-4f8cff?style=flat-square)](#download)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3ddc84?style=flat-square&logo=android&logoColor=white)](#android)

NearDrop shares files, photos and clipboard text between your phone and your PC in the style of AirDrop. It works over your local Wi-Fi: no account, no cloud, no cable.

NearDrop was called SimpleDrop before 0.4.0. The old SimpleDrop releases stay on the [Releases](https://github.com/neroxx08/NearDrop/releases) page with an `Archive` title prefix.

The project has two parts:

- **NearDrop for Android** — a Liquid Glass app with three tabs: Send, Receive and Settings. Send to a paired PC, tap another Android phone with NFC, and see nearby AirDrop devices on the Send tab (read-only for now). Devices and pairing live in Settings; Clipboard is hidden for now.
- **NearDrop for PC** — a small service and a desktop widget. For now it runs on Fedora with Niri and DMS. Support for all Linux distros is the next step.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-share.png" width="180" alt="Send screen"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-receive.png" width="180" alt="Receive screen"><br><sub><b>Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-settings.png" width="180" alt="Settings screen"><br><sub><b>Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-animation.png" width="180" alt="NFC send animation"><br><sub><b>NFC tap</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-airdrop.png" width="180" alt="Nearby AirDrop section"><br><sub><b>Nearby AirDrop</b></sub></td>
  </tr>
</table>

## Features

- **Nearby AirDrop (read-only)**: the Send tab scans Bluetooth Low Energy advertisements and lists the Apple devices around, with their AirDrop state (`AirDrop on` or `AirDrop off`), roughly how close they are and what they are doing. On iPhone, set AirDrop to Everyone for 10 minutes to show as `AirDrop on`. NearDrop can see AirDrop devices but cannot send files to AirDrop yet.
- **Send files** from the app or from any share menu: all file types, several files at once, and text shares.
- **Phone to phone with an NFC tap**: keep NearDrop open on the Receive tab of the receiving phone, open Share on the sending phone and hold the two phones together. A glowing tap burst and a top-light flash play, then the photos are pulled into the light by themselves and land on the other phone. Both phones must be on the same Wi-Fi; NFC only shares the address and session key. The receiver saves photos in `Pictures/NearDrop`, videos in `Movies/NearDrop` and other files in `Download/NearDrop`, and shows each new arrival with a slide-in card and preview.
- **Photo fan**: several photos appear as a fanned stack of up to 6 cards that turns gently. With more than 6, a `+X` badge shows how many are hidden. During a send, the cards are pulled into the light one by one, turning as they go.
- **Top light and stars**: a soft light glows from the top edge over the top quarter of the screen, and small stars across the whole width get pulled up into it, on the Receive tab and on the swipe-to-send screen. When you swipe up to send, the photo is pulled up into the light the same way (with soft haptic pulses while you drag). Speed, star count and suction force can be tuned in Settings → Send animation, with a Preview button that opens a sample photo.
- **Settings grid**: square tiles for Appearance, Send animation, Devices, Experience, Updates and About; the tiles animate in one after another and each option sheet slides in. Tap a tile to open its options.
- **Live progress**: percentage, speed, file counter, success screen and send history.
- **Shared clipboard**: the PC side is ready; the Android Clipboard tab is hidden for now and will come back later.
- **Pair once** with a 6-digit code. The PC keeps a secret token for each paired phone.
- **Liquid Glass UI**: blur, vibrancy and lens refraction, plus a tint menu (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) and a tint strength slider.
- **Themes**: dark, light or system, picked with a liquid glass tab selector; accent colors Ocean, Violet, Emerald and Sunset; in dark mode, a Background slider goes from pure AMOLED black to soft dark grey.
- **Launcher icon follows the accent color**: Ocean, Violet, Emerald or Sunset.
- **Extra settings**: Liquid glass on/off, 120 Hz and haptics.
- **Setup screen** on first launch: device name, accent color, mode and options. You can reopen it from Settings.
- **Built-in updates**: check GitHub releases, download the APK with a progress bar, then read What's new after the update.
- **DMS widget (PC)**: hidden when idle; it appears during a transfer with a progress ring, percent and speed, and opens a control center with Live, Pair and Files tabs. One notification per batch.

## Download

| What | File | Notes |
| --- | --- | --- |
| **Android 9+** | `NearDrop-android-0.5.1.apk` | Latest Android release |
| **PC** — Fedora · Niri · DMS | `NearDrop-pc-0.4.0.tar.gz` | Service, command line tool, DMS widget and installer |

All files and preview images are on the [Releases](https://github.com/neroxx08/NearDrop/releases/latest) page.

## Android

**Requirements:** Android 9 (API 28) or newer.

1. Download the latest APK from [Releases](https://github.com/neroxx08/NearDrop/releases/latest).
2. Open it and allow installs from this source when Android asks.
3. To update later, use **Settings → Updates → Check for updates** in the app, or install the new APK over the old one. Your data is kept.

NearDrop has a new package name. SimpleDrop 0.3.3-rev5 and older stay as a separate app: uninstall SimpleDrop after the move, then pair your PC again in NearDrop.

Clipboard is hidden for now and will come back in a later release.

Optional: enable **NearDrop clipboard sync** in Android's accessibility settings to sync the clipboard in the background while the screen is on.

## PC (Fedora · Niri · DMS)

**Requirements:** Fedora Workstation, Python 3, `curl` and DMS (DankMaterialShell) on Niri or another Wayland compositor. For the shared clipboard, install `wl-clipboard` (`sudo dnf install wl-clipboard`). `firewalld` is optional: the installer opens ports `8787/tcp` and `8787/udp` when it is active. Upgrading from SimpleDrop: run `./install.sh install`; it removes the old SimpleDrop service, binaries and DMS plugin. Old config and received files are kept.

```bash
tar -xzf NearDrop-pc-0.4.0.tar.gz
cd NearDrop-pc-0.4.0
./install.sh
```

With no argument, `./install.sh` opens a menu: install or update, status, full check, restart the service, logs, reinstall the DMS plugin, open the firewall, uninstall. The same actions work as commands:

```bash
./install.sh install      # install or update everything
./install.sh update       # update and restart the service
./install.sh status       # versions: folder, installed files, running service, plugin
./install.sh doctor       # full check: versions, service, plugin, firewall
./install.sh uninstall    # remove NearDrop (keeps settings and files)
```

Then in DMS: **Settings → Plugins → Scan for Plugins**, enable **NearDrop**, and add it to your DankBar.

- **Received files**: in your Pictures folder under `NearDrop` (run `neardropctl status` to see the exact path).
- **Config and paired phones**: `~/.config/neardrop/config.json` (mode 600).
- **Pair code**: `neardropctl code` or `neardropctl status`.
- **Service logs**: `journalctl --user -u neardropd -f`.

More PC details are in `pc/README.md`, inside the release archive.

## Pair and send

1. Put both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. On the PC, get the 6-digit code: run `neardropctl code`, or open the Pair tab in the NearDrop widget during or right after a transfer.
3. On the phone: **Settings → Manage devices → Pair a PC**, pick your PC in the list (or type its IP address), and enter the code.
4. Share files from any app to NearDrop and swipe up, or open NearDrop → **Send → Choose files**.
5. Files arrive on the PC, the DMS capsule shows progress, and one notification appears for the whole batch.

Phone to phone (both Android 9+ with NFC, same Wi-Fi): keep NearDrop open on the **Receive** tab of the receiving phone, open the share sheet on the sending phone, pick NearDrop, then hold the two phones together. The sending phone shows a glowing tap burst, the photos fly into the top light by themselves, and they appear on the receiving phone a moment later. NFC is only used to pass the address and one-time session key; the files travel over Wi-Fi.

If the PC does not show up on the phone, check that both devices are on the same Wi-Fi, then type the PC's IP address (shown by `neardropctl status`).

## How it works

- **Discovery**: UDP broadcast on port 8787. The phone sends `NEARDROP_DISCOVER_V1`; the PC answers with its name, id and port. You can also type the PC's IP address.
- **Pairing**: `POST /v1/pair` with the 6-digit code. The PC returns a secret token for that phone and picks a new code.
- **Transfers**: HTTP uploads to port 8787, one file at a time (`POST /v1/transfer`), with optional batch headers. The PC saves each file in its receive folder and sends one notification for the batch.
- **Nearby AirDrop**: Bluetooth Low Energy scan of Apple Continuity advertisements (company ID `0x004C`) while the Send tab is open. Nearby Info (`0x10`) is sent all the time by iPhone, iPad and Mac, and its AirDrop-receiving bit marks the device as `AirDrop on`; AirDrop adverts (`0x05`) mark a device with the share sheet open and Handoff (`0x0C`) adds other Apple devices. Detection is read-only: stock Android gives apps no access to Apple's AWDL link, so files still go to a paired PC or another NearDrop phone.
- **Phone to phone (Android)**: while NearDrop is open, the phone runs a small HTTP server on a random port and answers NFC readers through host card emulation (custom AID `NEARDROP-ANDROID`). The sending phone reads the receiver's name, Wi-Fi address, port and one-time session token from the NFC payload, then uploads each file to `POST /v1/transfer` with that token.
- **Clipboard**: `GET /v1/clip` and `POST /v1/clip`, authenticated with the phone token. The PC reads and writes the clipboard with `wl-clipboard` (with a fallback to `dms cl copy` for writing). The last 20 clips stay in memory.
- **Widget**: a local admin API (`/v1/admin/status`, `/v1/admin/pill` and others) drives the DMS capsule and its popout.

## Privacy

- Everything stays on your local network. NearDrop has no account, no telemetry and no cloud.
- Only paired phones with a valid token can send files or use the clipboard on the PC. Phone to phone, only a phone that read the receiver's one-time session key over NFC can upload.
- The PC keeps the shared clipboard in memory only (latest 20 clips); it is cleared when the service restarts.
- The only online request is the update check from the Android app to GitHub.
- Nearby AirDrop only reads Bluetooth advertisements around you while the Send tab is open and in the foreground. Nothing is sent, kept or uploaded; devices are forgotten after 15 seconds without an advert.

## Versions

Versions use the form `0.X.Y-revZ`. Small updates bump the revision (`rev1`, `rev2`, ...), and the Android `versionCode` goes up by one at every release. After each update, the app shows **What's new** with the real changes; the same notes are on the release page.

## Roadmap

- [x] Android app and Fedora companion (Niri + DMS)
- [x] Rename to NearDrop (0.4.0)
- [ ] Linux for all distros: portable PC side
- [ ] Android: deeper optimization and polish
- [ ] Windows
- [ ] Next platforms (iOS and others): to be decided

## Credits

- Liquid Glass components adapted from AndroidLiquidGlass (`com.kyant.backdrop` and shapes).

---

Made by [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
