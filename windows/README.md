# NearDrop for Windows — 2.0.0-beta.1

NearDrop 2.0 has a Windows tray app (`neardrop_win.py`) that runs the shared
NearDrop service (`../pc/neardropd`), the shared AirDrop engine
(`../pc/airdrop`) and speaks the NearDrop protocol with the Android app **and**
Apple AirDrop with iPhone, iPad and Mac (beta).

This folder builds the Windows **Setup.exe** on Linux, with no root and no
Windows machine:

- **Payload** (`payload/`, git-ignored): Python 3.12 embeddable (amd64) + the
  runtime wheels + the app files + NekoDrop 3.7.4 (the AirDrop radio).
- **Installer** (`build/NearDrop-Windows-2.0.0-beta.1-Setup.exe`): NSIS 3.10,
  x64, per-machine, GPL-3.0.

## Install (for users)

1. Run `NearDrop-Windows-2.0.0-beta.1-Setup.exe` (64-bit Windows 10 or 11).
2. Keep the **AirDrop radio (NekoDrop 3.7.4)** component if you want AirDrop.
   It is a separate GPL-2.0 program; uncheck it (or use `/SKIPNEKO`) to install
   NearDrop only. NekoDrop stays installed if NearDrop is later uninstalled.
3. NearDrop starts in the system tray and starts with Windows.

For AirDrop: open NekoDrop once, set its AirDrop mode to **On demand** (or
**Concurrent**), and turn its own "Allow receiving" off. Then in NearDrop's
tray menu choose **AirDrop → Turn on for 15 minutes**; on the iPhone choose
*Share → AirDrop* and set AirDrop to **Everyone for 10 Minutes**.

### Tray app

`neardrop_win.py` (pystray + Pillow) launches `neardropd` as a background
process (`pythonw.exe`, no console window) and only talks to the local admin
API on `127.0.0.1:8787`. It shows one tray icon with:

- the PC name and version;
- pending requests, each with **Allow once / Always allow / Deny** (and
  **Block** when the device repeats requests), for Android and AirDrop;
- **Send files…** / **Send folder…** submenus listing nearby devices
  (`iPhone (AirDrop)`, Android phones), with a file/folder picker;
- **AirDrop** submenu: state and remaining time, *Turn on for 15 minutes*,
  *Turn on for 60 minutes*, *Turn off*, radio error or setup hint, and
  *Get NekoDrop (AirDrop radio)…* (opens the NekoDrop program when installed,
  otherwise its releases page);
- **Open received files**, **Rename this PC…**, **Start with Windows**
  (checkbox), **Quit** (turns AirDrop off and stops the service).

Desktop notifications: new request, received batch (Android or AirDrop), sent
items, send failure, AirDrop on/off/error. Only one tray instance runs per
session (named mutex).

