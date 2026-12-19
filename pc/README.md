# NearDrop for Linux (PC)

Current PC version: **1.0.0** (Linux release `linux-v1.0.0`). The PC side is a background service, a command
line tool, a native GTK3 **settings window**, a borderless **receive overlay**
and a DMS/Dux **bar widget** that is the main control surface. It works on
Fedora Workstation (Niri + DankMaterialShell / Dux Shell) and was checked on
Ubuntu 24.04.

There are **no desktop notifications** and **no browser**: the daemon never
calls `notify-send` or DMS notifications, and there is no web UI. When files
arrive, a separate overlay process dims the screen and plays the receive
animation at 60 fps.

This folder holds the PC side of NearDrop:

- `neardropd`: a small service (Python 3, standard library only) that runs on
  your PC and receives photos and files from the NearDrop Android app over
  your local Wi-Fi. It saves them in the chosen save folder and launches the
  receive overlay at the start of each batch. Clipboard support was removed
  for now.
- `neardropctl`: a command line helper to show the status, the pair code,
  rename the PC, unpair a phone, read or change the save folder
  (`neardropctl folder [path]`) or open the PC settings window
  (`neardropctl ui`).
- `neardrop-app`: the native PC **settings window** (Python 3 + PyGObject +
  GTK3). Configuration only: PC name, pair code, paired phones, save folder
  with a folder picker, service info, and **in-app updates** (check GitHub,
  download and install the latest `linux-v` release).
- `neardrop-overlay`: the native receive overlay (Python 3 + PyGObject + GTK3 +
  Cairo). On Wayland it uses gtk-layer-shell so it is a layer-shell surface,
  not a normal window: it covers the screen, dims the desktop underneath and
  stays out of the task bar. Without gtk-layer-shell it falls back to an
  undecorated fullscreen window.
- `neardrop-ui`: launcher for the PC settings window; it starts
  `neardrop-app`.
- `dms-plugin/NearDrop`: bar widget and control popout for DankMaterialShell /
  Dux Shell, with a settings page (`NearDropSettings.qml`).
- `assets/`: menu entry (`neardrop.desktop`) and icon (`neardrop.svg`).
- `install.sh` / `uninstall.sh`: install or remove everything for your user
  (no root needed, except for the firewalld rule). The installer asks the
  system package manager to install GTK3 / PyGObject when they are missing,
  and tries to install `gtk-layer-shell` for the borderless overlay.

## What is new in 1.0.0

### In-app updates (Linux)

The **UPDATES** card at the bottom of the settings window checks GitHub for
the newest stable `linux-v` release (draft and pre-release entries are
skipped). It shows the available version and download size; **Install update**
downloads the `.tar.gz` from the official GitHub release URL, checks every
path in the archive before extracting it, runs `install.sh update` (your
settings and received files are kept, the service restarts) and then offers
**Restart settings** to reopen the new version. The **Check for updates**
button is the only online request on the PC side, and it runs only when you
click it. Errors show the reason (for example GitHub unreachable or installer
output). The manual `./install.sh update` route still works.

### Clean 1.0.0 releases

Releases restart on a clean base at 1.0.0: `android-v1.0.0` for Android and
`linux-v1.0.0` for Linux, with old 0.x releases and tags removed. Windows is
not available yet; a future Windows build will use `pc-windows-v`.

### Highlights from 0.9.3

#### Settings-only PC app

Open the settings window with `neardrop-ui`, `neardropctl ui`, `./install.sh ui`
or the **NearDrop** entry in your application menu. It holds only the
configuration:

- **Pair code** — six-box code, **Copy code** and **New code**.
- **This PC** — PC name (sent to the phone after pairing), address and port.
- **Save location** — the folder where received files are stored, with
  **Change folder…** (GTK folder picker) and **Open folder**.
- **Paired phones** — list with **Unpair** (two clicks to confirm).
- **Service** — version, address and commands.

Everything else lives outside the app: receiving, recent files and quick
actions are in the DMS widget, and the receive animation is its own process.
The shared clipboard was removed from the app, the daemon and the widget for
now.

