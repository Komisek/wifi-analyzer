# Architecture

Wi-Fi Analyzer is a single-module Android app written in Kotlin with Jetpack Compose. It follows a simple MVVM split: Compose screens observe a `ViewModel`, the `ViewModel` talks to repositories, and domain objects stay free of Android UI types.

## Layers

```
ui/          Compose screens + WifiAnalyzerViewModel
data/        WifiRepository, Room history, DataStore, OUI asset, ping tester
domain/      Models, filters, export, channel mapping, scoring, ping stats
```

### UI (presentation)

`MainActivity` hosts a bottom navigation scaffold with four routes: Networks, Channels, Signal, and Connection. History opens from the top app bar so the bottom bar stays uncluttered. An info action opens the About dialog (version, MIT license, project URL).

`WifiAnalyzerViewModel` owns scan state, persisted filters, auto-scan, signal history, channel advice, measurement sessions, and the network-quality test. Screens collect `StateFlow` values and do not call `WifiManager` directly.

User-visible text lives in `res/values/strings.xml` (English, default) and `res/values-cs/strings.xml` (Czech). The app follows the system language and supports per-app language through `locales_config.xml`.

Runtime permissions (location, and nearby Wi-Fi devices on Android 13+) are requested from the activity. After they are granted, the ViewModel restarts the connection monitor so SSID/BSSID can be read.

### Domain

Domain code lives in `cz.wifianalyzer.domain` and is covered by JVM unit tests.

**Frequency and channel mapping** (`FrequencyChannelMapper`):

- 2.4 GHz: channel 1 starts at 2412 MHz, 5 MHz spacing; channel 14 is 2484 MHz.
- 5 GHz: lookup table of UNII-1 through UNII-4 center frequencies, including DFS channels.
- 6 GHz: channel 1 starts at 5935 MHz.
- Channel span depends on band and width (20–320 MHz). Overlap is the fraction of the first channel’s span covered by the second.

**Channel scoring** (`ChannelRecommendationEngine`):

- Scores each candidate channel from 0 to 100 using overlap × RSSI weight.
- Co-channel networks get a 1.5× penalty.
- 2.4 GHz channels 1/6/11 get a +5 bonus; 6 GHz PSC channels get +3.
- When the phone is connected on the same band, the connected AP, co-located virtual BSSIDs, and same-SSID radios on that channel are excluded from interference. See [channel-recommendations.md](channel-recommendations.md).
- Explanations, verdicts, and connection notes are structured values; the UI turns them into localized sentences.

**Filters and grouping** (`NetworkFilters`):

- Band, search, security type, and minimum RSSI combine.
- Optional SSID grouping builds expandable groups with AP count, strongest RSSI, bands, and channels. Hidden SSIDs stay per-BSSID so unrelated unnamed APs are not merged.

**Export** (`ScanExport`): CSV and JSON for the current scan and saved history. See [export-format.md](export-format.md).

**Ping statistics** (`PingStatistics`, `PingOutputParser`): min/avg/max latency, jitter (mean absolute difference of consecutive RTTs), packet loss, and a verdict that separates a bad hop to the gateway from a bad internet path.

**History comparison** (`HistoryComparison`): connected RSSI delta, channel change, and co-channel interferer counts for two saved sessions.

**Connected identity** (`ConnectedNetworkIdentity`):

- Detects Android’s redacted placeholders (`<unknown ssid>`, `02:00:00:00:00:00`).
- Matches a live connection to a scan result by BSSID, or by SSID + frequency when BSSID is hidden.

**Vendor lookup** (`OuiLookup`):

- Loads a gzip asset generated from the IEEE MA-L, MA-M, and MA-S registries.
- Longest-prefix match: 36-bit, then 28-bit, then 24-bit.
- Locally administered / randomized MACs are marked and not looked up.
- The table is loaded lazily off the main thread.

### Data

`WifiRepository` is the only type that talks to Android Wi-Fi APIs.

- `WifiManager.startScan()` and `SCAN_RESULTS_AVAILABLE_ACTION` feed scan results.
- `WifiManager.scanResults` is mapped into `WifiNetwork`.
- `ConnectivityManager.NetworkCallback` tracks the active Wi-Fi network, link properties (IP, gateway, DNS), and transport info.
- On Android 12+ the callback is created with `NetworkCallback.FLAG_INCLUDE_LOCATION_INFO`. Without that flag, Android redacts SSID and BSSID even when location permission is granted.
- Live RSSI for the connected network is sampled about once per second from `WifiInfo`. That path is independent of scan throttling.

`UserPreferences` stores filter, grouping, sort, history retention, and the custom ping host in DataStore.

`HistoryRepository` stores measurement sessions in Room: timestamp, optional label, connected SSID/BSSID/channel/RSSI/link speeds, the scan snapshot, optional RSSI samples, and optional quality-test results. Data stays on the device. A retention setting deletes sessions older than 7, 30, or 90 days.

`OuiRepository` reads `assets/oui/oui.bin` (gzip payload without a `.gz` suffix, because Android unpacks `.gz` assets).

`NetworkQualityTester` runs `/system/bin/ping` when that binary is available and parses the output. If ICMP fails, it falls back to a TCP connect on ports 443, 80, or 53. The UI shows which method was used. The `INTERNET` permission is required for these probes and is used only when the user starts a test.

Scan export uses the Storage Access Framework (`ACTION_CREATE_DOCUMENT`) or the share sheet through a `FileProvider` cache file.

## Permissions

| Permission | Why |
| --- | --- |
| `ACCESS_WIFI_STATE` | Read scan results and connection info |
| `CHANGE_WIFI_STATE` | Request a scan |
| `ACCESS_NETWORK_STATE` | Observe the active Wi-Fi network |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Android requires location permission for Wi-Fi scans and unredacted identifiers |
| `NEARBY_WIFI_DEVICES` (`neverForLocation`) | Nearby Wi-Fi access on Android 13+ |
| `INTERNET` | Ping / TCP quality test to the gateway, `1.1.1.1`, and a user-chosen host (default `example.com`), only when the user starts the test |

Location services must also be enabled; otherwise scans return empty results.
