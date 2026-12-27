# NearDrop for PC (Linux) — 2.0.0-beta.1

NearDrop lets a PC and Android phones send files, photos and folders to each other over the local Wi-Fi, like AirDrop but open to any device with NearDrop. Since 2.0 (beta) it also speaks **Apple AirDrop** with iPhone, iPad and Mac. The PC side is a background service (`neardropd`), a command line fallback (`neardropctl`) and, on Linux, a **DMS / Dux 2.x bar widget** (Material 3 Expressive) that is the whole interface: no separate app, no web UI, no overlay. On Windows the same service runs behind a tray app (see `../windows/README.md`).

## Files

- `neardropd` — Python 3 background service: UDP discovery, trusted/blocked devices, requests, HTTP receive/send, folder zipping/extraction, updates, DMS IPC and a loopback admin API.
- `neardropctl` — CLI fallback (`status`, `nearby`, `send [--to <name|id>] <files>...`, `airdrop [status|check|on [minutes]|off]`, `clip`, `trusted`, `blocked`, `trust`, `untrust`, `block`, `unblock`, `requests`, `allow`, `deny`, `always`, `name`, `folder`, `clear`, `check-update`, `beta`, `experimental`, `experiment`, `update`, `reload-plugin`).
- `airdrop/` — AirDrop engine (adapted from MultiDrop, GPL-3.0): Bonjour/AirDrop discovery, TLS identity, HTTP receive/send server, Owly (D-Bus) and NekoDrop (pipe) radio clients. `vendor/` holds the pure-Python libraries it needs (aiohttp, zeroconf, dbus-next, ...), built by `tools/vendor-deps.sh`.
- `dms-plugin/NearDrop/` — QML plugin for DMS / Dux 2.x: `NearDropWidget.qml` (host), `NearDropPill.qml`, `NearDropIcon.png` (app icon, same art as the Android launcher icon), `assets/NearDropLogo.png` and `assets/NearDropLogoDark.png` (NearDrop logo mark without background, white and dark), `NearDropPopout.qml` (Android-like shell with a bottom navigation bar) with `NearDropSendTab.qml`, `NearDropReceiveTab.qml`, `NearDropDeviceTab.qml` (experimental), `NearDropSettingsTab.qml`, `NearDropSparkles.qml` (star animations), `NearDropSettings.qml`, `plugin.json`. New files in a release go under `assets/`: DMS hot reload cannot pick up new files added to a directory the shell already loaded until `dms restart`, while a new subdirectory loads fine.
- `install.sh` / `uninstall.sh` — installer/manager and uninstaller. `install.sh` also adds **Send with NearDrop** to Dolphin, Nautilus (Scripts menu) and Nemo.
- `systemd/neardropd.service` — user service unit.

The NearDrop protocol uses only the Python 3 standard library; AirDrop additionally uses the libraries bundled in `vendor/` (or `python3-aiohttp`, `python3-zeroconf`). DMS / Dux 2.x, Theme roles and the Material 3 Expressive QML components (`DCard`, `DButton`, `DTextField`, `DBadge`, `DLinearProgress`, `DLoadingIndicator`, `DFlickable`, `PopoutComponent`) are used by the widget. The plugin targets DMS `>=1.7.0` and Dux 2.x; it replaces the old 1.x plugin in `~/.config/DankMaterialShell/plugins/NearDrop`.

## What is new in 2.0.0-beta.1 (beta)

- **Apple AirDrop (beta).** Receive and send files with iPhone, iPad and Mac. On the iPhone, choose *Share → AirDrop* and set AirDrop to **Everyone for 10 Minutes**; this beta only accepts Everyone (Contacts Only / Apple ID comes later). Incoming AirDrop requests appear in the widget (and the Windows tray) with **Allow once / Always trust / Deny**; accepted files land in the receive folder like Android transfers.
- **AirDrop toggle in the Send tab.** The new AirDrop card shows the radio state, the remaining time and what is missing when the radio is not ready. *Turn on* starts AirDrop for 15 minutes (max 2 hours; Wi-Fi may disconnect briefly while the AWDL link is up); Apple devices then appear in the nearby list as "Apple device" and can receive staged files. From the CLI: `neardropctl airdrop status|check|on [minutes]|off`.
- **Radio.** Linux uses **Owly** (`owlyd`, separate MIT program, system D-Bus) and opens TCP 8771 in firewalld/ufw. Windows uses **NekoDrop**'s local service. NearDrop probes the radio and explains how to install or fix it; Android transfers work even without a radio.
- **Windows support.** Same `neardropd` and AirDrop engine, with a tray app, notifications and an NSIS `Setup.exe` (see `../windows/README.md`).
- **Linux packages for every distribution.** Release assets: universal tarball (`./install.sh`), `.deb`, `.rpm`, Arch `.pkg.tar.zst` (+ `PKGBUILD`). The tarball installer copies the AirDrop engine and its Python libraries into `~/.local/share/neardrop/{airdrop,vendor}`; the distribution packages install them in `/usr/lib/neardrop/`.
- **GPL-3.0.** NearDrop is now under the GNU GPL v3.0 (`../LICENSE`, `../THIRD_PARTY_NOTICES.md`).
- **Android app unchanged** in this release (stays at 1.5.1 beta; protocol compatible).
- **Version 2.0.0-beta.1** for the service, CLI and widget.

## What is new in 1.5.1-beta.9 (beta)

- **One notification per received batch.** When a phone sends several files, the PC now shows a single desktop notification for the whole total (`N files received · size · from phone`, with the file names) instead of one per file. The bar pill still shows Receiving for the whole batch, then Received once. If `notify-send` is not installed, the notification is skipped without error.
- **Version 1.5.1-beta.9** for the service, CLI and widget (Android 1.5.1-beta.6).

