# NearDrop for Fedora (Niri + DMS)

This folder holds the PC side of NearDrop:

- `neardropd`: a small service (Python 3, standard library only) that runs on
  your PC and receives photos and files from the NearDrop Android app over
  your local Wi-Fi. It also shares the PC clipboard with the phone (`wl-paste`
  / `wl-copy` from `wl-clipboard`, with a fallback to `dms cl copy` to write).
- `neardropctl`: a command line helper to show the status, the pair code,
  rename the PC or unpair a phone.
- `dms-plugin/NearDrop`: the NearDrop **V2** widget for Niri/DMS. The bar
  pill is completely hidden at rest and spawns only for a reception (animated
  capsule: progress ring, percent, speed, sheen). The daemon reveals the pill
  immediately when a transfer starts (via DMS IPC `widget reveal`) and resets
  it when idle, so fast sends no longer miss the pill. Its popout is a full control
  center with three tabs: **Live** (big animated ring, speed, files), **Pair**
  (6-digit code, new code, copy, rename the PC, paired phones with unpair) and
  **Files** (recent files with thumbnails, open, open folder).
- `install.sh` / `uninstall.sh`: install or remove everything for your user
  (no root needed, except for the firewalld rule).

## How it works

1. Both devices are on the same Wi-Fi network (LAN).
2. The phone finds the PC by UDP broadcast on port 8787, or you type the PC's
   IP address in the app.
3. You pair once: the widget in DMS shows a 6-digit code, you type it in the
   app. The PC gives the phone a secret token and picks a new code.
4. When you swipe up in the share screen, the app uploads the files over HTTP
   to the PC, one file after the other (never in parallel). The PC saves them in
   `~/Pictures/NearDrop` (or `~/Images/NearDrop` on recent Fedora).
5. While files arrive, the capsule spawns in the bar with a progress ring,
   percentage, file counter and speed. When the last file of the batch is saved,
   the ring fills, flashes and bursts, then the capsule collapses and nothing
   stays in the bar. The popout stays usable for a few minutes after opening it
   (Live / Pair / Files tabs).
6. You get ONE DMS notification for the whole batch (with Open / Open Folder
   buttons for single photos), not one per file.
7. The Android app uses a full AMOLED theme with Liquid Glass (blur, color
   vibrancy and lens refraction over a dark aurora backdrop). It has three tabs:
   **Send** (pick any files and send them directly with live progress and
   history), **Clipboard** (shared clipboard, manual copy/send, history) and
   **Devices** (pair, rename, choose the destination).
8. Shared clipboard: the daemon exposes `GET /v1/clip` and `POST /v1/clip`
   (authenticated with the paired phone token). It keeps the latest 20 clips in
   memory only. On the phone, the optional **NearDrop clipboard sync**
   accessibility service copies text both ways in the background while the
   screen is on; clips flagged as passwords/OTP by apps are ignored.
9. NearDrop appears in every share menu: any file type (`*/*`), multiple
   files, text shared from other apps, and the text selection menu
   (`PROCESS_TEXT`). Text shares go to the PC clipboard.

Wi-Fi Direct is possible with your Wi-Fi card (it supports P2P client, GO and
device modes), but NetworkManager does not manage P2P links well. The LAN mode
works on every Wi-Fi network and is used first.

Note: the invisible-at-rest pill uses the DMS `visibilityCommand` feature
(current DMS 2.x). On an older DMS the pill stays in the bar, but the
animations and the popout still work.

## Install and update

Requirements: Fedora Workstation (Python 3 is already there), `curl`, and DMS
(DankMaterialShell) running on Niri or any other Wayland compositor.

Unpack the release archive, then run the manager:

```bash
tar -xzf NearDrop-pc-0.4.0.tar.gz
cd NearDrop-pc-0.4.0
./install.sh
```

Coming from SimpleDrop: `./install.sh install` removes the old SimpleDrop service, binaries and DMS plugin first. Old config and received files are kept.

With no argument, `./install.sh` opens a menu:

```
1) Install / update   -> NearDrop 0.4.0 (keeps settings and files)
2) Status and versions
3) Full check (doctor)
4) Restart the service
5) Show service logs
6) Reinstall the DMS plugin
7) Open the firewall (8787 tcp/udp)
8) Uninstall (keeps settings and files)
9) Quit
```

The same actions exist as commands for scripts:

```bash
./install.sh install      # install or update everything
./install.sh update       # update to this folder's version and restart the service
./install.sh status       # versions: folder, installed files, running service, plugin
./install.sh doctor       # full check: versions, service, plugin, firewall
./install.sh restart
./install.sh logs
./install.sh plugin
./install.sh firewall
./install.sh uninstall
```

The installer puts:

- `~/.local/bin/neardropd` and `~/.local/bin/neardropctl`
- `~/.config/systemd/user/neardropd.service` (enabled and started)
- the DMS plugin in `~/.config/dms/plugins/NearDrop` (DMS 2.x) and/or
  `~/.config/DankMaterialShell/plugins/NearDrop` (older DMS)
- opens ports `8787/tcp` and `8787/udp` in firewalld if it is active

Then in DMS:

1. Settings → Plugins → Scan for Plugins.
2. Enable **NearDrop**.
3. Add it to your DankBar (or dock).

## Check the version

On the PC:

```bash
neardropctl status          # first line: NearDrop 0.4.0 - <name> (neardropctl 0.4.0)
neardropctl version         # client and running service versions
neardropd --version         # version of the installed binary
./install.sh status           # folder, installed files, running service and plugin
./install.sh doctor           # tells you if an old service still runs
```

