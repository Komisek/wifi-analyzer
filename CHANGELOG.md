# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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

[1.0.0]: https://github.com/Komisek/wifi-analyzer/releases/tag/v1.0.0
