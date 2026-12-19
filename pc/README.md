# NearDrop for Linux (PC)

Current PC version: **1.0.3** (Linux release `linux-v1.0.3`). The PC side is a background service (`neardropd`), a command line fallback (`neardropctl`) and a **DMS / Dux bar widget** that is the whole control surface and the receive display.

## Files

- `neardropd` — Python 3 background service: UDP discovery, pairing, HTTP receive/send, unpaired transfer requests, updates, DMS IPC and a loopback admin API.
- `neardropctl` — CLI fallback (`status`, `code`, `new-code`, `folder`, `unpair`, `check-update`, …).
- `dms-plugin/NearDrop/` — QML/Qt Quick DMS/Dux plugin: `NearDropWidget.qml`, `NearDropSettings.qml`, `plugin.json`.
- `install.sh` / `uninstall.sh` — installer/manager and uninstaller.
- `systemd/neardropd.service` — user service unit.

The full-screen `neardrop-overlay` process, the separate GTK settings app (`neardrop-app`/`neardrop-ui`), the web UI and clipboard support are removed. The service and CLI use only the Python 3 standard library; no GTK3, PyGObject, gtk-layer-shell, browser or notification tool is needed.

## What is new in 1.0.3

- **Full-screen overlay removed.** Receiving and "Ready to receive…" now live in the widget only, so nothing covers the desktop while you work. Upgrading removes any old `neardrop-overlay` binary; GTK/layer-shell are no longer installed or checked.
- **Unpaired transfers with Allow / Deny.**
  - **Phone → PC:** an unpaired Android phone sends `POST /v1/request`. The widget Receive tab (and the capsule) shows a Transfer request card with **Deny** / **Allow**; the phone polls `GET /v1/request` and uploads only after **Allow**, using `X-NearDrop-Request`. Paired phones keep sending directly with no prompt.
  - **PC → phone:** when the selected nearby phone is not paired with this PC, sending first asks the phone (`POST /v1/request` with the discovery session token). The capsule and Send card show `?` / "Waiting for the phone…" until the request is allowed or denied on Android. Paired phones receive directly.
- **Capsule fixed and upgraded.** The capsule now sets `implicitWidth`/`implicitHeight` on its root item, so DMS reserves the right width and it no longer overlaps the clock/date. It shows **“Receiving… 42% · 2.3 MB/s”** with a live ring, a **`?`** with the request context while an allow/deny request is pending or waiting for phone approval, and the green **Received** check when a batch finishes. The vertical capsule shows the ring/percent or `?` too.
- **Receive animation in the widget.** When files arrive, stars and sparks flow into the ring, the halo pulses and the ring gently breathes. The Send card keeps its outgoing star animation.
- **Android-like interface.** Near-black glass cards (`#0D0E12` / `#08090C`), soft icy accent (`#7DD3FC` default), stronger rounded cards (20–28 px), pill buttons and chips, compact section labels and clearer transfer-request styling, aligned with the Android app.
- **Version 1.0.3.**

## Install

Requirements: Linux with Python 3 and systemd user services, `curl`, and DMS or Dux Shell with plugins for the widget. `firewalld` is optional: `install.sh` opens `8787/tcp` and `8787/udp` when it is active; with other firewalls (for example `ufw`) open those ports yourself.

```bash
tar -xzf NearDrop-linux-1.0.3.tar.gz
cd NearDrop-linux-1.0.3
./install.sh
```

With no argument a menu opens. The same actions work as commands:

```bash
./install.sh install      # install or update everything (programs, plugin, service)
./install.sh update       # update to this folder and restart the service
./install.sh plugin       # reinstall the DMS plugin only
./install.sh status       # versions: folder, installed files, service, plugin
./install.sh doctor       # full check: versions, service, plugin, firewall
./install.sh uninstall    # remove NearDrop (keeps settings and files)
```

After installing the plugin, open DMS Settings → Plugins → Scan for Plugins and enable **NearDrop**. The plugin settings only hold the service port (default `8787`).

To update later: widget → **Settings → Check now → Install update** (settings and received files are kept, the service restarts), or download the new `linux-v` archive and run `./install.sh update`.

## Using the widget

Click the capsule in the bar to open the popout with four tabs:

- **Receive** — transfer request banner with **Deny** / **Allow** for unpaired phones, animated ring with percent, speed, size and source while receiving, **Show in folder**, **Send files**, and recent files (click to open).
- **Send** — nearby Android phones on the same Wi-Fi with **Scan**, each tagged **Paired** or **Not paired · Allow on phone**. The starry Send/drop card accepts drag & drop; **Add files** opens the system picker; sending to an unpaired phone shows `?` and waits for approval on the phone.
- **Devices** — pairing code in six boxes, **Copy code** / **New code**, PC address, inline rename, paired phones with two-click **Unpair**.
- **Settings** — **Updates** (automatic check at service start, cached 24 h, **Check now**, red dot when available, **Install update**), **This PC** (name, pair code, save folder with **Change** picker and **Open**, address, port), **Appearance** (Dark/Light/System, accent Ocean/Violet/Emerald/Sunset, animation speed Slow/Normal/Fast, stars Few/Normal/Many), **Paired phones**.

The widget polls the local service with `XMLHttpRequest` (160 ms while receiving, sending, preparing or waiting for a transfer request; 900 ms on Devices while busy; 1200 ms idle) and writes each value only when it changes.

