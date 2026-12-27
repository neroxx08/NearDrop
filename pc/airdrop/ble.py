"""BLE AirDrop advertisement that wakes nearby Apple receivers before sending.

Adapted from MultiDrop (GPL-3.0), whose notes follow.

iPhones (and Macs) only publish `_airdrop._tcp` on AWDL once they see a
sender's Apple Continuity "AirDrop" advertisement. Without it a Linux sender
usually finds nobody.

On air: manufacturer data, company 0x004C (Apple), value = Continuity TLV
type 0x05, length 18. Two body shapes are known:

* "os26" (current Apple devices): 40 <3 tag bytes> 00 00 00 00 03 <4 x 2-byte hashes> 00
* "published" (older iOS, and what the Windows AWDL programs woke iPhones with):
  00 x 8, 01, <4 x 2-byte hashes>, 00

We have no Apple identity, so the hashes are zero (Linux) or random (Windows)
and match no contact; a receiver set to "Everyone" accepts it.
"""

from __future__ import annotations

import secrets
import sys

APPLE = 0x004C
AIRDROP_TLV = 0x05
SHAPES = ("os26", "published")


class BleError(Exception):
    pass


def payload(shape: str = "os26", hashes: bytes = bytes(8), tag: bytes = bytes(3)) -> bytes:
    """Manufacturer data value (without the company id)."""
    if len(hashes) != 8 or len(tag) != 3:
        raise ValueError("hashes: 8 bytes, tag: 3 bytes")
    if shape == "os26":
        body = b"\x40" + tag + bytes(4) + b"\x03" + hashes + b"\x00"
    elif shape == "published":
        body = bytes(8) + b"\x01" + hashes + b"\x00"
    else:
        raise ValueError(f"unknown shape {shape!r}, one of {SHAPES}")
    return bytes([AIRDROP_TLV, len(body)]) + body


if sys.platform == "win32":
    from .ble_win import BleError, WinAdvertiser  # noqa: F811 (re-export)

    def advertiser(shape: str = "published", connectable: bool = False) -> WinAdvertiser:
        # The form Windows AWDL radio programs woke iPhones with: random hashes.
        return WinAdvertiser(APPLE, payload(shape, hashes=secrets.token_bytes(8)))
else:
    def advertiser(shape: str = "os26", connectable: bool = False):
        from .ble_bluez import advertisement
        return advertisement(APPLE, payload(shape), connectable)


__all__ = ["APPLE", "AIRDROP_TLV", "BleError", "SHAPES", "advertiser", "payload"]
