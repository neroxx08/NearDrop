"""Types shared by the AirDrop engine: devices, offers and safe file writes.

Adapted from MultiDrop (GPL-3.0) core.py (itself following the LocalSend
client's rules for safe names and no overwrites).
"""

from __future__ import annotations

import hashlib
import os
import re
from collections.abc import Awaitable, Callable
from dataclasses import dataclass, field
from pathlib import Path


@dataclass
class Device:
    id: str                # stable per protocol (AirDrop service id, endpoint, ...)
    name: str
    address: str
    port: int
    model: str | None = None
    device_type: str | None = "apple"
    extra: dict = field(default_factory=dict)

    def label(self) -> str:
        return f"{self.name} [airdrop] {self.address}:{self.port}"


@dataclass
class OfferFile:
    id: str
    name: str              # as sent by the peer, untrusted
    size: int
    mime: str | None = None
    sha256: str | None = None
    text: str | None = None  # set when the "file" is really a text message
    size_known: bool = True  # False: the sender did not say (older AirDrop senders)


@dataclass
class IncomingOffer:
    protocol: str
    sender_name: str
    sender_address: str
    files: list[OfferFile]

    @property
    def total_size(self) -> int:
        return sum(f.size for f in self.files)


# Returns the ids of the files to accept; an empty set rejects the offer.
OfferHandler = Callable[[IncomingOffer], Awaitable[set[str]]]
# Called with (event, details) for progress and completion messages.
EventHandler = Callable[[str, dict], None]


def _noop_event(event: str, details: dict) -> None:
    pass


class TransferError(Exception):
    pass


class ChecksumError(TransferError):
    pass


_UNSAFE = re.compile(r"[\x00-\x1f\x7f]")
# Not allowed in Windows file names; ":" would also make "C:x" a drive path
# or "a.txt:x" an NTFS stream, so it goes everywhere.
_NOT_ON_WINDOWS = re.compile(r'[<>:"|?*]')
_WINDOWS_DEVICES = {"CON", "PRN", "AUX", "NUL", *(f"COM{i}" for i in range(10)),
                    *(f"LPT{i}" for i in range(10))}


def safe_relative_path(name: str) -> Path:
    """Turn a peer-supplied file name into a safe relative path.

    Folder transfers send names like "dir/sub/file.txt", which are kept as
    subdirectories. Absolute paths (also "//x" and Windows drives or shares),
    "..", empty parts and control characters are removed so the result can
    never leave the download directory, and every part is a valid Windows
    file name.
    """
    parts = []
    # Split by hand: PurePosixPath keeps a leading "//" as the root part.
    for part in re.split(r"[/\\]", name):
        part = _NOT_ON_WINDOWS.sub("_", _UNSAFE.sub("", part)).strip()
        part = part.rstrip(". ")            # Windows drops these; ".." becomes ""
        if not part:
            continue
        if part.split(".")[0].upper() in _WINDOWS_DEVICES:
            part = "_" + part
        parts.append(part[:255])
    if not parts:
        parts = ["unnamed"]
    return Path(*parts)


def unique_path(path: Path) -> Path:
    """Return `path`, or "name (n).ext" if it already exists."""
    if not path.exists():
        return path
    stem, suffix = path.stem, path.suffix
    n = 1
    while True:
        candidate = path.with_name(f"{stem} ({n}){suffix}")
        if not candidate.exists():
            return candidate
        n += 1


class IncomingFileWriter:
    """Writes one incoming file to `<dest>.part`, then renames it into place.

    Enforces the announced size and, if given, the SHA-256 checksum.
    """

    def __init__(self, download_dir: Path, offer_file: OfferFile):
        self.offer_file = offer_file
        rel = safe_relative_path(offer_file.name)
        target = Path(download_dir) / rel
        target.parent.mkdir(parents=True, exist_ok=True)
        self.target = unique_path(target)
        self.part = unique_path(self.target.with_name(self.target.name + ".part"))
        self._f = open(self.part, "xb")
        self._hash = hashlib.sha256()
        self.received = 0

    def write(self, chunk: bytes) -> None:
        self.received += len(chunk)
        if self.received > self.offer_file.size:
            raise TransferError("more data than announced")
        self._hash.update(chunk)
        self._f.write(chunk)

    def finish(self) -> Path:
        self._f.close()
        if self.received != self.offer_file.size:
            self.abort()
            raise TransferError(
                f"size mismatch: got {self.received}, expected {self.offer_file.size}")
        expected = self.offer_file.sha256
        if expected and self._hash.hexdigest() != expected.lower():
            self.abort()
            raise ChecksumError("sha256 mismatch")
        # The name may have been taken while we were receiving.
        self.target = unique_path(self.target)
        os.rename(self.part, self.target)
        return self.target

    def abort(self) -> None:
        if not self._f.closed:
            self._f.close()
        self.part.unlink(missing_ok=True)


__all__ = ["ChecksumError", "Device", "EventHandler", "IncomingFileWriter", "IncomingOffer",
           "OfferFile", "OfferHandler", "TransferError", "_noop_event", "safe_relative_path",
           "unique_path"]
