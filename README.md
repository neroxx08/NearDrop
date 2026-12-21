# NearDrop

**AirDrop-style file sharing between Android and your PC, over your local Wi-Fi.**
No account, no cloud, no cable.

[![Android](https://img.shields.io/github/v/release/neroxx08/NearDrop?filter=android-v*&label=Android&logo=android&logoColor=white&color=3ddc84&style=flat-square)](https://github.com/neroxx08/NearDrop/releases?q=android-v)
[![Linux](https://img.shields.io/github/v/release/neroxx08/NearDrop?filter=linux-v*&label=Linux&logo=linux&logoColor=black&color=fcc624&style=flat-square)](https://github.com/neroxx08/NearDrop/releases?q=linux-v)
[![Issues](https://img.shields.io/github/issues/neroxx08/NearDrop?style=flat-square)](https://github.com/neroxx08/NearDrop/issues)

## Why NearDrop

- **Private:** files go directly from device to device on your local network.
- **Simple:** pick a file, pick a device, send.
- **Reliable:** transfers can resume after a Wi-Fi interruption, and a send queue lets you pause, resume or cancel.

## Supported platforms

| Platform | Requirements | Status | Download |
| --- | --- | --- | --- |
| Android | Android 9+ | Stable | [Latest releases](https://github.com/neroxx08/NearDrop/releases?q=android-v) |
| Linux | Desktop session | Stable | [Latest releases](https://github.com/neroxx08/NearDrop/releases?q=linux-v) |
| Windows | – | Planned | – |

> Pre-release (beta) builds are published on the same page and marked **Pre-release**.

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
See the [Linux guide](pc/README.md) for installation details, the widget, the CLI and troubleshooting.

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

### Security and trust

Every incoming request can be **allowed once**, **always trusted** or **denied**.
A device is blocked only after 3 requests within 5 minutes.
More details in the [trust documentation](pc/README.md#trust-and-send).

## Experimental features (Labs)

Experimental features are **disabled by default**.

- **Android:** Settings → System → Experimental features
- **Linux:** run `neardropctl experimental` ([guide](pc/README.md#experimental-features-labs))

Experiments can be disabled remotely through [`experiments.json`](experiments.json).

## Documentation

- [Linux / PC guide](pc/README.md)
- [Release notes and changelog](https://github.com/neroxx08/NearDrop/releases)

## Support

- Found a bug or have an idea? [Open an issue](https://github.com/neroxx08/NearDrop/issues/new).
- On Android, you can also use **Report a problem** in the app settings.
