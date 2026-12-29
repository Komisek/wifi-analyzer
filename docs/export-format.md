# Export format

Wi-Fi Analyzer can export the current scan and saved measurement history as CSV or JSON. Files are written through the Storage Access Framework or the Android share sheet. The app does not request extra storage permissions.

Timestamps are UTC ISO-8601 (`2026-12-29T16:51:09Z`). CSV follows RFC 4180: fields that contain a comma, quote, or newline are wrapped in double quotes, and quotes inside a field are doubled.

## Scan CSV

Header:

```
timestamp,ssid,bssid,vendor,rssi,frequency_mhz,channel,width_mhz,band,standard,security,connected
```

| Column | Meaning |
| --- | --- |
| `timestamp` | Scan time |
| `ssid` | Network name, empty for a hidden SSID |
| `bssid` | Access-point MAC |
| `vendor` | IEEE OUI organization name, or empty |
| `rssi` | Signal strength in dBm |
| `frequency_mhz` | Center frequency |
| `channel` | Channel number |
| `width_mhz` | Channel width, `0` if unknown |
| `band` | `2.4 GHz`, `5 GHz`, or `6 GHz` |
| `standard` | `Wi-Fi 4` … `Wi-Fi 7`, or `unknown` |
| `security` | `Open`, `WEP`, `WPA`, `WPA2`, `WPA3`, `WPA2/WPA3`, `OWE`, `WPA2-Enterprise`, `WPA3-Enterprise`, or `unknown` |
| `connected` | `true` when the BSSID matches the current connection |

Example:

```
timestamp,ssid,bssid,vendor,rssi,frequency_mhz,channel,width_mhz,band,standard,security,connected
2026-12-29T16:00:00Z,"Cafe, Lobby",24:5A:4C:11:22:33,Ubiquiti Inc,-61,5180,36,80,5 GHz,Wi-Fi 6,WPA3,true
```

## Scan JSON

```json
{
  "exportedAt": "2026-12-29T16:05:00Z",
  "scanTimestamp": "2026-12-29T16:00:00Z",
  "connectedBssid": "24:5A:4C:11:22:33",
  "networks": [
    {
      "timestamp": "2026-12-29T16:00:00Z",
      "ssid": "Cafe, Lobby",
      "bssid": "24:5A:4C:11:22:33",
      "vendor": "Ubiquiti Inc",
      "rssi": -61,
      "frequencyMhz": 5180,
      "channel": 36,
      "widthMhz": 80,
      "band": "5 GHz",
      "standard": "Wi-Fi 6",
      "security": "WPA3",
      "connected": true
    }
  ]
}
```

## History CSV

Each access point from every saved session is one row. Session columns are prepended to the scan columns:

```
session_id,session_timestamp,session_label,session_type,timestamp,ssid,bssid,vendor,rssi,frequency_mhz,channel,width_mhz,band,standard,security,connected
```

`session_type` is `snapshot`, `recording`, or `quality`.

## History JSON

```json
{
  "exportedAt": "2026-12-29T16:05:00Z",
  "sessions": [
    {
      "id": 1,
      "timestamp": "2026-12-29T16:00:00Z",
      "label": "living room",
      "type": "snapshot",
      "connectedSsid": "Home",
      "connectedBssid": "24:5A:4C:11:22:33",
      "connectedChannel": 36,
      "connectedRssi": -55,
      "txLinkSpeedMbps": 433,
      "rxLinkSpeedMbps": 390,
      "networks": [ ]
    }
  ]
}
```

`networks` uses the same object shape as the scan JSON export.
