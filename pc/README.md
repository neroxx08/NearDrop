# NearDrop for Linux (PC)

Current PC version: **1.0.2** (Linux release `linux-v1.0.2`). The PC side is a background service, a command
line fallback, a borderless **receive overlay** and a DMS/Dux **bar widget** that is the control surface.
There is no separate PC settings app any more: all settings live in the widget. It works on
Fedora Workstation (Niri + DankMaterialShell / Dux Shell) and was checked on
Ubuntu 24.04.

There are **no desktop notifications** and **no browser**: the daemon never
calls `notify-send` or DMS notifications, and there is no web UI. When files
arrive, a separate overlay process dims the screen and plays the receive
animation at 60 fps. The widget keeps the dark NearDrop identity (no Liquid
Glass on the PC) and shares accent colours, star density and animation speed
with the overlay.

This folder holds the PC side of NearDrop:

- `neardropd`: a small service (Python 3, standard library only) that runs on
  your PC and receives photos and files from the NearDrop Android app over
  your local Wi-Fi. It also discovers nearby Android phones for PC → phone
  sending, stores the appearance settings, sends the "Ready to receive…"
  overlay signal and handles **in-app updates** (check GitHub, download and
  install the latest `linux-v` release). Clipboard support was removed for now.
- `neardropctl`: a command line fallback to show the status, the pair code,
  rename the PC, unpair a phone, read or change the save folder
  (`neardropctl folder [path]`) or check for updates
  (`neardropctl check-update`).
- `neardrop-overlay`: the native receive overlay (Python 3 + PyGObject + GTK3 +
  Cairo). On Wayland it uses gtk-layer-shell so it is a layer-shell surface,
  not a normal window: it covers the screen, dims the desktop underneath and
  stays out of the task bar. Without gtk-layer-shell it falls back to an
  undecorated fullscreen window. Besides receiving, it shows **Ready to
  receive…** with a fade in/out when a paired phone is about to send to this
  PC.
- `dms-plugin/NearDrop`: bar widget and full popout for DankMaterialShell /
  Dux Shell: **Receive**, **Send**, **Devices**, **Settings**, with a small
  settings page (`NearDropSettings.qml`) for the service port.
- `install.sh` / `uninstall.sh`: install or remove everything for your user
  (no root needed, except for the firewalld rule). The installer asks the
  system package manager to install GTK3 / PyGObject when they are missing,
  and tries to install `gtk-layer-shell` for the borderless overlay.

## What is new in 1.0.2

### Widget rewritten from scratch

- `NearDropWidget.qml` was rewritten cleanly (still QML / Qt Quick, the only
  language DMS executes) instead of patching the old 2800-line file. The four
  tabs, appearance, in-app updates, drag & drop, stars, bar pills and the
  **Ready to receive…** state are all kept.
- **Fixes:**
  - Empty / broken popout: tab labels overlapped and cards sat on top of each
    other because children used anchors inside `Row`/`Column` (Qt disables
    those positioners) and a rename row bound its width to its own Row
    (polish loop). All positioners now only contain plain, fixed-size items;
    every row is laid out with explicit wrappers.
  - Black or transparent panels, gradients and rows: `rgba(...)` CSS strings
    are not valid Qt colour values. Translucent colours now come from
    `Qt.rgba()` (`QColor`); a CSS helper is kept only for the Canvas stars.
  - Receive ring was drawn off-centre; it now sits in a centred 150 px box.
  - Popout content reports both `height` and `implicitHeight`, so
    `PluginPopout` sizes the popout correctly.
  - Inline buttons now put their icon + label inside their own content row
    (the old `PillButton` left consumer children unanchored at 0,0).
- **Checked** in a real Qt Quick 6.8 runtime (offscreen) with DMS API stubs
  and the real daemon: 37 checks pass, zero QML warnings/errors, screenshots
  of all tabs, bar pills and the offline / preparing / sending / done states;
  real send to a fake Android phone; update check against a fake release
  server. It was not loaded in a live DMS/Dux session here.

## What is new in 1.0.1

