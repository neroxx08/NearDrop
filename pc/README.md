# NearDrop for Linux (PC)

Current PC version: **0.9.2**. The PC side is a background service, a command
line tool, a native GTK3 PC app with a full-screen receive overlay, and a
DMS/Dux bar plugin. It works on Fedora Workstation (Niri + DankMaterialShell /
Dux Shell) and was checked on Ubuntu 24.04.

There are **no desktop notifications** in 0.9.2: the daemon never calls
`notify-send` or DMS notifications. When files arrive, the native app shows a
full-screen overlay instead (dimmed screen, stars along the bottom edge, files
arriving one by one).

This folder holds the PC side of NearDrop:

- `neardropd`: a small service (Python 3, standard library only) that runs on
  your PC and receives photos and files from the NearDrop Android app over
  your local Wi-Fi. It also shares the PC clipboard with the phone (`wl-paste`
  / `wl-copy` from `wl-clipboard`, with a fallback to `dms cl copy` to write)
  and launches the receive overlay at the start of each batch.
- `neardropctl`: a command line helper to show the status, the pair code,
  rename the PC, unpair a phone or open the PC app (`neardropctl ui`).
- `neardrop-app`: the native PC app (Python 3 + PyGObject + GTK3 + Cairo). It
  opens the main window (Receive, Clipboard, Devices, Settings) and also
  provides the full-screen receive overlay (`--overlay`). No browser, no
  Chromium, no web server.
- `neardrop-ui`: launcher for the PC app; it starts `neardrop-app`.
- `dms-plugin/NearDrop`: bar widget and control popout for DankMaterialShell /
  Dux Shell, with a settings page (`NearDropSettings.qml`).
- `assets/`: menu entry (`neardrop.desktop`) and icon (`neardrop.svg`).
- `install.sh` / `uninstall.sh`: install or remove everything for your user
  (no root needed, except for the firewalld rule). The installer asks the
  system package manager to install GTK3 / PyGObject when they are missing.

## What is new in 0.9.2

### PC app (native GTK3, full-screen receive overlay)

Open the main window with `neardrop-ui`, `neardropctl ui`, `./install.sh ui`
or the **NearDrop** entry in your application menu. There is no web UI and no
`/ui` URL anymore: the old browser app and the local HTTP UI server were
removed.

- **Full-screen receive overlay** — when a phone starts sending a batch, the
  daemon opens a separate overlay window on your screen. The screen dims,
  stars glow across the bottom edge on the full width, and received files land
  one by one as glass cards with a live progress pill (percent, speed, file
  count, sender). It closes on its own after the batch, or with Escape / a
  click.
- **Main window** — dark glass header with tabs **Receive**, **Clipboard**,
  **Devices** and **Settings**, a Cairo-drawn animated hero with a star field,
  live progress while a transfer is running, and a grid of recent files with
  image thumbnails (click a card to open it, or **Open folder** for the
  receive folder). A **Preview animation** button replays the receive effect
  at any time.
- **Clipboard** — shows the current shared text and the last 20 clips (kept in
  memory while the service runs), lets you send text to the phone and copy any
  history entry back.
- **Devices** — six-box pairing code with **Copy code** / **New code**, PC
  rename, address and port, receive folder, and paired phones with **Unpair**.
- **Settings** — receive folder, DMS plugin install hint, background service
  command, clipboard tools status and version footer. There is no notifier
  setting and no test notification button.
- **No notifications at all** — the daemon no longer detects or calls
  `notify-send` / DMS notifications, and `/v1/admin/test-notify` is gone. Only
  the receive animation remains.
- **Honest note** — the native app was checked under Xvfb (window tabs, live
  daemon data, overlay during a real HTTP upload), not on a physical Wayland
  desktop with a GPU. GTK3 needs a running display server; on a headless PC
  without a desktop, use `neardropctl` and the DMS plugin.

### DMS / Dux plugin (`dms-plugin/NearDrop`)

- **Bar pill (always visible)** — send icon and `NearDrop` at rest, a live
  progress ring + percentage while files arrive, then a green check with
  `Received` for a few seconds after a batch. A vertical bar variant is
  included too.
- **Popout** — three tabs:
  - **Receive**: animated progress ring, speed, received/total size, file
    counter, done state with stats, **Show in folder**, **Open PC app**, and
    the recent files list (click to open).
  - **Devices**: pairing code in six boxes, copy/new code, PC info, rename
    field, paired phones with **Unpair**.
  - **Settings**: service version, clipboard tools, open full PC app and open
    folder. The notifier row and test notification button were removed.
- **Settings page** — `NearDropSettings.qml` exposes the local service port
  (default `8787`, stored with plugin key `port`).