## What is new in 1.5.1-beta.8 (beta)

- **Denied instead of Failed.** When the phone refuses a send (Accept / Deny, or Block), the bar pill shows **Denied** with a block icon and the send page title shows **Denied** with **Denied on the phone.** Older phone answers that say declined or denied are both recognized.
- **Version 1.5.1-beta.8** for the service, CLI and widget (Android 1.5.1-beta.4).

## What is new in 1.5.1-beta.7 (beta)

- **Fixed-width bar pill.** The pill keeps one fixed width, wide enough for every label ("NearDrop request", "Receiving 100%"), so the capsule never resizes or cuts text. Vertical bars keep a fixed narrow width with "NearDrop" and "request" on two lines.
- **Request blink.** On an incoming request the whole collapsed pill flashes white with "NearDrop request" and the NearDrop logo mark. The logo shows without its background (transparent) at bar icon size; a dark copy is drawn over the white flash.
- **Hold a file 2 seconds to send.** Drag files or folders onto the collapsed pill: after a 2 second hold it turns into "Send" with a pop and expanding rings. Release: the popout opens on the Send page, the files are staged, and the nearby list title becomes "Choose device".
- **Updates fixed.** New plugin files now live in `assets/` (new subdirectory) so DMS hot reload loads them; new files directly in the plugin folder failed with Qt's `File name mismatch` until `dms restart`. `install.sh` swaps the plugin folder with a rollback copy, gives each `dms` reload call a timeout and uses non-interactive sudo when it runs without a terminal. After an update the old widget requests one more plugin reload when the service and plugin files already have the new version, and the new service retries the reload if `install.sh` could not reload the plugin.
- **Plugin settings page fixed.** `NearDropSettings.qml` had an extra quote and could not load; it loads again.
- **Version 1.5.1-beta.7** for the service, CLI and widget (Android stays 1.5.1-beta.3).

## What is new in 1.5.1-beta.6 (beta)

- **Phone request counts.** The daemon adds `photos` and `folders` counts to the request sent to phones, so Android shows "3 photos and 1 file" instead of a plain file count. Older Android versions ignore the new fields.
- **Version 1.5.1-beta.6** for the service, CLI and widget (Android 1.5.1-beta.3).

## What is new in 1.5.1-beta.5 (beta)

- **Fix: the automatic update no longer gets stuck on “Updating…”.** `install.sh update` restarts `neardropd`, and systemd stopped every process of the service, including the installer itself, before it could finish or write its result. The service now starts the installer in its own transient unit (`systemd-run --user`), so it survives the restart; without `systemd-run` it falls back to a detached process. The wrapper also limits the install to 150 seconds.
- **Robust update confirmation.** The widget now counts the update as done as soon as the service answers with the target version and the plugin folder is complete, even when the installer log has no result line. A log without a result line that stops changing for 120 seconds is reported as failed instead of “running” forever.
- **Appearance options that did nothing are removed.** **Tab animation** and **Glow effects** are no longer shown in Settings → Appearance. The API still accepts the old fields, so saved settings keep working.
- **Version 1.5.1-beta.5** for the service, CLI and widget.

## What is new in 1.5.1-beta.4 (beta)

- **New Android-like interface.** The popout has a bottom navigation bar (Send, Receive, optional Device, Settings). Each page is one scrollable list with fewer buttons.
- **Settings with menus and sub-pages.** The Settings page is a menu: **This PC** (name, address, versions, save folder, PC check), **Trusted & blocked**, **Appearance** (accent, stars, speed, corners, animations, star trails), **Updates** (check, update, beta channel, reload, feedback), **Labs** and **About**. Each row opens its own sub-page with a back arrow. The settings search field and the long single page are removed.
- **Closed pill shows the NearDrop app icon** (same art as the Android launcher icon) followed by `NearDrop`. For an incoming request, the pill shows `Request` and blinks white instead of `?`.
- **No refresh every second.** The 650 ms / 1.1 s status timer and the 3 s nearby timer are removed. The widget keeps one long-poll request open on the new `GET /v1/admin/wait?timeout=20` endpoint: the service answers as soon as the status changes (incoming request, transfer progress, update result) and returns after 20 seconds with no change. The phone list is refreshed only when Send opens, after a new file pick and when the refresh icon is tapped.
- **Simpler send flow.** **Files** / **Folder** buttons, the ready-to-send list, and nearby phones with a single **Send** button (**Unblock** for blocked devices). Trust and block actions live in **Settings → Trusted & blocked**.
- **Fewer animations, no overlapping motion.** The sliding tab indicator, pulsing tab glow, animated sheen and tab scale/fade are removed. Only transfer/request stars and the pill animations remain.
- **Version 1.5.1-beta.4** for the service, CLI and widget.

## What is new in 1.5.1-beta.3 (beta)

- **Fix: the widget loads again in DMS/Dux.** `NearDropSendTab.qml` and `NearDropReceiveTab.qml` set `accentColor` twice on `NearDropSparkles`. Newer Qt versions reject a property bound twice (`Property value set multiple times`), so `NearDropSendTab`, then `NearDropPopout`, then `NearDropWidget` could not load. Each star block now sets `accentColor` once, to the tab accent color. The Send stars keep their palette: `starColor` is `Theme.tertiary` (was `Theme.primary`), `coolColor` stays `Theme.secondary`.
- **Version 1.5.1-beta.3** for the service, CLI and widget.

## What is new in 1.5.1-beta.2 (previous beta)

