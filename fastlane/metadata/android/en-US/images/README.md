# Store images

F-Droid and Google Play both read this Fastlane layout. Place finished files next to this README. Do not commit empty placeholder PNGs.

## Required for a complete listing

| File | Size | Notes |
| --- | --- | --- |
| `icon.png` | 512×512 PNG | Generated from the adaptive launcher icon (`ic_launcher_background` + `ic_launcher_foreground`). Replace it if you redesign the launcher icon. |
| `featureGraphic.png` | 1024×500 PNG or JPEG | Play feature graphic. Landscape banner shown above the description. **Still needed.** |
| `phoneScreenshots/1.png` … | Phone screenshots, PNG or JPEG | Play requires at least 2 phone screenshots; 4–8 is better. Capture the real UI, not mockups. **Still needed.** |

Suggested phone screenshots:

1. Networks tab with a live scan
2. Channels tab with the occupancy chart and recommendations
3. Signal tab with the RSSI chart
4. Connection tab with link details
5. Connection tab during or after a quality test
6. History list or a saved measurement

Use a device or emulator running Android 12 or newer. Prefer 1080×1920 or larger. Keep the status bar tidy. Czech screenshots can go in `../../cs-CZ/images/phoneScreenshots/` if you want a localized listing; otherwise Play and F-Droid fall back to `en-US`.

Optional: `sevenInchScreenshots/` and `tenInchScreenshots/` for tablets.

The same `icon.png`, `featureGraphic.png`, and `phoneScreenshots/` files are used by F-Droid. F-Droid also expects a short description, full description, and a changelog named after `versionCode` (`changelogs/3.txt` for 1.1.1).