- **No curl dependency** — the widget polls `http://127.0.0.1:<port>/v1/admin/status`
  with `XMLHttpRequest`: every 320 ms while a transfer is live, every 1500 ms
  otherwise. UI state is animated with QML properties; the canvas rings only
  repaint when the percentage changes.
- Installed for DMS 2 / Dux Shell in `~/.config/dms/plugins/NearDrop` and for
  DMS 1 in `~/.config/DankMaterialShell/plugins/NearDrop` (whichever folders
  exist; DMS 2 layout by default).

Honest note: the QML was syntax-checked with `qmllint` and reviewed against
the DMS plugin API, but it has not been loaded inside a live DMS/Dux session on
this machine. If your DMS version uses other property names, the widget may
need a small fix; the PC app and `neardropctl` do not depend on it.

## How it works

1. Both devices are on the same Wi-Fi network (LAN).
2. The phone finds the PC by UDP broadcast on port 8787, or you type the PC's
   IP address in the app.
3. You pair once: the PC app's **Devices** tab, the DMS popout,
   `neardropctl code` or `neardropctl status` shows a 6-digit code; you type it
   in the Android app. The PC gives the phone a secret token and picks a new
   code.
4. When you send from the phone (for example Send → Local → Send), the app
   uploads the files over HTTP to the PC, one file after the other (never in
   parallel). The PC saves them in `~/Pictures/NearDrop` (or
   `~/Images/NearDrop` on recent Fedora).
5. As soon as the first upload of a batch starts, the daemon launches the
   full-screen receive overlay (`neardrop-app --overlay`). The overlay shows
   stars across the bottom, then each file landing one by one with the live
   pill. The main window, the DMS pill and `neardropctl status` also show the
   live progress and recent files.
6. No desktop notification is sent for the batch.
7. Shared clipboard: the daemon exposes `GET /v1/clip` and `POST /v1/clip`
   (authenticated with the paired phone token). It keeps the latest 20 clips in
   memory only. The PC app can set and copy clips too. On the phone, the
   optional **NearDrop clipboard sync** accessibility service copies text both
   ways while the screen is on.
8. NearDrop appears in every Android share menu: any file type (`*/*`),
   multiple files, text shared from other apps, and the text selection menu.

## Install and update

Requirements: Linux with Python 3, systemd user services, `curl` (used by the
installer health checks). The native PC app needs GTK3 and PyGObject
(`python3-gobject`); the installer tries to install them with `apt`, `dnf`,
`pacman` or `zypper` when they are missing (it may ask for your sudo password
or ask you to install them yourself). Optional: `wl-clipboard` for the shared
clipboard (`sudo dnf install wl-clipboard`). No browser or Chromium is needed.
Tested on Fedora Workstation and Ubuntu 24.04 (service: discovery, pairing,
transfer, receive, overlay launch and installer file copy; PC app under Xvfb).

Unpack the release archive, then run the manager:

```bash
tar -xzf NearDrop-pc-0.9.2.tar.gz
cd NearDrop-pc-0.9.2
./install.sh
```

Coming from SimpleDrop: `./install.sh install` removes the old SimpleDrop
service and binaries first. Old config and received files are kept.
Coming from NearDrop PC 0.7.0 or older: `./install.sh update` replaces the
binaries, installs the native PC app (`neardrop-app`), removes the old web UI
folder `~/.local/share/neardrop/ui/`, updates the launcher, icon, menu entry
and DMS plugin, then restarts the service. Your settings and received files
are kept.

With no argument, `./install.sh` opens a menu:

```
1) Install / update   -> NearDrop 0.9.2 (keeps settings and files)
2) Status and versions
3) Full check (doctor)
4) Restart the service
5) Show service logs
6) Open the NearDrop PC app
7) Reinstall the DMS plugin
8) Open the firewall (8787 tcp/udp)
9) Uninstall (keeps settings and files)
10) Quit
```

The same actions exist as commands for scripts:

```bash
./install.sh install      # install or update everything
./install.sh update       # update to this folder's version and restart the service
./install.sh ui           # open the NearDrop PC app
./install.sh status       # versions: folder, installed files, running service, plugin
./install.sh doctor       # full check: versions, service, PC app, plugin, firewall
./install.sh restart
./install.sh logs
./install.sh plugin
./install.sh firewall
./install.sh uninstall
```

The installer puts:

- `~/.local/bin/neardropd`, `~/.local/bin/neardropctl`,
  `~/.local/bin/neardrop-ui`, `~/.local/bin/neardrop-app`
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

## Open the PC app