### One place for everything: the DMS widget

The separate GTK settings window (`neardrop-app`, `neardrop-ui`, menu entry
and icon) is removed; `./install.sh update` deletes the old files. The widget
popout now has four tabs:

- **Receive** — animated ring, speed, received/total size, file counter, done
  state with stats, **Show in folder**, **Send files**, recent files list
  (click to open).
- **Send** — lists nearby Android phones on the same Wi-Fi (discovered over
  UDP, refreshed while the tab is open), lets you select one, add files with
  the system file picker (`zenity`, `kdialog` or a GTK fallback) **or drag
  and drop** them on the card, then starts the send. A starry canvas animation
  plays only inside the widget while files upload with live progress; the
  phone accepts them through its normal receiving server, no extra setup.
- **Devices** — pairing code in six boxes, **Copy code** / **New code**, PC
  info, inline rename, paired phones with **Unpair** (click twice to confirm).
- **Settings** — everything that used to be in the PC app plus appearance:
  - **Updates**: automatic check when the service starts (cache 24 h), **Check
    now**, red dot on the Settings tab and on the bar pill when an update is
    available, **Install update** (downloads the `linux-v` `.tar.gz`, checks
    every archive path, runs `install.sh update`, settings and received files
    are kept, the service restarts).
  - **This PC**: rename, pair code, save folder with **Change** (folder
    picker) and **Open**, address and service info.
  - **Appearance**: theme Dark / Light / System, accent colour Ocean / Violet
    / Emerald / Sunset, animation speed Slow / Normal / Fast and star density
    Few / Normal / Many. Accent, speed and stars apply to the receive overlay
    and to the widget animations; the theme applies to the widget palette.
  - **Paired phones** with **Unpair**.
  - The CLI fallback is `neardropctl`.

The bar pill shows **Received** with a green check after a batch and a small
red dot when an update is available.

### "Ready to receive…" overlay when Android selects this PC

When a paired phone picks this PC in **Send → Local**, it sends a best-effort
heartbeat (`POST /v1/prepare` with its paired device headers, every 2 s) and
the daemon immediately opens `neardrop-overlay --waiting`: the same dimmed
overlay with a fade in, the stars, the exact title **“Ready to receive…”**
and the phone name. It closes with a fade out when the phone deselects this
PC, starts the send, switches target or closes the app; the daemon also drops
the state after 6 s without a heartbeat, so a killed app still closes it.
Escape or a click closes it too. When the first file of the batch arrives,
the same overlay switches straight to the receiving animation (no second
overlay is started).

### PC → phone sending

The daemon broadcasts the NearDrop discovery probe on UDP 8787, collects
Android replies (`kind: "android"` with port and session token) and exposes
them in the widget Send tab. Files are uploaded one by one to the phone's
`POST /v1/transfer` with the session token as `X-NearDrop-Token`, with batch
headers so the phone shows and stores the batch like a normal send. The
widget shows progress, speed and a final **Files sent** state.

### Still true from 1.0.0

- **Borderless, dimmed, 60 fps receive overlay** — GTK frame clock, cached
  Pango layouts and dimmed backdrop, frame-time stars/cards/bursts, measured
  60.0 fps under Xvfb with `NEARDROP_OVERLAY_DEBUG=1`. No footer text;
  Escape, space, Enter or a click closes it, and it closes by itself after the
  batch. No notifications.
- **Fast widget polling** — writes each value only when it changes (devices,
  recent files, transfer, update and appearance each have a signature),
  polls every 160 ms while receiving/sending/waiting for a phone, 900 ms on
  Devices, 1200 ms idle; rings are GPU Qt Quick Shapes and percent animates
  locally with a `NumberAnimation`.
- **Clean releases** — `android-v1.0.1` and `linux-v1.0.2` are the only
  releases; old 0.x releases and tags were removed earlier.