- **Automatic updates.** The widget checks for a new `linux-v` release every 15 seconds while the service is online. When a version is available and no transfer, send, staged file, prepare job or pending request is running, it installs by itself. The bar pill shows **Updating…**, **Upgrading…**, **Update OK** or **Update Error** and returns to its normal state. The next check is 6 hours after an update or an up-to-date answer, and 30 minutes after an error.
- **The widget no longer reloads itself during an update.** It sends the install request, waits for the result in `/v1/admin/status` (`update.installing`, `update.last`, `version`, `plugin.version`, `plugin.complete`) with a 3-minute deadline, and does not call `/plugin/reload` automatically. The installer reloads the plugin at the end. The manual **Reload widget** / **Reload** buttons still call `/plugin/reload`.
- **No false “Update OK”.** When no update is available, the automatic check stays silent. The button **Update to vX** and **Check updates** still give feedback.
- **Safer requests.** Each admin request has its own timeout timer, and the install result is read even when the status response did not change between two polls.
- **Files dropped during an install** are refused with a notice instead of racing the restart.
- **Beta channel.** Turning **Receive beta versions** on or off triggers an immediate automatic check.
- **Fix:** the popout and Settings tab read `update.installing` instead of the `installing_until` field that the service never sent.
- **Version 1.5.1-beta.2** for the service, CLI and widget.

## What is new in 1.5.1-beta.1 (previous beta)

- **Version aligned with Android 1.5.1-beta.1.** The service, CLI and widget are now 1.5.1-beta.1. This beta has no Linux feature changes; the 1.5.1 changes are in the Android app.
- **Version 1.5.1-beta.1** for the service, CLI and widget.

## What is new in 1.5.0 (previous stable)

- **Resumable uploads from Android.** `POST /v1/transfer` accepts an optional `X-NearDrop-Offset` header. With an offset, the service appends to the existing `.part` file instead of starting over. A wrong offset returns HTTP 409 `{"ok": false, "error": "offset_mismatch", "offset": <current size>}`. Without the header, uploads work as before.
- **Interrupted uploads keep their partial file.** A network cut keeps the `.part` file so the phone can resume. Uploads without `Content-Length` (chunked) still work; their final size is not checked.
- **Capabilities in `/v1/info`.** The reply now has `"resume": true` and `"free_bytes"` (free space in the receive folder, or -1 if unknown).
- **Resume probe.** `GET /v1/resume` with headers `X-NearDrop-Name` and `X-NearDrop-File-Size` returns `{"offset": n}` (the size of the existing `.part` file, or 0). The Android app uses it before resuming so the offset always matches the partial file.
- **Stale partial cleanup.** `.part` files older than 24 hours in the receive folder are removed at startup and periodically.
- **Version 1.5.0** for the service, CLI and widget, aligned with Android 1.5.0.

## What is new in 1.5.0-beta.1 (beta)

- First beta of these changes, aligned with Android 1.5.0-beta.1.

## What is new in 1.3.4 (previous stable)

- **Version aligned with Android 1.3.4.** The service, CLI and widget are now 1.3.4. This release has no Linux feature changes; the 1.3.4 changes are in the Android app.
- **Version 1.3.4** for the service, CLI and widget.

## What is new in 1.3.3 (previous stable)

- **Version aligned with Android 1.3.3.** The service, CLI and widget are now 1.3.3. This release has no Linux feature changes; the 1.3.3 changes are in the Android app.
- **Version 1.3.3** for the service, CLI and widget.

## What is new in 1.3.2-beta.1 (previous beta)

- **No separate Updates screen.** The dedicated Updates screen and its doorway row are removed. The Settings list now has one **About & version** card: round NearDrop mark, NearDrop, version (service + widget), channel badge, live update text, a big full-width **Check updates** button and the **Update to vX** button when a release is available.
- **Update and version settings dropdown.** Directly under the Check updates button sits a collapsible **Update and version settings** dropdown (collapsed by default, animated chevron). It holds the **Receive beta versions** toggle, the beta note, the GitHub releases note, **Reload widget**, **Send beta feedback** (on beta builds or with the beta channel on) and the tail of the installer log. The About text, service and widget versions and credits stay in the same card, below the dropdown.
- **First-run Device check.** On the first popout open after install the widget shows a loading screen with an M3 Expressive loading indicator (`DLoadingIndicator`) and a linear progress bar (`DLinearProgress`). It asks `/v1/admin/capabilities` and reveals each detected PC capability one by one: Python runtime, Wi-Fi interface, Wi-Fi Direct (best effort via `iw` / `p2p` interface / NetworkManager `wifi-p2p`), PC clipboard tools (`wl-copy`, `xclip`, `xsel`), online updates (`curl`), systemd service, save folder, DMS widget files, plus Android-only items (NFC, haptics) for a complete summary. It ends on a full recap with the compatible protocols (Wi-Fi, Wi-Fi Direct when detected, PC clipboard when a tool exists) and a big **Done** button at the bottom. Done posts `POST /v1/admin/capabilities {done: true}` so the screen is not shown again. Offline shows an error with **Retry** / **Close**.
- **Device capabilities button.** Settings → About & version has a **Device capabilities** button that reopens the same loading + summary screen any time (search: `capabilities`, `compatibility`, `wifi direct`, `nfc`, `haptics`, `protocols`).
- **Search.** Searching `about`, `version`, `updates`, `beta`, `channel`, `check`, `install`, `what's new`, `feedback`, `automatic`, `reload widget`, `device`, `capabilities` or `protocols` shows the About & version card.
- **Version 1.3.2-beta.1** for the service, CLI and widget (beta pre-release on GitHub; turn on **Receive beta versions** in About & version to get it).

## What is new in 1.3.1

