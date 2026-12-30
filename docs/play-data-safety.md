# Google Play Data safety (draft)

This is a draft of the Play Console **App content → Data safety** answers for Wi-Fi Analyzer 1.1.1. Confirm each answer against the current APK before you submit. Play’s definition of *collected* is data transmitted off the device.

Privacy policy URL:

https://github.com/Komisek/wifi-analyzer/blob/main/PRIVACY.md

## Overview

| Question | Draft answer | Why |
| --- | --- | --- |
| Does the app collect or share any of the required user data types? | **Yes** | A user-started quality test sends packets off the device. Scan history is not uploaded by the app. |
| Is all user data encrypted in transit? | **No** | The quality test uses ICMP ping or a plain TCP connect. There is no HTTPS upload of app data. |
| Do you provide a way for users to request that their data is deleted? | **Yes, on device** | History can be deleted in the app. There is no developer-held account or server copy to delete. Android backup copies, if enabled, are controlled by the user’s Google account. |
| Independent security review | **No** | None has been done. |

If Play’s form treats “data leaves the device” strictly, declare the quality-test traffic. If a reviewer interprets on-device Wi-Fi scans as collected location, that would be incorrect for this code: the app never reads GPS and never uploads scan results.

## Data types

### Location

| Item | Draft |
| --- | --- |
| Approximate location | Not collected |
| Precise location | Not collected |

The app requests `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` because Android gates Wi-Fi scans behind those permissions. `LocationManager` is used only to check whether location is enabled. The app does not read coordinates, store them, or send them.

SSID/BSSID values stay on the device unless the user exports or shares them. They are not sent to the developer.

You still need to complete Play’s **location permissions** declaration and explain that location is required for Wi-Fi scanning.

### Personal info, financial info, health, messages, photos, audio, files, calendar, contacts

Not collected. The app has no accounts and does not read those sources.

CSV/JSON export writes a file the user chooses. That is user-initiated sharing, not collection by the developer.

### App activity

Not collected. No analytics SDK, no in-app browsing log uploaded anywhere.

### App info and performance

Not collected. No crash SDK.

### Device or other IDs

Not collected by the developer. A quality-test target can observe the device IP address as part of ordinary IP networking. The app does not read advertising ID, IMEI, or a custom device ID.

### Network traffic from the quality test

When the user starts a test, the app probes:

- the Wi-Fi gateway, if known
- `1.1.1.1`
- the custom host, defaulting to `example.com`

Declare this under a network or diagnostics purpose if the form asks about data transmitted off the device. Purpose: **App functionality**. Optional: the user can simply not start the test. Sharing: the packets go to the chosen hosts, not to the developer. Ephemeral processing: the app keeps results only if the user saves them locally.

## Data sharing

The developer does not share user data with third parties. Quality-test packets reach the gateway, `1.1.1.1` (Cloudflare), and the host the user chose. Export/share sends a file only to a destination the user picks.

## Security practices

- Data is stored locally in Room and DataStore.
- Release builds enable R8.
- No account authentication.
- Users can delete history in the app.

## Permissions to mention in the listing

- Location: required by Android for Wi-Fi scans; coordinates are not read
- Nearby Wi-Fi devices (Android 13+)
- Internet: only for the user-started ping/TCP test
- Wi-Fi state / change Wi-Fi state / network state

## Czech store listing note

The Czech privacy section is in [PRIVACY.md](../PRIVACY.md). Use the same Data safety answers for the Czech listing.