Honest note: the QML was checked with `qmllint` (with stub modules for the DMS
API) and its daemon endpoints were exercised against a test daemon, but it has
not been loaded inside a live DMS/Dux session on this machine. The overlay
(waiting + receive + cancel fade) was tested under Xvfb against real HTTP
calls; the layer-shell path needs a real Wayland session and the folder/file
picker dialogs need a normal desktop (tested with a fake `zenity` in `PATH`).

## How it works

1. Both devices are on the same Wi-Fi network (LAN).
2. The phone finds the PC by UDP broadcast on port 8787, or you type the PC's
   IP address in the app.
3. You pair once: the DMS widget (**Devices** or **Settings**), `neardropctl
   code` or `neardropctl status` shows a 6-digit code; you type it in the
   Android app. The PC gives the phone a secret token and picks a new code.
4. **Phone → PC**: when you send from the phone (Send → Local → Send), the
   app uploads the files over HTTP to the PC, one file after the other (never
   in parallel). The PC saves them in the save folder (`~/Pictures/NearDrop`
   by default, or whatever you picked in the widget).
5. As soon as the first upload of a batch starts, the daemon launches
   `neardrop-overlay` (or hands over from an existing waiting overlay). The
   overlay dims the screen and shows stars across the bottom, then each file
   landing one by one with the live pill. The DMS pill and `neardropctl
   status` show the progress and recent files.
6. **PC → phone**: in the widget **Send** tab, pick a nearby Android phone,
   add files (picker or drag & drop) and tap **Send**. The daemon uploads to
   the phone's receiver; the phone stores the files in its Pictures / Movies /
   Download NearDrop folders like any received file.
7. No desktop notification is sent for the batch.
8. NearDrop appears in every Android share menu: any file type (`*/*`),
   multiple files, text shared from other apps, and the text selection menu.

## Install and update

Requirements: Linux with Python 3, systemd user services, `curl` (used by the
installer health checks). The receive overlay needs GTK3 and PyGObject
(`python3-gi`, `python3-gi-cairo`, `gir1.2-gtk-3.0` on Debian/Ubuntu; the
installer tries to install them with `apt`, `dnf`, `pacman` or `zypper` when
they are missing and may ask for your sudo password). Optional:
`gtk-layer-shell` for the borderless dimmed overlay on Wayland. No browser,
Chromium or clipboard tool is needed. DMS / Dux Shell with the NearDrop plugin
is needed for the settings widget.

Unpack the release archive, then run the manager:

```bash
tar -xzf NearDrop-linux-1.0.2.tar.gz
cd NearDrop-linux-1.0.2
./install.sh
```

To update later, open the DMS widget → **Settings → Check now → Install
update**; or unpack a newer `linux-v` archive and run `./install.sh update`.
Your settings, appearance and received files are kept.

Coming from 0.9.3 or older: install 1.0.x once by hand from the archive
(`./install.sh update`); from 1.0.0 on, later Linux releases install from the
widget (the automatic check runs when the service starts). Upgrading from
1.0.0 removes `neardrop-app`, `neardrop-ui`, the menu entry and the icon, keeps
your config and folder, and updates the DMS plugin to the new widget.

With no argument, `./install.sh` opens a menu:

```
1) Install / update   -> NearDrop 1.0.2 (keeps settings and files)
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
./install.sh doctor       # full check: versions, service, overlay, plugin, firewall
./install.sh restart
./install.sh logs
./install.sh plugin
./install.sh firewall
./install.sh uninstall
```

The installer puts:

- `~/.local/bin/neardropd`, `~/.local/bin/neardropctl`,
  `~/.local/bin/neardrop-overlay`
- `~/.config/systemd/user/neardropd.service` (enabled and started)
- the DMS plugin (`plugin.json`, `NearDropWidget.qml`, `NearDropSettings.qml`)
  in `~/.config/dms/plugins/NearDrop` and/or
  `~/.config/DankMaterialShell/plugins/NearDrop`
- opens ports `8787/tcp` and `8787/udp` in firewalld if it is active

It also removes the old `~/.local/share/neardrop/ui/` web app folder, the old
`neardrop-app` / `neardrop-ui` binaries and the old menu entry/icon from
previous versions. After installing the plugin, open DMS Settings → Plugins →
Scan for Plugins and enable **NearDrop** in your bar (or reload DMS if it was
already listed).

