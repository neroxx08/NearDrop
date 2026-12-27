"""Shared helpers for the NearDrop AirDrop engine tests."""

import socket
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))


class Events(list):
    def __call__(self, event, details):
        self.append((event, details))

    def of(self, name):
        return [d for e, d in self if e == name]


async def accept_all(offer):
    return {f.id for f in offer.files}


async def reject_all(offer):
    return set()


def free_port() -> int:
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]