- **About & updates merged (1.3.1; replaced in 1.3.2 by the About & version card and its Update and version settings dropdown).** The dedicated screen was **About & updates**: round mark, NearDrop, service and widget versions, channel badge, big **Check updates**, **Receive beta versions**, **Send beta feedback**, **Reload widget** and a compact About block (what NearDrop does, service/widget versions, credits).
- **Personalization (Settings → Personalization).** Searchable section with accent presets (Ocean, Violet, Emerald, Sunset), a custom accent hue palette and ±15° hue steps (sets `accent_hue`, reset with **Use preset accent color**), and steppers for **Stars** density (0.3–1.5), **Animation speed** (0.5–1.6) and **Corner roundness** (0–1, scales card radii), plus toggles for **Glow effects**, **Animations** (off = reduced motion), **Star trails** and **Tab animation**. Every change is sent to `POST /v1/admin/appearance` and the widget reflects the saved state.
- **New animations.** Animated accent sheen drifting behind the popout tabs, pulsing glow behind the selected tab pill, tab pages that fade and scale in, accent-colored stars that follow the chosen hue, sparkle bursts gated by the glow switch, and corner radii that follow the roundness control across Send, Receive, Device and Settings. Everything degrades cleanly when **Animations** is off or DMS requests reduced motion.
- **Daemon appearance fields.** `appearance` now has `accent_hue` (`null` or 0–360), `corners` (0–1, default 0.5), `glow` (default true), `motion` (default true), `trail` (default true) and `tab_animation` (default true) next to `theme`, `accent`, `speed` and `stars`; values are clamped and bad types are ignored on load and on `POST /v1/admin/appearance`.
- **Version 1.3.1** for the service, CLI and widget.

## What is new in 1.3.0

- **Dedicated Updates screen.** Widget **Settings → Updates** is now a full screen with a Back button, round NearDrop logo, version, channel badge, one big **Check updates** button, **Receive beta versions** and **Update automatically** toggles, **What's new** and **Send beta feedback**. Settings rows are grouped (This PC, Updates, Sharing & trust, Experimental) with a search field that filters both rows and settings inside them.
- **Text from phone.** Android text shares go to `POST /v1/clip` (JSON `{text}`, 1 to 20000 characters, device headers `X-NearDrop-Device` and `X-NearDrop-Token`, same auth as `/v1/prepare`). `GET /v1/clip` returns `{seq, text, from, at, history}` (last 10); `status.clip` has the latest. The daemon copies the text to the Linux clipboard with `wl-copy`, `xclip` or `xsel` when installed, and the **Receive** tab shows a **Text from phone** card. `neardropctl clip` prints it.
- **Direct send.** `neardropctl nearby` lists nearby phones and PCs. `neardropctl send --to <name or id> <files>` sends straight to that device; plain `send` also sends directly when exactly one non-blocked phone is nearby, otherwise it stages the files and prints the `--to` hint.
- **Discovery fixed.** UDP discovery binds the discovery port (8787, `NEARDROP_DISCOVER_PORT` to change it) instead of the HTTP port and advertises the real HTTP port; replies are sent on every interface broadcast address. The `device_tab` experiment includes `NearDropDeviceTab.qml` in plugin installs.
- **Hardening.** `POST /v1/admin/*` requires `Content-Type: application/json` (415 otherwise) and refuses cross-site or non-local `Origin` (403); bodies are drained so keep-alive stays in sync. 4 GiB upload and 8 GiB archive limits, PC → phone retry resumes from the failing file, state saves are race-free.
- **Installer.** The systemd unit uses the real install folder, `install.sh` supports ufw (`sudo ufw allow 8787`) and `install.sh doctor` checks it.
- **Widget polish.** Offline text points to `./install.sh` and `./install.sh doctor`; Device tab actions are disabled offline; two-step Block confirmation in the Device tab, Send list clear and Trust; Trust clarification and firewall/port hint on Send; null guards; status updates only when data changes; plugin version 1.3.0.
- **Version 1.3.0** for the service, CLI and widget.

## What is new in 1.2.6

- **Beta channel.** **Receive beta versions** in the widget **Settings → Updates** (or `neardropctl beta [on|off]`, `POST /v1/admin/update/beta {enabled}`). Off by default: pre-releases and `-beta` / `-rc` tags are ignored. On: the newest build wins (`1.2.7-beta.2` > `1.2.7-beta.1` > `1.2.6`), and a final stable release beats its betas. A downloaded beta is not auto-installed after the option is turned off.
- **Experimental Features (Labs).** **Settings → Updates → Experimental Features**, off by default, with the warning **These features may be unstable and cause crashes**. Each experiment has its own switch, a description, known bugs and **Report a bug**. CLI: `neardropctl experimental [on|off]` and `neardropctl experiment <id> [on|off]`; admin API: `POST /v1/admin/experimental {enabled}` and `POST /v1/admin/experiment {id, enabled}` (returns `409 disabled_remotely` while listed remotely). `status.experiments` has `enabled`, `active` and `items`. State is saved in `config.json` (`experimental_enabled`, `experiments`).
- **Kill switch.** The service reads [`experiments.json`](../experiments.json) from the repository (`{"disabled": ["device_tab"]}`) every 6 hours; listed experiments turn off, show **Turned off remotely for now.** and cannot be re-enabled while listed.
- **First experiment: Device tab.** `device_tab` adds a **Device** tab to the widget: early preview of trusted and blocked devices with **Untrust**, **Block** and **Unblock**.
- **Feedback.** **Report a bug** on each experiment and **Send beta feedback** in Updates (shown on beta builds or with the beta channel on) open a prefilled GitHub issue in your browser; nothing is sent without your confirmation.
- **Version 1.2.6** for the service, CLI and widget.

## What is new in 1.2.4