## Open the NearDrop widget

Click the **NearDrop** pill in the DMS/Dux bar. Everything is in the popout:
Receive, Send, Devices and Settings (PC name, pair code, save folder, paired
phones, updates and appearance). There is no separate settings window; the
small DMS plugin settings page only holds the service port (default `8787`).

## Check the version

On the PC:

```bash
neardropctl status          # first line: NearDrop 1.0.2 - <name> (neardropctl 1.0.2)
neardropctl version         # client and running service versions
neardropd --version         # version of the installed binary
neardrop-overlay --version  # version of the overlay
./install.sh status         # folder, installed files, running service, overlay and plugin
./install.sh doctor         # tells you if an old service still runs or a file is missing
```

On the phone: open the NearDrop app, the version is shown in **About** or the
footer (`NearDrop V1.0.1 for Android`).

NearDrop 0.4.0 renamed the protocol strings to `NEARDROP_*` and the HTTP
headers to `X-NearDrop-*`. Android and PC must both run 0.4.0 or newer to talk
to each other; an old SimpleDrop install cannot connect to NearDrop. PC 1.0.2
keeps the same protocol and works with Android 0.8.x, 0.9.x, 1.0.0 and 1.0.1
(the "Ready to receive…" signal needs Android 1.0.1). Android and Linux are
published as separate releases with their own tags: `android-v1.0.1` and
`linux-v1.0.2` (Windows will use `pc-windows-v` when it exists).

## Pair and send

1. To pair a new phone, click the DMS pill → **Devices** (or **Settings**),
   or run `neardropctl code` / `neardropctl status`.
2. On the phone: open NearDrop → **Settings → Devices → Pair a PC**.
   Pick your PC in the list (or open **Enter the PC address manually** and type
   its IP address) and type the 6-digit code.
3. **Phone → PC**: on the phone open **Send**, tap **Pick Files**, choose one
   or several files. On the **Local** tab pick your PC; the PC overlay opens
   with **Ready to receive…** as soon as the PC is chosen. Tap **Send**: the
   files are pulled up by the star animation, then sent to your PC.
4. **PC → phone**: in the DMS widget open **Send**, tap **Scan** if needed,
   select your Android phone, add files with **Add files** or drag & drop
   them on the starry card, then tap **Send**. Accepting files from the PC
   needs no setup on the phone.
5. The files land in the save folder (`~/Pictures/NearDrop` by default). On the
   PC, the overlay dims the screen and shows the stars and the files arriving
   one by one for phone → PC; the DMS popout and `neardropctl status` show the
   progress and recent files. No desktop notification is sent.

If the PC does not appear in the phone's list, check that both devices are on
the same Wi-Fi (not a guest network with client isolation), then type the PC
address shown in the DMS widget **Settings** or by `neardropctl status`. For
PC → phone, open NearDrop on the Android phone (Receive tab or Background
mode) and keep both devices on the same Wi-Fi.

## Commands

```bash
neardropctl status               # status, address, pair code, paired phones, recent files
neardropctl code                 # new pair code
neardropctl name "ROG Strix"     # rename this PC (shown on the phone)
neardropctl folder               # show the save folder
neardropctl folder ~/Downloads/ND  # change the save folder
neardropctl unpair "Xiaomi 13T"
neardropctl check-update         # ask the service to check GitHub for a linux-v release
systemctl --user status neardropd
journalctl --user -u neardropd -f
```

Config and paired tokens: `~/.config/neardrop/config.json` (mode 600; also
holds the appearance settings).
Received files: `~/Pictures/NearDrop` by default (see `neardropctl folder`).

## Uninstall

```bash
./uninstall.sh
# or, from the unpacked archive:
./install.sh uninstall
```

