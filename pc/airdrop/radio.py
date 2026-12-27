"""AWDL radios: the programs that give this computer an `awdl0` interface.

AirDrop runs over AWDL, Apple's own Wi-Fi link. NearDrop speaks AirDrop itself
but drives no Wi-Fi card: that is the job of a separate program:

* Linux: Owly's system service (owlyd, https://github.com/t4t5/owly, MIT),
  reached over the system D-Bus (io.github.t4t5.Owly.Radio1).
* Windows: nekodrop's service (https://github.com/zheznanohana/nekodrop,
  GPL-2.0, a separate program), reached over its control pipe `\\\\.\\pipe\\nekodrop`.

Adapted from MultiDrop (GPL-3.0): radio/{base,owly,nekodrop,cards}.py.
"""

from __future__ import annotations

import asyncio
import json
import logging
import os
import re
import shutil
import subprocess
import sys
from abc import ABC, abstractmethod
from dataclasses import asdict, dataclass, field

from .common import TransferError

log = logging.getLogger("neardrop.airdrop.radio")


@dataclass
class Probe:
    """What a radio says about itself. `say` is for the user: what stands in
    the way, or how to get the program."""
    installed: bool = False
    ready: bool = False
    say: str = ""
    card: str = ""
    url: str = ""                 # where to get the program, if it is missing
    keeps_wifi: bool | None = None      # normal Wi-Fi stays on; None = unknown
    wrong_channel: bool = False   # only the Wi-Fi's channel is in the way
    details: dict = field(default_factory=dict)

    def to_dict(self) -> dict:
        return asdict(self)


class Radio(ABC):
    """Brings `awdl0` up and down. start() may only be undone by stop(); a
    radio must end its session by itself if NearDrop dies."""

    name = ""

    @abstractmethod
    async def probe(self) -> Probe:
        """Read-only and without admin rights; never raises for a missing program."""

    @abstractmethod
    async def start(self, seconds: int) -> None:
        """Bring the radio up; TransferError says why it did not work."""

    @abstractmethod
    async def stop(self) -> None:
        """Give the Wi-Fi card back, also after a start() that failed halfway.
        Does nothing if there is nothing of ours to undo."""

    async def alive(self) -> bool:
        """Still up? Called every few seconds while on, also to keep it up."""
        return True

    def configure(self, cfg: dict) -> None:
        """Adjust the AirDrop settings (announcements, service id) for this radio."""


# ---------------------------------------------------------------------------
# Linux: Owly's radio service, owlyd, over the system D-Bus
# ---------------------------------------------------------------------------

OWLY_NAME = "io.github.t4t5.Owly"
OWLY_PATH = "/io/github/t4t5/Owly"
OWLY_RADIO = "io.github.t4t5.Owly.Radio1"
DBUS_PROPERTIES = "org.freedesktop.DBus.Properties"
OWLY_MISSING = {"org.freedesktop.DBus.Error.ServiceUnknown",
                "org.freedesktop.DBus.Error.NameHasNoOwner",
                "org.freedesktop.DBus.Error.Spawn.ServiceNotFound"}
OWLY_URL = "https://github.com/t4t5/owly#install"


class OwlyError(TransferError):
    def __init__(self, error: str, message: str):
        super().__init__(message or error)
        self.error = error


def _dbus_lib():
    """(BusType, Message, MessageType, MessageBus) from dbus-fast or dbus-next."""
    try:
        from dbus_fast import BusType, Message, MessageType
        from dbus_fast.aio import MessageBus
        return BusType, Message, MessageType, MessageBus
    except ImportError:
        pass
    try:
        from dbus_next import BusType, Message, MessageType
        from dbus_next.aio import MessageBus
        return BusType, Message, MessageType, MessageBus
    except ImportError:
        return None


def from_report(data: dict) -> Probe:
    """A Probe from owlyd's Probe() report: {"hardware", "missing": [{"id",
    "say"}], and with Owly also "mode", "driver", ...}."""
    if not isinstance(data, dict):
        raise ValueError("expected a JSON object")
    missing = [m for m in data.get("missing") or [] if isinstance(m, dict)]
    mode = data.get("mode")
    return Probe(
        installed=True,
        ready=data.get("hardware") is True and not missing,
        say=" ".join(str(m.get("say", "")) for m in missing)
            or ("" if data.get("hardware") is True else "This Wi-Fi card cannot do AirDrop."),
        card=str(data.get("driver") or ""),
        url="" if data.get("hardware") is True and not missing else OWLY_URL,
        keeps_wifi=None if not mode else mode in ("shared", "concurrent"),
        wrong_channel=bool(missing) and all(m.get("id") == "radio" for m in missing),
        details=data)


