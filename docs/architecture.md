# Architecture

Wi-Fi Analyzer is a single-module Android app written in Kotlin with Jetpack Compose. It follows a simple MVVM split: Compose screens observe a `ViewModel`, the `ViewModel` talks to a repository, and domain objects stay free of Android UI types.

## Layers

```
ui/          Compose screens + WifiAnalyzerViewModel
data/        WifiRepository (WifiManager, ConnectivityManager)
domain/      Models, frequency/channel mapping, channel scoring
```

### UI (presentation)

`MainActivity` hosts a bottom navigation scaffold with four routes: Networks, Channels, Signal, and Connection. An info action in the top bar opens the About dialog (version, MIT license, project URL).

`WifiAnalyzerViewModel` owns scan state, filters, auto-scan, signal history, and channel advice. Screens collect `StateFlow` values and do not call `WifiManager` directly.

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

**Connected identity** (`ConnectedNetworkIdentity`):

- Detects Android’s redacted placeholders (`<unknown ssid>`, `02:00:00:00:00:00`).
- Matches a live connection to a scan result by BSSID, or by SSID + frequency when BSSID is hidden.

**Vendor lookup** (`OuiLookup`) maps the first three MAC octets of a BSSID to a short vendor name for common AP makers.

### Data

`WifiRepository` is the only type that talks to Android Wi-Fi APIs.

- `WifiManager.startScan()` and `SCAN_RESULTS_AVAILABLE_ACTION` feed scan results.
- `WifiManager.scanResults` is mapped into `WifiNetwork`.
- `ConnectivityManager.NetworkCallback` tracks the active Wi-Fi network, link properties (IP, gateway, DNS), and transport info.
- On Android 12+ the callback is created with `NetworkCallback.FLAG_INCLUDE_LOCATION_INFO`. Without that flag, Android redacts SSID and BSSID even when location permission is granted.
- Live RSSI for the connected network is sampled about once per second from `WifiInfo`. That path is independent of scan throttling.

The app never opens a network socket. The manifest does not request `android.permission.INTERNET`.

## Permissions

| Permission | Why |
| --- | --- |
| `ACCESS_WIFI_STATE` | Read scan results and connection info |
| `CHANGE_WIFI_STATE` | Request a scan |
| `ACCESS_NETWORK_STATE` | Observe the active Wi-Fi network |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Android requires location permission for Wi-Fi scans and unredacted identifiers |
| `NEARBY_WIFI_DEVICES` (`neverForLocation`) | Nearby Wi-Fi access on Android 13+ |

Location services must also be enabled; otherwise scans return empty results.
