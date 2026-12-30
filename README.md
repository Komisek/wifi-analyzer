# Wi-Fi Analyzer

[Česky](README.cs.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-green.svg)](https://developer.android.com/about/versions/12)
[![Release](https://img.shields.io/github/v/release/Komisek/wifi-analyzer)](https://github.com/Komisek/wifi-analyzer/releases)

Native Android app for inspecting nearby Wi-Fi networks, channel occupancy, and the connection you are using. It is free and open source under the [MIT License](LICENSE).

The UI follows the system language. **English** is the default; **Czech** is included. You can also pick a language for this app in Android settings.

<!-- TODO: add screenshots under docs/screenshots/ and embed them here. -->

## Features

The app has four tabs, plus History from the top bar:

### Networks (`Sítě`)
- Live Wi-Fi scan via `WifiManager`
- Manual scan, pull-to-refresh, and optional auto-scan
- Band filters for 2.4 GHz, 5 GHz, and 6 GHz
- Search by SSID or BSSID
- Sort by signal strength, channel, or name
- Filters for security type and minimum signal strength
- Optional grouping of access points that share an SSID
- Save a measurement snapshot and export the current scan as CSV or JSON
- Per-network details: SSID, BSSID, RSSI (dBm), band, channel, frequency, channel width, Wi-Fi standard, security, vendor (IEEE OUI, including MA-M and MA-S)

### Channels (`Kanály`)
- Channel occupancy chart drawn with Jetpack Compose Canvas
- Overlapping curves based on channel width and signal strength
- Color legend of networks sorted by signal strength, including the connected network
- Recommended channels scored 0–100, evaluated against the connected network and its current channel
- Non-overlapping 2.4 GHz channels 1 / 6 / 11
- DFS channels on 5 GHz and PSC channels on 6 GHz

See [docs/channel-recommendations.md](docs/channel-recommendations.md) for how scoring works.

### Signal (`Signál`)
- Real-time signal strength over time
- Track the connected network and selected networks from the scan
- Current / min / average / max dBm
- Roaming detection when the connected BSSID changes

### Connection (`Připojení`)
- Details of the current Wi-Fi connection
- SSID, BSSID, RSSI, frequency, channel, channel width
- Live signal chart with statistics and roaming markers
- TX/RX link speed and maximum supported rates
- IPv4/IPv6 addresses, gateway, DNS servers
- Wi-Fi standard and security type
- Save a snapshot or record connected RSSI into History
- Network quality test: latency, jitter, and packet loss to the gateway, 1.1.1.1, and a custom host

### History
- Saved snapshots, RSSI recordings, and quality-test results
- Session detail, comparison of two sessions, delete, and export
- Retention of 7, 30, or 90 days

## Supported radios

- **Bands:** 2.4 GHz, 5 GHz, 6 GHz
- **Standards:** Wi-Fi 4, Wi-Fi 5, Wi-Fi 6, Wi-Fi 6E, Wi-Fi 7
- **Channel widths:** 20, 40, 80, 160, 320 MHz
- **Security:** WPA3, WPA2, WPA2/WPA3, OWE, WPA2-Enterprise, WPA3-Enterprise, Open

## Requirements

- Android 12 or newer (`minSdk` 31)
- Location permission (required by Android for Wi-Fi scans)
- Nearby devices permission on Android 13+
- Location services turned on (Android requires this for scan results)

## Install

- **F-Droid:** coming soon
- **Google Play:** coming soon
- **GitHub Releases:** [github.com/Komisek/wifi-analyzer/releases](https://github.com/Komisek/wifi-analyzer/releases)

### Install from GitHub Releases

1. Open [GitHub Releases](https://github.com/Komisek/wifi-analyzer/releases) and download the latest `wifi-analyzer-X.Y.Z.apk`.
2. On the phone, allow installs from the browser or file manager:
   **Settings → Apps → Special app access → Install unknown apps**.
3. Open the APK and install it.
4. Grant location (and nearby devices on Android 13+) when the app asks.

You can also install over USB with debugging enabled:

```bash
adb install -r wifi-analyzer-1.1.1.apk
```

### Faster scans

Android throttles Wi-Fi scans to **4 scans every 2 minutes**. To scan more often:

1. Enable **Developer options**: Settings → About phone → tap **Build number** seven times.
2. Open Settings → System → Developer options.
3. Turn **Wi-Fi scan throttling** off.

## Privacy

Scan results, connection details, measurement history, and quality-test results stay on the device. The app has no analytics. A quality test sends probes only to the hosts listed below.

The `INTERNET` permission is used only when you start a ping or TCP quality test. The test contacts the default gateway, `1.1.1.1`, and the host you enter (default `example.com`).

Location permission is used only because Android gates Wi-Fi scan results and unredacted SSID/BSSID behind it. The app does not read GPS coordinates.

Full policy: [PRIVACY.md](PRIVACY.md).

Vendor names come from the public IEEE Registration Authority MA-L, MA-M, and MA-S listings. That data is **not** covered by the MIT license. See [NOTICE](NOTICE) and [app/src/main/assets/oui/README.md](app/src/main/assets/oui/README.md).

## Build from source

You need:

- JDK 17
- Android SDK with platform 36 and build-tools 36.0.0

Debug APK (runs unit tests, then builds):

```bash
./scripts/build-apk.sh
```

The debug APK is copied to `dist/wifi-analyzer-debug.apk`.

Signed release APK:

```bash
cp keystore.properties.example keystore.properties
# edit keystore.properties with your keystore path and passwords
./scripts/build-release.sh
```

The signed APK is copied to `dist/wifi-analyzer-<versionName>.apk`.

Signed Play bundle:

```bash
./scripts/build-bundle.sh
```

The signed AAB is copied to `dist/wifi-analyzer-<versionName>.aab`. Store publishing: [docs/google-play.md](docs/google-play.md) and [docs/fdroid/SUBMITTING.md](docs/fdroid/SUBMITTING.md).

Manual commands:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

More detail: [docs/building.md](docs/building.md). Release process: [docs/releasing.md](docs/releasing.md).

On ARM64 Linux or Windows on ARM (including some WSL setups), Google’s Linux build-tools are x86-64 binaries and need emulation. See [docs/building.md](docs/building.md).

## Project structure

```
app/src/main/java/cz/wifianalyzer/
├── domain/                 # Channel mapping, scoring, filters, export, models
├── data/                   # Wi-Fi APIs, Room history, DataStore, OUI, ping
└── ui/                     # Jetpack Compose screens (MVVM)
docs/                       # Architecture, export format, scoring, build, release
scripts/                    # Local builds and the IEEE OUI generator
```

Architecture notes: [docs/architecture.md](docs/architecture.md).

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md). Please run `./gradlew testDebugUnitTest` before opening a PR.

## License

This project is licensed under the [MIT License](LICENSE). Copyright (c) 2026 Pavel Rypien.

The bundled IEEE OUI vendor table is separate from the MIT-licensed source. See [NOTICE](NOTICE).
