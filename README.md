# NearDrop

**English** · [Français](README.fr.md)

NearDrop shares files, photos and clipboard text between your phone and your PC in the style of AirDrop. It works over your local Wi-Fi: no account, no cloud, no cable.

[![Latest release](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=release)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Android](https://img.shields.io/badge/Android-0.8.0-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-0.4.0-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

| Platform | Version | Download | Requirements |
| --- | --- | --- | --- |
| **Android** | **0.8.0** | [`NearDrop-android-0.8.0.apk`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-android-0.8.0.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **0.4.0** | [`NearDrop-pc-0.4.0.tar.gz`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-pc-0.4.0.tar.gz) | Python 3 and systemd user services; the DMS widget needs DMS (DankMaterialShell) on Wayland |

All files and preview images are on the [Releases](https://github.com/neroxx08/NearDrop/releases/latest) page.

## Linux compatibility check

| Distro | Service + CLI | Installer | DMS widget | Status |
| --- | --- | --- | --- | --- |
| **Fedora Workstation** (Niri + DMS) | Works | Works | Works | Main target |
| **Ubuntu 24.04** | Tested: discovery, pairing, transfer, receive | Tested: files copied | Needs DMS | Service and installer work |
| **Debian, Arch, openSUSE, others** | Not tested | Not tested | Needs DMS | Expected to work; not officially tested |

- The service uses only the Python 3 standard library. DMS and Niri are needed only for the desktop widget; without DMS, notifications use `notify-send`.
- On Ubuntu 24.04, the installer copies the service, CLI, systemd unit and DMS plugin. The firewall step only handles `firewalld`. If `ufw` is active, open ports `8787/tcp` and `8787/udp` yourself (`sudo ufw allow 8787`).
- Ubuntu 24.04 was tested with the service and installer only: not with the Android app over Wi-Fi, and not with the DMS widget.

NearDrop was called SimpleDrop before 0.4.0. The old SimpleDrop releases stay on the [Releases](https://github.com/neroxx08/NearDrop/releases) page with an `Archive` title prefix.

The project has two parts:

- **NearDrop for Android** — a Liquid Glass app with three tabs: Send, Receive and Settings. Pick one or multiple files, switch between Tap-to-share (NFC) and Local (Wi-Fi or a paired PC) with the liquid tabs at the bottom, then tap Share. Devices and pairing live in Settings; Clipboard is hidden for now.
- **NearDrop for PC** — a small service and a desktop widget. It targets Fedora with Niri and DMS; the service also runs on other Linux distros (see the compatibility check above). Support for all Linux distros is the next step.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-share.png" width="180" alt="Send screen"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-receive.png" width="180" alt="Receive screen"><br><sub><b>Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-settings.png" width="180" alt="Settings screen"><br><sub><b>Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-animation.png" width="180" alt="NFC send animation"><br><sub><b>NFC tap</b></sub></td>
  </tr>
</table>

## Features

- **New Send screen**: one **Pick one or multiple files** button and centred thumbnails of the picked files (up to 3, with a `+N` tile when there are more). A liquid tab bar at the bottom switches between **Tap-to-share** (hold two phones together with NFC, then tap **Share**) and **Local** (stars rise into the top light, and a **Choose device** button opens a sheet with your paired PCs and the NearDrop phones on the same Wi-Fi).
- **Pick where files go**: in Local mode, after you pick files and tap Share, the send flow lists them in a bounded card that stays inside the screen, then a liquid dock. Liquid tabs switch between PC and Android, the list shows the matching devices, and you pick the exact device to send to: the Send button shows its name. A liquid Cancel button sits right beside the tabs. Android phones on the same Wi-Fi show up in the Android tab while NearDrop is open on their Receive tab, or while their Background mode is on.
- **Send files** from the app or from any share menu: all file types, several files at once, and text shares.
- **Phone to phone with an NFC tap**: keep NearDrop open on the Receive tab of the receiving phone, open Share on the sending phone and hold the two phones together. A glowing tap burst and a top-light flash play, then the photos are pulled into the light by themselves and land on the other phone. Both phones must be on the same Wi-Fi; NFC only shares the address and session key. The receiver saves photos in `Pictures/NearDrop`, videos in `Movies/NearDrop` and other files in `Download/NearDrop`, and shows each new arrival with a slide-in card and preview.
- **Photo fan**: several photos appear as a fanned stack of up to 6 cards that turns gently. With more than 6, a `+X` badge shows how many are hidden. During a send, the cards are pulled into the light one by one, turning as they go. With many photos, the whole fan shrinks to stay inside the screen edges.
- **Top light and stars**: a soft light glows from the top edge over the top quarter of the screen. On the Receive tab the stars leave the light and fall toward the bottom of the screen, as if they are coming into the phone; on the swipe-to-send screen they get pulled up into the light. When you tap **Share** in the Send tab, the stars burst out of the top light and stream down the screen, as if the files are leaving the phone. When you swipe up to send, the photo is pulled up into the light the same way (with soft haptic pulses while you drag). Speed, star count and suction force can be tuned in Settings → Send animation, with a Preview button that opens a sample photo.
- **Settings grid**: square tiles for Appearance, Send animation, Devices, Experience, Updates, About and Permissions; the tiles animate in one after another with a soft breathing glow, each option sheet slides in, and a sliding Apply button appears when a new accent color waits to be applied. Tap a tile to open its options.
- **Liquid pairing and setup**: pairing a PC has a pulsing radar while scanning, glass PC cards, a fold-out manual address field and six code boxes that pop as you type, with a shake on a wrong code. Setup, Devices and Settings share the same glass tiles, with soft colour light drifting behind every screen in light mode, and a flat black background in dark mode.
- **More motion**: tabs slide and fade, sheets reveal their content, send phases cross-fade, the success badge bursts with rings and tiny stars, and the Send flow slides up when it opens.
- **Updates options**: in **Settings → Updates**, turn on **Receive Beta Version** to get beta releases (may be unstable or crash), and **Update Automatically** to download a new release in the background and install it the next time you open NearDrop. The accent color picker has an **Apply** button: the preview no longer changes the app while you drag.
- **Update toast**: when a newer release is on GitHub, a small animated glass toast slides in at the top when you open the app. It shows the new version and a thin line that drains while it waits; tap it to open Updates.
- **Permissions page**: **Settings → Permissions** shows the live status of background mode, notifications, battery optimization, NFC, install updates, clipboard sync, Wi-Fi and vibration, with a shortcut to the right Android settings screen for the ones you can change. Statuses refresh when you come back.
- **Background mode**: turn it on in **Settings → Permissions** and NearDrop keeps receiving while the app is in the background. Nearby phones on the same Wi-Fi still see this phone and can send files to it. An ongoing notification shows that NearDrop is ready, and another notification tells you when a file arrives; tap it to open the Receive tab. The Permissions page also has shortcuts for notifications and battery optimization.
- **Live progress**: percentage, speed, file counter, success screen and send history.
- **Shared clipboard**: the PC side is ready; the Android Clipboard tab is hidden for now and will come back later.
- **Pair once** with a 6-digit code, now in a liquid sheet with a scanning radar, glass PC cards and popping code boxes. The PC keeps a secret token for each paired phone.
- **Liquid Glass UI**: blur, vibrancy and lens refraction, plus a tint menu (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) and a tint strength slider.
- **Themes**: dark, light or system, picked with a liquid glass tab selector; accent colors Ocean, Violet, Emerald and Sunset; in dark mode, a Background slider goes from pure AMOLED black to soft dark grey.
- **Launcher icon follows the accent color**: Ocean, Violet, Emerald or Sunset.
- **Extra settings**: Liquid glass on/off, 120 Hz and haptics.
- **Setup screen** on first launch: device name, accent color, mode and options. You can reopen it from Settings.
- **Built-in updates**: check GitHub releases, download the APK with a progress bar, then read What's new after the update.
- **DMS widget (PC)**: hidden when idle; it appears during a transfer with a progress ring, percent and speed, and opens a control center with Live, Pair and Files tabs. One notification per batch.

## Android

**Requirements:** Android 9 (API 28) or newer.

1. Download the latest APK from [Releases](https://github.com/neroxx08/NearDrop/releases/latest).
2. Open it and allow installs from this source when Android asks.
3. To update later, use **Settings → Updates → Check for updates** in the app, or install the new APK over the old one. Your data is kept.

NearDrop has a new package name. SimpleDrop 0.3.3-rev5 and older stay as a separate app: uninstall SimpleDrop after the move, then pair your PC again in NearDrop.

Clipboard is hidden for now and will come back in a later release.

Optional: enable **NearDrop clipboard sync** in Android's accessibility settings to sync the clipboard in the background while the screen is on.

## PC (Linux)

**Requirements:** Linux with Python 3 and systemd user services, `curl`, and DMS (DankMaterialShell) on Niri or another Wayland compositor for the widget. See the [Linux compatibility check](#linux-compatibility-check) above. For the shared clipboard, install `wl-clipboard` (`sudo dnf install wl-clipboard` on Fedora, `sudo apt install wl-clipboard` on Ubuntu). `firewalld` is optional: the installer opens ports `8787/tcp` and `8787/udp` when it is active. On other firewalls (for example `ufw`), open those two ports yourself. Upgrading from SimpleDrop: run `./install.sh install`; it removes the old SimpleDrop service, binaries and DMS plugin. Old config and received files are kept.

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
3. On the phone: **Settings → Devices → Pair a PC**, pick your PC in the list (or open **Enter the PC address manually** and type its IP address), and enter the code.
4. Share files from any app to NearDrop and swipe up, or open NearDrop → **Send**, tap **Pick one or multiple files**, keep **Local** selected and tap **Share**. In the send flow, choose PC or Android, pick the exact device and tap **Send to <device>**.
5. Files arrive on the PC, the DMS capsule shows progress, and one notification appears for the whole batch.

Phone to phone (both Android 9+ with NFC, same Wi-Fi): keep NearDrop open on the **Receive** tab of the receiving phone, open the share sheet on the sending phone, pick NearDrop, then hold the two phones together. The sending phone shows a glowing tap burst, the photos fly into the top light by themselves, and they appear on the receiving phone a moment later. NFC is only used to pass the address and one-time session key; the files travel over Wi-Fi.

Phone to phone over Wi-Fi without NFC: keep NearDrop open on the **Receive** tab of the receiving phone, then on the sending phone open **Send**, pick the files, keep **Local** selected, tap **Share**, tap **Android** in the dock and choose the phone in the list. The phone shows up while its Receive tab is open, or all the time while **Background mode** is on (Settings → Permissions on the receiving phone, with the notifications permission and the battery exemption for the best reliability).

If the PC does not show up on the phone, check that both devices are on the same Wi-Fi, then type the PC's IP address (shown by `neardropctl status`).

## How it works

- **Discovery**: UDP broadcast on port 8787. The phone sends `NEARDROP_DISCOVER_V1`; the PC answers with its name, id and port. An Android phone that has NearDrop open on the Receive tab answers the same request with `kind: "android"` and a one-time session token, so the sender's Android tab can list it and send over Wi-Fi. You can also type the PC's IP address.
- **Pairing**: `POST /v1/pair` with the 6-digit code. The PC returns a secret token for that phone and picks a new code.
- **Transfers**: HTTP uploads to port 8787, one file at a time (`POST /v1/transfer`), with optional batch headers. The PC saves each file in its receive folder and sends one notification for the batch.
- **Phone to phone (Android)**: while NearDrop is open, the phone runs a small HTTP server on a random port and answers NFC readers through host card emulation (custom AID `NEARDROP-ANDROID`). The sending phone reads the receiver's name, Wi-Fi address, port and one-time session token from the NFC payload, then uploads each file to `POST /v1/transfer` with that token.
- **Clipboard**: `GET /v1/clip` and `POST /v1/clip`, authenticated with the phone token. The PC reads and writes the clipboard with `wl-clipboard` (with a fallback to `dms cl copy` for writing). The last 20 clips stay in memory.
- **Widget**: a local admin API (`/v1/admin/status`, `/v1/admin/pill` and others) drives the DMS capsule and its popout.

## Privacy

- Everything stays on your local network. NearDrop has no account, no telemetry and no cloud.
- Only paired phones with a valid token can send files or use the clipboard on the PC. Phone to phone, only a phone that read the receiver's one-time session key over NFC, or got it in the receiver's discovery reply while its Receive tab is open, can upload.
- The PC keeps the shared clipboard in memory only (latest 20 clips); it is cleared when the service restarts.
- The only online request is the update check from the Android app to GitHub.
- NearDrop asks for no Bluetooth or location permission: discovery runs only on your local Wi-Fi network. Other NearDrop phones on the same Wi-Fi see this phone only while you stay on the Receive tab or while Background mode is on. The Permissions page in Settings lists every capability and links to Android settings.

## Versions

Versions use the form `0.X.Y-revZ`. Small updates bump the revision (`rev1`, `rev2`, ...), and the Android `versionCode` goes up by one at every release. After each update, the app shows **What's new** with the real changes; the same notes are on the release page.

## Roadmap

- [x] Android app and Linux companion (Fedora, Niri + DMS)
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
