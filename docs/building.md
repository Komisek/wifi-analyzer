# Building

Local builds do not use GitHub Actions. You need a JDK and the Android SDK on the machine that compiles the APK.

## Requirements

- **JDK 17** (Gradle and the Android Gradle Plugin in this repo target JVM 17)
- **Android SDK**
  - `platforms;android-36`
  - `build-tools;36.0.0`
  - `platform-tools` (for `adb`, optional for compile)

Example on Ubuntu/Debian:

```bash
sudo apt install openjdk-17-jdk unzip
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

mkdir -p "$HOME/Android/Sdk/cmdline-tools"
# Download command-line tools from https://developer.android.com/studio#command-tools
unzip commandlinetools-linux-*.zip -d "$HOME/Android/Sdk/cmdline-tools/"
mv "$HOME/Android/Sdk/cmdline-tools/cmdline-tools" "$HOME/Android/Sdk/cmdline-tools/latest"

export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install \
  "platform-tools" \
  "platforms;android-36" \
  "build-tools;36.0.0"

export PATH="$PATH:$ANDROID_HOME/platform-tools"
```

`scripts/build-apk.sh` writes `local.properties` with `sdk.dir` if the file is missing. `local.properties` is gitignored.

## Debug build

```bash
./scripts/build-apk.sh
```

The script checks JDK and the SDK, runs `./gradlew testDebugUnitTest`, builds `assembleDebug`, and copies the APK to `dist/wifi-analyzer-debug.apk`.

Manual equivalent:

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK path: `app/build/outputs/apk/debug/app-debug.apk`.

## Signed release build

Release signing reads, in order:

1. `keystore.properties` in the repository root
2. Environment variables `WIFI_ANALYZER_KEYSTORE`, `WIFI_ANALYZER_STORE_PASSWORD`, `WIFI_ANALYZER_KEY_ALIAS`, `WIFI_ANALYZER_KEY_PASSWORD`

Copy the example file and edit it:

```bash
cp keystore.properties.example keystore.properties
```

Create a keystore if you do not already have one (keep this file private, never commit it). Modern `keytool` writes a PKCS12 store, which requires the key password to match the store password:

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias wifi-analyzer \
  -keyalg RSA -keysize 2048 -validity 10000
```

Then:

```bash
./scripts/build-release.sh
```

The script **fails** if signing is not configured. It runs unit tests, builds `assembleRelease`, and copies the APK to `dist/wifi-analyzer-<versionName>.apk`.

## Signed Play bundle

Google Play wants an Android App Bundle. Use the same signing configuration as the release APK:

```bash
./scripts/build-bundle.sh
```

The script **fails** if signing is not configured. It runs unit tests, builds `bundleRelease`, and copies the AAB to `dist/wifi-analyzer-<versionName>.aab`. See [google-play.md](google-play.md).

If you run `./gradlew assembleRelease` without a keystore, Gradle prints a warning and produces an **unsigned** APK so contributors can still compile. That unsigned APK is not suitable for distribution.

Release builds enable R8 minification and resource shrinking.

See [releasing.md](releasing.md) for versioning and GitHub Releases.

## ARM64 Linux and WSL

Google ships Linux `build-tools` (including `aapt2`) as **x86-64** binaries. On ARM64 hosts they will not run natively:

- ARM64 Linux (Raspberry Pi OS 64-bit, Asahi, ARM cloud VMs, …)
- Windows on ARM with WSL
- Some Chromebook Linux containers

Typical symptom: `aapt2` fails with `cannot execute binary file: Exec format error`, or sdkmanager installs packages that then crash.

Workarounds:

1. **Build on an x86-64 machine** or an x86-64 CI runner you control. This is the simplest option.
2. **Enable x86-64 emulation** on the ARM64 host, then retry the Gradle build:
   - Debian/Ubuntu: install `qemu-user-static` and `binfmt-support`, and ensure the `qemu-x86_64` handler is registered.
   - After that, x86-64 `aapt2` can run under emulation. Builds are slower.
3. On **WSL**, use an x86-64 Windows host when you can. WSL on ARM inherits the same x86-64 `aapt2` limitation.

Android Studio’s bundled tools do not remove this constraint for command-line `build-tools` on ARM64 Linux.

## Unit tests

```bash
./gradlew testDebugUnitTest
```

Tests cover frequency/channel mapping, channel scoring and connected-network exclusion, OUI lookup (including MA-M / MA-S and locally administered MACs), filters and SSID grouping, CSV/JSON export escaping, ping parsing and jitter/loss, history comparison, connected-network identity, and Wi-Fi models.

Refresh the offline vendor table with `python3 scripts/update-oui.py`. The generated `assets/oui/oui.bin` is committed so builds work offline.
