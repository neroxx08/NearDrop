"""Radios (nekodrop pipe, Owly D-Bus), cards and reports.

Adapted from MultiDrop (GPL-3.0) tests/test_radio_nekodrop.py and
tests/test_radio_owly.py; the Owly part uses an in-process fake bus because
the test machine has no D-Bus daemon.
"""

import json

import pytest

from airdrop import radio
from airdrop.common import TransferError
from airdrop.radio import (NekodropRadio, OwlyRadio, Probe, choose, from_report,
                           missing_radio, parse_cards)


# -- nekodrop's service over its control pipe --------------------------------

class Service:
    """Behaves like NekoDropService: a state line for every client, then commands."""

    def __init__(self, **state):
        self.state = {"event": "state", "radio": "off", "mode": "on-demand",
                      "effectiveMode": "on-demand", "card": "Intel AX211",
                      "hardwareId": "PCI\\VEN_8086&DEV_51F0", "detail": "", **state}
        self.commands = []
        self.fails = ""
        self.lag = 0                    # answers until "wake" shows

    def __call__(self, command=None):
        line = json.dumps(self.state).encode() + b"\n"
        if self.lag:
            self.lag -= 1
            if not self.lag:
                self.state.update(radio="on", detail="")
        if command:
            self.commands.append(command["do"])
            if command["do"] == "wake" and self.state["radio"] == "error":
                self.lag = 2 if command.get("retry") else 0     # else it is ignored
            elif command["do"] == "wake":
                self.state.update(radio="error" if self.fails else "on", detail=self.fails)
            elif command["do"] == "stop":
                self.state["radio"] = "off"
        return line


async def test_neko_wake_touch_and_stop():
    service = Service()
    nek = NekodropRadio(service)
    probe = await nek.probe()
    assert probe.ready and probe.card == "Intel AX211" and probe.keeps_wifi is False
    await nek.start(600)
    assert await nek.alive()
    await nek.stop()
    await nek.stop()
    assert service.commands == ["client-open", "wake", "touch", "stop"]
    assert not await nek.alive()


async def test_neko_a_radio_that_was_on_stays_on():
    """nekodrop's own app uses it, or it carries the normal Wi-Fi."""
    service = Service(radio="on")
    nek = NekodropRadio(service)
    await nek.start(600)
    await nek.stop()
    assert service.commands == []


async def test_neko_concurrent_mode_is_never_stopped():
    service = Service(mode="concurrent", effectiveMode="concurrent")
    nek = NekodropRadio(service)
    assert (await nek.probe()).keeps_wifi
    await nek.start(600)
    await nek.stop()
    assert "stop" not in service.commands


async def test_neko_errors_are_told():
    service = Service()
    service.fails = "firmware did not boot"
    with pytest.raises(TransferError, match="firmware did not boot"):
        await NekodropRadio(service).start(60)
    assert "switched off" in (await NekodropRadio(Service(mode="off")).probe()).say
    assert "no Wi-Fi card" in (await NekodropRadio(Service(hardwareId=None)).probe()).say
    probe = await NekodropRadio(lambda command: b"hello\n").probe()
    assert probe.installed and not probe.ready


async def test_neko_an_old_error_can_be_retried():
    service = Service(radio="error", detail="card was busy")
    nek = NekodropRadio(service)
    assert (await nek.probe()).ready
    await nek.start(60)
    assert await nek.alive()


async def test_neko_not_installed_names_the_card(monkeypatch):
    def nobody(command):
        raise FileNotFoundError(radio.NEKODROP_PIPE)
    monkeypatch.setattr(radio, "list_cards", lambda: parse_cards(CARDS))
    probe = await NekodropRadio(nobody).probe()
    assert not probe.installed and probe.url and "Intel(R) Wi-Fi 6E AX211" in probe.say
    with pytest.raises(TransferError):
        await NekodropRadio(nobody).start(60)


CARDS = json.dumps([
    {"FriendlyName": "Realtek PCIe GbE Family Controller",
     "InstanceId": r"PCI\VEN_10EC&DEV_8168&SUBSYS_12345678&REV_15\01"},
    {"FriendlyName": "WireGuard Tunnel", "InstanceId": r"SWD\WINTUN\{ABC}"},
    {"FriendlyName": "Intel(R) Wi-Fi 6E AX211 160MHz",
     "InstanceId": r"PCI\VEN_8086&DEV_51F0&SUBSYS_00948086&REV_01\3"},
])


def test_cards():
    found = parse_cards(CARDS)
    assert [(c["id"], c["supported"]) for c in found] == [
        ("pci:10ec:8168", False), ("pci:8086:51f0", True)]
    assert missing_radio(found).keeps_wifi
    assert "nekodrop" in missing_radio(found).say
    one = json.dumps({"FriendlyName": "Qualcomm FastConnect 7800 Wi-Fi",
                      "InstanceId": r"PCI\VEN_17CB&DEV_1107&SUBSYS_1\4"})
    probe = missing_radio(parse_cards(one))
    assert "Qualcomm" in probe.say and "LocalSend" in probe.say and not probe.url
    assert parse_cards("") == [] and parse_cards("not json") == []
    assert "no Wi-Fi card" in missing_radio([]).say


# -- Owly's radio service over D-Bus ----------------------------------------

class FakeVariant:
    def __init__(self, value):
        self.value = value


