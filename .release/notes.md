NearDrop for **Linux (PC) 1.2.1** — release `linux-v1.2.1`. Pair it with **Android 1.2.0** (`android-v1.2.0`).

## Highlights

### Hyper Island pill on request
- When a phone or PC asks to send files, a dark Hyper Island capsule pops at the top of the screen (`PanelWindow` overlay, layer `overlay`, click-through mask limited to the capsule).
- It expands to a card with the device, file count, first file and size chip, three round actions (**Allow once**, **Always trust**, **Block**) and a collapse button, then collapses after 9 s.
- Soft accent glow and small drifting stars surround it. Clicking the capsule expands it; the app icon or file chip opens the NearDrop popout. Toggle in plugin settings (**Hyper Island pill**).

### Three tabs in the widget
- **Send** — send hero, staged files and folders, nearby phones with Send / Trust / Block / Untrust / Unblock.
- **Receive** — request hero, pending requests with **Allow once / Always trust / Block**, incoming progress and received files. The tab badge shows the number of requests.
- **Settings** — This PC, Trusted devices, Blocked devices, Updates and Reload widget.
- Material 3 Expressive tab bar with sliding indicator and a global notice.

### One-click update that reloads everything
- **Update now** in Settings checks, downloads the latest stable `linux-v` archive, runs the installer, waits for the result and reloads the widget automatically.
- Plugin install is now atomic: the new folder is built in `.NearDrop.new.$$` from an explicit file list, verified with `cmp` and the version, then swapped in (stale files from older versions are removed).
- `install.sh update` returns a real exit code on service/plugin failure; the daemon logs to `~/.config/neardrop/update.log` with a final `__NEARDROP_UPDATE_RC__=` marker and exposes `status.update.last` (`at`, `ok`, `running`, `error`, `log`) plus `status.plugin` (`version`, `complete`, `missing`, `matches`).
- New `POST /v1/admin/plugin/reload` (tries `dms ipc call plugins reload nearDrop`, then `dms ipc plugin-scan reload/rescan nearDrop`).
- If the service and widget files differ, the widget warns and never reloads a half-updated folder.

### Star animations
- `NearDropSparkles.qml` draws small rising stars with short trails and twinkle, plus sparkle bursts on arrival and actions, around the Hyper Island and on the Send / Receive hero cards.
- Density and speed follow `status.appearance` (`stars`, `speed`); new `GET /v1/admin/appearance`. Toggle in plugin settings (**Star animations**).

## Upgrade

- From 1.2.0: use **Settings → Update now** in the widget once this release exists, or unpack `NearDrop-linux-1.2.1.tar.gz` and run `./install.sh update` (or `./install.sh plugin` to reinstall only the plugin folder cleanly).
- Settings, trusted/blocked lists, peer tokens and received files are kept.
- Plugin folder now has 12 files in `~/.config/dms/plugins/NearDrop` (`qmldir`, `plugin.json`, widget, pill, popout shell, 3 tabs, Hyper Island, sparkles, shared singleton, settings).

## Verification

- Python syntax of `neardropd` and `neardropctl`, `bash -n install.sh`.
- Running `neardropd` answered `/v1/info`, `/v1/admin/status` (with `appearance`, `plugin`, `update.last` for ok / failed / running logs), `/v1/admin/appearance` and `/v1/admin/plugin/reload` (graceful error without `dms`).
- `install.sh plugin` with a fake `dms` in `PATH`: stale file removed, 12 files identical to the source, reload command plus fallback.
- QML files compiled and rendered in an offscreen Qt Quick runtime with API stubs: Hyper Island (compact, expanded, light wallpaper, stars), the three tabs and the widget root.
- **Not checked here:** live DMS/Dux session on Wayland (overlay window, input mask, real bar layout, theme accents, drag & drop from a file manager) and a full live one-click update from GitHub to a desktop. `install.sh update` was not run end-to-end in this environment.

![Hyper Island preview](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.2.1/preview-linux-island.png)

## Checksum (SHA-256)

- `NearDrop-linux-1.2.1.tar.gz`: `__SHA256__`