On the phone: open the NearDrop app, the footer shows
`NearDrop V0.4.2 for Android`.

NearDrop 0.4.0 renamed the protocol strings to `NEARDROP_*` and the HTTP
headers to `X-NearDrop-*`. Android and PC must both run 0.4.0 or newer to talk
to each other; an old SimpleDrop install cannot connect to NearDrop.

## Shared clipboard

The Android Clipboard tab is hidden for now (0.4.2) and will come back later.
The PC side stays ready.

- PC → phone: copy text on the PC (or run `printf 'hello' | wl-copy`). On the
  phone open **NearDrop → Clipboard** and tap **Copy to phone**, or enable
  **NearDrop clipboard sync** under **Enable auto sync** to get it
  automatically in the background.
- Phone → PC: copy text on the phone, then tap **Send phone clipboard to PC**
  in the Clipboard tab (or let auto sync send it). The text is written to the
  PC clipboard with `wl-copy`.
- The daemon needs `wl-clipboard` for reading and writing the PC clipboard
  (`sudo dnf install wl-clipboard`). Without it, writing falls back to
  `dms cl copy` and reading the PC clipboard is disabled.
- History: `GET /v1/clip` returns the current text plus the last 20 clips
  (in memory, cleared on service restart).

## Android app (0.4.2)

- Liquid Glass interface (AndroidLiquidGlass Backdrop) with AMOLED background.
- Three tabs: Send, Receive and Settings. Devices and pairing live in Settings.
- Top light with stars pulled upward across the whole width (Receive tab and swipe-to-send); the photo is sucked up into the light on send. Settings is a grid of square tiles (Appearance, Send animation, Devices, Experience, Updates, About); the Send animation tile has speed, star count and suction force sliders plus a Preview button.
- In-app file sharing directly from the Send tab (any file type, progress,
  speed, success screen, recent sends).
- NearDrop in every share menu, including text shares and the text selection
  menu. Lots more haptics everywhere (tabs, pickers, swipe threshold, send,
  success, copy, errors).
- Shared clipboard with optional background accessibility service.
- Widget bug fixes: pill appears at the start of the transfer, done animation
  plays even when the pill spawns after a fast send, and capsule scale jitter
  was removed.

## Pair and send

1. The widget is hidden when idle. To pair a new phone, click the capsule
   while a transfer runs or right after it (the done capsule stays about 4 s),
   then open the **Pair** tab: the 6-digit code is there, with **New code**,
   **Copy code**, **Rename** and **Unpair**. You can also use
   `neardropctl code` or `neardropctl status` in a terminal.
2. On the phone: open NearDrop → **Settings → Devices → Pair a PC**.
   Pick your PC in the list (or open **Enter the PC address manually** and type
   its IP address) and type the 6-digit code.
3. In the gallery or any app: share files (or text) with NearDrop and swipe
   up. You can also open NearDrop → **Send** → **Choose files**, then pick your
   PC or an Android phone in the send flow.
4. The files land in `~/Pictures/NearDrop`. The widget shows the progress
   (count, percentage, speed), plays a small animation at the end, and ONE
   notification pops up for the whole batch.

If the PC does not appear in the phone's list, check that both devices are on
the same Wi-Fi (not a guest network with client isolation), then type the PC
address shown in the widget (for example `192.168.1.20`).

## Commands

```bash
neardropctl status          # status, address, pair code, paired phones, recent files
neardropctl code            # new pair code
neardropctl name "ROG Strix"  # rename this PC (shown on the phone)
neardropctl unpair "Xiaomi 13T"
systemctl --user status neardropd
journalctl --user -u neardropd -f
```

Config and paired tokens: `~/.config/neardrop/config.json` (mode 600).
Received files: `~/Pictures/NearDrop`.

## Uninstall

```bash
cd pc
./uninstall.sh
```

This keeps the config and the received files. To remove the firewalld rule:
`sudo firewall-cmd --permanent --remove-port=8787/tcp --remove-port=8787/udp && sudo firewall-cmd --reload`.

## Protocol (v1)

- UDP 8787 discovery: the phone sends `NEARDROP_DISCOVER_V1`; the PC answers
  `NEARDROP_HELLO_V1 {"name":...,"id":...,"port":8787,"proto":1}`.
- `GET /v1/info`: PC name and id.
- `POST /v1/pair` `{"code","device_name","device_id"}`: returns the token and
  the PC id/name.
- `POST /v1/transfer` with headers `X-NearDrop-Device`, `X-NearDrop-Token`,
  `X-NearDrop-Name` (base64 file name), `X-NearDrop-From` (base64 phone
  name), `X-NearDrop-Mime`, and the raw file as body (fixed length or chunked).
  Optional batch headers for a phone sending several files in a row:
  `X-NearDrop-Batch` (id), `X-NearDrop-Batch-Index` (1..N),
  `X-NearDrop-Batch-Total` (N), `X-NearDrop-Batch-Bytes` (total bytes).
  The answer includes the saved name, size and `server_name` (so the phone
  picks up a rename made on the PC).
- Admin (loopback only): `GET /v1/admin/status` (also returns `transfer`:
  active file, index/total, percent, overall_percent, speed in bytes/s;
  `last_done`: last finished batch for the widget animation; `ui_hold`),
  `GET /v1/admin/pill` (200 while the bar pill must exist, 404 otherwise),
  `POST /v1/admin/hold` `{"seconds"}` (keeps the pill alive while the popout
  is open), `POST /v1/admin/code`, `POST /v1/admin/unpair`,
  `POST /v1/admin/name`.
