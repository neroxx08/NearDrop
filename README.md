# NearDrop

**AirDrop-style file sharing between Android and your PC, over your local Wi-Fi.**
No account, no cloud, no cable. NearDrop 2.0 (beta) also speaks **Apple AirDrop** with iPhone, iPad and Mac on Linux and Windows PCs.

[![Android](https://img.shields.io/github/v/release/neroxx08/NearDrop?filter=android-v*&label=Android&logo=android&logoColor=white&color=3ddc84&style=flat-square)](https://github.com/neroxx08/NearDrop/releases?q=android-v)
[![Linux](https://img.shields.io/github/v/release/neroxx08/NearDrop?filter=linux-v*&label=Linux&logo=linux&logoColor=black&color=fcc624&style=flat-square)](https://github.com/neroxx08/NearDrop/releases?q=linux-v)
[![Windows](https://img.shields.io/github/v/release/neroxx08/NearDrop?filter=windows-v*&label=Windows&logo=windows&logoColor=white&color=0078d4&style=flat-square)](https://github.com/neroxx08/NearDrop/releases?q=windows-v)
[![Issues](https://img.shields.io/github/issues/neroxx08/NearDrop?style=flat-square)](https://github.com/neroxx08/NearDrop/issues)

## Why NearDrop

- **Private:** files go directly from device to device on your local network.
- **Simple:** pick a file, pick a device, send.
- **Reliable:** transfers can resume after a Wi-Fi interruption, and a send queue lets you pause, resume or cancel.

## Supported platforms

| Platform | Requirements | Status | Download |
| --- | --- | --- | --- |
| Android | Android 9+ | Stable | [Latest releases](https://github.com/neroxx08/NearDrop/releases?q=android-v) |
| Linux | Python 3.11+, desktop session; Owly for AirDrop | Beta (unstable) | [Latest releases](https://github.com/neroxx08/NearDrop/releases?q=linux-v) |
| Windows | 64-bit Windows 10/11; NekoDrop for AirDrop | Beta (unstable) | [Latest releases](https://github.com/neroxx08/NearDrop/releases?q=windows-v) |

> Pre-release (beta) builds are published on the same page and marked **Pre-release**.
> AirDrop needs a Wi-Fi card that the radio supports: Owly on Linux (https://github.com/t4t5/owly), NekoDrop on Windows (https://github.com/zheznanohana/nekodrop). Android transfers work everywhere.

## Installation

### Android

1. Download the latest `.apk` from the [releases page](https://github.com/neroxx08/NearDrop/releases?q=android-v).
2. Install it and follow the first-run guide.
3. For later updates, go to **Settings → About → Search for update**.

To get beta builds: **Settings → About → three-dot menu → Receive Beta Version**, then **Search for update**.

### Linux

```bash
tar -xzf NearDrop-linux-<version>.tar.gz
cd NearDrop-linux-<version>
./install.sh
```

Then open the **NearDrop DMS/Dux widget**.
Other packages for the same version: `.deb` (Debian, Ubuntu, Mint...), `.rpm` (Fedora, openSUSE, RHEL...) and `.pkg.tar.zst` (Arch, Manjaro, EndeavourOS) on the [Linux releases page](https://github.com/neroxx08/NearDrop/releases?q=linux-v).
See the [Linux guide](pc/README.md) for installation details, AirDrop with Owly, the widget, the CLI and troubleshooting.

### Windows

1. Download `NearDrop-Windows-<version>-Setup.exe` from the [Windows releases page](https://github.com/neroxx08/NearDrop/releases?q=windows-v).
2. Run it. Keep the **AirDrop radio (NekoDrop)** component if you want iPhone, iPad and Mac transfers (supported Wi-Fi cards only); it is not needed for Android.
3. NearDrop starts in the system tray. Use its menu to allow requests, send files, turn AirDrop on or off, open received files, rename the PC or start with Windows.

See the [Windows guide](windows/README.md) for details, logs and limits.

## Features

### Android

- Send and receive files, photos and folders
- Send queue with pause, resume and cancel
- Resumable transfers after a Wi-Fi cut
- Trusted and blocked devices
- Background receiving and received-file notifications
- NFC tap-to-share
- Hyper Island support on Xiaomi
- NearDrop Lite
- Personalization: light and dark themes, AMOLED mode, high contrast, Material 3 Expressive motion

### Linux

- Background service
- `neardropctl` command-line tool
- DMS/Dux bar widget
- Resumable uploads
- One-click updates

### Windows

- Tray app with notifications (also starts automatically with Windows)
- Send files and folders, allow or deny requests from the tray menu
- Same service and AirDrop engine as Linux

### AirDrop (beta, Linux and Windows)

- Send and receive with **iPhone, iPad and Mac** (AirDrop set to *Everyone for 10 Minutes*; Contacts Only / Apple ID is planned)
- Toggle in the Send tab (default 15 minutes, max 2 hours) or `neardropctl airdrop on 15`
- Works with Owly (Linux) or NekoDrop's radio (Windows); NearDrop tells you what is missing
- Free software under **GPL-3.0**; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

### Security and trust

Every incoming request can be **allowed once**, **always trusted** or **denied**.
A device is blocked only after 3 requests within 5 minutes.
More details in the [trust documentation](pc/README.md#trust-and-send).

## Experimental features (Labs)

Experimental features are **disabled by default**.

- **Android:** Settings → System → Experimental features
- **Linux:** run `neardropctl experimental` ([guide](pc/README.md#experimental-features-labs))

## Documentation

- [Linux / PC guide](pc/README.md)
- [Windows installer and tray guide](windows/README.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md)
- [Release notes and changelog](https://github.com/neroxx08/NearDrop/releases)

## Support

- Found a bug or have an idea? [Open an issue](https://github.com/neroxx08/NearDrop/issues/new).
- On Android, you can also use **Report a problem** in the app settings.

## License

NearDrop is free software under the **GNU General Public License v3.0** ([LICENSE](LICENSE)).
Third-party components and their licences are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