- **Deny instead of Block.** Pending request cards show **Allow once**, **Deny** and **Always trust**. **Deny** (`POST /v1/admin/request {id, decision:"deny"}`) rejects the request without blocking the device; the phone shows the request as denied and can ask again.
- **Block only for repeat senders.** The service counts requests per device in a 5 minute window. Pending requests expose `recent` (requests from this device in the last 5 minutes, including this one) and `can_block` (`recent > 3`) in `status.requests` / `status.request`. When `can_block` is true, the widget card shows **Sent N requests in 5 minutes.** and a **Block this device** button, and `neardropctl requests` only lists `block` for those devices.
- **Version 1.2.4** for the service, CLI and widget.

## What is new in 1.2.2

- **Hyper Island overlay removed from Linux.** Hyper Island is the Android feature on Xiaomi phones with HyperOS 3, not a desktop overlay. The top-screen island pill, its overlay window, the shared ownership singleton and the **Hyper Island pill** setting are removed; plugin installs that came from 1.2.1 are cleaned up because the installer replaces the whole plugin folder. Star animations on the Send and Receive hero cards are kept.
- **Version 1.2.2** for the service, CLI and widget (Android 1.2.2 adds the Hyper Island support on HyperOS 3).

## What is new in 1.2.1

- **Three tabs.** The popout is now a Material 3 Expressive tab shell with a sliding indicator and a global notice: **Send** (hero, staged files/folders, nearby phones with Send/Trust/Block/Untrust/Unblock), **Receive** (hero, pending requests with Allow once / Always trust / Block, incoming progress, received files) and **Settings** (This PC, Trusted devices, Blocked devices, Updates, Reload widget). The tab switches to Receive when a new request arrives.
- **One-click update that reloads everything.** `install.sh plugin` now builds the new plugin folder in `.NearDrop.new.$$`, copies an explicit file list, verifies every file with `cmp` and the version, then swaps the folder in one step (stale files from older versions are removed). `install.sh update` returns a real exit code when the service or plugin fails. The daemon writes `update.log` with a final `__NEARDROP_UPDATE_RC__=` marker and exposes it as `status.update.last` (`{at, ok, running, error, log}`), checks the installed plugin folder (`status.plugin`: `version`, `complete`, `missing`, `matches`) and exposes `POST /v1/admin/plugin/reload` (tries `dms ipc call plugins reload nearDrop`, then `dms ipc plugin-scan reload/rescan nearDrop`). In the widget, **Update now** checks if needed, installs, waits for the result, then reloads the widget by itself. If the service version and the widget files differ, the widget never reloads a half-updated folder: it shows a notice (and **Reload** / `./install.sh plugin` guidance) instead.
- **Star animations.** `NearDropSparkles.qml` (Canvas) draws small stars rising into the top edge with a short trail and twinkle, plus a 12-star burst on request arrival and on actions. Used on the Send / Receive hero cards. Density and speed follow `status.appearance` (`stars` 0.3–1.5, `speed` 0.5–1.6 from the Android appearance settings); toggle with the plugin setting **Star animations**.
- **Service polish.** `GET /v1/admin/appearance` and the `appearance` block in `/v1/admin/status`; the widget polls faster while a request is waiting or an update is running. Version **1.2.1**.

## What is new in 1.2.0

- **Trusted devices replace paired devices.** There are no pairing codes anymore. The incoming whitelist is **Trusted**, the incoming blacklist is **Blocked**. Old `paired` entries are reset once on upgrade (no migration): the trusted list starts empty and devices ask again.
- **Allow once / Always trust / Block.** An unknown device asks with `POST /v1/request`. The widget shows a simple card with **Allow once**, **Always trust** and **Block**. Blocked devices are refused immediately. Trusted devices are allowed with no prompt. Legacy `/v1/pair` answers HTTP 410 with a clear message.
- **One clean pill.** The bar pill shows a short icon + state: `NearDrop`, `Receiving 42%`, `Sending 88%`, `?`, `Received`, `Sent`, `1 ready`, `Offline`… Its width is hard-capped (128 px horizontal, 58 px vertical) and measured from the text so it never overflows the bar; long states elide, and the vertical pill shortens progress to `42%`. It has a state pop, busy rotation, attention halo and a drop highlight. Dragging files onto the pill highlights it and opens the popout after a short hover; dropping queues them and opens the popout.
- **Everything from the widget.** Pick files or a folder, remove/clear staged items, send, trust/untrust, block/unblock, resolve requests, open the save folder or a received file, rename the PC, change the save folder, check for and install updates (layout in 1.2.1: Send / Receive / Settings tabs).
- **Fast send.** Right-click **Send with NearDrop** in Dolphin/Nautilus/Nemo, or drag & drop files/folders onto the bar pill or the Send card. Sending starts from the staged list with one tap.
- **Folders.** A folder is zipped on send with `X-NearDrop-Archive: folder`; the receiver extracts it safely (zip-slip protected) into a single new folder and keeps the zip if extraction fails. Folders work PC → PC, PC → phone and phone → PC.
- **Material 3 Expressive theme.** Light/dark and accent follow DMS/Dux via `Theme` roles; all text is in English.

## Install

Requirements: Linux with Python 3, systemd user services, `curl`, and DMS or Dux 2.x with plugins. `firewalld` is optional; `install.sh` opens `8787/tcp` and `8787/udp` when it is active. With `ufw` or another firewall, open those ports yourself.