### Borderless, dimmed, 60 fps receive overlay

`neardropd` starts `neardrop-overlay` when a batch begins.

- **Not a window on Wayland** — with `gtk-layer-shell` the overlay is anchored
  to every screen edge on the overlay layer, with an RGBA transparent surface:
  the desktop stays visible and is dimmed. It has no decoration, no task-bar
  entry and does not reserve screen space. Without gtk-layer-shell it falls
  back to a borderless fullscreen window.
- **Smooth animation** — driven by the GTK frame clock (one frame per screen
  refresh). Pango layouts and the dimmed backdrop are cached; stars, cards and
  bursts are frame-time based. Measured **60.0 fps under Xvfb** (software
  rendering) with `NEARDROP_OVERLAY_DEBUG=1`.
- **Content** — title and progress bar, stars rising across the full bottom
  edge over a warm light line, file cards landing one by one with a landing
  glow, thumbnail or extension tile, live incoming-file pill (name, percent,
  speed) and a done state with a green check burst.
- **No footer text** — the old "Press Esc to close" hint is gone. Escape, space,
  Enter or a click still closes it; it also closes by itself after the batch.
- **No notifications** — the animation is the only receive alert.

### DMS / Dux widget rewritten (`dms-plugin/NearDrop`)

- **Bar pill (always visible)** — send icon and `NearDrop` at rest, a live
  progress ring + percentage while files arrive, then a green check with
  `Received` for a few seconds after a batch. Horizontal and vertical bars are
  supported.
- **Popout** — three tabs:
  - **Receive**: animated ring, speed, received/total size, file counter, done
    state with stats, **Show in folder**, **Open settings**, recent files list
    (click to open).
  - **Devices**: pairing code in six boxes, **Copy code** / **New code**, PC
    info, inline rename, paired phones with **Unpair** (click twice to
    confirm).
  - **Settings**: **Open PC settings** (starts the settings window), service
    info, save folder and **Open folder**.
- **Why it is fast now** — the old widget replaced its whole status object and
  rebuilt every binding and delegate on each poll, and animated Canvas rings
  every frame. The new widget writes each value only when it changes (devices
  and recent files only when their signature changes), draws rings with GPU
  Qt Quick Shapes (`PathAngleArc`) instead of Canvas, animates percent locally
  with a `NumberAnimation`, and polls every 160 ms while receiving, 1200 ms
  idle. Actions (new code, rename, unpair) update the widget immediately from
  the response.
- **Settings page** — `NearDropSettings.qml` exposes the local service port
  (default `8787`, stored with plugin key `port`).
- Installed for DMS 2 / Dux Shell in `~/.config/dms/plugins/NearDrop` and for
  DMS 1 in `~/.config/DankMaterialShell/plugins/NearDrop` (whichever folders
  exist; DMS 2 layout by default).

Honest note: the QML was checked with `qmllint` (with stub modules for the DMS
API) and reviewed against the DMS plugin API, but it has not been loaded inside
a live DMS/Dux session on this machine. The overlay was tested under Xvfb
(real HTTP upload from the daemon, FPS measured); the layer-shell path needs
a real Wayland session and the folder picker dialog needs a normal desktop
icon theme.

## How it works

1. Both devices are on the same Wi-Fi network (LAN).
2. The phone finds the PC by UDP broadcast on port 8787, or you type the PC's
   IP address in the app.
3. You pair once: the PC settings window, the DMS popout, `neardropctl code`
   or `neardropctl status` shows a 6-digit code; you type it in the Android
   app. The PC gives the phone a secret token and picks a new code.
4. When you send from the phone (for example Send → Local → Send), the app
   uploads the files over HTTP to the PC, one file after the other (never in
   parallel). The PC saves them in the save folder (`~/Pictures/NearDrop` by
   default, or whatever you picked in the settings window).
