# Releasing

Releases are built locally and uploaded to GitHub Releases. This repository does not use GitHub Actions.

## Versioning

Use [Semantic Versioning](https://semver.org/) and Git tags of the form `vX.Y.Z`.

| Field | Where | Example |
| --- | --- | --- |
| `versionName` | `app/build.gradle.kts` | `"1.1.1"` |
| `versionCode` | `app/build.gradle.kts` | `3` (integer, must increase on every Play/sideload update) |
| Git tag | annotated tag | `v1.1.1` |
| APK file | GitHub Release asset | `wifi-analyzer-1.1.1.apk` |
| AAB file | Google Play upload | `wifi-analyzer-1.1.1.aab` |
| Fastlane changelog | `fastlane/metadata/android/*/changelogs/<versionCode>.txt` | `3.txt` |

For each release:

1. Set `versionName` to the new semver.
2. Increment `versionCode` by at least 1.
3. Add a section to [CHANGELOG.md](../CHANGELOG.md).
4. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and the Czech file under `cs-CZ`.
5. Commit those files on `main` (or merge the release PR).

## Build the signed APK

Configure signing as described in [building.md](building.md), then:

```bash
./scripts/build-release.sh
```

Confirm the output:

```bash
ls -lh dist/wifi-analyzer-1.1.1.apk
```

For Google Play, also build the signed bundle:

```bash
./scripts/build-bundle.sh
ls -lh dist/wifi-analyzer-1.1.1.aab
```

Play upload steps: [google-play.md](google-play.md). F-Droid inclusion: [fdroid/SUBMITTING.md](fdroid/SUBMITTING.md).

Keep the keystore and `keystore.properties` off GitHub. Losing the keystore means you cannot ship updates that Android will treat as the same app.

## Create the GitHub Release

Install the [GitHub CLI](https://cli.github.com/) and authenticate (`gh auth login`). From the repository root, with the version commit already on `main`:

```bash
git tag -a v1.1.1 -m "Wi-Fi Analyzer 1.1.1"
git push origin v1.1.1

gh release create v1.1.1 \
  dist/wifi-analyzer-1.1.1.apk \
  --title "Wi-Fi Analyzer 1.1.1" \
  --notes-file CHANGELOG.md
```

`--notes-file CHANGELOG.md` publishes the whole changelog. For later versions, pass a file that contains only the new section, or use `--notes` with a short summary.

Users install the APK from:

https://github.com/Komisek/wifi-analyzer/releases

## Checklist

- [ ] `versionName` / `versionCode` updated
- [ ] `CHANGELOG.md` updated
- [ ] `./gradlew testDebugUnitTest` passes
- [ ] `./scripts/build-release.sh` produced a signed APK
- [ ] `./scripts/build-bundle.sh` produced a signed AAB (Play)
- [ ] Fastlane changelog for the new `versionCode`
- [ ] Tag `vX.Y.Z` pushed
- [ ] GitHub Release created and APK uploaded
