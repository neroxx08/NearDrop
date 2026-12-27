"""AirDrop backend (protocol side) for NearDrop.

Needs an AWDL interface (`awdl0`: on Linux provided by Owly's service, on
Windows by nekodrop's radio service; see radio.py); without it start() fails
with a clear message. Everything above the radio is tested on loopback.

Adapted from MultiDrop (GPL-3.0) (itself based on omdrop-plugin by Brent
Kearney, MIT). NearDrop is GPL-3.0.
"""

from __future__ import annotations

import asyncio
import contextlib
import logging
import secrets
import tempfile
from pathlib import Path

from . import client, netif, radio
from .common import (Device, EventHandler, IncomingOffer, OfferFile, OfferHandler,
                     TransferError, _noop_event)
from .identity import ensure_identity
from .server import AirDropServer

log = logging.getLogger("neardrop.airdrop")
WAKE_TIMEOUT = 15.0
WAKE_RETRY = 0.5


def interface_address(name: str) -> str | None:
    """IPv6 link-local address of an interface with its scope ("fe80::…%awdl0",
    on Windows "fe80::…%<index>"), or None."""
    found = netif.find(name)
    return found.scoped if found else None


def text_file_name(text: str) -> str:
    """"Shopping list.txt" for a text starting with "Shopping list\\n…": the
    receiver sees a file (AirDrop knows only files and links), so name it
    after its first line."""
    first = next((line for line in text.splitlines() if line.strip()), "")
    name = "".join(c for c in first if c.isprintable() and c not in '/\\:*?"<>|').strip(" .")
    if len(name) > 40:
        name = name[:40].rsplit(" ", 1)[0] if " " in name[:40] else name[:40]
    return f"{name.strip(' .') or 'Text'}.txt"


