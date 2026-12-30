# Google Play release

Builds run locally. This repository does not use GitHub Actions.

## Target API requirement

As of 30 December 2026, Google Play requires **new apps and updates to target Android 16 (API level 36) or higher**. That rule has been in force since 31 August 2026. The optional extension window ended on 1 November 2026.

Sources:

- [Target API level requirements for Google Play apps](https://support.google.com/googleplay/android-developer/answer/11926878) (Play Console Help)
- [Meet Google Play’s target API level requirement](https://developer.android.com/google/play/requirements/target-sdk) (Android Developers, updated 24 December 2026)

This app now sets `compileSdk = 36` and `targetSdk = 36`. `minSdk` stays 31.

## Play App Signing

Use Play App Signing. Keep the existing release keystore as the **upload key**:

1. Create the app in [Play Console](https://play.google.com/console) with application id `cz.wifianalyzer`.
2. When Play asks about app signing, choose Play App Signing and let Google manage the app signing key.
3. Upload the first AAB signed with the same keystore that `scripts/build-release.sh` uses (`keystore.properties` or the `WIFI_ANALYZER_*` environment variables).
4. After the first upload, Play treats that certificate as the upload key. Later AABs must be signed with the same upload key.
5. Keep the keystore and passwords off GitHub. Losing the upload key is recoverable through Play support; losing a self-managed app signing key is not.

Do not create a second application id for Play. F-Droid and GitHub Releases can keep using the same id if the signing certificates differ; users cannot update across certificates without uninstalling.

## Build the signed AAB

Install Android SDK Platform 36 and Build-Tools 36.0.0. Configure signing as in [building.md](building.md), then:

```bash
./scripts/build-bundle.sh
```

The script runs unit tests, builds `bundleRelease`, and writes `dist/wifi-analyzer-<versionName>.aab`.

GitHub Releases can still ship the APK from `./scripts/build-release.sh`. Play wants the AAB.

## Closed testing for new personal accounts

Personal Play Console accounts created after 13 November 2023 must run a closed test before production:

- at least **12 testers**
- opted in **continuously for 14 days**
- then apply for production access on the Play Console dashboard

Source: [App testing requirements for new personal developer accounts](https://support.google.com/googleplay/android-developer/answer/14151465).

Internal testing is optional and useful before the closed track. Open testing is available only after production access.

## Store listing

Use the Fastlane files under `fastlane/metadata/android/`:

| Play field | File |
| --- | --- |
| App name | `en-US/title.txt` and `cs-CZ/title.txt` |
| Short description | `*/short_description.txt` (max 80 characters) |
| Full description | `*/full_description.txt` |
| What’s new | `*/changelogs/3.txt` for versionCode 3 |

The owner still needs to add:

- 512×512 `icon.png` (generated in this repo)
- 1024×500 `featureGraphic.png`
- at least two phone screenshots

Default language: English (`en-US`). Add Czech (`cs-CZ`) as a translation.

Category suggestion: Tools. Tags: Wi-Fi, network.

## Content rating

Complete the IARC questionnaire in Play Console. This is a utility with no user-generated public content, no violence, and no ads. Answer the location question honestly: the app requests location permission because Android requires it for Wi-Fi scans, and it does not collect GPS coordinates.

## Data safety

Draft answers: [play-data-safety.md](play-data-safety.md). Fill the form from those notes and from the current APK, not from memory.

## Privacy policy URL

Play requires a privacy policy URL. Use:

https://github.com/Komisek/wifi-analyzer/blob/main/PRIVACY.md

That URL works after `PRIVACY.md` is on `main`. Until then, use the same path on the branch that contains the file.

## Release flow

1. Bump `versionName` / `versionCode`, update `CHANGELOG.md` and `fastlane/.../changelogs/<versionCode>.txt`.
2. `./scripts/build-bundle.sh`
3. Upload the AAB to internal testing, then closed testing.
4. Complete store listing, content rating, data safety, ads declaration (no ads), target audience, and the privacy policy URL.
5. After the 12 testers / 14 days requirement, apply for production access if the account is a new personal account.
6. Roll out to production.

Also publish the matching GitHub Release APK if you want sideload users to get the same version.
