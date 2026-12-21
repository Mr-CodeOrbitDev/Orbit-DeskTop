<p align="center"><img src="logo/logo_512.png" width="140" alt="Desktop 11 logo"></p>

# Desktop 11

A self-contained Linux desktop (Debian + XFCE) inside one Android app. No Termux, no root.

[![Build](https://github.com/Mr-CodeOrbitDev/Orbit-DeskTop/actions/workflows/build.yml/badge.svg)](https://github.com/Mr-CodeOrbitDev/Orbit-DeskTop/actions/workflows/build.yml)

## Download
Get `Desktop11.apk` from [Releases](https://github.com/Mr-CodeOrbitDev/Orbit-DeskTop/releases/latest).

## Features
- Turn ON / Turn OFF buttons
- Portrait screen matched to the phone
- Works offline after installation
- Built-in demo desktop
- Apps: XFCE desktop, terminal, file manager, Mousepad editor

## Requirements
- Android 8.0 or newer, 64-bit (arm64)
- About 3 GB free storage

## Install
1. Uninstall any older version.
2. Install the APK and open it.
3. Tap **Turn ON Desktop**. The first start unpacks the system, so keep the app open.
4. Allow background activity for the app. On Android 14+, enable *Disable child process restrictions* in Developer options.

## How it works
GitHub Actions builds a Debian arm64 filesystem and bundles it with PRoot into the APK.
The app runs TigerVNC and noVNC on 127.0.0.1 and shows the desktop in a WebView.

## Project layout
| Path | Purpose |
|---|---|
| `app/` | Android app (Kotlin) |
| `rootfs/` | Linux image and start script |
| `.github/workflows/` | APK build and release |

## Known limitations
- No GPU acceleration; video and games are slow.
- No web browser included.
- The local VNC server has no password, so other apps on the phone could connect to it.
- Signed with a temporary debug key, so updates need a reinstall (app data is lost).
- Not suitable for the Play Store (targets Android API 28).

## Credits
Debian, XFCE, TigerVNC, noVNC and PRoot, each under its own license.
