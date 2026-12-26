#!/bin/bash
#
# build-apk.sh - Lokální build skript pro Wi-Fi Analyzer APK
#
# Tento skript zkompiluje Android aplikaci a vytvoří instalovatelný APK soubor.
# Určeno pro WSL/Linux prostředí.
#
# Použití:
#   ./scripts/build-apk.sh
#
# Požadavky:
#   - JDK 17+ (JAVA_HOME musí být nastaveno)
#   - Android SDK (ANDROID_HOME nebo ANDROID_SDK_ROOT musí být nastaveno)
#   - Android Build Tools a Platform 35
#

set -e

# Barvy pro výstup
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Funkce pro výpis
info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

success() {
    echo -e "${GREEN}[OK]${NC} $1"
}

warning() {
    echo -e "${YELLOW}[VAROVÁNÍ]${NC} $1"
}

error() {
    echo -e "${RED}[CHYBA]${NC} $1"
    exit 1
}

# Přejít do root adresáře projektu
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$PROJECT_ROOT"

echo ""
echo "=============================================="
echo "   Wi-Fi Analyzer - Lokální build (WSL/Linux)"
echo "=============================================="
echo ""

# 1. Kontrola JDK
info "Kontrola Java Development Kit (JDK)..."

if [ -z "$JAVA_HOME" ]; then
    # Zkusit najít JDK automaticky
    if command -v java &> /dev/null; then
        JAVA_PATH=$(which java)
        JAVA_HOME=$(dirname $(dirname $(readlink -f "$JAVA_PATH")))
        export JAVA_HOME
        warning "JAVA_HOME nebylo nastaveno, použito: $JAVA_HOME"
    else
        error "JDK není nainstalováno. Nainstalujte JDK 17+:
        
  Ubuntu/Debian: sudo apt install openjdk-17-jdk
  Fedora:        sudo dnf install java-17-openjdk-devel
  
  Poté nastavte JAVA_HOME:
  export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64"
    fi
fi

# Ověřit verzi Java
JAVA_VERSION=$("$JAVA_HOME/bin/java" -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ -z "$JAVA_VERSION" ] || [ "$JAVA_VERSION" -lt 17 ]; then
    error "Je vyžadováno JDK 17+. Nalezená verze: $JAVA_VERSION"
fi

success "JDK $JAVA_VERSION nalezeno: $JAVA_HOME"

# 2. Kontrola Android SDK
info "Kontrola Android SDK..."

# Zkusit různé proměnné prostředí
if [ -z "$ANDROID_HOME" ]; then
    if [ -n "$ANDROID_SDK_ROOT" ]; then
        ANDROID_HOME="$ANDROID_SDK_ROOT"
    elif [ -d "$HOME/Android/Sdk" ]; then
        ANDROID_HOME="$HOME/Android/Sdk"
    elif [ -d "/usr/local/android-sdk" ]; then
        ANDROID_HOME="/usr/local/android-sdk"
    fi
fi

if [ -z "$ANDROID_HOME" ] || [ ! -d "$ANDROID_HOME" ]; then
    error "Android SDK nebylo nalezeno. Nainstalujte Android SDK a nastavte ANDROID_HOME:

  1. Stáhněte Command Line Tools z https://developer.android.com/studio#command-tools
  2. Rozbalte a nainstalujte:
     mkdir -p ~/Android/Sdk/cmdline-tools
     unzip commandlinetools-linux-*.zip -d ~/Android/Sdk/cmdline-tools/
     mv ~/Android/Sdk/cmdline-tools/cmdline-tools ~/Android/Sdk/cmdline-tools/latest
  
  3. Nainstalujte potřebné komponenty:
     ~/Android/Sdk/cmdline-tools/latest/bin/sdkmanager --install \\
       'platform-tools' \\
       'platforms;android-35' \\
       'build-tools;35.0.0'
  
  4. Přidejte do ~/.bashrc nebo ~/.zshrc:
     export ANDROID_HOME=\$HOME/Android/Sdk
     export PATH=\$PATH:\$ANDROID_HOME/platform-tools"
fi

export ANDROID_HOME
export ANDROID_SDK_ROOT="$ANDROID_HOME"

# Kontrola platform-tools a platforms
if [ ! -d "$ANDROID_HOME/platform-tools" ]; then
    warning "platform-tools nebyly nalezeny. Spusťte:
    $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --install 'platform-tools'"
fi

if [ ! -d "$ANDROID_HOME/platforms/android-35" ]; then
    warning "Platform 35 nebyla nalezena. Spusťte:
    $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --install 'platforms;android-35'"
fi

success "Android SDK nalezeno: $ANDROID_HOME"

# 3. Kontrola Gradle wrapperu
info "Kontrola Gradle wrapperu..."

if [ ! -f "./gradlew" ]; then
    error "Gradle wrapper (gradlew) nebyl nalezen. Ujistěte se, že jste v kořenovém adresáři projektu."
fi

if [ ! -x "./gradlew" ]; then
    chmod +x ./gradlew
    info "Nastaven spustitelný bit pro gradlew"
fi

if [ ! -f "./gradle/wrapper/gradle-wrapper.jar" ]; then
    error "gradle-wrapper.jar nebyl nalezen. Projekt je poškozený."
fi

success "Gradle wrapper je připraven"

# 4. Vytvoření local.properties
info "Kontrola local.properties..."

if [ ! -f "local.properties" ]; then
    echo "sdk.dir=$ANDROID_HOME" > local.properties
    success "Vytvořen local.properties s sdk.dir=$ANDROID_HOME"
else
    if ! grep -q "sdk.dir" local.properties; then
        echo "sdk.dir=$ANDROID_HOME" >> local.properties
        info "Přidáno sdk.dir do local.properties"
    fi
fi

# 5. Spuštění testů
echo ""
info "Spouštění unit testů..."

./gradlew testDebugUnitTest --no-daemon

if [ $? -ne 0 ]; then
    error "Unit testy selhaly. Opravte chyby a spusťte znovu."
fi

success "Všechny unit testy prošly"

# 6. Build APK
echo ""
info "Kompilace Debug APK..."

./gradlew assembleDebug --no-daemon

if [ $? -ne 0 ]; then
    error "Build selhal. Zkontrolujte chyby výše."
fi

success "Build úspěšně dokončen"

# 7. Kopírování APK do dist/
info "Kopírování APK do dist/..."

mkdir -p dist

APK_SOURCE="app/build/outputs/apk/debug/app-debug.apk"
APK_DEST="dist/wifi-analyzer-debug.apk"

if [ -f "$APK_SOURCE" ]; then
    cp "$APK_SOURCE" "$APK_DEST"
    success "APK zkopírováno do: $APK_DEST"
else
    error "APK soubor nebyl nalezen: $APK_SOURCE"
fi

# 8. Informace o výsledku
APK_SIZE=$(du -h "$APK_DEST" | cut -f1)

echo ""
echo "=============================================="
echo "   Build dokončen!"
echo "=============================================="
echo ""
echo "  APK soubor: $APK_DEST"
echo "  Velikost:   $APK_SIZE"
echo ""
echo "  Pro instalaci na Pixel 10 Pro:"
echo "  1. Zkopírujte APK na telefon (USB / cloud)"
echo "  2. Povolte instalaci z neznámých zdrojů"
echo "  3. Otevřete APK a nainstalujte"
echo ""
echo "  Nebo přes ADB:"
echo "  adb install -r $APK_DEST"
echo ""
