# NearDrop for Linux (PC) — 1.2.0

NearDrop lets a PC and Android phones send files, photos and folders to each other over the local Wi-Fi, like AirDrop but open to any device with NearDrop. The PC side is a background service (`neardropd`), a command line fallback (`neardropctl`) and a **DMS / Dux 2.x bar widget** (Material 3 Expressive) that is the whole interface: no separate app, no web UI, no overlay.

## Files

- `neardropd` — Python 3 background service: UDP discovery, trusted/blocked devices, requests, HTTP receive/send, folder zipping/extraction, updates, DMS IPC and a loopback admin API.
- `neardropctl` — CLI fallback (`status`, `send`, `trusted`, `blocked`, `trust`, `untrust`, `block`, `unblock`, `requests`, `allow`, `deny`, `always`, `name`, `folder`, `clear`, `check-update`).
- `dms-plugin/NearDrop/` — QML plugin for DMS / Dux 2.x: `NearDropWidget.qml`, `NearDropPill.qml`, `NearDropPopout.qml`, `NearDropSettings.qml`, `plugin.json`.
- `install.sh` / `uninstall.sh` — installer/manager and uninstaller. `install.sh` also adds **Send with NearDrop** to Dolphin, Nautilus (Scripts menu) and Nemo.
- `systemd/neardropd.service` — user service unit.

Only the Python 3 standard library is used. DMS / Dux 2.x, Theme roles and the Material 3 Expressive QML components (`DCard`, `DButton`, `DTextField`, `DBadge`, `DLinearProgress`, `DLoadingIndicator`, `DFlickable`, `PopoutComponent`) are used by the widget. The plugin targets DMS `>=1.7.0` and Dux 2.x; it replaces the old 1.x plugin in `~/.config/DankMaterialShell/plugins/NearDrop`.

## What is new in 1.2.0

- **Trusted devices replace paired devices.** There are no pairing codes anymore. The incoming whitelist is **Trusted**, the incoming blacklist is **Blocked**. Old `paired` entries are reset once on upgrade (no migration): the trusted list starts empty and devices ask again.
- **Allow once / Always trust / Block.** An unknown device asks with `POST /v1/request`. The widget shows a simple card with **Allow once**, **Always trust** and **Block**. Blocked devices are refused immediately. Trusted devices are allowed with no prompt. Legacy `/v1/pair` answers HTTP 410 with a clear message.
- **One clean pill.** The bar pill shows a short icon + state: `NearDrop`, `Receiving 42%`, `Sending 88%`, `?`, `Received`, `Sent`, `1 ready`, `Offline`… Its width is hard-capped (128 px horizontal, 58 px vertical) and measured from the text so it never overflows the bar; long states elide, and the vertical pill shortens progress to `42%`. It has a state pop, busy rotation, attention halo and a drop highlight. Dragging files onto the pill highlights it and opens the popout after a short hover; dropping queues them and opens the popout.
- **One stacked-card popout.** No tabs: Receive/hero progress, pending requests with 3 buttons, Send (staged files + nearby devices with **Send / Trust / Block / Untrust / Unblock**), live receive + recent files, Trusted devices, Blocked devices, This PC (name, address, save folder) and Updates.
- **Everything from the widget.** Pick files or a folder, remove/clear staged items, send, trust/untrust, block/unblock, resolve requests, open the save folder or a received file, rename the PC, change the save folder, check for and install updates.
- **Fast send.** Right-click **Send with NearDrop** in Dolphin/Nautilus/Nemo, or drag & drop files/folders onto the bar pill or the Send card. Sending starts from the staged list with one tap.
- **Folders.** A folder is zipped on send with `X-NearDrop-Archive: folder`; the receiver extracts it safely (zip-slip protected) into a single new folder and keeps the zip if extraction fails. Folders work PC → PC, PC → phone and phone → PC.
- **Material 3 Expressive theme.** Light/dark and accent follow DMS/Dux via `Theme` roles; all text is in English.
- **Version 1.2.0.**

## Install

Requirements: Linux with Python 3, systemd user services, `curl`, and DMS or Dux 2.x with plugins. `firewalld` is optional; `install.sh` opens `8787/tcp` and `8787/udp` when it is active. With `ufw` or another firewall, open those ports yourself.

```bash
tar -xzf NearDrop-linux-1.2.0.tar.gz
cd NearDrop-linux-1.2.0
./install.sh
```

With no argument a menu opens. The same actions work as commands:

```bash
./install.sh install      # install or update everything (programs, plugin, service, menus)
./install.sh update       # update to this folder and restart the service
./install.sh plugin       # reinstall the DMS plugin only
./install.sh status       # versions: folder, installed files, service, plugin
./install.sh doctor       # full check: versions, service, plugin, firewall
./install.sh uninstall    # remove NearDrop (keeps config and received files)
```

After installing the plugin: DMS Settings → Plugins → Scan for Plugins, then enable **NearDrop**. The plugin settings only hold the service port (default `8787`).

To update later: widget → **Updates → Check for updates → Install**, or download a new `linux-v` archive and run `./install.sh update`.

## Using the widget

Click the pill to open the single stacked-card popout:

- **Receiving / Notice** — live progress with percent, size, speed and source; update notice.
- **Requests** — unknown device card with **Allow once**, **Always trust**, **Block**.
- **Send** — staged files/folders, **Add files**, **Add folder**, **Clear list**, **Nearby devices** with **Send**, **Trust** / **Untrust**, **Block** / **Unblock**.
- **Receive** — live card + recent files (open a file or the save folder).
- **Trusted devices** — whitelist with **Untrust** and **Block**.
- **Blocked devices** — blacklist with **Unblock**.
- **This PC** — PC name, address, version, save folder (**Change folder**, **Open folder**).
- **Updates** — **Check for updates**, **Install vX.Y.Z** when available.

