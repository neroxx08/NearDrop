"""Identity, interface parsing, BLE payload and backend helper tests."""

import asyncio
import os
import stat

import pytest

from airdrop import AirDropBackend, ble, netif
from airdrop.common import TransferError, safe_relative_path, unique_path


def test_mac_from_link_local():
    assert netif.mac_from_link_local("fe80::a8bb:ccff:fedd:eeff") == "aabbccddeeff"
    assert netif.mac_from_link_local("fe80::1") == ""
    assert netif.mac_from_link_local("not-an-address") == ""


def test_ble_payload_shapes():
    for shape in ble.SHAPES:
        data = ble.payload(shape)
        assert data[0] == ble.AIRDROP_TLV and data[1] == len(data) - 2 == 18
    assert ble.payload("os26")[2] == 0x40
    assert ble.payload("published")[2] == 0x00
    assert ble.payload("os26", hashes=bytes(range(8)), tag=b"\x01\x02\x03")[3:6] == b"\x01\x02\x03"
    with pytest.raises(ValueError):
        ble.payload("unknown")
    with pytest.raises(ValueError):
        ble.payload("os26", hashes=b"\0")


def test_identity_generated_once(tmp_path):
    from airdrop.identity import ensure_identity
    ident = ensure_identity(tmp_path / "id")
    assert ident.cert_path.exists() and ident.key_path.exists()
    if os.name == "posix":
        assert stat.S_IMODE(ident.key_path.stat().st_mode) == 0o600
    first = ident.cert_path.read_bytes()
    again = ensure_identity(tmp_path / "id")
    assert again.cert_path.read_bytes() == first
    assert ident.server_ssl_context() is not None
    assert ident.client_ssl_context() is not None


def test_service_id_auto_and_mac(tmp_path, monkeypatch):
    a = AirDropBackend(name="PC", download_dir=tmp_path / "in", state_dir=tmp_path / "st")
    assert len(a.service_id) == 12 and int(a.service_id, 16) >= 0
    b = AirDropBackend(name="PC", download_dir=tmp_path / "in", state_dir=tmp_path / "st")
    assert b.service_id == a.service_id
    # The lease ended: the saved id comes back.
    c = AirDropBackend(name="PC", download_dir=tmp_path / "in", state_dir=tmp_path / "st2",
                       service_id="aabbccddeeff")
    assert c.service_id == "aabbccddeeff"
    monkeypatch.setattr(netif, "mac", lambda name: "001122334455")
    d = AirDropBackend(name="PC", download_dir=tmp_path / "in", state_dir=tmp_path / "st3",
                       service_id="mac")
    assert d.service_id == "001122334455"


def test_text_file_name():
    from airdrop import text_file_name
    assert text_file_name("Shopping list\nmilk") == "Shopping list.txt"
    assert text_file_name("\n\n") == "Text.txt"
    assert "/" not in text_file_name("a/b:c")


def test_common_paths(tmp_path):
    assert safe_relative_path("../../etc/passwd") == safe_relative_path("etc/passwd")
    assert ".." not in safe_relative_path("a/../../b").parts
    assert safe_relative_path("CON.txt").name == "_CON.txt"
    (tmp_path / "f.txt").write_text("x")
    assert unique_path(tmp_path / "f.txt").name == "f (1).txt"


async def test_ble_unavailable_is_only_a_warning(tmp_path):
    """_wake must swallow a missing Bluetooth/system bus (BLE is optional)."""
    backend = AirDropBackend(name="PC", download_dir=tmp_path / "in", state_dir=tmp_path / "st",
                             ble=True, ble_linger=0)
    async with asyncio.timeout(10):
        async with backend._wake():
            pass
    assert backend._ble is None


async def test_backend_start_without_interface_fails(tmp_path):
    backend = AirDropBackend(name="PC", download_dir=tmp_path / "in", state_dir=tmp_path / "st",
                             interface="nonexistent0")
    with pytest.raises(TransferError, match="nonexistent0"):
        await backend.start()