class FakeReply:
    def __init__(self, body=None, error=None, error_name=""):
        _bus_type, _message, message_type, _message_bus = radio._dbus_lib()
        self.message_type = message_type.ERROR if error else message_type.METHOD_RETURN
        self.body = [error] if error else (body or [])
        self.error_name = error_name


class FakeBus:
    """An in-process owlyd: io.github.t4t5.Owly.Radio1."""

    def __init__(self):
        self.report = {"hardware": True, "missing": [], "mode": "shared", "driver": "mt7925e"}
        self.lease = 0
        self.calls = []
        self.refuse = ""
        self.error_name = "io.github.t4t5.Owly.Error.Busy"
        self.probe_error = False
        self.connected = True

    async def call(self, message):
        member = message.member
        if member == "Probe":
            if self.probe_error:
                return FakeReply(error=self.refuse or "not here", error_name=self.error_name)
            return FakeReply([json.dumps(self.report)])
        if member == "Acquire":
            self.calls.append(("Acquire", message.body[0]))
            if self.refuse:
                return FakeReply(error=self.refuse, error_name=self.error_name)
            self.lease = 7
            return FakeReply([7, {"interface": "awdl0", "index": 4,
                                  "mac": "aa:bb:cc:dd:ee:ff",
                                  "announce": FakeVariant((64, 16400, 1000000))}])
        if member == "Release":
            self.calls.append(("Release", message.body[0]))
            self.lease = 0
            return FakeReply([])
        if member == "Get":
            return FakeReply([FakeVariant(self.lease)])
        raise AssertionError(f"unexpected D-Bus call {member}")

    def disconnect(self):
        self.connected = False


def fake_owly():
    bus = FakeBus()

    async def connect():
        return bus
    return bus, connect


async def test_owly_probe_report():
    bus, connect = fake_owly()
    probe = await OwlyRadio(connect=connect).probe()
    assert probe.installed and probe.ready and probe.keeps_wifi and probe.card == "mt7925e"
    assert probe.to_dict()["ready"] is True
    assert bus.connected is False            # probe always closes its bus


async def test_owly_lease_from_start_to_stop():
    bus, connect = fake_owly()
    owly = OwlyRadio(connect=connect)
    assert not await owly.alive()
    await owly.start(600)
    assert await owly.alive()
    cfg = {"mdns": False, "service_id": "", "announce_burst": 3, "announce_gap": 0.05,
           "announce_interval": 3.0}
    owly.configure(cfg)
    assert cfg["mdns"] is True and cfg["service_id"] == "mac"
    assert (cfg["announce_burst"], round(cfg["announce_gap"], 4),
            cfg["announce_interval"]) == (64, 0.0164, 1.0)
    await owly.stop()
    await owly.stop()
    assert bus.calls == [("Acquire", 600), ("Release", 7)]


async def test_owly_a_lost_lease_is_noticed():
    bus, connect = fake_owly()
    owly = OwlyRadio(connect=connect)
    await owly.start(60)
    bus.lease = 0                     # the link was lost, owlyd ended it
    assert not await owly.alive()
    assert not await owly.alive()
    await owly.stop()


async def test_owly_refusal_and_wrong_channel():
    bus, connect = fake_owly()
    bus.refuse = "omdrop has the radio"
    owly = OwlyRadio(connect=connect)
    with pytest.raises(TransferError, match="omdrop has the radio"):
        await owly.start(60)
    assert not bus.connected
    await owly.stop()
    assert bus.calls == [("Acquire", 60)]
    bus.report["missing"] = [{"id": "radio", "say": "Wi-Fi is on channel 36."}]
    probe = await OwlyRadio(connect=connect).probe()
    assert probe.wrong_channel and not probe.ready and "channel 36" in probe.say


async def test_owly_not_installed():
    bus, connect = fake_owly()
    bus.probe_error = True
    bus.error_name = "org.freedesktop.DBus.Error.ServiceUnknown"
    probe = await OwlyRadio(connect=connect).probe()
    assert not probe.installed and "needs Owly" in probe.say and probe.url


async def test_owly_no_system_bus():
    probe = await OwlyRadio("unix:path=/nonexistent/bus").probe()
    assert not probe.installed and not probe.ready


def test_from_report():
    probe = from_report({"hardware": False, "missing": []})
    assert probe.installed and not probe.ready and "cannot do AirDrop" in probe.say
    probe = from_report({"hardware": True, "missing": [], "mode": "exclusive", "driver": "iwlwifi"})
    assert probe.ready and probe.keeps_wifi is False and probe.card == "iwlwifi"
    probe = from_report({"hardware": True, "missing": [{"id": "radio", "say": "Wi-Fi is on channel 36."}]})
    assert probe.wrong_channel and not probe.ready


class FakeRadio(radio.Radio):
    def __init__(self, probe, name="Fake"):
        self.name = name
        self._probe = probe

    async def probe(self):
        return self._probe

    async def start(self, seconds):
        pass

    async def stop(self):
        pass


async def test_choose_prefers_ready_then_installed():
    ready = FakeRadio(Probe(installed=True, ready=True), "Ready")
    blocked = FakeRadio(Probe(installed=True, say="blocked"), "Blocked")
    assert (await choose([blocked, ready]))[0] is ready
    assert (await choose([blocked]))[0] is blocked
    chosen, probe = await choose([FakeRadio(Probe(say="none"))])
    assert chosen is None and probe.say == "none"
    assert (await choose([]))[0] is None