5. As soon as the first upload of a batch starts, the daemon launches
   `neardrop-overlay`. The overlay dims the screen and shows stars across the
   bottom, then each file landing one by one with the live pill. The DMS pill
   and `neardropctl status` show the progress and recent files.
6. No desktop notification is sent for the batch.
7. NearDrop appears in every Android share menu: any file type (`*/*`),
   multiple files, text shared from other apps, and the text selection menu.

## Install and update

Requirements: Linux with Python 3, systemd user services, `curl` (used by the
installer health checks). The native PC windows need GTK3 and PyGObject
(`python3-gobject`); the installer tries to install them with `apt`, `dnf`,
`pacman` or `zypper` when they are missing (it may ask for your sudo password
or ask you to install them yourself). Optional: `gtk-layer-shell` for the
borderless dimmed overlay on Wayland (`sudo dnf install gtk-layer-shell` on
Fedora, `sudo apt install gir1.2-gtklayershell-0.1` on Ubuntu; the installer
tries it best-effort). No browser, Chromium or clipboard tool is needed.
Tested on Fedora Workstation and Ubuntu 24.04 (service: discovery, pairing,
transfer, receive, overlay launch and installer file copy; PC windows under
Xvfb).

Unpack the release archive, then run the manager:

```bash
tar -xzf NearDrop-linux-1.0.0.tar.gz
cd NearDrop-linux-1.0.0
./install.sh
```

To update later, open the PC settings window and use **UPDATES → Check for
updates → Install update**, then **Restart settings**; or unpack a newer
`linux-v` archive and run `./install.sh update`. Your settings and received
files are kept.

Coming from 0.9.3 or older: install 1.0.0 once by hand from this archive
(`./install.sh update`); from 1.0.0 on, later Linux releases install from the
settings window. Coming from SimpleDrop: `./install.sh install` removes the
old SimpleDrop service and binaries first, then installs `neardrop-app`
(settings window) and `neardrop-overlay`, removes the old web UI folder and
updates the launcher, icon, menu entry and DMS widget.

With no argument, `./install.sh` opens a menu:

```
1) Install / update   -> NearDrop 1.0.0 (keeps settings and files)
2) Status and versions
3) Full check (doctor)
4) Restart the service
5) Show service logs
6) Open the NearDrop PC settings window
7) Reinstall the DMS plugin
8) Open the firewall (8787 tcp/udp)
9) Uninstall (keeps settings and files)
10) Quit
```

The same actions exist as commands for scripts:

```bash
./install.sh install      # install or update everything
./install.sh update       # update to this folder's version and restart the service
./install.sh ui           # open the NearDrop PC settings window
./install.sh status       # versions: folder, installed files, running service, plugin
./install.sh doctor       # full check: versions, service, PC settings, overlay, plugin, firewall
./install.sh restart
./install.sh logs
./install.sh plugin
./install.sh firewall
./install.sh uninstall
```

The installer puts:

- `~/.local/bin/neardropd`, `~/.local/bin/neardropctl`,
  `~/.local/bin/neardrop-ui`, `~/.local/bin/neardrop-app`,
  `~/.local/bin/neardrop-overlay`
- `~/.local/share/applications/neardrop.desktop` and
  `~/.local/share/icons/hicolor/scalable/apps/neardrop.svg` (menu entry + icon)
- `~/.config/systemd/user/neardropd.service` (enabled and started)
- the DMS plugin (`plugin.json`, `NearDropWidget.qml`, `NearDropSettings.qml`)
  in `~/.config/dms/plugins/NearDrop` and/or
  `~/.config/DankMaterialShell/plugins/NearDrop`
- opens ports `8787/tcp` and `8787/udp` in firewalld if it is active

It also removes the old `~/.local/share/neardrop/ui/` web app folder from
previous versions. After installing the plugin, open DMS Settings → Plugins →
Scan for Plugins and enable **NearDrop** in your bar (or reload DMS if it was
already listed).

## Open the PC settings window

```bash
neardrop-ui                 # native GTK3 settings window
neardropctl ui              # same
./install.sh ui             # same, from the unpacked archive
neardrop-app                # directly, if ~/.local/bin is on your PATH
```