class OwlyRadio(Radio):
    name = "Owly"

    def __init__(self, bus_address: str | None = None, connect=None):
        self._address = bus_address     # tests: a private bus
        self._connect = connect         # tests: a fake bus factory
        self._bus = None                # kept while we hold a lease
        self._lease = 0
        self._announce: tuple[int, int, int] | None = None

    async def _connect_bus(self):
        if self._connect is not None:
            return await self._connect()
        libs = _dbus_lib()
        if libs is None:
            raise TransferError(
                "AirDrop needs python3-dbus-fast (or dbus-next) to talk to Owly")
        BusType, _Message, _MessageType, MessageBus = libs
        try:
            return await MessageBus(bus_address=self._address, bus_type=BusType.SYSTEM).connect()
        except Exception as e:
            raise TransferError(f"no system D-Bus: {e}") from e

    @staticmethod
    async def _call(bus, member: str, signature: str = "", body: list | None = None,
                    interface: str = OWLY_RADIO, timeout: float = 10) -> list:
        libs = _dbus_lib()
        if libs is None:
            raise TransferError("python3-dbus-fast (or dbus-next) is missing")
        _BusType, Message, MessageType, _MessageBus = libs
        try:
            reply = await asyncio.wait_for(bus.call(Message(
                destination=OWLY_NAME, path=OWLY_PATH, interface=interface, member=member,
                signature=signature, body=body or [])), timeout)
        except TimeoutError:
            raise TransferError(f"Owly did not answer in time ({member})") from None
        except TransferError:
            raise
        except Exception as e:
            raise TransferError(f"Owly: {e}") from e
        if reply is None:
            raise TransferError("Owly closed the connection")
        if reply.message_type is MessageType.ERROR:
            raise OwlyError(reply.error_name or "", str(reply.body[0]) if reply.body else "")
        return reply.body

    async def probe(self) -> Probe:
        try:
            bus = await self._connect_bus()
        except TransferError as e:
            return Probe(say=str(e), url=OWLY_URL)
        try:
            [report] = await self._call(bus, "Probe")
            data = json.loads(report)
            return from_report(data)
        except OwlyError as e:
            if e.error in OWLY_MISSING:
                return Probe(say="AirDrop needs Owly, a free radio service for your Wi-Fi card. "
                                 "Install it once, then try again.", url=OWLY_URL)
            return Probe(installed=True, say=f"Owly: {e}")
        except (TransferError, ValueError) as e:
            return Probe(installed=True, say=f"Owly: {e}")
        finally:
            try:
                bus.disconnect()
            except Exception:
                pass

    async def start(self, seconds: int) -> None:
        bus = await self._connect_bus()
        try:
            # Exclusive mode takes the station down first, which can take a while.
            lease, link = await self._call(bus, "Acquire", "u", [seconds], timeout=60)
        except BaseException as e:
            try:
                bus.disconnect()            # ends a lease that was granted meanwhile
            except Exception:
                pass
            if isinstance(e, OwlyError):
                raise TransferError(f"Owly: {e}") from None
            raise
        self._bus, self._lease = bus, lease
        burst = link.get("announce") if isinstance(link, dict) else None
        if burst is not None and hasattr(burst, "value"):
            burst = burst.value
        try:
            self._announce = tuple(int(x) for x in burst) if burst is not None else None
        except (TypeError, ValueError):
            self._announce = None

    async def stop(self) -> None:
        bus, lease = self._bus, self._lease
        self._bus, self._lease = None, 0
        if bus is None:
            return
        try:
            await self._call(bus, "Release", "t", [lease], timeout=45)
        except TransferError as e:
            log.debug("release: %s", e)     # already over: its time was up, the link was lost
        finally:
            try:
                bus.disconnect()
            except Exception:
                pass

    async def alive(self) -> bool:
        if self._bus is None or not getattr(self._bus, "connected", False):
            return False
        try:
            [value] = await self._call(self._bus, "Get", "ss", [OWLY_RADIO, "Lease"],
                                       interface=DBUS_PROPERTIES)
        except TransferError as e:
            log.debug("lease: %s", e)
            return False
        value = getattr(value, "value", value)
        return value == self._lease

    def configure(self, cfg: dict) -> None:
        cfg["mdns"] = True
        cfg["service_id"] = "mac"
        if self._announce:
            copies, gap_us, pause_us = self._announce
            cfg["announce_burst"] = copies
            cfg["announce_gap"] = gap_us / 1e6
            cfg["announce_interval"] = pause_us / 1e6


