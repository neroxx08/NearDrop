#!/usr/bin/env python3
"""NearDrop tray app for Windows (2.0 beta).

Runs the shared NearDrop service (neardropd, same folder) in the background and
puts a tray icon with notifications in front of it:

  - incoming NearDrop requests from Android: Allow once / Always allow / Deny
  - incoming AirDrop requests from iPhone, iPad and Mac
  - send files or folders to a nearby device (Android app or Apple AirDrop)
  - AirDrop on / off (needs the NekoDrop radio, a separate GPL-2.0 program)
  - open received files, rename this PC, start with Windows, quit

Only the standard library plus pystray and Pillow (bundled in the installer's
embedded Python) are used. All admin calls go to the local service API on
127.0.0.1.
"""

import json
import os
from pathlib import Path
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
import webbrowser

VERSION = "2.0.0-beta.1"
NEKO_URL = "https://github.com/zheznanohana/nekodrop/releases/latest"
NEKO_HINT = (
    "NekoDrop is the AirDrop radio for Windows. Install it, open it once, choose "
    "On demand (or Concurrent) as AirDrop mode, and turn its own Allow receiving off."
)
RUN_KEY = r"Software\Microsoft\Windows\CurrentVersion\Run"
RUN_NAME = "NearDrop"
CREATE_NO_WINDOW = 0x08000000

APP_DIR = Path(__file__).resolve().parent
DAEMON_PATH = APP_DIR / "neardropd"
ICON_PATH = APP_DIR / "icon.ico"


def log(text):
    """Best-effort debug line in the daemon log (pythonw has no console)."""
    try:
        log_dir = config_dir() / "logs"
        log_dir.mkdir(parents=True, exist_ok=True)
        with open(log_dir / "tray.log", "a", encoding="utf-8") as handle:
            handle.write(time.strftime("%Y-%m-%d %H:%M:%S ") + str(text) + "\n")
    except Exception:
        pass


def config_dir():
    base = os.environ.get("APPDATA") or os.path.join(str(Path.home()), "AppData", "Roaming")
    return Path(os.environ.get("NEARDROP_CONFIG_DIR") or os.path.join(base, "NearDrop"))


def resolve_port():
    env = (os.environ.get("NEARDROP_PORT") or "").strip()
    if env.isdigit():
        return int(env)
    try:
        with open(config_dir() / "config.json", "r", encoding="utf-8") as handle:
            state = json.load(handle)
        port = int(state.get("port") or 0)
        if 0 < port < 65536:
            return port
    except Exception:
        pass
    return 8787


def format_bytes(size):
    try:
        value = float(size)
    except (TypeError, ValueError):
        return "0 B"
    for unit in ("B", "KB", "MB", "GB", "TB"):
        if value < 1024 or unit == "TB":
            return f"{int(value)} {unit}" if unit == "B" else f"{value:.1f} {unit}"
        value /= 1024.0
    return "0 B"


def wrap_text(text, width=46, max_lines=4):
    words = str(text or "").split()
    lines, current = [], ""
    for word in words:
        if not current:
            current = word
        elif len(current) + 1 + len(word) <= width:
            current += " " + word
        else:
            lines.append(current)
            current = word
    if current:
        lines.append(current)
    if len(lines) > max_lines:
        lines = lines[:max_lines]
        lines[-1] = lines[-1][: max(0, width - 1)].rstrip() + "…"
    return lines


# ---------------------------------------------------------------------------
# Local service API
# ---------------------------------------------------------------------------


class Api:
    """Minimal JSON client for the loopback admin API (no proxy)."""

    def __init__(self, port):
        self.port = int(port)
        self.base = f"http://127.0.0.1:{self.port}/v1/admin"
        self._opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))

    def request(self, method, path, body=None, timeout=3.0):
        data = None
        headers = {"Accept": "application/json"}
        if body is not None:
            data = json.dumps(body).encode("utf-8")
            headers["Content-Type"] = "application/json"
        req = urllib.request.Request(self.base + path, data=data, headers=headers, method=method)
        try:
            with self._opener.open(req, timeout=timeout) as response:
                code = response.status
                raw = response.read()
        except urllib.error.HTTPError as exc:
            code = exc.code
            try:
                raw = exc.read()
            except Exception:
                raw = b""
        except Exception as exc:
            return 0, {"ok": False, "error": "offline", "message": str(exc)}
        try:
            payload = json.loads(raw.decode("utf-8")) if raw else {}
        except Exception:
            payload = {}
        if not isinstance(payload, dict):
            payload = {}
        if "ok" not in payload:
            payload["ok"] = code == 200
        return code, payload

    def get(self, path, timeout=3.0):
        return self.request("GET", path, None, timeout)

    def post(self, path, body=None, timeout=10.0):
        return self.request("POST", path, body if body is not None else {}, timeout)


