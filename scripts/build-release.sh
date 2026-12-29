#!/bin/bash
#
# build-release.sh - Signed release APK for Wi-Fi Analyzer
#
# Runs unit tests, builds assembleRelease, and copies the APK to
# dist/wifi-analyzer-<versionName>.apk.
#
# Signing is required. Provide either:
#   - keystore.properties in the repository root (see keystore.properties.example)
#   - or environment variables:
#       WIFI_ANALYZER_KEYSTORE
#       WIFI_ANALYZER_STORE_PASSWORD
#       WIFI_ANALYZER_KEY_ALIAS
#       WIFI_ANALYZER_KEY_PASSWORD
#
# Usage:
#   ./scripts/build-release.sh
#

set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

info() { echo -e "${BLUE}[INFO]${NC} $1"; }
success() { echo -e "${GREEN}[OK]${NC} $1"; }
warning() { echo -e "${YELLOW}[WARNING]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$PROJECT_ROOT"

echo ""
echo "=============================================="
echo "   Wi-Fi Analyzer - Signed release build"
echo "=============================================="
echo ""

if [ -z "${JAVA_HOME:-}" ]; then
    if command -v java >/dev/null 2>&1; then
        JAVA_PATH="$(command -v java)"
        JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$JAVA_PATH")")")"
        export JAVA_HOME
        warning "JAVA_HOME was not set, using: $JAVA_HOME"
    else
        error "JDK 17+ is required. Install a JDK and set JAVA_HOME."
    fi
fi

if [ -z "${ANDROID_HOME:-}" ]; then
    if [ -n "${ANDROID_SDK_ROOT:-}" ]; then
        ANDROID_HOME="$ANDROID_SDK_ROOT"
    elif [ -d "$HOME/Android/Sdk" ]; then
        ANDROID_HOME="$HOME/Android/Sdk"
    elif [ -d "/usr/local/android-sdk" ]; then
        ANDROID_HOME="/usr/local/android-sdk"
    fi
fi

if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "$ANDROID_HOME" ]; then
    error "Android SDK not found. Set ANDROID_HOME. See docs/building.md."
fi

export ANDROID_HOME
export ANDROID_SDK_ROOT="$ANDROID_HOME"

if [ ! -x "./gradlew" ]; then
    chmod +x ./gradlew
fi

if [ ! -f "local.properties" ]; then
    echo "sdk.dir=$ANDROID_HOME" > local.properties
    success "Created local.properties with sdk.dir=$ANDROID_HOME"
elif ! grep -q "sdk.dir" local.properties; then
    echo "sdk.dir=$ANDROID_HOME" >> local.properties
fi

read_property() {
    local key="$1"
    local file="$2"
    if [ -f "$file" ]; then
        grep -E "^${key}=" "$file" | tail -n 1 | cut -d'=' -f2- | tr -d '\r' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//'
    fi
}

STORE_FILE="${WIFI_ANALYZER_KEYSTORE:-}"
STORE_PASSWORD="${WIFI_ANALYZER_STORE_PASSWORD:-}"
KEY_ALIAS="${WIFI_ANALYZER_KEY_ALIAS:-}"
KEY_PASSWORD="${WIFI_ANALYZER_KEY_PASSWORD:-}"

if [ -f "keystore.properties" ]; then
    STORE_FILE="${STORE_FILE:-$(read_property storeFile keystore.properties)}"
    STORE_PASSWORD="${STORE_PASSWORD:-$(read_property storePassword keystore.properties)}"
    KEY_ALIAS="${KEY_ALIAS:-$(read_property keyAlias keystore.properties)}"
    KEY_PASSWORD="${KEY_PASSWORD:-$(read_property keyPassword keystore.properties)}"
fi

if [ -z "$STORE_FILE" ] || [ -z "$STORE_PASSWORD" ] || [ -z "$KEY_ALIAS" ] || [ -z "$KEY_PASSWORD" ]; then
    error "Release signing is not configured.

Copy keystore.properties.example to keystore.properties and fill in:
  storeFile, storePassword, keyAlias, keyPassword

Or export:
  WIFI_ANALYZER_KEYSTORE
  WIFI_ANALYZER_STORE_PASSWORD
  WIFI_ANALYZER_KEY_ALIAS
  WIFI_ANALYZER_KEY_PASSWORD

See docs/building.md and docs/releasing.md."
fi

if [[ "$STORE_FILE" != /* ]]; then
    STORE_FILE="$PROJECT_ROOT/$STORE_FILE"
fi

if [ ! -f "$STORE_FILE" ]; then
    error "Keystore file not found: $STORE_FILE"
fi

success "Release signing configuration found"

VERSION_NAME="$(grep -E 'versionName\s*=' app/build.gradle.kts | head -n 1 | sed -E 's/.*\"([^\"]+)\".*/\1/')"
if [ -z "$VERSION_NAME" ]; then
    error "Could not read versionName from app/build.gradle.kts"
fi

info "Version: $VERSION_NAME"

echo ""
info "Running unit tests..."
./gradlew testDebugUnitTest --no-daemon
success "Unit tests passed"

echo ""
info "Building signed release APK (R8 minify + shrink)..."
./gradlew assembleRelease --no-daemon
success "Release build finished"

APK_SOURCE=""
for candidate in \
    "app/build/outputs/apk/release/app-release.apk" \
    "app/build/outputs/apk/release/app-release-unsigned.apk"
do
    if [ -f "$candidate" ]; then
        APK_SOURCE="$candidate"
        break
    fi
done

if [ -z "$APK_SOURCE" ]; then
    error "Release APK was not found under app/build/outputs/apk/release/"
fi

if [[ "$APK_SOURCE" == *unsigned* ]]; then
    error "Release APK is unsigned. Check keystore.properties / environment variables."
fi

mkdir -p dist
APK_DEST="dist/wifi-analyzer-${VERSION_NAME}.apk"
cp "$APK_SOURCE" "$APK_DEST"

APK_SIZE="$(du -h "$APK_DEST" | cut -f1)"

echo ""
echo "=============================================="
echo "   Release build complete"
echo "=============================================="
echo ""
echo "  APK:     $APK_DEST"
echo "  Size:    $APK_SIZE"
echo "  Version: $VERSION_NAME"
echo ""
echo "  Install with:"
echo "  adb install -r $APK_DEST"
echo ""