This removes the binaries (`neardropd`, `neardropctl`, `neardrop-overlay`,
plus the old `neardrop-app`/`neardrop-ui` if still present), the systemd unit
and the DMS plugin. It keeps the config and the received files. To remove the
firewalld rule:
`sudo firewall-cmd --permanent --remove-port=8787/tcp --remove-port=8787/udp && sudo firewall-cmd --reload`.

## Protocol (v1)

- UDP 8787 discovery: the phone sends `NEARDROP_DISCOVER_V1`; the PC answers
  `NEARDROP_HELLO_V1 {"name":...,"id":...,"port":8787,"proto":1}`.
  An Android phone on its Receive tab (or in Background mode) answers the
  same probe with `kind: "android"`, `port`, `token` and `id`; the PC uses
  that reply for PC → phone sending.
- `GET /v1/info`: PC name and id.
- `POST /v1/pair` `{"code","device_name","device_id"}`: returns the token and
  the PC id/name.
- `POST /v1/prepare` (paired device headers `X-NearDrop-Device`,
  `X-NearDrop-Token`) `{"active": true|false}`: heartbeat for the "Ready to
  receive…" overlay; the PC forgets it after 6 s without a beat.
- `POST /v1/transfer` with headers `X-NearDrop-Device`, `X-NearDrop-Token`,
  `X-NearDrop-Name` (base64 file name), `X-NearDrop-From` (base64 phone
  name), `X-NearDrop-Mime`, and the raw file as body (fixed length or chunked).
  Optional batch headers for a phone sending several files in a row:
  `X-NearDrop-Batch` (id), `X-NearDrop-Batch-Index` (1..N),
  `X-NearDrop-Batch-Total` (N), `X-NearDrop-Batch-Bytes` (total bytes).
  The answer includes the saved name, size and `server_name` (so the phone
  picks up a rename made on the PC). PC → phone sends use the same endpoint
  and headers on the phone's receiver, with the discovery session token.
- Clipboard endpoints (`/v1/clip`) were removed in 0.9.3.
- In-app updates are handled by the daemon (it reads
  `https://api.github.com/repos/neroxx08/NearDrop/releases`, picks the newest
  stable `linux-v` release with a `.tar.gz` asset, checks that the download
  URL is a GitHub release URL, checks every archive path before extracting and
  runs `install.sh update`). The check runs automatically when the service
  starts (result cached for 24 h) and when the widget asks for **Check now**.
- Admin API (loopback only, `127.0.0.1` / `::1`; there is no `/ui` web app):
  - `GET /v1/admin/status`: full state, including `transfer` (active file,
    index/total, percent, overall_percent, speed in bytes/s), `last_done`
    (last finished batch for the receive animation), `recent`, `devices`,
    `receive_dir`, `appearance`, `update`, `prepare` and `send`.
  - `GET /v1/admin/pill` (200 while the bar pill must exist, 404 otherwise),
    `POST /v1/admin/hold` `{"seconds"}`.
  - `GET /v1/admin/file?path=...` → a received file inside the receive folder
    (paths outside are refused).
  - `POST /v1/admin/receive_dir` `{"path"}` → change the save folder (created
    if needed, must be writable).
  - `POST /v1/admin/code`, `POST /v1/admin/unpair` `{"id"}`,
    `POST /v1/admin/name` `{"name"}`.
  - `POST /v1/admin/open` `{"path"?}` (opens the receive folder or a file in
    it with `xdg-open`/`gio`).
  - `POST /v1/admin/appearance` `{"theme"?, "accent"?, "speed"?, "stars"?}`.
  - `POST /v1/admin/pick_files` / `POST /v1/admin/pick_folder` → open a
    native picker (`zenity`, `kdialog`, then a PyGObject GTK3 fallback);
    `pick_folder` also applies the chosen folder as the save folder.
  - `GET /v1/admin/nearby?refresh=1` → nearby Android phones (id, name, host,
    port, session token). `POST /v1/admin/send` `{"files": [...], "device":
    {...}}` → start a PC → phone send; progress is in `/v1/admin/status`
    under `send`.
  - `POST /v1/admin/update/check` (force a GitHub check) and
    `POST /v1/admin/update/install` (download and run the update).