def error_text(code, data):
    data = data if isinstance(data, dict) else {}
    err = str(data.get("error") or "")
    msg = str(data.get("message") or "")
    table = {
        "offline": "NearDrop service is not responding.",
        "airdrop_off": "Turn AirDrop on first (menu > AirDrop > Turn on).",
        "airdrop_unavailable": msg or "AirDrop is not available on this PC.",
        "airdrop_busy": msg or "AirDrop is busy. Try again in a moment.",
        "airdrop_failed": msg or "AirDrop could not start.",
        "airdrop_starting": msg or "AirDrop is already starting.",
        "bad_files": "Add at least one file or folder first.",
        "file_not_found": "A chosen file no longer exists.",
        "device_not_found": (
            "Device not found. Keep NearDrop open on Android (same Wi-Fi), or turn "
            "AirDrop on for iPhone and iPad/Mac."
        ),
        "already_sending": "A send is already running.",
        "bad_name": "Enter a PC name.",
        "not_found": "This request is no longer pending.",
        "bad_decision": "Unknown decision.",
        "bad_minutes": msg or "Choose a duration between 1 and 120 minutes.",
    }
    return table.get(err) or msg or err or f"Request failed ({code})."


# ---------------------------------------------------------------------------
# Windows helpers (pickers, autostart, NekoDrop lookup)
# ---------------------------------------------------------------------------


def _run_powershell(script, timeout=240):
    flags = CREATE_NO_WINDOW if os.name == "nt" else 0
    proc = subprocess.run(
        ["powershell", "-NoProfile", "-STA", "-ExecutionPolicy", "Bypass", "-Command", script],
        capture_output=True,
        text=True,
        timeout=timeout,
        creationflags=flags,
    )
    return proc.returncode, (proc.stdout or "").strip(), (proc.stderr or "").strip()


def pick_files():
    if os.name != "nt":
        return []
    script = (
        "Add-Type -AssemblyName System.Windows.Forms; "
        "$d = New-Object System.Windows.Forms.OpenFileDialog; "
        "$d.Title = 'NearDrop: choose files to send'; $d.Multiselect = $true; "
        "if ($d.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) { "
        "$d.FileNames | ForEach-Object { Write-Output $_ } }"
    )
    try:
        code, out, _ = _run_powershell(script)
    except Exception as exc:
        log(f"pick_files failed: {exc}")
        return []
    if code != 0:
        return []
    return [line.strip() for line in out.splitlines() if line.strip() and os.path.isfile(line.strip())]


def pick_folder():
    if os.name != "nt":
        return []
    script = (
        "Add-Type -AssemblyName System.Windows.Forms; "
        "$d = New-Object System.Windows.Forms.FolderBrowserDialog; "
        "$d.Description = 'NearDrop: choose a folder to send'; "
        "if ($d.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) { "
        "Write-Output $d.SelectedPath }"
    )
    try:
        code, out, _ = _run_powershell(script)
    except Exception as exc:
        log(f"pick_folder failed: {exc}")
        return []
    if code != 0:
        return []
    return [line.strip() for line in out.splitlines() if line.strip() and os.path.isdir(line.strip())]


def ask_text(title, prompt, default=""):
    if os.name != "nt":
        return ""
    safe_default = str(default or "").replace("'", "''")
    safe_prompt = str(prompt).replace("'", "''")
    safe_title = str(title).replace("'", "''")
    script = (
        "Add-Type -AssemblyName Microsoft.VisualBasic; Add-Type -AssemblyName System.Windows.Forms; "
        f"$v = [Microsoft.VisualBasic.Interaction]::InputBox('{safe_prompt}', '{safe_title}', '{safe_default}'); "
        "[Console]::Out.Write($v)"
    )
    try:
        code, out, _ = _run_powershell(script, timeout=120)
    except Exception as exc:
        log(f"ask_text failed: {exc}")
        return ""
    if code != 0:
        return ""
    return out.strip()


def _entry_command():
    exe = sys.executable
    if os.name == "nt":
        pythonw = Path(exe).with_name("pythonw.exe")
        if pythonw.exists():
            exe = str(pythonw)
    return f'"{exe}" "{Path(__file__).resolve()}"'


