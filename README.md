# ATVX

Android TV toolbox written in Kotlin + Jetpack Compose. Talks to a TV over ADB/TCP directly (no `adb` binary, no desktop server) and exposes the useful ADB surface as a Material 3 Expressive remote.

## Features

- **Devices** — add by IP:port, discover over mDNS (`_adb._tcp` / `_adb-tls-connect._tcp`), remember and reconnect.
- **Dashboard** — model, Android version, ABI, serial, uptime, CPU/RAM/storage/network live stats, reboot / power menu.
- **Apps** — list user and system packages, open, force-stop, enable/disable, clear data, edit runtime permissions, pull APK, uninstall, install APK.
- **Files** — browse the device filesystem, upload from the phone, download to the phone, create folders, delete.
- **Remote** — D-pad, back/home/menu, volume, power, media keys, text input, relative touch/swipe touchpad.
- **Shell** — run arbitrary `adb shell` commands with history and quick presets.
- **Tools** — trim app caches, reboot, reboot to recovery/bootloader, power off, capture a screenshot.

## Requirements

- A device reachable over the network with ADB enabled on TCP, e.g. `adb tcpip 5555` (Android TV: enable network debugging in developer options).
- Android 8.0+ (API 26) on the phone.
- On first connection the TV shows an RSA fingerprint prompt. ATVX generates and stores its own key pair.

> Wireless debugging pairing (Android 11+ `_adb-tls-pairing`) is not implemented; use classic ADB over TCP (`:5555`).

## Build

The repository has no committed Gradle wrapper. Locally:

```bash
gradle :app:assembleDebug      # or: gradle wrapper && ./gradlew :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

CI (`.github/workflows/build.yml`) builds the debug APK on every push to `main` with Gradle 9.6.1, JDK 17, `compileSdk 37.1`, and uploads it as the `atvx-debug-apk` artifact.

## Toolchain

| Component | Version |
|-----------|---------|
| AGP | 9.4.1 (built-in Kotlin) |
| Compose compiler plugin | 2.4.20 |
| Compose BOM | 2026.12.00 |
| Gradle | 9.6.1 |
| compileSdk | 37.1 |
| targetSdk | 36 |
| minSdk | 26 |
| ADB client | [dadb](https://github.com/mobile-dev-inc/dadb) 2.0.0 |

## Project layout

```
app/src/main/kotlin/app/atvx/
├── data/          # ADB manager, models, persistence
├── ui/            # screens + shared composables
├── util/          # formatting helpers
├── AppViewModel.kt
└── MainActivity.kt
```

## License

MIT — see [LICENSE](LICENSE).