```bash
tar -xzf NearDrop-linux-1.2.2.tar.gz
cd NearDrop-linux-1.2.2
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

After installing the plugin: DMS Settings → Plugins → Scan for Plugins, then enable **NearDrop**. The plugin settings hold the service port (default `8787`) and **Star animations**.

To update later: do nothing. The widget checks for a new `linux-v` release and installs it by itself when no transfer, send, staged file, prepare job or pending request is running (the bar pill shows **Updating…**, **Upgrading…**, **Update OK** or **Update Error**). You can also press **Settings → About & version → Check updates** or **Update to vX**, or download a new `linux-v` archive and run `./install.sh update`. The installer restarts the service, updates the plugin files and reloads the plugin. If the widget files are stale, run `./install.sh plugin` and press **Reload widget**.

## Beta channel

- **Toggle.** Android: Settings → App → Updates → **Receive beta versions**. Linux: widget **Settings → About & version → Update and version settings → Receive beta versions**, saved as `update_beta` in `config.json` (also `neardropctl beta [on|off]` or `POST /v1/admin/update/beta {enabled: true|false}`, which switches the channel and checks again right away). `status.update.beta` shows the current channel.
- **Tags.** Stable releases use `android-vX.Y.Z` / `linux-vX.Y.Z`. Beta builds use `android-vX.Y.Z-beta.N` / `linux-vX.Y.Z-beta.N` and are marked **pre-release** on GitHub (never mark a beta as latest).
- **Stable users** (option off) ignore every pre-release and every tag with a `-beta` / `-rc` suffix, even if the pre-release box was forgotten.
- **Beta users** (option on) get the newest build, where `1.2.7-beta.2` > `1.2.7-beta.1` > `1.2.6`, and the final `1.2.7` stable beats its betas. A downloaded beta is not auto-installed after the option is turned off.
- **Feedback.** On beta builds (or with the beta channel on), **Send beta feedback** in Settings → About & version → Update and version settings opens a prefilled GitHub issue with version, channel, system and PC name.

## Experimental features (Labs)

Off by default. Turn on **Experimental Features** in the widget **Settings → Experimental** (or `neardropctl experimental on`), then enable each experiment separately (`neardropctl experiment device_tab on`).

- Each experiment shows a description, known bugs and **Report a bug** (prefilled GitHub issue with the `bug` label).
- Remote kill switch: the repository [`experiments.json`](../experiments.json) lists disabled experiment ids. The service refreshes it every 6 hours (`NEARDROP_EXPERIMENTS_URL` overrides the URL), turns listed experiments off and refuses to re-enable them while listed.
- First experiment, `device_tab`: adds a **Device** tab preview to the widget with trusted and blocked devices.

## Using the widget

Click the bar pill to open the popout. It has three tabs (four with the experimental **Device** tab) and a global notice:

- **Send** — status card while sending, **Files** / **Folder** buttons (also drop files on the pill or use Send with NearDrop), the ready-to-send list with **Clear**, and nearby phones with **Send** (**Unblock** when blocked). The phone list refreshes when Send opens, after a pick and with the refresh icon.
- **Receive** — pending requests with **Allow once / Deny** and **Always trust** (plus **Block** after more than 3 requests from the same device in 5 minutes), live receive progress, **Text from <phone>** for shared text (`/v1/clip`) and received files (**Open folder**). The badge on the Receive tab shows the number of requests.
- **Settings** — a menu of rows that open sub-pages: This PC (name, address, versions, save folder, PC check), Trusted & blocked, Appearance (accent presets and hue, Stars, Animation speed, Corner roundness, Animations, Star trails), Updates (check, update, beta channel, **Reload widget**, **Beta feedback**, installer log), Labs (master switch, experiments, **Report a bug**) and About.
- **Device** (experimental) — early Device tab preview: trusted and blocked devices with **Untrust**, **Block**, **Unblock**.

The widget does not poll `/status` every second. It keeps one long-poll request open on `/v1/admin/wait` (20 s server timeout); the service answers as soon as the state changes. One-shot `/status` requests run on startup, when the popout opens and after user actions.

### Pill states

| State | Shows |
| --- | --- |
| Idle / offline | app icon + `NearDrop` / `Offline` |
| Receiving / sending | `Receiving 42%` / `Sending 88%` |
| Waiting for the phone | `Waiting` |
| Request pending | app icon + `Request`, blinking white |
| Sent / received batch | `Sent` / `Received` |
| Staged files | `1 ready` |
| Update badge in popout | Receive tab badge, Settings → About & version |

## Trust and send

1. Both devices on the same Wi-Fi network (avoid guest networks with client isolation).
2. On the phone, share or pick files and send to the PC. The PC pill shows `Request` (blinking white) and the **Receive** tab shows a request with **Allow once**, **Deny** and **Always trust**.
   - **Allow once**: accepts this request only.
   - **Deny**: rejects this request without blocking the device; it can ask again.
   - **Always trust**: adds the device to the incoming whitelist and returns a trust token; next sends go straight through.
   - **Block this device**: only shown after more than 3 requests from the same device in 5 minutes; adds the device to the blacklist so all its incoming transfers are refused (`blocked`).
3. PC → phone: in the widget **Send**, add files/folder, pick a nearby Android phone, tap **Send**. If the phone does not trust this PC yet, the phone shows **Allow once / Always trust / Deny** (plus **Block this device** after repeat requests); the PC pill shows `Waiting`, then sending progress. After **Always trust** the PC saves the phone's token and sends directly next time.
4. Quick send on the PC: right-click files/folders → **Send with NearDrop** (Dolphin/Nautilus/Nemo), or drop them on the pill/Send card. They appear in **Send** as staged files; pick a phone and tap **Send**.
5. Files arrive in the save folder (`~/Pictures/NearDrop` by default). Folders sent from a phone are extracted into their own folder.

If the phone does not see the PC, check the Wi-Fi and the PC address shown in **This PC** / `neardropctl status`.

## Protocol summary (1.2)

- **Discovery** — UDP broadcast on port 8787 (`NEARDROP_DISCOVER_PORT` overrides the UDP port; the HTTP port is advertised in the reply, not used for discovery). `NEARDROP_DISCOVER_V1`; replies use `NEARDROP_HELLO_V1 {…}` with `kind: "pc"` or `"android"`, id, name, port and (Android) session token. `/v1/info` returns id, name, port, kind, proto `2`, version.
- **Clipboard** — `POST /v1/clip` with `{text}` and `X-NearDrop-Device` / `X-NearDrop-Token` (trusted device required; empty text or more than 20000 characters gets HTTP 400). `GET /v1/clip` returns the latest text and the last 10 entries.
- **Requests** — `POST /v1/request` with `{device_id, device_name, kind, files, bytes, first_file}`:
  - blocked → HTTP 200 `{ok:false,status:"blocked",error:"blocked"}`;
  - trusted → `{ok:true,status:"allowed",token:"…"}` (token lets the sender upload directly next time);
  - unknown → `{ok:true,id,status:"pending"}`.
  - `GET /v1/request?id=…&device=…` returns `status` and `token` when allowed.
  - Pending requests in `status.requests` / `status.request` carry `recent` (requests from this device in the last 5 minutes, including this one) and `can_block` (`recent > 3`).
- **Admin** — `POST /v1/admin/request {id, decision:"once"|"trust"|"block"|"deny"}`; `POST /v1/admin/trust {device_id, name, kind, decision:"trust"|"block"|"untrust"|"unblock"}`; legacy `{id, allow:true|false}` and `/v1/admin/unpair` still work.
- **Transfers** — `POST /v1/transfer` with headers `X-NearDrop-Device`, `X-NearDrop-Token` (trust token), or `X-NearDrop-Request` for an approved request; `X-NearDrop-Kind`, `X-NearDrop-Name` (base64), `X-NearDrop-Mime`, `X-NearDrop-From`, optional batch headers and `X-NearDrop-Archive: folder` for zipped folders. Blocked devices get HTTP 403 `blocked`.
- **Pairing** — `POST /v1/pair` and `/v1/admin/code` return HTTP 410 `pairing_removed`.
- **Appearance** — `appearance` in `/v1/admin/status` and `POST /v1/admin/appearance` accept `theme`, `accent`, `speed` (0.5–1.6), `stars` (0.3–1.5), `accent_hue` (`null` or 0–360), `corners` (0–1), `glow`, `motion`, `trail` and `tab_animation` (booleans). `glow` and `tab_animation` are still accepted for compatibility but have no control in the 1.5.1-beta.5 Settings page.
- **Capabilities** — `GET /v1/admin/capabilities` runs a fresh detection and returns `{ok, items:[{id,label,ok,optional,detail}], protocols, checked_at, checked}` (also cached in `status.capabilities.result`); `POST /v1/admin/capabilities {done: true|false}` saves `capabilities_done` in `config.json` and returns `{ok, checked}`. `status.capabilities` is `{checked, result}`.
- **Loopback admin API** — `/v1/admin/status` (includes `appearance`, `plugin`, `clip`, `capabilities`, `update.beta` and `update.last`), `/v1/admin/wait?timeout=20` (long-poll: answers when the status changes, or after 20 s with `wait_changed: false`), `/appearance`, `/capabilities`, `/plugin/reload`, `/pill`, `/nearby`, `/queue`, `/send`, `/request`, `/trust`, `/pick_files`, `/pick_send_folder`, `/pick_folder`, `/open`, `/name`, `/receive_dir`, `/update/check`, `/update/beta`, `/experimental`, `/experiment`, `/update/install`, `/hold`, `/file`. `POST` requires `Content-Type: application/json` (415 otherwise) and a local `Origin` (403 otherwise).
- **Updates** — daemon checks GitHub `linux-v` releases, downloads the archive, validates paths, runs `install.sh update` in a wrapper that logs to `~/.config/neardrop/update.log` and writes `__NEARDROP_UPDATE_RC__=<code>`. The installer reloads the DMS plugin. The widget updates automatically: `/v1/admin/update/check`, then `/v1/admin/update/install`, then it confirms with `update.installing`, `update.last.running/ok/at/error`, `version` and `plugin.version/complete` from `/v1/admin/status`. It never calls `/plugin/reload` by itself; only the manual **Reload widget** / **Reload** buttons do.

## Files and troubleshooting

- Config, trusted/blocked lists and peer tokens: `~/.config/neardrop/config.json` (mode 600).
- Received files: `~/Pictures/NearDrop` by default; change in **This PC → Change folder** or `neardropctl folder <path>`.
- Logs: `journalctl --user -u neardropd -f`.
- Widget offline: `systemctl --user status neardropd`, then `./install.sh doctor`.
- Capsule missing after enabling the widget: check `~/.config/dms/plugins/NearDrop/plugin.json` (version 1.5.1-beta.9), run `./install.sh plugin` to replace the folder cleanly (old files removed), and check that DMS 2.x/Dux is running. If DMS shows `Property value set multiple times`, the widget files set a property twice and must be replaced with `./install.sh plugin`. After an update fails with a QML `File name mismatch` error, run `dms restart` once: Qt keeps the plugin folder listing for the life of the shell. Releases after 1.5.1-beta.7 put new files in `assets/` so hot reload works.
- Update failed: `cat ~/.config/neardrop/update.log` (the last lines are also shown in **Settings → About & version → Update and version settings**). If the widget files do not match the service, run `./install.sh plugin`, then **Reload widget**.
- Firewall: open `8787/tcp` and `8787/udp` (`sudo ufw allow 8787`, or `./install.sh firewall`; `./install.sh doctor` checks it).

## Verification and limits

- The daemon 1.2 was tested locally with a full protocol harness: schema reset, `/v1/pair` 410, pending → once/trust/block/unblock, blocked refusal, zip-slip safe folder extraction, folder send/receive, staged queue/send, peer token reuse and revocation with one retry (all checks passed).
- The 1.2.2 changes were checked locally: Python syntax of `neardropd` / `neardropctl`, `bash -n install.sh`, a running `neardropd` answering `/v1/info` and `/v1/admin/status`, and `install.sh plugin` with a fake `dms` in `PATH` (old 1.2.1 files including the Hyper Island overlay removed, 9 files identical to the source). QML files were compiled and rendered in an offscreen Qt Quick runtime with API stubs: the three tabs and the widget root (stars kept, no island overlay).
- The 1.3.2-beta.1 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, a QML brace/paren/bracket balance check over all plugin files, and a live daemon smoke test (version 1.3.2-beta.1, `/v1/info`, `/v1/admin/status`, `GET /v1/admin/capabilities` item list and protocols, `POST /v1/admin/capabilities {done:true}` persisted after restart, 415 on non-JSON). The new Settings layout, dropdown and device-check screen were not rendered in a QML/DMS runtime here.
- The 1.3.1 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, a QML brace/paren/bracket balance check, and a live daemon smoke test (version 1.3.1, `/v1/admin/appearance` defaults, POST with `accent_hue`, `corners`, `glow`, `motion`, `trail`, `tab_animation`, `status.appearance` persistence, clamping and bad-type rejection, 415 on non-JSON). The new QML animations and personalization controls were not rendered in a QML/DMS runtime here.
- The 1.3.0 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n` on `install.sh` / `uninstall.sh`, a live daemon smoke test (version 1.3.0, `/v1/admin/trust`, `/v1/clip` POST/GET/history/too long/bad token, `status.clip`, admin 415 / 403, UDP discovery reply on the discovery port with the advertised HTTP port), and a QML brace/paren balance check. The clipboard tools `wl-copy` / `xclip` / `xsel` were not installed here, so the copy to the desktop clipboard itself is best effort and not checked.
- The 1.5.1-beta.2 changes were checked statically: QML brace/paren/bracket balance on the changed widget files, checks of every field against the daemon (`update.installing`, `update.last`, `plugin.version`, `plugin.complete`), and `python3 -m py_compile` on `neardropd` / `neardropctl`. The new automatic update was not run in a live DMS/Dux session.
- The 1.5.1-beta.4 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, a live daemon smoke test of `/v1/admin/wait` (1 s timeout returned after 1.0 s with `wait_changed: false`; a name change returned in 0.75 s with `wait_changed: true`), and a Qt 6.12 `QQmlComponent` load of all 9 QML files (no syntax or duplicate-property error; only the missing libGL in this container stopped QtQuick). The plugin still was not loaded in a live DMS/Dux session, so the new bottom navigation, sub-pages, pill icon and blinking Request pill were not seen on screen.
- The 1.5.1-beta.3 fix was checked with Qt 6.12 QML tooling (PySide6). Compiling the 1.5.1-beta.2 `NearDropSendTab.qml` and `NearDropReceiveTab.qml` with `QQmlComponent` reproduced `Property value set multiple times` at 133:25 and 159:25; the fixed files report no duplicate binding and no syntax error (only the missing QtQuick graphics libraries in this container). `qmllint --bare` reported no syntax errors, and a duplicate-binding scan over all 9 plugin QML files found no other property bound twice. The widget still was not loaded in a live DMS/Dux session.
- The 1.5.1-beta.5 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, a live daemon smoke test of the new update launcher (a fake `systemd-run` receives `--user --unit`, the installer runs in a working directory with `install.sh`, and its log ends with the result marker; the detached fallback also writes the marker), the 120 s stale-log check, and a Qt 6.12 `QQmlComponent` load of all 9 QML files (no syntax or duplicate-property error). The real systemd restart with the installer in a transient unit, and the new Settings → Appearance page, were not run on a live desktop.
- The 1.5.1-beta.7 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, `jq` on `plugin.json`, a Qt 6.12 `QQmlComponent` load of all 9 QML files (all OK), a Qt 6.12 runtime check of the pill and widget (fixed width 156 horizontal / 66 vertical, "NearDrop request" label and logo paths, "Send" hint label, popout switched to the Send tab on `sendOpenTick`, stale widget calling one auto reload), and a full simulated widget update on a fake GitHub release (old 1.5.1-beta.7 daemon → check → install → `install.sh update` → new 1.5.1-beta.8 service, plugin folder with `assets/`, `update.log` ending in `__NEARDROP_UPDATE_RC__=0`). Two reload cases passed: when the installer's plugin reload failed, the new service retried it (`post-update plugin reload ok`); when the installer reload succeeded, the new service skipped its extra reload (`plugin already reloaded after update`). Fake `systemd-run`, `systemctl` and `dms` were used; no real DMS shell or real systemd restart ran here.
- The 1.5.1-beta.8 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, `plugin.json` version, a Qt 6.12 `QQmlComponent` load of all 9 QML files (all OK), and Qt 6.12 runtime checks of the widget and popout: a send error `declined on the phone` gives activity `denied`, pill label `Denied` with the `block` icon, send page title `Denied` and detail `Denied on the phone.` (also for an error that says `denied`), while a plain network error still shows `Failed` / `Could not send`. The widget was not loaded in a live DMS/Dux session, so the Denied pill was not seen on screen.
- The 1.5.1-beta.9 changes were checked locally: `python3 -m py_compile` on `neardropd` / `neardropctl`, `bash -n install.sh`, `plugin.json` version, and a Python check of the batch notification: a finished 3-file batch calls `notify-send` once with `3 files received`, the total size, the sender and the file names; a single file gives `File received` with its name and size; without `notify-send` the call is skipped without error. The real desktop notification was not displayed here (no desktop session).
- **Not checked here:** the plugin was not loaded inside a live DMS/Dux session on a real Wayland desktop, so the real bar layout, white blink size over the host capsule, theme accents, drag & drop from a file manager (2 second hold, Send morph, drop → Choose device) and a real GitHub update with systemd still need to be tried on the desktop.