class AirDropBackend:
    """AirDrop receiver and sender over one AWDL interface."""

    name = "airdrop"

    def __init__(self, *, name: str, download_dir, state_dir, interface: str = "awdl0",
                 port: int = 8771, bind: str = "", mdns: bool = True,
                 mdns_addresses: list[str] | None = None, service_id: str = "auto",
                 announce_interval: float = 3.0, announce_burst: int = 3,
                 announce_gap: float = 0.05, ble: bool = True, ble_linger: float = 15.0,
                 ble_shape: str = "published", ble_connectable: bool = False,
                 model: str = "PC"):
        self.name = str(name or "PC")
        self.model = str(model or "PC")
        self.download_dir = Path(download_dir)
        self.state_dir = Path(state_dir)
        self.interface = interface
        self.requested_port = int(port)
        self.bind = bind
        self.mdns = bool(mdns)
        self.mdns_addresses = list(mdns_addresses or [])
        self.announce_interval = float(announce_interval)
        self.announce_burst = int(announce_burst)
        self.announce_gap = float(announce_gap)
        self.ble = bool(ble)
        self.ble_linger = float(ble_linger)
        self.ble_shape = ble_shape
        self.ble_connectable = bool(ble_connectable)
        self.identity = ensure_identity(self.state_dir)
        self.service_id = self._resolve_service_id(service_id)
        self.server: AirDropServer | None = None
        self._publisher = None
        self._http = None
        self._ble = None
        self._ble_users = 0
        self._ble_stop: asyncio.Task | None = None

    def _resolve_service_id(self, value) -> str:
        value = str(value or "auto").strip()
        if value == "mac":
            mac = netif.mac(self.interface)
            if mac:
                return mac
            value = "auto"
        if value and value != "auto":
            return value
        self.state_dir.mkdir(parents=True, exist_ok=True)
        id_file = self.state_dir / "service-id"
        if not id_file.exists():
            id_file.write_text(f"{secrets.randbits(48):012x}\n")
        return id_file.read_text().strip()

    # -- connection settings ------------------------------------------------

    @property
    def port(self) -> int:
        return self.server.port if self.server else self.requested_port

    def _bind(self) -> str:
        if self.bind:
            return self.bind
        addr = interface_address(self.interface)
        if addr is None:
            raise TransferError(
                f"AirDrop: no interface {self.interface} (the AWDL radio is not running)")
        return addr

    @property
    def http(self):
        import aiohttp
        if self._http is None:
            self._http = aiohttp.ClientSession(connector=aiohttp.TCPConnector(
                ssl=self.identity.client_ssl_context(), force_close=True))
        return self._http

    # -- BLE wake-up --------------------------------------------------------

    @contextlib.asynccontextmanager
    async def _wake(self):
        """BLE AirDrop advertisement while discovering/sending, so iPhones
        publish themselves; shared by concurrent users. It stays on for
        `ble_linger` seconds after the last user. Failing BLE is only a warning
        (the receiver may be awake anyway)."""
        if not self.ble:
            yield
            return
        self._ble_users += 1
        if self._ble_stop is not None:      # reuse the lingering advertisement
            self._ble_stop.cancel()
            self._ble_stop = None
        try:
            if self._ble is None:
                from . import ble
                try:
                    adv = ble.advertiser(self.ble_shape, self.ble_connectable)
                    await adv.start()
                    self._ble = adv
                except (ble.BleError, OSError) as e:
                    log.warning("AirDrop wake-up: %s", e)
            yield
        finally:
            self._ble_users -= 1
            if self._ble_users == 0 and self._ble is not None:
                if self.ble_linger > 0:
                    self._ble_stop = asyncio.ensure_future(self._stop_ble(self.ble_linger))
                else:
                    await self._stop_ble()

    async def _stop_ble(self, after: float = 0) -> None:
        if after:
            await asyncio.sleep(after)
        if self._ble_users == 0 and self._ble is not None:
            ble_adv, self._ble = self._ble, None
            try:
                await ble_adv.stop()
            except Exception as e:
                log.debug("stop BLE advertisement: %s", e)

    # -- lifecycle ----------------------------------------------------------

    async def start(self, on_offer: OfferHandler | None = None,
                    on_event: EventHandler = _noop_event) -> None:
        host = self._bind()
        server = AirDropServer(name=self.name, model=self.model,
                               download_dir=self.download_dir, host=host,
                               port=self.requested_port,
                               ssl_context=self.identity.server_ssl_context(),
                               on_offer=on_offer, on_event=on_event)
        await server.start()
        self.server = server
        if self.mdns:
            from .mdns import Publisher
            self._publisher = Publisher(self.mdns_addresses or [host],
                                        interval=self.announce_interval,
                                        burst=self.announce_burst,
                                        gap=self.announce_gap)
            await self._publisher.start(self.service_id, server.port)

    async def stop(self) -> None:
        if self._ble_stop is not None:
            self._ble_stop.cancel()
            self._ble_stop = None
        self._ble_users = 0
        await self._stop_ble()
        if self._publisher is not None:
            try:
                await self._publisher.stop()
            except Exception as e:
                log.debug("stop mDNS: %s", e)
            self._publisher = None
        if self.server is not None:
            await self.server.stop()
            self.server = None
        if self._http is not None:
            await self._http.close()
            self._http = None

    # -- discovery and sending ----------------------------------------------

    async def discover(self, timeout: float = 4.0) -> list[Device]:
        from .mdns import browse
        addresses = self.mdns_addresses or [self._bind()]
        # Found addresses are link-local: they need our interface's scope.
        scope = None if self.mdns_addresses else addresses[0].partition("%")[2] or None
        async with self._wake():
            found = await browse(timeout, addresses, scope, exclude=self.service_id)
            # Keep the phone awake through the HTTPS handshake as well.
            async def ask(f) -> Device | None:
                try:
                    answer = await client.discover(self.http, f.address, f.port)
                except Exception:
                    return None
                return Device(id=f.service_id,
                              name=str(answer.get("ReceiverComputerName") or f.service_id),
                              address=f.address, port=f.port,
                              model=answer.get("ReceiverModelName"), device_type="apple")
            devices = [d for d in await asyncio.gather(*(ask(f) for f in found)) if d]
        return sorted(devices, key=lambda d: d.name.lower())

    async def resolve(self, address: str, port: int | None = None) -> Device:
        port = port or 8771
        async with self._wake():
            answer = await self._ready(address, port)
        name = str(answer.get("ReceiverComputerName") or address)
        return Device(id=f"{address}:{port}", name=name, address=address, port=port,
                      model=answer.get("ReceiverModelName"), device_type="apple")

    async def _ready(self, address: str, port: int) -> dict:
        """BLE wake-up is asynchronous; retry only the read-only handshake.

        Macs close their listener while asleep, and need time after advertising
        starts. Never retry Ask/Upload automatically: that could send twice.
        """
        import aiohttp
        deadline = asyncio.get_running_loop().time() + WAKE_TIMEOUT
        while True:
            remaining = deadline - asyncio.get_running_loop().time()
            try:
                async with asyncio.timeout(max(0, remaining)):
                    return await client.discover(self.http, address, port)
            except (aiohttp.ClientError, OSError, TimeoutError, TransferError) as e:
                if asyncio.get_running_loop().time() >= deadline:
                    raise TransferError(
                        f"AirDrop receiver at {address}:{port} did not wake up; "
                        "open AirDrop on the receiving device and enable Everyone, "
                        f"then search again ({e})") from None
                await asyncio.sleep(
                    min(WAKE_RETRY, max(0, deadline - asyncio.get_running_loop().time())))

    async def send(self, device, paths, on_event: EventHandler = _noop_event,
                   text: str | None = None) -> None:
        urls: list[str] = []
        tmp = None
        paths = list(paths)
        if text is not None:
            if text.startswith(("http://", "https://")) and not paths:
                urls = [text]
            else:   # AirDrop has no plain-text type: send it as a .txt file
                tmp = tempfile.TemporaryDirectory()
                note = Path(tmp.name) / text_file_name(text)
                note.write_bytes(text.encode())     # as typed, no CRLF on Windows
                paths = [*paths, note]
        try:
            async with self._wake():
                receiver = await self._ready(device.address, device.port)
                # sharingd retires the Discover handler after its response.
                # Ask needs a NEW connection; Upload must reuse the Ask one.
                import aiohttp
                async with aiohttp.ClientSession(connector=aiohttp.TCPConnector(
                        ssl=self.identity.client_ssl_context(), limit=1)) as transfer:
                    await client.send(transfer, device.address, device.port,
                                      our_name=self.name, sender_id=self.service_id,
                                      model=self.model, paths=paths, urls=urls,
                                      on_event=on_event,
                                      target=receiver.get("ReceiverComputerName") or device.name)
        finally:
            if tmp is not None:
                tmp.cleanup()


__all__ = ["AirDropBackend", "Device", "IncomingOffer", "OfferFile", "TransferError",
           "_noop_event", "ensure_identity", "interface_address", "netif", "radio",
           "text_file_name"]