```bash
neardrop-ui                 # native GTK3 app
neardropctl ui              # same
./install.sh ui             # same, from the unpacked archive
neardrop-app                # directly, if ~/.local/bin is on your PATH
```

The window opens on the **Receive** tab. Use the tabs at the top to switch to
**Clipboard**, **Devices** and **Settings**. The daemon finds the window port
from its config (`port`, default `8787`); you can also pass `--port <port>` to
`neardrop-app`.

## Check the version

On the PC:

```bash
neardropctl status          # first line: NearDrop 0.9.2 - <name> (neardropctl 0.9.2)
neardropctl version         # client and running service versions
neardropd --version         # version of the installed binary
./install.sh status         # folder, installed files, running service, PC app and plugin
./install.sh doctor         # tells you if an old service still runs or a file is missing
```

On the phone: open the NearDrop app, the version is shown in **About** or the
footer (`NearDrop V0.9.2 for Android`).

NearDrop 0.4.0 renamed the protocol strings to `NEARDROP_*` and the HTTP
headers to `X-NearDrop-*`. Android and PC must both run 0.4.0 or newer to talk
to each other; an old SimpleDrop install cannot connect to NearDrop. PC 0.9.2
keeps the same protocol and works with Android 0.8.x and 0.9.x.

## Shared clipboard

- PC → phone: copy text on the PC (or paste it in the PC app's **Clipboard**
  tab and press **Set PC clipboard**). On the phone, auto sync or the clipboard
  action picks it up.
- Phone → PC: copy text on the phone and send it to the PC (auto sync or the
  clipboard action). The text is written to the PC clipboard with `wl-copy`
  and appears in the PC app's **Clipboard** tab.
- The daemon needs `wl-clipboard` for reading and writing the PC clipboard
  (`sudo dnf install wl-clipboard`). Without it, writing falls back to
  `dms cl copy`; the PC app still stores clips in memory and shows the tools
  status in **Clipboard** and **Settings**.
- History: `GET /v1/clip` returns the current text plus the last 20 clips
  (in memory, cleared on service restart).

## Pair and send

1. To pair a new phone, open the PC app → **Devices**, or click the DMS pill →
   **Devices**, or run `neardropctl code` / `neardropctl status`.
2. On the phone: open NearDrop → **Settings → Devices → Pair a PC**.
   Pick your PC in the list (or open **Enter the PC address manually** and type
   its IP address) and type the 6-digit code.
3. On the phone: open **Send**, tap **Pick Files**, choose one or several
   files. On the **Local** tab the screen shows **Ready to send**; tap
   **Send**. The files are pulled up by the star animation, then sent to your
   PC. In the Tap-to-share (NFC) or Local device picker you can also switch
   destination.
4. The files land in `~/Pictures/NearDrop`. On the PC, the full-screen overlay
   shows the stars and the files arriving one by one; the main app, the DMS
   popout and `neardropctl status` show the progress and recent files. No
   desktop notification is sent.

If the PC does not appear in the phone's list, check that both devices are on
the same Wi-Fi (not a guest network with client isolation), then type the PC
address shown by the PC app (**Devices**) or `neardropctl status`.

## Commands

```bash
neardropctl status          # status, address, pair code, paired phones, recent files
neardropctl ui              # open the PC app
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
./uninstall.sh
# or, from the unpacked archive:
./install.sh uninstall
```

This removes the binaries (`neardropd`, `neardropctl`, `neardrop-ui`,
`neardrop-app`), the launcher, menu entry, icon, systemd unit and DMS plugin.
It keeps the config and the received files. To remove the firewalld rule:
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
- `GET /v1/clip`, `POST /v1/clip`: shared clipboard (phone token needed).
- Admin API (loopback only, `127.0.0.1` / `::1`; there is no `/ui` web app
  anymore):
  - `GET /v1/admin/status`: full state, including `transfer` (active file,
    index/total, percent, overall_percent, speed in bytes/s), `last_done`
    (last finished batch for the receive animation), `recent`, `devices`,
    `clipboard` summary and `receive_dir`.
  - `GET /v1/admin/pill` (200 while the bar pill must exist, 404 otherwise),
    `POST /v1/admin/hold` `{"seconds"}`.
  - `GET /v1/admin/file?path=...` → a received file inside the receive folder
    (used for thumbnails and opening files; paths outside are refused).
  - `GET /v1/admin/clipboard`, `POST /v1/admin/clipboard` `{"text"}`.
  - `POST /v1/admin/code`, `POST /v1/admin/unpair` `{"id"}`,
    `POST /v1/admin/name` `{"name"}`.
  - `POST /v1/admin/open` `{"path"?}` (opens the receive folder or a file in
    it with `xdg-open`/`gio`).