The widget polls the local service with `XMLHttpRequest` (650 ms status, 3 s nearby while open).

### Pill states

| State | Shows |
| --- | --- |
| Idle / offline | `NearDrop` / `Offline` |
| Receiving / sending | `Receiving 42%` / `Sending 88%` |
| Waiting for the phone | `Waiting` |
| Request pending | `?` |
| Sent / received batch | `Sent` / `Received` |
| Staged files | `1 ready` |
| Update badge in popout | Updates card / notice |

## Trust and send

1. Both devices on the same Wi-Fi network (avoid guest networks with client isolation).
2. On the phone, share or pick files and send to the PC. The PC pill shows `?` and the popout shows a request with **Allow once**, **Always trust** and **Block**.
   - **Allow once**: accepts this request only.
   - **Always trust**: adds the device to the incoming whitelist and returns a trust token; next sends go straight through.
   - **Block**: adds the device to the blacklist; all its incoming transfers are refused (`blocked`).
3. PC → phone: in the widget **Send**, add files/folder, pick a nearby Android phone, tap **Send**. If the phone does not trust this PC yet, the phone shows **Allow once / Always trust / Block**; the PC pill shows `Waiting`, then sending progress. After **Always trust** the PC saves the phone's token and sends directly next time.
4. Quick send on the PC: right-click files/folders → **Send with NearDrop** (Dolphin/Nautilus/Nemo), or drop them on the pill/Send card. They appear in **Send** as staged files; pick a phone and tap **Send**.
5. Files arrive in the save folder (`~/Pictures/NearDrop` by default). Folders sent from a phone are extracted into their own folder.

If the phone does not see the PC, check the Wi-Fi and the PC address shown in **This PC** / `neardropctl status`.

## Protocol summary (1.2)

- **Discovery** — UDP broadcast on port 8787. `NEARDROP_DISCOVER_V1`; replies use `NEARDROP_HELLO_V1 {…}` with `kind: "pc"` or `"android"`, id, name, port and (Android) session token. `/v1/info` returns id, name, port, kind, proto `2`, version.
- **Requests** — `POST /v1/request` with `{device_id, device_name, kind, files, bytes, first_file}`:
  - blocked → HTTP 200 `{ok:false,status:"blocked",error:"blocked"}`;
  - trusted → `{ok:true,status:"allowed",token:"…"}` (token lets the sender upload directly next time);
  - unknown → `{ok:true,id,status:"pending"}`.
  - `GET /v1/request?id=…&device=…` returns `status` and `token` when allowed.
- **Admin** — `POST /v1/admin/request {id, decision:"once"|"trust"|"block"|"deny"}`; `POST /v1/admin/trust {device_id, name, kind, decision:"trust"|"block"|"untrust"|"unblock"}`; legacy `{id, allow:true|false}` and `/v1/admin/unpair` still work.
- **Transfers** — `POST /v1/transfer` with headers `X-NearDrop-Device`, `X-NearDrop-Token` (trust token), or `X-NearDrop-Request` for an approved request; `X-NearDrop-Kind`, `X-NearDrop-Name` (base64), `X-NearDrop-Mime`, `X-NearDrop-From`, optional batch headers and `X-NearDrop-Archive: folder` for zipped folders. Blocked devices get HTTP 403 `blocked`.
- **Pairing** — `POST /v1/pair` and `/v1/admin/code` return HTTP 410 `pairing_removed`.
- **Loopback admin API** — `/v1/admin/status`, `/pill`, `/nearby`, `/queue`, `/send`, `/request`, `/trust`, `/pick_files`, `/pick_send_folder`, `/pick_folder`, `/open`, `/name`, `/receive_dir`, `/update/check`, `/update/install`, `/hold`, `/file`.
- **Updates** — daemon checks GitHub `linux-v` releases, downloads the archive, validates paths, runs `install.sh update` and restarts.

## Files and troubleshooting

- Config, trusted/blocked lists and peer tokens: `~/.config/neardrop/config.json` (mode 600).
- Received files: `~/Pictures/NearDrop` by default; change in **This PC → Change folder** or `neardropctl folder <path>`.
- Logs: `journalctl --user -u neardropd -f`.
- Widget offline: `systemctl --user status neardropd`, then `./install.sh doctor`.
- Capsule missing after enabling the widget: check `~/.config/dms/plugins/NearDrop/plugin.json` (version 1.2.0) and that DMS 2.x/Dux is running.
- Firewall: open `8787/tcp` and `8787/udp` (for example `sudo ufw allow 8787`, or `./install.sh firewall` for firewalld).

## Verification and limits

- The daemon 1.2 was tested locally with a full protocol harness: schema reset, `/v1/pair` 410, pending → once/trust/block/unblock, blocked refusal, zip-slip safe folder extraction, folder send/receive, staged queue/send, peer token reuse and revocation with one retry (all checks passed).
- The QML plugin was rendered in an offscreen Qt Quick runtime with API stubs and the real daemon: pill widths stay inside 128 px horizontal / 58 px vertical, the stacked-card popout renders, and the widget's real XHR flow was exercised (status poll, file drop → staged + popout auto-open, pending request `?`, clear, offline pill). **It was not loaded inside a live DMS/Dux session on a real desktop**, so bar integration, theme accents and drag & drop from a real file manager should be checked on the desktop.