def autostart_enabled():
    """True when NearDrop starts with Windows (installer HKLM entry or HKCU entry)."""
    if os.name != "nt":
        return False
    try:
        import winreg
    except Exception:
        return False
    for root in (winreg.HKEY_CURRENT_USER, winreg.HKEY_LOCAL_MACHINE):
        for view in (winreg.KEY_WOW64_64KEY, winreg.KEY_WOW64_32KEY):
            try:
                with winreg.OpenKey(root, RUN_KEY, 0, winreg.KEY_READ | view) as key:
                    value, _ = winreg.QueryValueEx(key, RUN_NAME)
                if str(value or "").strip():
                    return True
            except OSError:
                continue
    return False


def set_autostart(enabled):
    """Toggle the HKCU Run entry. Returns (ok, message)."""
    if os.name != "nt":
        return False, "Only on Windows."
    try:
        import winreg
        if enabled:
            with winreg.CreateKeyEx(winreg.HKEY_CURRENT_USER, RUN_KEY, 0, winreg.KEY_SET_VALUE) as key:
                winreg.SetValueEx(key, RUN_NAME, 0, winreg.REG_SZ, _entry_command())
            return True, ""
        errors = []
        for root, label in ((winreg.HKEY_CURRENT_USER, "user"), (winreg.HKEY_LOCAL_MACHINE, "machine")):
            try:
                with winreg.OpenKey(root, RUN_KEY, 0, winreg.KEY_SET_VALUE) as key:
                    winreg.DeleteValue(key, RUN_NAME)
            except FileNotFoundError:
                pass
            except OSError:
                errors.append(label)
        if errors and autostart_enabled():
            return False, (
                "The installer's start-up entry needs administrator rights. "
                "Turn it off in Task Manager > Startup apps, or run NearDrop as administrator."
            )
        return True, ""
    except Exception as exc:
        return False, str(exc)


def find_nekodrop():
    """Best-effort lookup of the installed NekoDrop program (optional radio)."""
    if os.name != "nt":
        return ""
    import winreg

    roots = (
        (winreg.HKEY_LOCAL_MACHINE, r"Software\Microsoft\Windows\CurrentVersion\Uninstall"),
        (winreg.HKEY_LOCAL_MACHINE, r"Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall"),
        (winreg.HKEY_CURRENT_USER, r"Software\Microsoft\Windows\CurrentVersion\Uninstall"),
    )
    folders = []
    for root, path in roots:
        try:
            with winreg.OpenKey(root, path) as uninstall:
                index = 0
                while True:
                    try:
                        name = winreg.EnumKey(uninstall, index)
                    except OSError:
                        break
                    index += 1
                    try:
                        with winreg.OpenKey(uninstall, name) as entry:
                            display = ""
                            try:
                                display, _ = winreg.QueryValueEx(entry, "DisplayName")
                            except OSError:
                                pass
                            if "nekodrop" not in str(display or "").lower():
                                continue
                            for value_name in ("InstallLocation", "DisplayIcon"):
                                try:
                                    value, _ = winreg.QueryValueEx(entry, value_name)
                                except OSError:
                                    continue
                                value = str(value or "").strip().strip('"')
                                if not value:
                                    continue
                                if "," in value and value.lower().endswith(".exe,0"):
                                    value = value.rsplit(",", 1)[0]
                                candidate = Path(value.strip('"'))
                                if candidate.is_file() and candidate.suffix.lower() == ".exe":
                                    return str(candidate)
                                if candidate.is_dir():
                                    folders.append(candidate)
                    except OSError:
                        continue
        except OSError:
            continue
    for extra in (
        os.environ.get("ProgramFiles", r"C:\Program Files") + r"\NekoDrop",
        os.environ.get("ProgramFiles(x86)", r"C:\Program Files (x86)") + r"\NekoDrop",
        os.environ.get("LOCALAPPDATA", "") + r"\Programs\NekoDrop",
        os.environ.get("LOCALAPPDATA", "") + r"\NekoDrop",
    ):
        if extra and os.path.isdir(extra):
            folders.append(Path(extra))
    names = ("nekodrop.exe", "NekoDrop.exe", "nekodrop-gui.exe", "nekodrop-tray.exe", "nekodrop-app.exe")
    for folder in folders:
        for name in names:
            candidate = folder / name
            if candidate.is_file():
                return str(candidate)
        try:
            for child in sorted(folder.glob("*.exe")):
                if "nekodrop" in child.name.lower() and "setup" not in child.name.lower():
                    return str(child)
        except OSError:
            pass
    return ""


def open_target(target):
    """Open a file, folder or URL with the default Windows program."""
    try:
        os.startfile(str(target))  # type: ignore[attr-defined]
        return True
    except Exception:
        try:
            webbrowser.open(str(target))
            return True
        except Exception:
            return False