# ---------------------------------------------------------------------------
# Windows: nekodrop's service as the AWDL radio, over its control pipe
# ---------------------------------------------------------------------------

NEKODROP_PIPE = r"\\.\pipe\nekodrop"
NEKODROP_URL = "https://github.com/zheznanohana/nekodrop/releases/latest"
NEKODROP_START_TIMEOUT = 45.0   # taking over the card and loading its firmware
NEKODROP_OLD_ERROR = 5.0
NEKODROP_MAX_LINE = 1 << 20

# PCI IDs nekodrop lists as working (docs/COMPATIBILITY.md of 3.6.0; its
# "planned" and "untested" ones are left out). "True": normal Wi-Fi can stay on.
_CARDS = {
    "Intel AX201": ("8086", "02f0 06f0 34f0 3df0 4df0 43f0 a0f0", True),
    "Intel AX200": ("8086", "2723", True),
    "Intel AX203": ("8086", "7740", True),
    "Intel AX210": ("8086", "2725", True),
    "Intel AX211": ("8086", "7af0 7a70 51f0 51f1 54f0 7f70 7e40", True),
    "Intel BE200": ("8086", "272b", False),
    "Intel BE201": ("8086", "a840", True),
    "Intel BE211": ("8086", "e440", True),
    "MediaTek MT7902": ("14c3", "7902", True),
    "MediaTek MT7920": ("14c3", "7920", True),
    "MediaTek MT7921": ("14c3", "7961 0608", False),
    "MediaTek MT7922": ("14c3", "7922 0616", True),
    "MediaTek MT7925": ("14c3", "7925 0717", True),
    "MediaTek MT7927": ("14c3", "7927 6639 0738", False),
    "Realtek RTL8821CE": ("10ec", "c821", False),
    "Realtek RTL8822CE": ("10ec", "c822", False),
    "Realtek RTL8852BE": ("10ec", "b852 b85b", False),
    "Realtek RTL8852CE": ("10ec", "c852", False),
    "Realtek RTL8922AE": ("10ec", "8922", False),
}
SUPPORTED = {f"pci:{vendor}:{device}": (name, keeps_wifi)
             for name, (vendor, devices, keeps_wifi) in _CARDS.items()
             for device in devices.split()}

_CARD_ID = re.compile(r"^(PCI|USB)\\V(?:EN|ID)_([0-9A-F]{4})&(?:DEV|PID)_([0-9A-F]{4})", re.I)
_CARD_LIST = ("Get-PnpDevice -Class Net -PresentOnly | "
              "Select-Object FriendlyName,InstanceId | ConvertTo-Json -Compress")
_WIRELESS = re.compile(r"wi-?fi|wireless|wlan|802\.11", re.I)


def parse_cards(text: str) -> list[dict]:
    """Physical network cards from Get-PnpDevice's JSON (one object or a list)."""
    try:
        data = json.loads(text) if text.strip() else []
    except ValueError:
        return []
    cards = []
    for item in data if isinstance(data, list) else [data]:
        if not isinstance(item, dict):
            continue
        m = _CARD_ID.match(str(item.get("InstanceId") or ""))
        if not m:
            continue                    # virtual adapters (Wintun, VPN, Hyper-V)
        card_id = f"{m[1]}:{m[2]}:{m[3]}".lower()
        card = {"name": str(item.get("FriendlyName") or card_id), "id": card_id,
                "supported": card_id in SUPPORTED}
        if card not in cards:
            cards.append(card)
    return cards


