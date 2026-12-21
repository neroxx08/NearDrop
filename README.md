# NearDrop

Share files, photos and folders between Android and your PC, like AirDrop — over local Wi-Fi. No account, no cloud, no cable.

[![Linux](https://img.shields.io/badge/Linux-1.5.0-fcc624?style=flat-square&logo=linux&logoColor=black)](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.5.0)
[![Linux (beta)](https://img.shields.io/badge/Linux%20%28beta%29-1.5.1--beta.1-orange?style=flat-square&logo=linux&logoColor=black)](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.5.1-beta.1)
[![Android](https://img.shields.io/badge/Android-1.5.0-3ddc84?style=flat-square&logo=android&logoColor=white)](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.0)
[![Android (beta)](https://img.shields.io/badge/Android%20%28beta%29-1.5.1--beta.1-orange?style=flat-square&logo=android&logoColor=white)](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.1-beta.1)

## Download

| Platform | Stable | Beta |
| --- | --- | --- |
| **Android** (9+) | [APK 1.5.0](https://github.com/neroxx08/NearDrop/releases/download/android-v1.5.0/NearDrop-android-1.5.0.apk) · [release notes](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.0) | [APK 1.5.1-beta.1](https://github.com/neroxx08/NearDrop/releases/download/android-v1.5.1-beta.1/NearDrop-android-1.5.1-beta.1.apk) · [release notes](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.1-beta.1) |
| **Linux (PC)** | [Tar 1.5.0](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.5.0/NearDrop-linux-1.5.0.tar.gz) · [release notes](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.5.0) | [Tar 1.5.1-beta.1](https://github.com/neroxx08/NearDrop/releases/download/linux-v1.5.1-beta.1/NearDrop-linux-1.5.1-beta.1.tar.gz) · [release notes](https://github.com/neroxx08/NearDrop/releases/tag/linux-v1.5.1-beta.1) |

[All releases](https://github.com/neroxx08/NearDrop/releases) · [All tags](https://github.com/neroxx08/NearDrop/tags) · Windows: not available yet.

## What's new

- [Android 1.5.1-beta.1](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.1-beta.1) — beta after 1.5.0: About split Search for update button with the Receive Beta Version menu and the static app icon, AMOLED mode keeps dark grey cards, AMOLED disabled in light theme, Permissions X/8 enabled dropdown and Check device capabilities button in Status and capabilities, and a simple Haptics switch in Personalization.
- [Android 1.5.0](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.0) — send queue with pause, resume and cancel, resumable transfers after a Wi-Fi cut, checks and protocol before sending, received-file notifications, light theme and high contrast, Your data, Material 3 Expressive motion. Linux 1.5.0 adds resumable uploads and a resume probe to the daemon.
- [Android 1.3.4](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.3.4) — one shared Settings layout (Back button with text and title at the top, action button at the bottom), Status and capabilities page merging Permissions and Device capabilities, Phone model field in Report a problem, Linux version aligned.
- [Android 1.3.3](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.3.3) — Settings as full pages with a Back button, Personalization sub-menus, simpler Performance and About, Update available panel.
- [Android 1.3.2-beta.1](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.3.2-beta.1) — first-run Device check, Experimental Wi-Fi Direct, bottom navigation highlight removed.
- [More release notes](https://github.com/neroxx08/NearDrop/releases) · [Linux changelog](pc/README.md)

## Quick start

**Android (9+):** download the [APK](#download), install it, follow the first-run guide. Later updates: **Settings → About → Check update**. Beta builds can be installed from the [beta APK](#download) or the [beta release](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.5.1-beta.1).

**Linux (PC):**

```bash
tar -xzf NearDrop-linux-1.5.0.tar.gz
cd NearDrop-linux-1.5.0
./install.sh
```

Then open the **NearDrop DMS/Dux widget**. The [Linux guide](pc/README.md) covers [install](pc/README.md#install), the [widget](pc/README.md#using-the-widget), the [CLI](pc/README.md) and [troubleshooting](pc/README.md#files-and-troubleshooting).

## Features

- **Android:** Send / Receive, Trusted / Blocked devices, background receiving, NFC tap-to-share, Hyper Island on Xiaomi, NearDrop Lite, Personalization and [Experimental features](https://github.com/neroxx08/NearDrop/releases/tag/android-v1.3.4).
- **Linux:** service + `neardropctl` CLI + DMS/Dux bar widget, one-click updates, stars and appearance settings.
- **Experimental features (Labs):** off by default. Android: **Settings → System → Experimental features**. Linux: `neardropctl experimental` ([guide](pc/README.md#experimental-features-labs)). Remote kill switch: [experiments.json](experiments.json).
- **Trust:** Allow once / Always trust / Deny; Block only after 3 requests in 5 minutes. [Details](pc/README.md#trust-and-send).

## Links

- [All releases & downloads](https://github.com/neroxx08/NearDrop/releases)
- [Linux / PC documentation](pc/README.md)
- [Issues & bug reports](https://github.com/neroxx08/NearDrop/issues) · [New issue](https://github.com/neroxx08/NearDrop/issues/new)
- [experiments.json](experiments.json)
