# Third-party notices

NearDrop is free software under the **GNU General Public License v3.0**
(see [LICENSE](LICENSE)). It uses and adapts the works listed below. Their
licences apply to the parts derived from them.

## AirDrop engine (`pc/airdrop/`)

The Apple AirDrop engine (`pc/airdrop/`, used by NearDrop on Linux and Windows)
is adapted from **MultiDrop** by digitaldanis and contributors:

- MultiDrop: https://github.com/digitaldanis/multidrop — GNU GPL v3.0
- MultiDrop itself follows **omdrop-plugin / omdrop airdrop-serve.py** by
  Brent (MIT): https://github.com/netmojo-systems/omdrop-plugin

NearDrop's `pc/airdrop/` files remain under the GNU GPL v3.0. The protocol
constants and the BLE discovery code in `ble.py` keep their upstream notices.

## Optional AirDrop radio programs (not part of NearDrop)

NearDrop speaks AirDrop itself and needs one of these separate programs to
bring up the AWDL Wi-Fi link. They are not covered by NearDrop's licence.

- **Owly** (Linux), MIT License, Copyright (c) 2026 T4T5 —
  https://github.com/t4t5/owly. The user installs `owlyd` separately. NearDrop
  talks to it over the system D-Bus (`io.github.t4t5.Owly.Radio1`).
- **NekoDrop 3.7.4** (Windows), GNU GPL v2.0 —
  https://github.com/zheznanohana/nekodrop, official release asset
  `nekodrop-3.7.4-setup.exe`. NearDrop contains none of NekoDrop's code: it
  talks to NekoDrop's local service pipe (`\\.\pipe\nekodrop`). The NearDrop
  Windows installer bundles the unmodified NekoDrop setup as an optional
  component ("AirDrop radio"); its licence is installed as
  `redist/nekodrop-LICENSE.txt`. NekoDrop source code:
  https://github.com/zheznanohana/nekodrop

## Bundled Python libraries

NearDrop ships pure-Python libraries so AirDrop works without `pip`:

- **Linux** (tarball `vendor/`, packages `/usr/lib/neardrop/vendor/`, built by
  `pc/tools/vendor-deps.sh`).
- **Windows** (installer `python\Lib\site-packages\`, installed from PyPI
  wheels for CPython 3.12 win_amd64 by `windows/build-payload.sh`).

| Library | Version | Licence | Project |
| --- | --- | --- | --- |
| aiohttp | 3.14.5 | Apache-2.0 AND MIT | https://github.com/aio-libs/aiohttp |
| aiohappyeyeballs | 2.7.1 | PSF-2.0 | https://github.com/aio-libs/aiohappyeyeballs |
| aiosignal | 1.4.0 | Apache-2.0 | https://github.com/aio-libs/aiosignal |
| attrs | 26.1.0 | MIT | https://github.com/python-attrs/attrs |
| frozenlist | 1.8.0 | Apache-2.0 | https://github.com/aio-libs/frozenlist |
| multidict | 7.1.0 (Linux) / 7.3.0 (Windows) | Apache-2.0 | https://github.com/aio-libs/multidict |
| propcache | 0.5.4 | Apache-2.0 | https://github.com/aio-libs/propcache |
| yarl | 1.25.1 | Apache-2.0 | https://github.com/aio-libs/yarl |
| idna | 3.22 | BSD-3-Clause | https://github.com/kjd/idna |
| typing_extensions | 4.16.0 | PSF-2.0 | https://github.com/python/typing_extensions |
| ifaddr | 0.2.0 | MIT | https://github.com/pirate/ifaddr |
| zeroconf | 0.154.1 | LGPL-2.1-or-later | https://github.com/python-zeroconf/python-zeroconf |
| dbus-next (Linux only) | 0.2.3 | MIT | https://github.com/altdesktop/python-dbus-next |
| cryptography (Windows only) | 51.0.1 | Apache-2.0 OR BSD-3-Clause | https://github.com/pyca/cryptography |
| cffi (Windows only) | 2.1.1 | MIT-0 | https://github.com/python-cffi/cffi |
| pycparser (Windows only) | 3.12 | BSD-3-Clause | https://github.com/eliben/pycparser |
| pystray (Windows only) | 0.19.5 | LGPL-3.0 | https://github.com/moses-palmer/pystray |
| Pillow (Windows only) | 13.0.0 | MIT-CMU | https://github.com/python-pillow/Pillow |
| six (Windows only) | 1.17.0 | MIT | https://github.com/benjaminp/six |
| winrt-runtime (Windows only) | 4.2.1 | MIT | https://github.com/pywinrt/pywinrt |
| winrt-Windows.Devices.Bluetooth.Advertisement (Windows only) | 10.0.28000.3231 | MIT | https://github.com/pywinrt/pywinrt |
| winrt-Windows.Foundation (Windows only) | 10.0.28000.3231 | MIT | https://github.com/pywinrt/pywinrt |
| winrt-Windows.Foundation.Collections (Windows only) | 10.0.28000.3231 | MIT | https://github.com/pywinrt/pywinrt |
| winrt-Windows.Storage.Streams (Windows only) | 10.0.28000.3231 | MIT | https://github.com/pywinrt/pywinrt |

Each library's `*.dist-info/` folder in the bundle holds its own licence text
and copyright notices. `zeroconf` (LGPL-2.1-or-later) and `pystray`
(LGPL-3.0) are used unmodified as separate libraries; their source code is at
the project links above.

## Microsoft Windows runtime (Windows installer only)

`windows/build-payload.sh` bundles the **Python 3.12.10 embeddable package**
(amd64) from https://www.python.org/downloads/windows/, (c) Python Software
Foundation, PSF-2.0 licence, unmodified. Its licence is in
`python\LICENSE.txt` in the install folder.

## AirDrop protocol notes

The AirDrop protocol details (Bonjour service records, BLE manufacturer data,
AirDrop HTTP endpoints, `AirDrop` TLS certificate rules) were implemented from
public protocol documentation and from the open-source projects listed above.
NearDrop is not affiliated with, endorsed by or sponsored by Apple Inc.
Apple, iPhone, iPad, Mac and AirDrop are trademarks of Apple Inc.
