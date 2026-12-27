# NearDrop Linux packaging

`build-linux.sh` builds every Linux release asset for the version read from
`pc/neardropd` (`VERSION = "..."`):

| Asset | For |
| --- | --- |
| `NearDrop-linux-<version>.tar.gz` | any distribution with Python >= 3.11 (`./install.sh`) |
| `neardrop_<version>_all.deb` | Debian, Ubuntu, Linux Mint, Pop!_OS, ... |
| `neardrop-<version>.noarch.rpm` | Fedora, openSUSE, RHEL and friends |
| `neardrop-<version>-any.pkg.tar.zst` | Arch Linux, Manjaro, EndeavourOS, ... |
| `PKGBUILD` | source build for Arch (same file as `arch/PKGBUILD`) |

```bash
pc/packaging/build-linux.sh              # uses the cached vendor bundle when present
REBUILD_VENDOR=1 pc/packaging/build-linux.sh
```

Outputs go to `pc/packaging/dist/` (ignored by git).

## How it works

- **AirDrop dependency bundle.** `pc/tools/vendor-deps.sh` builds a 100 %
  pure-Python bundle (no `.so`/`.pyd`, so one package fits every architecture
  and every Python >= 3.11): aiohttp and its helpers built without C
  extensions, zeroconf without its optional C extension, ifaddr, attrs, idna,
  typing_extensions and dbus-next (pure-Python D-Bus fallback for owlyd when
  `python3-dbus-fast` is not installed). `cryptography` is not bundled: the
  AirDrop engine falls back to the `openssl` command to generate its TLS
  certificate. `owly` (the AWDL radio service for Linux) stays a separate
  system package: https://github.com/t4t5/owly
- **Distribution packages** install the same `/usr` layout for every format:
  - `/usr/lib/neardrop/` — `neardropd`, `neardropctl`, `airdrop/`, `vendor/`,
    `dms-plugin/NearDrop/`
  - `/usr/bin/neardropd`, `/usr/bin/neardropctl` — thin python3 launchers that
    add `/usr/lib/neardrop` and `/usr/lib/neardrop/vendor` to `sys.path`
  - `/usr/bin/neardrop-widget-install` — copies the DMS/Dux 2.x widget into
    `~/.config/dms/plugins/NearDrop` for the current user and asks DMS to
    reload it (`NEARDROP_WIDGET_SRC` overrides the source directory)
  - `/usr/lib/systemd/user/neardropd.service`
  - `/usr/share/doc/neardrop/{copyright,README.md,LICENSE-GPL-3.0.txt,THIRD_PARTY_NOTICES.md}`
- **RPM without root.** `ensure-rpm-tools.sh` uses the system `rpmbuild` when
  available. Otherwise it downloads the Ubuntu/Debian `rpm` packages and
  their missing dependencies with a user-writable `apt-get` state, extracts
  them into `pc/packaging/build/rpm-tools/` and runs `rpmbuild` with
  `RPM_CONFIGDIR`/`LD_LIBRARY_PATH` pointing there. No sudo, no system change.
- **Tarball safety.** The in-app updater extracts the tarball itself and
  rejects symlinks and special files, so the tarball contains only regular
  files and directories and no `__pycache__`.

## After installing a distribution package

```bash
systemctl --user daemon-reload && systemctl --user enable --now neardropd
neardrop-widget-install        # DMS / Dux 2.x widget for the current user
neardropctl status
```

For AirDrop from an iPhone, iPad or Mac: install Owly once
(https://github.com/t4t5/owly), then turn AirDrop on in the NearDrop widget
(or `neardropctl airdrop on`).