### Capsule states

| State | Shows |
| --- | --- |
| Idle / offline | `NearDrop` / `NearDrop off` with the Send glyph |
| Receiving | Live ring + `Receiving… 42%` + live speed |
| Unpaired request pending | `?` badge + `<Phone> asks to send files ?` |
| PC → phone waiting for approval | `?` badge + `Waiting for phone approval ?` |
| Batch received | Green ring/check + `Received` / `N received` for a few seconds |
| Update available | Red dot on the capsule and Settings tab |

## Pair and send

1. Both devices on the same Wi-Fi network (avoid guest networks with client isolation).
2. Pair: PC widget **Devices** / **Settings** shows the 6-digit code; on Android open **Settings → Devices → Pair a PC**, pick the PC (or type its IP) and enter the code.
3. Phone → PC: on the phone open **Send**, pick files, keep **Local** selected and pick the PC. With a paired PC it sends immediately; with an unpaired PC the widget asks **Allow / Deny** (or the phone sends directly when unpaired transfers are allowed by the request flow).
4. PC → phone: in the widget **Send**, select the phone (tap **Scan** if needed), add files, tap **Send**. A paired phone receives directly; an unpaired phone asks for Allow on the phone.
5. Received files are saved in the save folder (`~/Pictures/NearDrop` by default). `neardropctl status` shows paths, device info and recent files.

While a paired Android phone has this PC selected in **Send → Local**, it sends `POST /v1/prepare {"active": true}` every 2 s; the widget shows **“Ready to receive…”** in the Receive tab and drops it after 6 s without a heartbeat or immediately on `active: false`. Nothing opens on the desktop.

## Protocol and API

- **Discovery** — UDP broadcast on port `8787`. `NEARDROP_DISCOVER_V1` gets `NEARDROP_HELLO_V1 {json}`: PC `{name,id,port,proto}`; Android `{id,name,port,kind:"android",token}`.
- **Pairing** — `POST /v1/pair` with the 6-digit code; returns a per-phone token and rotates the code.
- **Unpaired requests** — `POST /v1/request` with `{device_id, device_name, files, bytes, first_file}` returns `{ok, id, status}` (`pending`/`allowed`); `GET /v1/request?id=…` returns the current status; paired devices get `allowed` immediately. `POST /v1/admin/request` with `{id, allow}` (loopback only) accepts or refuses. An unpaired upload needs headers `X-NearDrop-Request: <id>` and `X-NearDrop-Device: <phone id>` within 180 s of approval.
- **Transfers** — `POST /v1/transfer` (paired: `X-NearDrop-Device` + `X-NearDrop-Token`; unpaired: request id above) with `X-NearDrop-Name` (base64), `X-NearDrop-Mime`, `X-NearDrop-From`, optional batch headers `X-NearDrop-Batch*`. PC → phone uses the same endpoint on Android with the discovery session token, `X-NearDrop-Kind: pc`, and `X-NearDrop-Request` for an unpaired phone.
- **Ready to receive** — `POST /v1/prepare {"active": true|false}` with paired device headers; state only (no overlay).
- **Loopback admin API** — used by the widget and `neardropctl`: `/v1/admin/status`, `/pill`, `/file`, `/open`, `/code`, `/unpair`, `/name`, `/receive_dir`, `/appearance`, `/pick_files`, `/pick_folder`, `/nearby`, `/send`, `/request`, `/update/check`, `/update/install`.
- **Updates** — the daemon checks GitHub `linux-v` releases (automatic at service start, cached 24 h, or **Check now**), downloads the archive, validates its paths, runs `install.sh update` and restarts.

## Files and troubleshooting

- Config and paired phones: `~/.config/neardrop/config.json` (mode 600, also appearance).
- Received files: `~/Pictures/NearDrop` by default; change in **Settings → Save folder → Change** or with `neardropctl folder <path>`.
- Logs: `journalctl --user -u neardropd -f`.
- Widget offline: `systemctl --user status neardropd`, then `./install.sh doctor`.
- Capsule missing after enabling the widget: check DMS has loaded the plugin (version 1.0.3) from `~/.config/dms/plugins/NearDrop/plugin.json`.
- Firewall: open `8787/tcp` and `8787/udp` (for example `sudo ufw allow 8787` or `./install.sh firewall` for firewalld).

## Verification and limits

- Daemon protocol was tested against real local HTTP clients: paired auto-allow and direct upload, unpaired pending → Allow/Deny → upload or 403, PC → fake unpaired phone request/poll/upload with `X-NearDrop-Kind: pc` and `X-NearDrop-Request`, pill visibility while waiting (28 checks passed).
- The QML widget was exercised in an offscreen Qt Quick runtime with DMS API stubs and the real daemon: popout tabs, capsule states (idle, receiving with percent/speed, request `?`, waiting `?`, done), Allow/Deny banner through `/v1/admin/request`, slow unpaired upload receive animation, drag & drop, appearance, update check, pairing/unpair and real PC → phone send; zero QML errors and zero layout warnings. It was **not** loaded inside a live DMS/Dux session on a real desktop here, so visual integration with the actual bar and its neighbouring widgets should be checked on the desktop.
- Wayland overlay/layer-shell is no longer used.
- Android HyperIsland/notification focus extras are best-effort and could not be tested on a real HyperOS device here; Android always keeps the standard ongoing/request notification fallback.
