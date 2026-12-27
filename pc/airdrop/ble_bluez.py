"""The AirDrop wake-up advertisement on Linux: BlueZ over D-Bus (see ble.py).

Adapted from MultiDrop (GPL-3.0) (quickshare/ble.py and airdrop/ble_bluez.py).
Uses dbus-fast when installed, otherwise the pure-Python dbus-next fallback.
Uses org.bluez.LEAdvertisingManager1 as a normal user: it registers an
advertisement and unregisters it again; adapter settings are never touched.
"""

# No "from __future__ import annotations": the D-Bus library reads the
# signatures from the annotations at runtime.

import logging

log = logging.getLogger("neardrop.airdrop.ble")

OBJECT_PATH = "/org/neardrop/airdrop/advertisement0"


def _dbus_lib():
    """(BusType, Variant, PropertyAccess, ServiceInterface, dbus_property, MessageBus)."""
    try:
        from dbus_fast import BusType, PropertyAccess, Variant
        from dbus_fast.aio import MessageBus
        from dbus_fast.service import ServiceInterface, dbus_property
        return BusType, Variant, PropertyAccess, ServiceInterface, dbus_property, MessageBus
    except ImportError:
        pass
    try:
        from dbus_next import BusType, Variant
        from dbus_next.aio import MessageBus
        from dbus_next.constants import PropertyAccess
        from dbus_next.service import ServiceInterface, dbus_property
        return BusType, Variant, PropertyAccess, ServiceInterface, dbus_property, MessageBus
    except ImportError:
        return None


from . import ble as _ble


class BleError(_ble.BleError):
    pass


class BleAdvertiser:
    """Registers one manufacturer-data advertisement for the current process."""

    def __init__(self, company: int, value: bytes, connectable: bool = False,
                 path: str = OBJECT_PATH):
        self._company = company
        self._value = value
        self._connectable = connectable
        self._path = path
        self._bus = None
        self._manager = None

    def _advertisement(self, libs):
        _BusType, Variant, PropertyAccess, ServiceInterface, dbus_property, _MessageBus = libs
        company, value, connectable = self._company, self._value, self._connectable

        class Advertisement(ServiceInterface):
            def __init__(self):
                super().__init__("org.bluez.LEAdvertisement1")
                self._type = "peripheral" if connectable else "broadcast"

            def Release(self):  # noqa: N802 (D-Bus name)
                log.debug("advertisement released by BlueZ")

            @dbus_property(access=PropertyAccess.READ)
            def Type(self) -> "s":  # noqa: N802,F821
                return self._type

            @dbus_property(access=PropertyAccess.READ)
            def ManufacturerData(self) -> "a{qv}":  # noqa: N802,F821
                return {company: Variant("ay", value)}

        # dbus-fast / dbus-next read the method signature from "_Release"; give
        # the method the plain D-Bus name Release.
        Advertisement.Release = _method_named("Release")(Advertisement.Release)
        return Advertisement()

    async def start(self) -> str:
        """Register the advertisement; returns the BlueZ adapter path used."""
        libs = _dbus_lib()
        if libs is None:
            raise BleError("BLE advertising unavailable: python3-dbus-fast or dbus-next is missing")
        BusType, _Variant, _PropertyAccess, _ServiceInterface, _dbus_property, MessageBus = libs
        try:
            self._bus = await MessageBus(bus_type=BusType.SYSTEM).connect()
            adapter = await self._find_adapter()
            self._bus.export(self._path, self._advertisement(libs))
            intro = await self._bus.introspect("org.bluez", adapter)
            obj = self._bus.get_proxy_object("org.bluez", adapter, intro)
            self._manager = obj.get_interface("org.bluez.LEAdvertisingManager1")
            await self._manager.call_register_advertisement(self._path, {})
            return adapter
        except BleError:
            await self.stop()
            raise
        except Exception as exc:
            await self.stop()
            raise BleError(f"BLE advertising unavailable: {exc}") from exc

    async def _find_adapter(self) -> str:
        intro = await self._bus.introspect("org.bluez", "/")
        root = self._bus.get_proxy_object("org.bluez", "/", intro)
        objects = await root.get_interface(
            "org.freedesktop.DBus.ObjectManager").call_get_managed_objects()
        for path, ifaces in sorted(objects.items()):
            if "org.bluez.LEAdvertisingManager1" in ifaces:
                powered = ifaces.get("org.bluez.Adapter1", {}).get("Powered")
                if powered is None or powered.value:
                    return path
        raise BleError("no powered Bluetooth adapter with LE advertising")

    async def stop(self) -> None:
        if self._bus is None:
            return
        try:
            if self._manager is not None:
                await self._manager.call_unregister_advertisement(self._path)
        except Exception as exc:
            log.debug("unregister failed: %s", exc)
        finally:
            self._manager = None
            try:
                self._bus.unexport(self._path)
            except Exception:
                pass
            self._bus.disconnect()
            self._bus = None


def _method_named(name: str):
    """@method() with an explicit D-Bus name, for any dbus library in use."""
    def decorate(func):
        libs = _dbus_lib()
        if libs is None:
            return func
        _BusType, _Variant, _PropertyAccess, _ServiceInterface, _dbus_property, _MessageBus = libs
        try:
            from dbus_fast.service import method as dbus_method
        except ImportError:
            from dbus_next.service import method as dbus_method
        return dbus_method(name=name)(func)
    return decorate


def advertisement(company: int, value: bytes, connectable: bool = False) -> BleAdvertiser:
    return BleAdvertiser(company, value, connectable)


__all__ = ["BleAdvertiser", "BleError", "advertisement"]
