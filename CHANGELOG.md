# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.1] - 2026-12-30

### Changed

- `compileSdk` and `targetSdk` are 36 so new Google Play submissions meet the Android 16 target API requirement in force since 31 August 2026.
- Android Gradle Plugin 8.9.1 and Gradle 8.11.1, the minimum toolchain for compiling against API 36.
- Release builds omit Git VCS metadata and Play dependency metadata so F-Droid and local artifacts stay comparable.

### Added

- Fastlane store listings for English and Czech, `PRIVACY.md`, Play Data safety notes, F-Droid submission notes, and `scripts/build-bundle.sh` for a signed Play AAB.

## [1.1.0] - 2026-12-29

### Added

- Networks filters for security type and minimum signal strength, combinable with band, search, and sort. Optional SSID grouping with expandable access-point lists. Filter and grouping choices persist in DataStore.
- CSV and JSON export of the current scan and measurement history through the Storage Access Framework or the share sheet. Formats are documented in [docs/export-format.md](docs/export-format.md).
- English UI as the default language, with Czech in `values-cs`. The app follows the system language and supports per-app language in Android settings.
- Offline IEEE OUI vendor lookup for MA-L, MA-M, and MA-S prefixes, including longest-match and randomized/locally administered MAC detection. Generator: `scripts/update-oui.py`.
- Local measurement history (Room): manual snapshots, optional connected-RSSI recording, session detail, two-session comparison, delete, export, and retention.
- Network quality test on the Connection tab: latency, jitter, and packet loss to the gateway, `1.1.1.1`, and a custom host, using ICMP ping with a TCP fallback.
- History entry in the top app bar.

### Changed

- `INTERNET` is requested only so a user-started ping or TCP test can reach the chosen targets. There is no analytics and no data upload.
- Channel recommendation copy is produced from structured domain values and localized in the UI.

## [1.0.0] - 2026-12-29

### Added

- Native Android Wi-Fi analyzer with four tabs: Networks, Channels, Signal, and Connection (Czech UI).
- Live network scan with band filters, search, and sorting by signal, channel, or SSID.
- Channel occupancy chart with a color legend, DFS/PSC labels, and connected-network highlighting.
- Channel recommendations scored 0–100, excluding the connected AP so it is not treated as interference against itself.
- Signal-over-time charts with min/average/max statistics and roaming detection.
- Connection details: SSID/BSSID, RSSI, channel, Wi-Fi standard, security, link speeds, IP, gateway, and DNS, plus a live signal chart.
- Support for 2.4 / 5 / 6 GHz, Wi-Fi 4–7, and 20–320 MHz channel widths.
- Offline operation: the app does not request the `INTERNET` permission.
- About dialog with version, MIT license, and a link to the project repository.
- MIT license, public documentation, and local debug/release build scripts.

[1.1.1]: https://github.com/Komisek/wifi-analyzer/releases/tag/v1.1.1
[1.1.0]: https://github.com/Komisek/wifi-analyzer/releases/tag/v1.1.0
[1.0.0]: https://github.com/Komisek/wifi-analyzer/releases/tag/v1.0.0