# ---------------------------------------------------------------------------
# Daemon process
# ---------------------------------------------------------------------------


class Daemon:
    """Spawns and stops neardropd (the shared service)."""

    def __init__(self):
        self.proc = None
        self.log_handle = None

    def _python(self):
        exe = Path(sys.executable)
        if os.name == "nt":
            console = exe.with_name("python.exe")
            if console.exists():
                return str(console)
        return str(exe)

    def spawn(self):
        if not DAEMON_PATH.exists():
            log(f"daemon script not found: {DAEMON_PATH}")
            return False
        if self.proc is not None and self.proc.poll() is None:
            return True
        log_dir = config_dir() / "logs"
        log_dir.mkdir(parents=True, exist_ok=True)
        self.log_handle = open(log_dir / "daemon.log", "ab", buffering=0)
        env = dict(os.environ)
        env.setdefault("PYTHONUTF8", "1")
        env.setdefault("PYTHONIOENCODING", "utf-8")
        flags = CREATE_NO_WINDOW if os.name == "nt" else 0
        try:
            self.proc = subprocess.Popen(
                [self._python(), "-u", str(DAEMON_PATH)],
                cwd=str(APP_DIR),
                stdin=subprocess.DEVNULL,
                stdout=self.log_handle,
                stderr=subprocess.STDOUT,
                creationflags=flags,
                env=env,
                close_fds=True,
            )
        except Exception as exc:
            log(f"could not start neardropd: {exc}")
            return False
        return True

    def ensure(self):
        if self.proc is not None and self.proc.poll() is None:
            return
        self.spawn()

    def stop(self):
        proc, self.proc = self.proc, None
        if proc is not None and proc.poll() is None:
            try:
                proc.terminate()
                proc.wait(timeout=5)
            except Exception:
                try:
                    proc.kill()
                except Exception:
                    pass
        if self.log_handle is not None:
            try:
                self.log_handle.close()
            except Exception:
                pass
            self.log_handle = None


# ---------------------------------------------------------------------------
# Tray menu model and controller (no pystray import here: testable headless)
# ---------------------------------------------------------------------------


class Entry:
    """One tray menu entry. children -> submenu, checked -> checkbox."""

    __slots__ = ("text", "action", "enabled", "checked", "children")

    def __init__(self, text, action=None, *, enabled=True, checked=None, children=None):
        self.text = text
        self.action = action
        self.enabled = enabled
        self.checked = checked
        self.children = children