def list_cards() -> list[dict]:
    try:
        r = subprocess.run(["powershell", "-NoProfile", "-NonInteractive", "-Command", _CARD_LIST],
                           capture_output=True, text=True, timeout=30,
                           creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    except (OSError, subprocess.SubprocessError):
        return []
    return parse_cards(r.stdout) if r.returncode == 0 else []


def missing_radio(cards: list[dict] | None = None) -> Probe:
    """No radio program is installed: say whether one exists for this PC."""
    cards = list_cards() if cards is None else cards
    known = next((c for c in cards if c["supported"]), None)
    if known:
        _, keeps_wifi = SUPPORTED[known["id"]]
        return Probe(say=f"Your {known['name']} can do AirDrop. Install nekodrop (free, open "
                         "source) once; NearDrop then turns AirDrop on from here.",
                     card=known["name"], url=NEKODROP_URL, keeps_wifi=keeps_wifi,
                     details={"cards": cards})
    wifi = next((c["name"] for c in cards if _WIRELESS.search(c["name"])), "")
    return Probe(say=(f"There is no AirDrop radio for your {wifi} yet. " if wifi else
                      "This PC has no Wi-Fi card that can do AirDrop. ")
                     + "iPhones can still reach this PC with the free LocalSend app.",
                 card=wifi, details={"cards": cards})


class NekodropRadio(Radio):
    name = "nekodrop"

    def __init__(self, talk=None):
        self._talk = talk or _talk      # tests: a fake service
        self._woke = False              # the radio was off before we asked for it

    def in_charge(self) -> bool:
        # In its "concurrent" mode the radio, and with it awdl0, is always up.
        return installed()

    async def _state(self, command: dict | None = None) -> dict:
        """The service's state; `command` is sent after reading it."""
        try:
            state = json.loads(await asyncio.wait_for(asyncio.to_thread(self._talk, command), 10))
        except TimeoutError:
            raise TransferError("nekodrop's service did not answer") from None
        except ValueError as e:
            raise TransferError(f"nekodrop's service answered something else: {e}") from None
        if not isinstance(state, dict):
            raise TransferError("nekodrop's service answered something else")
        return state

    async def probe(self) -> Probe:
        try:
            state = await self._state()
        except FileNotFoundError:
            return await asyncio.to_thread(missing_radio)
        except (OSError, TransferError) as e:
            return Probe(installed=True, say=f"nekodrop: {e}")
        say = ""
        if not state.get("hardwareId"):
            say = "nekodrop found no Wi-Fi card it can use for AirDrop."
        elif state.get("mode") == "off":
            say = "AirDrop is switched off in nekodrop. Choose “On demand” or “Concurrent” there."
        return Probe(installed=True, ready=not say, say=say, card=str(state.get("card") or ""),
                     keeps_wifi=state.get("effectiveMode") == "concurrent",
                     details={k: state.get(k) for k in (
                         "radio", "mode", "effectiveMode", "channel", "hardwareId", "detail")})

    async def start(self, seconds: int) -> None:
        try:
            before = await self._state()
            self._woke = before.get("radio") != "on"
            if self._woke:
                # "client-open" ends the pause nekodrop makes after its own app quits.
                await self._state({"do": "client-open"})
                await self._state({"do": "wake", "retry": True})
            clock = asyncio.get_running_loop().time
            woken = clock()
            while (state := await self._state()).get("radio") != "on":
                # An error from before takes a moment to go away.
                if state.get("radio") == "error" and (
                        before.get("radio") != "error" or clock() - woken > NEKODROP_OLD_ERROR):
                    raise TransferError(f"nekodrop: {state.get('detail') or 'the radio failed'}")
                if clock() - woken > NEKODROP_START_TIMEOUT:
                    raise TransferError("nekodrop's radio did not come up in time")
                await asyncio.sleep(0.5)
        except OSError as e:
            raise TransferError(f"nekodrop: {e}") from e

    async def stop(self) -> None:
        if not self._woke:
            return                      # it was on before: not ours to switch off
        self._woke = False
        try:
            # In concurrent mode the same radio carries the normal Wi-Fi.
            if (await self._state()).get("effectiveMode") != "concurrent":
                await self._state({"do": "stop"})
        except (OSError, TransferError) as e:
            log.warning("nekodrop: %s", e)

    async def alive(self) -> bool:
        try:
            return (await self._state({"do": "touch"})).get("radio") == "on"
        except (OSError, TransferError) as e:
            log.debug("nekodrop: %s", e)
            return False


def installed() -> bool:
    """Is nekodrop's service there? Lists the pipes instead of connecting."""
    try:
        return "nekodrop" in os.listdir("\\\\.\\pipe\\")
    except OSError:
        return False


def _talk(command: dict | None) -> bytes:
    """One connection: read the state line, then send the command (blocking)."""
    with _open_pipe() as pipe:
        line = bytearray()
        while not line.endswith(b"\n"):
            chunk = pipe.read(65536)
            if not chunk or len(line) > NEKODROP_MAX_LINE:
                raise TransferError("nekodrop's service closed the connection")
            line += chunk
            if (end := line.find(b"\n")) >= 0:
                del line[end + 1:]
        if command is not None:
            pipe.write(json.dumps(command).encode() + b"\n")
            os.fsync(pipe.fileno())     # until the service has read it
    return bytes(line)


if sys.platform == "win32":
    import ctypes
    from ctypes import wintypes

    _kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    _advapi32 = ctypes.WinDLL("advapi32", use_last_error=True)
    _kernel32.CreateFileW.restype = wintypes.HANDLE
    _kernel32.CreateFileW.argtypes = [wintypes.LPCWSTR, wintypes.DWORD, wintypes.DWORD,
                                      wintypes.LPVOID, wintypes.DWORD, wintypes.DWORD,
                                      wintypes.HANDLE]
    _kernel32.CloseHandle.argtypes = [wintypes.HANDLE]
    _kernel32.LocalFree.argtypes = [wintypes.HLOCAL]
    _kernel32.WaitNamedPipeW.argtypes = [wintypes.LPCWSTR, wintypes.DWORD]
    _advapi32.GetSecurityInfo.argtypes = [
        wintypes.HANDLE, ctypes.c_int, wintypes.DWORD, ctypes.POINTER(wintypes.LPVOID),
        wintypes.LPVOID, wintypes.LPVOID, wintypes.LPVOID, ctypes.POINTER(wintypes.HLOCAL)]
    _advapi32.IsWellKnownSid.argtypes = [wintypes.LPVOID, ctypes.c_int]

    _GENERIC_READ_WRITE = 0xC0000000
    _OPEN_EXISTING = 3
    # The server may identify us but not act as us.
    _SQOS_IDENTIFICATION = 0x00100000 | 0x00010000
    _ERROR_PIPE_BUSY = 231
    _SE_KERNEL_OBJECT, _OWNER = 6, 1
    _LOCAL_SYSTEM, _ADMINISTRATORS = 22, 26     # WELL_KNOWN_SID_TYPE

    def _open_pipe(path: str = NEKODROP_PIPE):
        """The pipe as an unbuffered file; FileNotFoundError without a service."""
        handle = _create(path)
        if handle == wintypes.HANDLE(-1).value and ctypes.get_last_error() == _ERROR_PIPE_BUSY:
            _kernel32.WaitNamedPipeW(path, 2000)
            handle = _create(path)
        if handle == wintypes.HANDLE(-1).value:
            raise ctypes.WinError(ctypes.get_last_error())
        if not _owned_by_system(handle):
            _kernel32.CloseHandle(handle)
            raise PermissionError(f"{path} does not belong to a Windows service")
        import msvcrt
        return os.fdopen(msvcrt.open_osfhandle(handle, os.O_RDWR | os.O_BINARY), "r+b",
                         buffering=0)

    def _create(path: str) -> int:
        return _kernel32.CreateFileW(path, _GENERIC_READ_WRITE, 0, None, _OPEN_EXISTING,
                                     _SQOS_IDENTIFICATION, None)

    def _owned_by_system(handle: int) -> bool:
        """Any user can create a pipe of this name while the service is not
        running; only the system and administrators own the real one."""
        owner, descriptor = wintypes.LPVOID(), wintypes.HLOCAL()
        if _advapi32.GetSecurityInfo(handle, _SE_KERNEL_OBJECT, _OWNER, ctypes.byref(owner),
                                     None, None, None, ctypes.byref(descriptor)):
            return False
        try:
            return any(_advapi32.IsWellKnownSid(owner, kind)
                       for kind in (_LOCAL_SYSTEM, _ADMINISTRATORS))
        finally:
            _kernel32.LocalFree(descriptor)
else:
    def _open_pipe(path: str = NEKODROP_PIPE):
        raise FileNotFoundError(path)


# ---------------------------------------------------------------------------
# Choosing a radio
# ---------------------------------------------------------------------------

def radios() -> list[Radio]:
    """The radios this system could have, best first."""
    if sys.platform == "win32":
        return [NekodropRadio()]
    if sys.platform == "linux":
        return [OwlyRadio()]
    return []


async def choose(candidates: list[Radio]) -> tuple[Radio | None, Probe]:
    """The first radio that is ready. If none is: the first installed one, with
    what stands in its way, or none and how to get one."""
    blocked: tuple[Radio, Probe] | None = None
    hint = Probe(say="AirDrop needs a Wi-Fi radio program; there is none for this system.")
    for i, radio in enumerate(candidates):
        probe = await radio.probe()
        if probe.ready:
            return radio, probe
        if probe.installed and blocked is None:
            blocked = radio, probe
        elif i == 0:
            hint = probe
    return blocked or (None, hint)


__all__ = ["NekodropRadio", "NEKODROP_PIPE", "OWLY_MISSING", "OwlyError", "OwlyRadio", "Probe",
           "Radio", "SUPPORTED", "choose", "from_report", "installed", "list_cards",
           "missing_radio", "parse_cards", "radios"]