Files and logs: settings in `%APPDATA%\NearDrop\config.json`, received files
in `%USERPROFILE%\Downloads\NearDrop`, logs in `%APPDATA%\NearDrop\logs\`
(`daemon.log`, `tray.log`). The daemon finds the AirDrop engine in
`<install>\app\airdrop` and the Python packages in the embedded Python's
`Lib\site-packages`.

## Build

Requirements on the Linux build host: `bash`, `curl`, `unzip`, `dpkg-deb`,
`python3` with `pip`, and internet access for the first build.

```bash
windows/build-payload.sh      # Python + wheels + app + NekoDrop -> windows/payload/
windows/build-installer.sh    # payload (refreshed) + NSIS compile -> windows/build/*.exe
```

`build-installer.sh` always refreshes the payload from the current sources
(`neardrop_win.py`, `../pc/neardropd`, `../pc/neardropctl`, `../pc/airdrop`,
`../LICENSE`, `../THIRD_PARTY_NOTICES.md`) and then compiles `installer.nsi`.
With the caches in `windows/build/cache` a rebuild takes a few seconds.

- **makensis**: taken from `PATH` when present. Otherwise `build-installer.sh`
  downloads the Ubuntu `nsis` + `nsis-common` 3.10-2ubuntu2.1 packages (amd64 or
  arm64) from `archive.ubuntu.com` and unpacks them to `windows/build/nsis/`.
  That `makensis` runs natively on Linux; NSIS is only needed at build time.
- Output can be moved with `NEARDROP_WIN_OUT=file`.

### What `build-payload.sh` puts in `windows/payload/`

| Folder | Contents |
| --- | --- |
| `python/` | Python 3.12.10 embeddable (amd64), SHA-256 checked, `python312._pth` rewritten to add `Lib\site-packages`, `..\app` and `import site`. |
| `python/Lib/site-packages/` | Windows wheels (win_amd64, CPython 3.12), pinned in the script: `aiohttp` 3.14.5, `cryptography` 51.0.1, `zeroconf` 0.154.1, `ifaddr` 0.2.0, `pystray` 0.19.5, `Pillow` 13.0.0, `winrt-Windows.Devices.Bluetooth.Advertisement` 10.0.28000.3231 + `winrt-runtime` 4.2.1, with their dependencies. |
| `app/` | `neardrop_win.py` (tray app), `neardropd`, `neardropctl`, `airdrop/` (AirDrop protocol + owly/NekoDrop radio clients), `icon.ico` (made from `pc/dms-plugin/NearDrop/NearDropIcon.png`), `LICENSE-GPL-3.0.txt`, `THIRD_PARTY_NOTICES.txt`. |
| `redist/` | `nekodrop-3.7.4-setup.exe` (SHA-256 `99b15668…ac9a` checked, official release asset), `nekodrop-LICENSE.txt` (GPL-2.0), `README.txt` (what NekoDrop is, source link). |

The NekoDrop installer is fetched at build time into the payload and embedded
compressed in the Setup.exe.

## What the installer does

`windows/installer.nsi` (MUI2, English, admin):

1. License page (GPL-3.0), components page, install folder
   (`C:\Program Files\NearDrop`, `/D=` overrides).
2. Stops a running NearDrop from the same folder (PowerShell/CIM: only
   `pythonw.exe`/`python.exe` whose path or command line contains the install
   folder, so the Setup/uninstaller itself is never touched).
3. Installs `python\`, `app\`, `redist\README.txt`, `redist\nekodrop-LICENSE.txt`.
4. Shortcuts on the Desktop and in Start Menu `NearDrop`, plus an uninstall
   shortcut; the shortcuts and the Finish page run
   `pythonw.exe "$INSTDIR\app\neardrop_win.py"` (no console window).
5. Autostart for every user (`HKLM\...\Run\NearDrop`), and a Windows Firewall
   rule allowing `pythonw.exe` (TCP/UDP 8787, and TCP 8771 on the AWDL adapter).
6. Optional **AirDrop radio (NekoDrop 3.7.4)** section: runs the bundled
   official installer silently (`/VERYSILENT /SUPPRESSMSGBOXES /NORESTART`).
   `/SKIPNEKO` disables the section. Deselecting it is enough for the GUI.
7. Uninstaller: stops NearDrop, removes the firewall rule, autostart entry,
   shortcuts and files. User data (`%APPDATA%\NearDrop`, received files) and
   NekoDrop are kept.

## AirDrop notes

- The AirDrop engine is adapted from MultiDrop (GPL-3.0). On Windows it talks
  to NekoDrop's local service pipe (`\\.\pipe\nekodrop`) to bring up the AWDL
  interface; NearDrop contains no NekoDrop code.
- NekoDrop is a separate program under GPL-2.0
  (<https://github.com/zheznanohana/nekodrop>), aggregated in one installer.
- AirDrop in this beta only accepts "Everyone for 10 Minutes" on the Apple
  device. Supported Wi-Fi cards come from NekoDrop's support list:
  <https://github.com/zheznanohana/nekodrop/blob/main/docs/COMPATIBILITY.md>.
  Without NekoDrop (or on an unsupported card), NearDrop still works with the
  Android app over the local Wi-Fi.

## Testing

`NEARDROP_WIN_ENTRY=path` builds with another entry script,
`ALLOW_MISSING_AIRDROP=1` allows a dry run when `pc/airdrop` does not exist.
Never use either variable for a release build.

What was checked on the Linux build machine:

- `build-payload.sh` + `build-installer.sh`: payload refreshed with the real
  `windows/neardrop_win.py`, Python 3.12.10 embeddable + wheels, `airdrop/`,
  licences; NSIS 3.10 compiles a valid PE Setup.exe.
- `neardrop_win.py` compiles (py_compile); its API client, polling,
  notifications, menu model and error paths were tested headlessly on Linux
  against a fake API and against the real `neardropd` (status, AirDrop failure
  notification, refresh); the pystray menu builder was checked with a stub
  `pystray` module.
- **Not checked:** the Setup.exe was not run on Windows, and the tray icon
  / notifications / pickers / autostart / NekoDrop install were not run on
  Windows (none was available). The PowerShell stop helper, firewall rules and
  `netsh` calls follow documented syntax but must be tried on a real Windows
  PC, together with the silent NekoDrop install switches.