class Controller:
    def __init__(self, api, daemon=None, notifier=None, ui_signal=None, stop_icon=None):
        self.api = api
        self.daemon = daemon
        self.notifier = notifier or (lambda title, msg: None)
        self.ui_signal = ui_signal or (lambda: None)
        self.stop_icon = stop_icon or (lambda: None)
        self.lock = threading.RLock()
        self.stop_event = threading.Event()
        self.quitting = False
        self.online = False
        self.status = {}
        self.nearby = []
        self._nearby_at = 0.0
        self._initialized = False
        self._seen_requests = set()
        self._last_done_seq = None
        self._send_mark = None
        self._send_was_active = False
        self._air_prev = None
        self._sig = None
        self._last_poll_ok = 0.0
        self._nekodrop_path = None

    # -- notifications ------------------------------------------------------

    def notify(self, title, message):
        try:
            self.notifier(str(title), str(message))
        except Exception as exc:
            log(f"notify failed: {exc}")

    # -- polling ------------------------------------------------------------

    def poll_once(self):
        """Poll the service once, send notifications for new events, return True if the UI changed."""
        changed = False
        with self.lock:
            if self.quitting:
                return False
            code, status = self.api.get("/status", timeout=1.5)
            if code != 200 or not status.get("ok"):
                was_online = self.online
                self.online = False
                self.status = {}
                if not was_online and self._sig is None:
                    self._sig = ("offline",)
                    changed = True
                elif was_online:
                    self._sig = ("offline",)
                    changed = True
                    if self._initialized:
                        self.notify("NearDrop", "NearDrop service stopped. Use the tray menu to start it again.")
                return changed
            self.online = True
            self.status = status
            self._last_poll_ok = time.time()
            self._handle_status(status)
            now = time.time()
            if now - self._nearby_at > 3.0:
                self._refresh_nearby_locked(refresh=False)
            return self._update_sig_locked() or changed

    def _refresh_nearby_locked(self, refresh):
        path = "/nearby?refresh=1" if refresh else "/nearby"
        code, data = self.api.get(path, timeout=6.0 if refresh else 2.0)
        self._nearby_at = time.time()
        if code == 200 and isinstance(data.get("devices"), list):
            self.nearby = [d for d in data["devices"] if isinstance(d, dict)]
            return True
        return False

    def _handle_status(self, status):
        requests = [r for r in (status.get("requests") or []) if isinstance(r, dict)]
        current_ids = {str(r.get("id") or "") for r in requests if r.get("id")}
        last_done = status.get("last_done") or {}
        seq = int(last_done.get("seq") or 0)
        send = status.get("send") or {}
        finished_at = float(send.get("finished_at") or 0.0)
        air = status.get("airdrop") or {}
        air_state = str(air.get("state") or "off")

        if not self._initialized:
            self._initialized = True
            self._seen_requests = set(current_ids)
            self._last_done_seq = seq
            self._send_mark = finished_at if (not send.get("active") and finished_at > 0) else None
            self._send_was_active = bool(send.get("active"))
            self._air_prev = air_state
            return

        # New incoming request
        for req in requests:
            rid = str(req.get("id") or "")
            if not rid or rid in self._seen_requests:
                continue
            name = str(req.get("name") or "Device")
            files = int(req.get("files") or 1)
            total = int(req.get("bytes") or 0)
            label = "AirDrop" if (req.get("protocol") == "airdrop" or req.get("kind") in ("apple", "airdrop")) else "NearDrop"
            detail = f"{name} wants to send {files} file{'s' if files != 1 else ''}"
            if total > 0:
                detail += f" ({format_bytes(total)})"
            first = str(req.get("first_file") or "")
            if first:
                detail += f": {first}"
            self.notify(f"{label} request", detail)
        self._seen_requests = set(current_ids)

        # Received batch finished (NearDrop Android or AirDrop)
        if self._last_done_seq is not None and seq > self._last_done_seq and seq > 0:
            count = int(last_done.get("count") or 0)
            sender = str(last_done.get("from") or "Device")
            names = [str(n) for n in (last_done.get("files") or []) if n]
            message = f"Received {count} file{'s' if count != 1 else ''} from {sender}"
            if names:
                message += ": " + ", ".join(names[:2]) + ("…" if len(names) > 2 else "")
            self.notify("NearDrop", message)
        if seq > 0:
            self._last_done_seq = max(self._last_done_seq or 0, seq)

        # Outgoing send finished with success or error
        active = bool(send.get("active"))
        waiting = bool(send.get("waiting"))
        if active and waiting:
            pass
        if not active and finished_at > 0 and finished_at != self._send_mark:
            self._send_mark = finished_at
            if send.get("done") is True:
                total = int(send.get("total") or 0)
                target = str(send.get("to") or "device")
                self.notify("NearDrop", f"Sent {total} item{'s' if total != 1 else ''} to {target}.")
            elif send.get("error"):
                self.notify("NearDrop send failed", str(send.get("error")))
        if active and not self._send_was_active:
            self._send_mark = None
        self._send_was_active = active

        # AirDrop state changes
        prev = self._air_prev
        if prev != air_state:
            error = str(air.get("error") or "")
            radio = str(air.get("radio") or "awdl0")
            if air_state == "on" and prev == "starting":
                note = str(air.get("note") or "")
                self.notify("NearDrop AirDrop", f"AirDrop is on ({radio}). {note}".strip())
            elif prev == "starting" and air_state == "off" and error:
                self.notify("NearDrop AirDrop", error)
            elif prev == "on" and air_state == "off":
                self.notify("NearDrop AirDrop", "AirDrop is off.")
            elif error and prev == "stopping" and air_state == "off":
                pass
        self._air_prev = air_state

    def _update_sig_locked(self):
        status = self.status
        air = status.get("airdrop") or {}
        requests = status.get("requests") or []
        sig = (
            True,
            str(status.get("name") or ""),
            tuple(str(r.get("id") or "") for r in requests),
            str(air.get("state") or ""),
            int((float(air.get("until") or 0.0) + 30) // 60),
            str(air.get("error") or ""),
            str(air.get("note") or ""),
            str(air.get("radio") or ""),
            bool((air.get("setup") or {}).get("ready")),
            str((air.get("setup") or {}).get("say") or ""),
            tuple((str(d.get("id") or ""), str(d.get("name") or "")) for d in self.nearby),
            bool(((status.get("send") or {}).get("active"))),
            autostart_enabled(),
        )
        if sig != self._sig:
            self._sig = sig
            return True
        return False

    def refresh_ui(self):
        with self.lock:
            self._update_sig_locked()
        self.ui_signal()

    # -- background loop ----------------------------------------------------

    def run_loop(self):
        last_start_try = 0.0
        while not self.stop_event.is_set():
            try:
                if self.daemon is not None and not self.online and time.time() - last_start_try > 4.0:
                    last_start_try = time.time()
                    self.daemon.ensure()
                if self.poll_once():
                    self.ui_signal()
            except Exception as exc:
                log(f"poll error: {exc}")
            self.stop_event.wait(0.75)

    # -- tooltip and menu ---------------------------------------------------

    def tooltip(self):
        if not self.online:
            return "NearDrop — service offline"
        name = str(self.status.get("name") or "NearDrop PC")
        air = self.status.get("airdrop") or {}
        state = str(air.get("state") or "off")
        if state == "on":
            left = max(0, int(round((float(air.get("until") or 0.0) - time.time()) / 60)))
            return f"NearDrop — {name} · AirDrop on ({left} min)"
        if state == "starting":
            return f"NearDrop — {name} · AirDrop starting…"
        return f"NearDrop — {name}"

    def menu_model(self):
        with self.lock:
            if not self.online:
                entries = [Entry("NearDrop — service offline", None, enabled=False)]
                if self.daemon is not None:
                    entries.append(Entry("Start NearDrop service", self._act_start_service))
                entries += [
                    None,
                    Entry(f"NearDrop {VERSION} (beta)", None, enabled=False),
                    Entry("Quit", self._act_quit),
                ]
                return entries
            status = self.status
            air = status.get("airdrop") or {}
            name = str(status.get("name") or "NearDrop PC")
            version = str(status.get("version") or VERSION)
            entries = [Entry(f"{name} — NearDrop {version}", None, enabled=False)]
            requests = [r for r in (status.get("requests") or []) if isinstance(r, dict)]
            for req in requests:
                entries.append(self._request_entry(req))
            if requests:
                entries.append(None)
            entries.extend(self._send_entries())
            entries.append(None)
            entries.extend(self._airdrop_entries(air))
            entries.append(None)
            entries.append(Entry("Open received files", self._act_open_received))
            entries.append(Entry("Rename this PC…", self._act_rename))
            entries.append(
                Entry("Start with Windows", self._act_toggle_autostart, checked=autostart_enabled())
            )
            entries.append(None)
            entries.append(Entry(f"NearDrop {version} (beta)", None, enabled=False))
            entries.append(Entry("Quit", self._act_quit))
            return entries

    def _request_entry(self, req):
        rid = str(req.get("id") or "")
        name = str(req.get("name") or "Device")
        files = int(req.get("files") or 1)
        label = f"{name}: {files} file{'s' if files != 1 else ''}"
        if req.get("protocol") == "airdrop" or req.get("kind") in ("apple", "airdrop"):
            label += " (AirDrop)"
        children = [
            Entry("Allow once", lambda rid=rid: self._act_request(rid, "once")),
            Entry("Always allow", lambda rid=rid: self._act_request(rid, "trust")),
            Entry("Deny", lambda rid=rid: self._act_request(rid, "deny")),
        ]
        if req.get("can_block"):
            children.append(Entry(f"Block {name}", lambda rid=rid: self._act_request(rid, "block")))
        return Entry(label, None, children=children)

    def _device_label(self, device):
        name = str(device.get("name") or "Device")
        proto = str(device.get("protocol") or "")
        kind = str(device.get("kind") or "")
        if proto == "airdrop" or kind in ("apple", "airdrop"):
            return f"{name} (AirDrop)"
        if kind == "pc":
            return f"{name} (PC)"
        return name

    def _send_entries(self):
        devices = list(self.nearby)
        files_children, folder_children = [], []
        for device in devices:
            label = self._device_label(device)
            files_children.append(Entry(label, lambda dev=device: self._act_send(dev, "files")))
            folder_children.append(Entry(label, lambda dev=device: self._act_send(dev, "folder")))
        if not devices:
            files_children.append(Entry("No device found — Refresh", self._act_refresh_nearby))
            folder_children.append(Entry("No device found — Refresh", self._act_refresh_nearby))
        else:
            for children in (files_children, folder_children):
                children.append(None)
                children.append(Entry("Refresh devices", self._act_refresh_nearby))
        return [
            Entry("Send files…", None, children=files_children),
            Entry("Send folder…", None, children=folder_children),
        ]

    def _airdrop_entries(self, air):
        state = str(air.get("state") or "off")
        setup = air.get("setup") if isinstance(air.get("setup"), dict) else {}
        radio = str(air.get("radio") or "")
        error = str(air.get("error") or "")
        until = float(air.get("until") or 0.0)
        if state == "on":
            left = max(0, int(round((until - time.time()) / 60)))
            head = f"AirDrop: on ({radio or 'awdl0'}, {left} min left)"
        elif state == "starting":
            head = "AirDrop: starting…"
        elif state == "stopping":
            head = "AirDrop: stopping…"
        else:
            head = "AirDrop: off"
        entries = [Entry(head, None, enabled=False)]
        if state in ("off", "starting"):
            entries.append(Entry("Turn on for 15 minutes", lambda: self._act_airdrop_on(15)))
            entries.append(Entry("Turn on for 60 minutes", lambda: self._act_airdrop_on(60)))
        if state in ("on", "starting"):
            entries.append(Entry("Turn off", self._act_airdrop_off))
        lines = []
        if error:
            lines.extend(wrap_text(error, 46, 3))
        elif state == "on":
            if air.get("note"):
                lines.extend(wrap_text(air.get("note"), 46, 3))
            lines.append("On the iPhone: Share > AirDrop, Everyone for 10 Minutes.")
            if radio or setup.get("card"):
                lines.append(f"Radio: {setup.get('card') or radio}")
        elif state == "off" and setup and not setup.get("ready"):
            say = str(setup.get("say") or "")
            if say:
                lines.extend(wrap_text(say, 46, 3))
            if setup.get("card"):
                lines.append(f"Wi-Fi card: {setup.get('card')}")
        for line in lines:
            entries.append(Entry(line, None, enabled=False))
        if state == "off" and setup and not setup.get("ready"):
            nekodrop = self.find_nekodrop_path()
            label = "Open NekoDrop…" if nekodrop else "Get NekoDrop (AirDrop radio)…"
            entries.append(Entry(label, self._act_neko))
        return entries

    def find_nekodrop_path(self):
        if self._nekodrop_path is None:
            try:
                self._nekodrop_path = find_nekodrop()
            except Exception:
                self._nekodrop_path = ""
        return self._nekodrop_path

    # -- actions ------------------------------------------------------------

    def _act_start_service(self):
        if self.daemon is not None:
            self.daemon.ensure()
        self.refresh_ui()

    def _act_request(self, rid, decision):
        code, data = self.api.post("/request", {"id": rid, "decision": decision}, timeout=12.0)
        if code != 200 or not data.get("ok"):
            self.notify("NearDrop", error_text(code, data))
        self.poll_once()
        self.refresh_ui()

    def _act_airdrop_on(self, minutes):
        code, data = self.api.post("/airdrop", {"on": True, "minutes": int(minutes)}, timeout=8.0)
        if code != 200 or not data.get("ok"):
            self.notify("NearDrop AirDrop", error_text(code, data))
        self.poll_once()
        self.refresh_ui()

    def _act_airdrop_off(self):
        code, data = self.api.post("/airdrop", {"on": False}, timeout=8.0)
        if code != 200 or not data.get("ok"):
            self.notify("NearDrop AirDrop", error_text(code, data))
        self.poll_once()
        self.refresh_ui()

    def _act_send(self, device, kind):
        paths = pick_folder() if kind == "folder" else pick_files()
        if not paths:
            return
        payload = {"files": paths, "device_id": str(device.get("id") or ""), "device": device}
        code, data = self.api.post("/send", payload, timeout=15.0)
        if code != 200 or not data.get("ok"):
            self.notify("NearDrop", error_text(code, data))
        self.poll_once()
        self.refresh_ui()

    def _act_open_received(self):
        code, data = self.api.post("/open", {}, timeout=8.0)
        if code != 200 or not data.get("ok"):
            folder = str((self.status or {}).get("receive_dir") or "")
            if not (folder and open_target(folder)):
                self.notify("NearDrop", error_text(code, data))

    def _act_rename(self):
        current = str((self.status or {}).get("name") or "NearDrop PC")
        name = ask_text("NearDrop", "PC name shown to phones:", current)
        if not name or name == current:
            return
        code, data = self.api.post("/name", {"name": name}, timeout=8.0)
        if code != 200 or not data.get("ok"):
            self.notify("NearDrop", error_text(code, data))
        self.poll_once()
        self.refresh_ui()

    def _act_toggle_autostart(self):
        want = not autostart_enabled()
        ok, message = set_autostart(want)
        if not ok:
            self.notify("NearDrop", message)
        else:
            if want:
                self.notify("NearDrop", "NearDrop will start with Windows.")
            elif message:
                self.notify("NearDrop", message)
        self.refresh_ui()

    def _act_refresh_nearby(self):
        with self.lock:
            self._refresh_nearby_locked(refresh=True)
            found = len(self.nearby)
        if found == 0:
            self.notify(
                "NearDrop",
                "No device found. Open NearDrop on Android and use the same Wi-Fi, or turn AirDrop on for an iPhone.",
            )
        self.refresh_ui()

    def _act_neko(self):
        path = find_nekodrop()
        self._nekodrop_path = path
        if path:
            open_target(path)
            self.notify("NearDrop AirDrop", NEKO_HINT)
        else:
            webbrowser.open(NEKO_URL)
            self.notify("NearDrop AirDrop", NEKO_HINT)
        self.refresh_ui()

    def _act_quit(self):
        log("quit requested")
        with self.lock:
            self.quitting = True
        try:
            self.api.post("/airdrop", {"on": False}, timeout=4.0)
        except Exception:
            pass
        self.stop_event.set()
        if self.daemon is not None:
            self.daemon.stop()
        try:
            self.stop_icon()
        except Exception:
            pass


# ---------------------------------------------------------------------------
# pystray glue
# ---------------------------------------------------------------------------


def build_pystray_menu(entries):
    import pystray

    items = []
    for entry in entries:
        if entry is None:
            items.append(pystray.Menu.SEPARATOR)
        elif entry.children is not None:
            items.append(pystray.MenuItem(entry.text, build_pystray_menu(entry.children)))
        elif entry.action is None or not entry.enabled:
            items.append(pystray.MenuItem(entry.text, None, enabled=False))
        elif entry.checked is not None:
            def make_handler(action):
                def handler(icon, item):
                    threading.Thread(target=action, daemon=True).start()
                return handler

            items.append(
                pystray.MenuItem(
                    entry.text,
                    make_handler(entry.action),
                    checked=lambda item, value=bool(entry.checked): value,
                )
            )
        else:
            def make_handler(action):
                def handler(icon, item):
                    threading.Thread(target=action, daemon=True).start()
                return handler

            items.append(pystray.MenuItem(entry.text, make_handler(entry.action)))
    return pystray.Menu(*items)


def _fallback_icon():
    from PIL import Image, ImageDraw

    image = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.ellipse((4, 4, 60, 60), fill=(30, 100, 220, 255))
    draw.polygon([(32, 18), (46, 42), (18, 42)], fill=(255, 255, 255, 255))
    return image


class TrayApp:
    def __init__(self, controller, icon_path):
        self.controller = controller
        self.icon_path = icon_path
        self.icon = None

    def notify(self, title, message):
        icon = self.icon
        if icon is None:
            return
        try:
            icon.notify(message, title)
        except Exception as exc:
            log(f"icon.notify failed: {exc}")

    def update_ui(self):
        icon = self.icon
        if icon is None:
            return
        try:
            with self.controller.lock:
                title = self.controller.tooltip()
                model = self.controller.menu_model()
            icon.title = title
            icon.menu = build_pystray_menu(model)
            icon.update_menu()
        except Exception as exc:
            log(f"update_ui failed: {exc}")

    def run(self):
        import pystray
        from PIL import Image

        try:
            image = Image.open(self.icon_path).convert("RGBA")
        except Exception:
            image = _fallback_icon()
        self.icon = pystray.Icon(
            "NearDrop",
            image,
            "NearDrop",
            menu=build_pystray_menu(self.controller.menu_model()),
        )
        self.controller.notifier = self.notify
        self.controller.ui_signal = self.update_ui
        self.controller.stop_icon = lambda: self.icon.stop()
        threading.Thread(target=self._poll_after_setup, daemon=True).start()
        self.icon.run()

    def _poll_after_setup(self):
        # Wait until pystray's message loop is ready, then run the poller.
        for _ in range(50):
            if self.icon is not None:
                break
            time.sleep(0.05)
        self.controller.run_loop()


def _acquire_single_instance():
    """Windows named mutex so a second launch only wakes nothing and exits."""
    try:
        import ctypes

        kernel32 = ctypes.windll.kernel32
        handle = kernel32.CreateMutexW(None, False, "Local\\NearDropTray2")
        if not handle:
            return True
        if kernel32.GetLastError() == 183:  # ERROR_ALREADY_EXISTS
            return None
        return handle
    except Exception:
        return True


def main():
    if os.name == "nt":
        mutex = _acquire_single_instance()
        if mutex is None:
            return 0
    port = resolve_port()
    api = Api(port)
    daemon = Daemon()
    controller = Controller(api, daemon)
    log(f"tray starting (port {port}, python {sys.executable})")
    app = TrayApp(controller, str(ICON_PATH))
    app.run()
    log("tray stopped")
    return 0


if __name__ == "__main__":
    sys.exit(main())
