# NearDrop

Share files, photos and folders between Android and your PC, like AirDrop — over your local Wi-Fi. No account, no cloud, no cable.

[![Android](https://img.shields.io/badge/Android-1.3.3-3ddc84?style=flat-square&logo=android&logoColor=white)](#current-versions)
[![Linux](https://img.shields.io/badge/Linux-1.3.3-fcc624?style=flat-square&logo=linux&logoColor=black)](#current-versions)

## Current versions

NearDrop is available as **Android 1.3.3** (`android-v1.3.3`) and **Linux (PC) 1.3.3** (`linux-v1.3.3`). These are stable releases. A Windows build is not available yet; when it exists it will use its own `pc-windows-v` release.

**New in 1.3.3 — Settings reorganized, full pages, simpler Performance and About (Android; Linux version aligned):**

- **Full pages with a Back button.** Settings sub-pages open as full pages, not bottom sheets. A Back button sits at the top left, and the Done buttons are removed from all settings pages.
- **Settings home cleaned up.** The Setup guide row and the Miscellaneous row are removed. New **System → Island** row opens an Island page; on phones that are not Xiaomi it shows **This phone doesn't support Island** instead of controls. New **System → Experimental features** row opens a clean Labs page (master switch, warning, per-feature flags, known bugs and **Report a bug**).
- **Personalization is a sub-menu list.** **Colors** (accent presets, spectrum picker, background level, corner roundness), **Haptics** (moved from the old Motion row; hidden when the phone does not support haptics), **Animations** (**Star rendering** and **Other animations**) and **Effects** (Glow and light, Background glow, Tab transitions, Reduce motion).
- **Performance is concise.** Only the **Use high refresh rate** switch, with the subtitle **May use more battery than usual.** and a warning before enabling. Profiles and the 60/90/120/144 picker are removed; NearDrop still picks the best profile automatically at first start. **Device capabilities** moved to **Performance → Device capabilities**, with a **Report a problem** button at the bottom that opens a prefilled GitHub issue.
- **About is simplified.** Big NearDrop logo, app name, version and build, and only the **Check update** button. Auto update, the beta toggle, the Lite switch, feedback and What's new cards are removed. When an update is available, a bottom panel shows **Update available** with **What's new** and two buttons: **Update now** and **Update later**.
- **Version 1.3.3** (Android versionCode 64; Linux service, CLI and widget 1.3.3).

**In 1.3.2-beta.1 — Updates screen removed, Check updates in Version, Device check, Experimental Wi-Fi Direct (Android + Linux):**

- **No separate Updates screen or row.** Updates now live in **Settings → App → About** on Android and in the **About & version** card on Linux.
- **Check updates button in the Version card.** Logo, app name, version and build, channel badge, then the big **Check updates** button with live state, progress, **Install update** and **What's new**.
- **Update and version settings dropdown.** A collapsible row right under the version card, collapsed by default, with **Receive beta versions**, **Update automatically**, **What's new** and the release notes. Searching about, version, updates, beta or install in Settings still finds it.
- **First-run Device check (Android and Linux).** After install, a loading screen with an M3 Expressive loading bar tests the device capabilities (Wi-Fi, Wi-Fi Direct, NFC, haptics, background receiving, battery, storage, display on Android; Python, Wi-Fi, Wi-Fi Direct, clipboard tools, updates, systemd, folder, widget on Linux) and shows a full summary with a **Done** button. NearDrop then uses only the protocols the device supports. Run it again any time from **Settings → System → Performance → Device capabilities**.
- **Experimental Wi-Fi Direct (Android, Labs).** Turn on **Wi-Fi Direct** in Settings → System → Experimental features, then open **Wi-Fi Direct (Experimental)** at the bottom of the Send tab: discover nearby Android phones, connect to form a direct link, see the group owner and phone addresses, then open Receive on the other phone and send over the direct link from Send → Nearby devices. Android only; Wi-Fi chips differ and the PC keeps using normal Wi-Fi.
- **Version 1.3.2-beta.1** (Android versionCode 63; Linux service, CLI and widget 1.3.2-beta.1). Beta build: expect rough edges, send feedback from Settings → About → Update and version settings → Send beta feedback on Android or the widget on Linux.

**In 1.3.1 — About + Version merged, much more personalization, more animations (Android + Linux):**

- **About + Version merged.** One card shows the animated NearDrop logo, app name, version and build, channel badge plus **Open updates** and **What's new**. Nothing is duplicated. On Linux the Updates screen is now **About & updates** (logo, version, channel, checks, beta/auto, What's new, feedback and an About block with service and widget versions).
- **Android Personalization, Animations tab.** One-tap presets (**Expressive**, **Calm**, **Instant**), Speed, Stars, Suction force, **Glow and light**, **Tab transitions** and **Reduce motion**.
- **Android Personalization, Appearance tab.** 10 accent presets, the full-spectrum accent picker, **Background** level (AMOLED to Soft), **Corner roundness** for cards, buttons and sheets, and **Background glow**.
- **New animations on Android.** A slow drifting accent aurora behind the app, springy press scale on buttons, a breathing NearDrop logo on About and Updates, calm fades when Reduce motion is on, and a shorter send in Instant mode.
- **Linux Personalization.** New appearance settings: `accent_hue` (custom hue on top of the preset accents), `corners` (0–1 roundness), `glow`, `motion`, `trail` and `tab_animation`. The widget Settings has a searchable **Personalization** section: accent presets and hue, Stars, Speed, Corner roundness, Glow effects, Animations, Star trails and Tab animation.
- **New animations on Linux.** Animated accent sheen behind the tabs, pulsing glow behind the tab bar, scale + fade tab transitions, cards that follow the corner roundness, and stars that follow trail / motion / glow.
- **Version 1.3.1** (Android versionCode 61; Linux service, CLI and widget 1.3.1).

**In 1.3.0 — easier setup and sharing, dedicated Updates screen, bug fixes (Android + Linux):**

- **Get started.** On a fresh install Android shows a short setup guide: name the phone, turn on background receiving, allow battery and check Wi-Fi. It shows on a fresh install only (the Setup guide row was removed from Settings in 1.3.3).
- **Dedicated Updates screen.** Big NearDrop logo, version, one big **Check updates** button, **Receive beta versions** toggle, **Update automatically** toggle and **What's new**. Android: **Settings → App → Updates**. Linux: widget **Settings → Updates** (with Back, round logo, version, channel and big **Check updates**).
- **Searchable grouped Settings.** Android Settings now groups rows under **Sharing**, **Look and feel**, **System** and **App**. The search field finds categories and the settings inside them (try `beta`, `background`, `dark background`, `text clipboard`, `updates`).
- **Text from Android to PC.** Sharing text from Android now sends it to the PC clipboard (`POST /v1/clip`); the Linux widget shows a **Text from phone** card and copies to the PC clipboard with `wl-copy`, `xclip` or `xsel` when installed. Text targets only PCs, since Android phones need files.
- **Sharing super easy.** Android is visible on Wi-Fi on any tab while the app is open; received files have an **Open** button; **Add more files** keeps the previous selection; backing out of tap-to-share keeps your files; the NFC/send animation is shorter.
- **Linux CLI.** `neardropctl nearby` lists nearby devices, `neardropctl send --to <name|id> <files>` sends straight to that phone (and plain `send` sends directly when exactly one phone is nearby), and `neardropctl clip` shows the last text from your phone.
- **Linux installer.** The systemd unit uses the real install folder, `install.sh` supports ufw, and `install.sh doctor` checks more.
- **Fixes.** Receiver truncation and archive clean-up, 4 GiB upload and 8 GiB archive limits, PC → phone resume from the failing file, 401 handling when the other phone restarts, Android 13+ notification handling, Device tab block confirmation, feedback dialog overflow, stale nearby phones refreshed with their new session, and static Receive tab tags.
- **Clipboard sync removed.** The experimental Android clipboard accessibility service is removed from the UI and manifest; only explicit **Send text to PC** is used.
- **Version 1.3.0** (Android versionCode 60, Linux service, CLI and widget 1.3.0). Wi-Fi Direct is not in 1.3.0; it is planned as an Experimental feature in a later release.

**In 1.2.6 — beta channel, Experimental Features and Device tab preview (Android + Linux):**

- **Beta channel.** Android: Settings → App → Updates → **Receive beta versions**. Linux: widget **Settings → Updates → Receive beta versions** (or `neardropctl beta on|off`). Beta builds are GitHub pre-releases (`android-vX.Y.Z-beta.N` / `linux-vX.Y.Z-beta.N`) and are ignored while the option is off.
- **Experimental Features (Labs).** Android: Settings → System → **Experimental features**; Linux: widget **Settings → Updates → Experimental Features** (or `neardropctl experimental on|off`, `neardropctl experiment device_tab on|off`). Off by default, with the warning **These features may be unstable and cause crashes**. Each experiment has its own switch, a description, known bugs and **Report a bug**.
- **Kill switch.** After 2 startup crashes in a row every experiment turns off automatically with a notice, and a remote list in [`experiments.json`](experiments.json) can disable an experiment for everyone.
- **First experiment: Device tab.** Adds an early **Device** tab with your trusted and blocked devices and quick actions (Untrust, Block, Unblock).
- **Feedback.** **Report a bug** on each experiment and **Send beta feedback** in Settings → About open a prefilled GitHub issue (version, channel, device info) or copy the report to the clipboard. Nothing is sent without your confirmation.
- **Linux 1.2.6:** `linux-v1.2.6` ships the same beta channel, Experimental Features, Device tab preview and feedback in the service, CLI and widget.

**In 1.2.4 — smaller Hyper Island, Deny and repeat-request Block (Android + Linux):**

- **Smaller Hyper Island with the official white mark.** The collapsed capsule shows the official white NearDrop ring and arrow (no blue badge) with the short **NearDrop request** text. The expanded card puts the sender and file count on the left and the file size on the right.
- **Deny instead of Block.** Requests show **Allow once / Always trust / Deny** on Android (Receive tab, NearDrop Lite, background notification, Hyper Island) and on the Linux widget Receive tab. **Deny** rejects the request without blocking the device.
- **Block only for repeat senders.** **Block** appears only when the same device sends more than 3 requests within 5 minutes (the card shows **Sent 4 requests in 5 minutes.**). On the Hyper Island, Block then replaces Deny; in the app and the widget it becomes an extra button.
- **Linux 1.2.4:** `linux-v1.2.4` ships the same request changes in the service, CLI and widget.

**In Android 1.2.3 — Hyper Island request redesign:**

- **Collapsed island.** The minimized capsule shows the blue NearDrop badge with a short message such as **Wants to send 1 file**.
- **Expanded island (Material 3 Expressive).** The expanded card shows the **Wants to send 1 file** headline, the sender and the file size, and pill buttons with Material 3 color roles: filled primary **Allow once**, tonal **Always trust** and tonal error **Block**, each with separate light and dark colors.
- **Settings → System → Island.** On Xiaomi phones, turn **Hyper Island** on or off, tap **Preview island** to see a sample request with the current settings (its buttons only close the preview), and tune the **Accent color** (Blue, Violet, Green, Orange, Pink, Teal), **Pill style** (Tonal or Solid), **Accent border**, **Visible for** duration (5–30 s) and **Show file size**. On other phones the page shows **This phone doesn't support Island**. The same options are in NearDrop Lite (Lite Settings → Miscellaneous).

**In 1.2.2 — real Hyper Island on Android, overlay removed from Linux:**

- **Hyper Island on Android (Xiaomi HyperOS 3).** On Xiaomi, Redmi and POCO phones with HyperOS 3, NearDrop now uses the HyperIsland ToolKit to show transfer requests in the Super Island with **Allow once / Always trust / Block** buttons, live receive progress with a bar and a progress ring, and a short confirmation when a file arrives. Standard Android notifications stay in place and remain the fallback on phones without Hyper Island (and on other brands). Allow **Show in status bar** for NearDrop if HyperOS asks.
- **Linux overlay removed.** Hyper Island belongs to Android on HyperOS 3, so the Linux (PC) widget no longer ships the Hyper Island pill, its overlay window or its toggle. Linux 1.2.2 keeps the **Send / Receive / Settings** tabs, one-click update with automatic reload, star animations on the Send and Receive hero cards, and the request card with **Allow once / Always trust / Block**.

**Still in Linux 1.2.1 — three tabs and one-click update:**

- **Three tabs in the widget.** The popout is split into **Send**, **Receive** and **Settings** with a Material 3 Expressive animated tab indicator. **Send** holds the send hero, staged files/folders and nearby phones; **Receive** holds the request card, incoming progress and received files; **Settings** holds This PC, trusted and blocked devices and Updates.
- **One-click update that reloads everything.** **Update now** checks, downloads and runs the installer, then the widget reloads itself automatically. Plugin files are replaced atomically (old stale `.qml` files are removed and every file is verified), the installer returns a real exit code, and the service exposes the installer log and result. If the service was updated but the widget files are not complete, the widget warns you instead of reloading a broken mix.
- **Star animations.** Small stars drift up with short trails and twinkle on the Send / Receive hero cards, with sparkle bursts on arrival and actions. Density and speed follow the appearance settings; toggle in plugin settings (**Star animations**).

**Also in 1.2.0 — trusted devices:**

- **Trusted replaces paired.** Pairing codes are gone. Each side has an incoming **whitelist** (**Always trust**) and **blacklist** (**Block**). Blocked devices are refused for every incoming transfer; trusted devices send without asking. Old `paired` entries are reset once on upgrade (no migration): the trusted list starts empty and devices ask again.
- **Allow once / Always trust / Block.** An unknown PC or phone asks with a simple card: **Allow once**, **Always trust**, **Block** — in the DMS widget, in the Android Receive tab, and as three actions in the Android background notification. **Always trust** returns a trust token so the next sends go straight through; if a receiver forgets the sender, the sender asks again once automatically.
- **Linux widget rewritten for DMS / Dux 2.x (Material 3 Expressive).** A compact animated pill (icon + short state, width capped and never overflowing the bar) and a single popout where everything is done (split into **Send / Receive / Settings** tabs since 1.2.1): requests, staged files, nearby phones with Send/Trust/Block, receiving progress and history, Trusted devices, Blocked devices, This PC and Updates.
- **Quick send.** Right-click **Send with NearDrop** in Dolphin, Nautilus or Nemo, or drag & drop files/folders onto the pill or Send card. A single tap sends to a nearby phone.
- **Folders.** Folders are zipped on send and extracted safely into their own folder on the receiver (PC or Android); if extraction fails the zip is kept.
- **Android aligned.** The app uses the same trusted/blocked vocabulary, shows the 3-button request card, has Trusted (whitelist) and Blocked (blacklist) sections, adds Trust/Block from nearby devices, and no longer uses pair codes.

| Platform | Version | Release | Download | Requirements |
| --- | --- | --- | --- | --- |
| **Android** | **1.3.3** | [Android release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.3.3) | [`NearDrop-android-1.3.3.apk`](https://github.com/neroxx08/NearDrop/releases/download/android-v1.3.3/NearDrop-android-1.3.3.apk) | Android 9 (API 28) or newer |
| **Linux (PC)** | **1.3.3** | [Linux release](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.3.3) | [`NearDrop-linux-1.3.3.tar.gz`](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.3.3/NearDrop-linux-1.3.3.tar.gz) | Python 3, systemd user services, DMS / Dux 2.x |

Both versions speak the same protocol and work together. All releases are on the [Releases](https://github.com/neroxx08/NearDrop/releases) page.

## Overview

- **NearDrop for Android** — a full **Material 3 Expressive** app with three tabs: **Send**, **Receive** and **Settings**. Send to nearby PCs and Android phones over Wi-Fi, trust or block devices, and follow transfers live.
- **NearDrop Lite mode** — a mode of the same Android app with the same features on a lighter interface with fewer animations. Lite Settings can switch back to NearDrop; nothing is installed or removed, your devices and settings stay.
- **NearDrop for Linux (PC)** — a background service (`neardropd`), a CLI fallback (`neardropctl`) and a **DMS/Dux 2.x bar widget** that is the whole control surface: a compact animated pill and a popout with **Send / Receive / Settings** tabs. No separate PC app, no web UI.

## Features

### Android

- **Send** — pick one or several files; destination via **Known devices**, nearby PCs and nearby Android phones. No pair code: the receiver asks **Allow once / Always trust / Deny** on the first send (**Block** appears only after more than 3 requests in 5 minutes). After **Always trust** the token is saved and later sends start right away.
- **Share menu** — accepts every file type, several files at once, shared text and the text selection menu. Tap-to-share (NFC) remains for phone-to-phone: NFC exchanges the address and session handshake, files travel over Wi-Fi and still ask the receiver unless trusted.
- **Receive** — receives files and folders from PCs and Android phones; a request card with **Allow once**, **Always trust** and **Deny** appears for unknown senders; **Block this device** appears only when the same device sent more than 3 requests in 5 minutes. Folder archives are extracted safely into `Download/NearDrop/<folder>` (photos and other files also land in `Pictures/NearDrop` / `Movies/NearDrop` / `Download/NearDrop` depending on type). Received cards have an **Open** button.
- **Visible on Wi-Fi on any tab** — while NearDrop is open (Send, Receive, Settings or Lite) other devices see this phone; the Receive tab shows real status tags (Wi-Fi receiver and NFC).
- **Send text to a PC** — share text from any app, pick a trusted PC and NearDrop copies it to the PC clipboard (`POST /v1/clip`).
- **Trusted / Blocked** — **Settings → Devices** shows This phone, Known devices, **Trusted devices · Whitelist** (Untrust / Block) and **Blocked devices · Blacklist** (Unblock). **Add device** scans nearby PCs/phones (Add / Trust / Block) or accepts a PC address (IP or IP:port), with no pairing code.
- **Background mode** — keeps receiving while the app is away. Ongoing progress notification, arrival notification, and request notifications with **Allow once / Always trust / Deny** actions (**Block** only after more than 3 requests in 5 minutes). On Xiaomi, Redmi and POCO phones with HyperOS 3, these notifications also appear in the Hyper Island / Super Island (white NearDrop mark and **NearDrop request** text when collapsed, sender and size on both sides and Allow once / Always trust / Deny buttons on requests, live progress bar and progress ring while receiving, short confirmation on arrival); standard notifications remain the fallback everywhere else.
- **Material 3 Expressive** — official Compose Material 3 Expressive components, expressive motion, draggable pill tab bar, accent presets and full-spectrum color picker, background level, corner roundness, glow and motion switches, aurora background, Lite mode, built-in updater and What's new page.
- **Reset on upgrade** — the old 1.0 paired device list is cleared once (storage schema 2); the trusted list starts empty.

### Linux (PC)

- **Service and CLI** — UDP discovery (UDP port 8787, HTTP port advertised), trusted/blocked model, Allow once / Always trust / Deny requests (Block only after more than 3 requests in 5 minutes), HTTP uploads on the HTTP port, PC → phone and phone → PC sending, folder zip/extraction, `/v1/clip` text to the PC clipboard, and `neardropctl` fallback (`nearby`, `send [--to <name|id>]`, `clip`, `trusted`, `blocked`, `trust`, `block`, `requests`, `allow`, `always`, `folder`, `check-update`, `beta`, `experimental`, …).
- **DMS / Dux 2.x widget** — Material 3 Expressive pill: icon + short state, hard-capped width (128 px horizontal / 58 px vertical), animated state pop, busy rotation, attention halo and drop highlight. Click to open the popout with three tabs (**Send**, **Receive**, **Settings**) and an animated tab indicator.
- **Star animations** — small rising stars with trails and twinkle plus sparkle bursts on the request card and on the Send / Receive hero cards, adjustable from the service appearance (`stars`, `speed`) and the plugin settings. The top-screen Hyper Island overlay from Linux 1.2.1 is removed in 1.2.2 (Hyper Island is the Android HyperOS 3 feature).
- **Quick actions** — **Send with NearDrop** in Dolphin, Nautilus and Nemo; drag & drop files/folders on the pill or Send tab; popout opens automatically when files are staged.
- **One-click updates** — automatic check at service start (cache 24 h); **Update now** in Settings checks, downloads the latest stable `linux-v` archive, replaces the plugin folder atomically, runs `install.sh update`, restarts the service and reloads the widget automatically. The installer log and result are shown in the widget.

## Install

### Android

**Requirements:** Android 9 (API 28) or newer.

1. Download `NearDrop-android-1.3.3.apk` from the [Android 1.3.3 release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.3.3).
2. Install it (allow installs from this source when Android asks). Install over the old app; your name/settings are kept.
3. Follow the short **Get started** guide (phone name, background receiving, battery). It shows on a fresh install only.
4. Update later from **Settings → App → About → Check update** or install the new APK over the old one. On Xiaomi phones with HyperOS 3, allow **Show in status bar** for NearDrop to see requests, progress and arrivals in the Hyper Island.

### Linux (PC)

**Requirements:** Linux with Python 3, systemd user services, `curl`, and DMS or Dux 2.x with plugins. `firewalld` is optional: `install.sh` opens `8787/tcp` and `8787/udp` when active; open them yourself with other firewalls (e.g. `sudo ufw allow 8787`).

```bash
tar -xzf NearDrop-linux-1.3.3.tar.gz
cd NearDrop-linux-1.3.3
./install.sh
```

With no argument, `./install.sh` opens a menu. Commands: `install`, `update`, `plugin`, `status`, `doctor`, `restart`, `logs`, `firewall`, `uninstall`.

Everything is configured from the **NearDrop DMS/Dux bar widget**: click the pill and use the **Send**, **Receive** and **Settings** tabs. After installing the plugin: DMS Settings → Plugins → Scan for Plugins, enable **NearDrop**. `neardropctl` remains the CLI fallback. More details are in `pc/README.md`, inside the release archive.

## Trust and send

1. Both devices on the same Wi-Fi network. Avoid guest networks with client isolation.
2. **Phone → PC:** on the phone pick files, choose the PC in **Known devices** / nearby devices, and send. The PC pill shows `?` and the popout **Receive** tab shows **Allow once**, **Deny**, **Always trust**.
   - **Allow once**: this request only.
   - **Deny**: rejects this request without blocking the device; it can ask again.
   - **Always trust**: whitelist the device and return a trust token; future sends go directly.
   - **Block this device**: only shown after the same device sent more than 3 requests in 5 minutes; blacklists the device and refuses its incoming transfers.
3. **PC → phone:** in the widget **Send**, add files/a folder, pick a nearby phone and tap **Send**. The phone shows **Allow once / Always trust / Deny** if the PC is not trusted (plus **Block this device** for repeat requests); after **Always trust** the PC saves the token and sends directly next time.
4. **Quick send on PC:** right-click → **Send with NearDrop** or drag & drop onto the pill/Send card; files are staged, then one tap sends to the selected phone.
5. **Folders:** zipped on send, extracted into their own folder on the receiver (zip-slip safe); the zip is kept if extraction fails.

## How it works

- **Discovery** — UDP broadcast on port 8787 (`NEARDROP_DISCOVER_V1` / `NEARDROP_HELLO_V1`), `kind: "pc"` or `"android"`; Android replies carry a session token. `/v1/info` reports protocol `2`.
- **Requests** — `POST /v1/request` returns blocked (`{ok:false,status:"blocked",error:"blocked"}`), allowed + trust token for trusted devices, or pending with an id. `GET /v1/request?id=…&device=…` returns the decision and token when allowed. Receivers show **Allow once**, **Always trust** and **Deny**; **Block** appears only after more than 3 requests from the same device within 5 minutes.
- **Transfers** — `POST /v1/transfer` authenticates with the trust token issued by the receiver, or with `X-NearDrop-Request` for an approved request. Blocked devices get HTTP 403 `blocked`. `X-NearDrop-Archive: folder` marks a zipped folder.
- **Pairing removed** — `POST /v1/pair` and the old admin code endpoint answer HTTP 410 `pairing_removed`.
- **Text to PC clipboard** — `POST /v1/clip` with JSON `{text}` (1 to 20000 characters) and the same device headers as `/v1/prepare` (`X-NearDrop-Device`, `X-NearDrop-Token`); `GET /v1/clip` returns `{seq, text, from, at, history}` (last 10). `status.clip` has the latest text. The daemon copies the text to the Linux clipboard with `wl-copy`, `xclip` or `xsel` when available.
- **PC widget / admin API** — loopback endpoints under `/v1/admin/` (`status`, `nearby`, `queue`, `send`, `request`, `trust`, `pick_files`, `pick_send_folder`, `pick_folder`, `open`, `name`, `receive_dir`, `update/check`, `update/beta`, `experimental`, `experiment`, `update/install`, `plugin/reload`, `appearance`, `pill`, `file`, `hold`). `POST` requires `Content-Type: application/json` and a local `Origin`; other requests get 415 / 403. The widget polls status every 650 ms (faster while a request or update is active).
- **Android receiver** — local HTTP server on a random port plus NFC HCE for tap-to-share; checks the incoming blacklist first, then trust tokens, then approved requests; extracts folder archives into `Download/NearDrop/<folder>`.
- **Beta channel** — **Receive beta versions** on Linux (widget Settings → About & version → Update and version settings, or `neardropctl beta on|off`). On Android the beta toggle was removed from About in 1.3.3; the saved preference still decides the channel. Beta builds use tags like `android-v1.2.7-beta.1` / `linux-v1.2.7-beta.1` and are marked **pre-release** on GitHub. With the option off, the updater ignores them (pre-release flag or `-beta` / `-rc` suffix), so stable users never get a beta. With it on, the newest build wins: `1.2.7-beta.2` > `1.2.7-beta.1` > `1.2.6`, and the final `1.2.7` stable beats its betas. A downloaded beta is not auto-installed after the option is turned off.
- **Experimental Features (Labs)** — off by default. Android: Settings → System → **Experimental features**; Linux: widget Settings → Updates, `neardropctl experimental [on|off]` and `neardropctl experiment <id> [on|off]` (or `POST /v1/admin/experimental`, `/v1/admin/experiment`; `status.experiments` lists items, flags and active ids). Every experiment has its own flag, described known bugs and **Report a bug**. Kill switch: after 2 startup crashes in a row (Android crash guard) every experiment flag turns off with a notice, and the remote [`experiments.json`](experiments.json) list (`{"disabled": ["device_tab"]}`) disables an experiment for everyone (Linux also refuses to turn it back on while listed). First experiment: `device_tab` adds a **Device** tab preview on Android and Linux.
- **Feedback** — **Report a bug** on each experiment (Android and Linux) and **Send beta feedback** on Linux (About & version, shown on beta builds or when the beta channel is on) build a report with version, build, channel, experiment and device info. Android About no longer shows a feedback card in 1.3.3. It opens a prefilled GitHub issue with the existing `bug` label or copies the report to the clipboard. Nothing is sent without your confirmation.
- **Updates** — GitHub `android-v` (Android app) and `linux-v` (PC daemon) releases and the beta channel above (`X.Y.Z-beta.N` pre-releases).

## Privacy

- Everything stays on the local network. No account, no telemetry, no cloud.
- Blocked devices are refused before any upload. Trusted devices use tokens issued by the receiver; unknown devices can only upload after a person chooses **Allow once** or **Always trust**.
- Text shared to a PC is copied to the PC clipboard; the PC service keeps only the last 10 texts in `config.json` so the widget can show the latest one. The old Android clipboard accessibility service is removed.
- Online requests only for update checks (GitHub), cached 24 h on the PC.
- No Bluetooth. Normal discovery runs on local Wi-Fi only. The optional Wi-Fi Direct experiment asks for Nearby devices on Android 13+ (Location only on Android 12 and older); it is never used for anything else. Other devices see this phone on any tab while NearDrop is open, or in the background while Background mode is on.

## Versioning

Versions use `X.Y.Z`, or `X.Y.Z-beta.N` for betas; Android `versionCode` increments each release. Releases are split by platform: `android-vX.Y.Z` and `linux-vX.Y.Z` (future Windows: `pc-windows-vX.Y.Z`). The Android updater reads `android-v` tags; the Linux updater reads `linux-v` tags. Beta releases are marked pre-release on GitHub and only appear with **Receive beta versions** on. The current stable releases are **Android 1.3.3** and **Linux 1.3.3**.

## Roadmap

- [x] Android app, Linux service and DMS widget
- [x] 1.0.0–1.0.4: clean platform releases, widget-only PC controls, Allow / Deny, Material 3 Expressive Android app, draggable tabs
- [x] 1.2.0: trusted/blocked model (whitelist/blacklist), Allow once / Always trust / Block, reset old paired list, rewritten DMS/Dux 2.x widget with bounded animated pill and stacked-card popout, quick send menus + drag & drop, folder zip/extraction, Android alignment
- [x] 1.2.1 (Linux): Send/Receive/Settings tabs, one-click update with automatic reload and atomic plugin install, star animations
- [x] 1.2.2: Android Hyper Island (Super Island) support on Xiaomi HyperOS 3, Linux Hyper Island overlay removed
- [x] 1.2.3 (Android): Hyper Island request redesign — NearDrop badge with a "Wants to send" collapsed text, Material 3 Expressive expanded card with tonal pills and accent border
- [x] 1.2.4 (Android + Linux): smaller Hyper Island request with the official white NearDrop mark and "NearDrop request" text, sender and size on both sides, Deny on Android and Linux, Block only after more than 3 requests in 5 minutes
- [x] 1.2.6 (Android + Linux): beta update channel, Experimental Features (Labs) off by default with crash guard and remote kill switch, feedback via prefilled GitHub issue or clipboard, first experiment: Device tab preview
- [x] 1.3.0 (Android + Linux): Get started setup guide, dedicated Updates screen, grouped searchable Settings, text from Android to PC clipboard (`/v1/clip`), easier sharing and received file Open, `neardropctl nearby` / `send --to` / `clip`, ufw and installer fixes, bug fixes
- [x] 1.3.1 (Android + Linux): About + Version merged, richer Personalization (presets, accent presets and custom hue, background level, corner roundness, glow, tab transitions, reduce motion, Linux appearance fields), new aurora / sheen / press / logo animations
- [x] 1.3.2-beta.1 (Android + Linux): Updates screen removed, Check updates button in the Version card, collapsible Update and version settings dropdown, first-run Device check with capabilities summary, bottom navigation highlight removed, Experimental (Labs) Wi-Fi Direct on Android
- [x] 1.3.3 (Android + Linux): Settings sub-pages as full pages with Back and no Done buttons, Personalization sub-menus (Colors, Haptics, Animations with Star rendering / Other animations, Effects), simpler Performance (Use high refresh rate only, Device capabilities with Report a problem), simplified About with an Update available panel (Update now / Update later), Island and Experimental features rows, Linux version aligned
- [ ] More Wi-Fi Direct / Bluetooth sharing work after the Android experiment
- [ ] Windows companion (not started)
- [ ] Linux packages for all distros
- [ ] Next platforms (to be decided)

## Credits

- Material 3 Expressive components from Jetpack Compose Material 3 (`androidx.compose.material3`, Apache 2.0) and Dux/DMS QML components.

---

Made by [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