The window opens on the single settings page. The daemon finds the window
port from its config (`port`, default `8787`); you can also pass `--port <port>`
to `neardrop-app`.

## Check the version

On the PC:

```bash
neardropctl status          # first line: NearDrop 1.0.0 - <name> (neardropctl 1.0.0)
neardropctl version         # client and running service versions
neardropd --version         # version of the installed binary
neardrop-overlay --version  # version of the overlay
./install.sh status         # folder, installed files, running service, PC settings, overlay and plugin
./install.sh doctor         # tells you if an old service still runs or a file is missing
```

On the phone: open the NearDrop app, the version is shown in **About** or the
footer (`NearDrop V1.0.0 for Android`).

NearDrop 0.4.0 renamed the protocol strings to `NEARDROP_*` and the HTTP
headers to `X-NearDrop-*`. Android and PC must both run 0.4.0 or newer to talk
to each other; an old SimpleDrop install cannot connect to NearDrop. PC 1.0.0
keeps the same protocol and works with Android 0.8.x, 0.9.x and 1.0.x. Android
and Linux are published as separate releases with their own tags:
`android-v1.0.0` and `linux-v1.0.0` (Windows will use `pc-windows-v` when it
exists).

## Pair and send

1. To pair a new phone, open the PC settings window, or click the DMS pill →
   **Devices**, or run `neardropctl code` / `neardropctl status`.
2. On the phone: open NearDrop → **Settings → Devices → Pair a PC**.
   Pick your PC in the list (or open **Enter the PC address manually** and type
   its IP address) and type the 6-digit code.
3. On the phone: open **Send**, tap **Pick Files**, choose one or several
   files. On the **Local** tab the screen shows **Ready to send**; tap
   **Send**. The files are pulled up by the star animation, then sent to your
   PC. In the Tap-to-share (NFC) or Local device picker you can also switch
   destination.
4. The files land in the save folder (`~/Pictures/NearDrop` by default). On the
   PC, the overlay dims the screen and shows the stars and the files arriving
   one by one; the DMS popout and `neardropctl status` show the progress and
   recent files. No desktop notification is sent.

If the PC does not appear in the phone's list, check that both devices are on
the same Wi-Fi (not a guest network with client isolation), then type the PC
address shown in the PC settings window or by `neardropctl status`.

## Commands

```bash
neardropctl status               # status, address, pair code, paired phones, recent files
neardropctl ui                   # open the PC settings window
neardropctl code                 # new pair code
neardropctl name "ROG Strix"     # rename this PC (shown on the phone)
neardropctl folder               # show the save folder
neardropctl folder ~/Downloads/ND  # change the save folder
neardropctl unpair "Xiaomi 13T"
systemctl --user status neardropd
journalctl --user -u neardropd -f
```

Config and paired tokens: `~/.config/neardrop/config.json` (mode 600).
Received files: `~/Pictures/NearDrop` by default (see `neardropctl folder`).

## Uninstall

```bash
./uninstall.sh
# or, from the unpacked archive:
./install.sh uninstall
```

This removes the binaries (`neardropd`, `neardropctl`, `neardrop-ui`,
`neardrop-app`, `neardrop-overlay`), the launcher, menu entry, icon, systemd
unit and DMS plugin. It keeps the config and the received files. To remove the
firewalld rule:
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
- Clipboard endpoints (`/v1/clip`) were removed in 0.9.3.
- In-app updates are handled by the settings window `neardrop-app` (it reads
  `https://api.github.com/repos/neroxx08/NearDrop/releases` and downloads the
  `linux-v` `.tar.gz` asset from the GitHub release URL).
- Admin API (loopback only, `127.0.0.1` / `::1`; there is no `/ui` web app):
  - `GET /v1/admin/status`: full state, including `transfer` (active file,
    index/total, percent, overall_percent, speed in bytes/s), `last_done`
    (last finished batch for the receive animation), `recent`, `devices` and
    `receive_dir`.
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
