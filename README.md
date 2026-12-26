# Wi-Fi Analyzer pro Android

Nativní Android aplikace pro analýzu Wi-Fi sítí, optimalizovaná pro **Google Pixel 10 Pro**.

## Funkce

Aplikace obsahuje 4 hlavní obrazovky:

### 1. Sítě (Network Scanner)
- Živé skenování Wi-Fi sítí pomocí `WifiManager`
- Ruční spuštění skenu, pull-to-refresh, automatické skenování
- Filtry podle pásma (2,4 GHz / 5 GHz / 6 GHz)
- Vyhledávání podle SSID nebo BSSID
- Řazení podle síly signálu, kanálu nebo názvu
- Zobrazení: SSID, BSSID, RSSI (dBm), pásmo, kanál, frekvence, šířka kanálu, Wi-Fi standard, zabezpečení, výrobce

### 2. Kanály (Channel Analyzer)
- Grafické zobrazení obsazenosti kanálů (Jetpack Compose Canvas)
- Překrývající se křivky podle šířky kanálu a síly signálu
- Barevná legenda sítí seřazená podle síly signálu, včetně označení připojené sítě
- Doporučené kanály s hodnocením 0-100, vyhodnocené vůči připojené síti a jejímu aktuálnímu kanálu
- Podpora nepřekrývajících se kanálů 1/6/11 (2,4 GHz)
- Označení DFS kanálů (5 GHz) a PSC kanálů (6 GHz)

### 3. Signál (Signal Strength Over Time)
- Real-time graf síly signálu v čase
- Sledování připojené sítě a vybraných sítí ze skenu
- Statistiky: aktuální / min / průměr / max dBm
- Detekce roaming přechodů mezi AP

### 4. Připojení (Connected Network Details)
- Detailní informace o aktuálním Wi-Fi připojení
- SSID, BSSID, RSSI, frekvence, kanál, šířka kanálu
- Živý graf síly signálu v čase se statistikami a roaming značkami
- TX/RX rychlost a maximální podporovaná rychlost
- IPv4/IPv6 adresy, brána, DNS servery
- Wi-Fi standard a typ zabezpečení

## Podporované technologie

- **Pásma:** 2,4 GHz, 5 GHz, 6 GHz
- **Standardy:** Wi-Fi 4, Wi-Fi 5, Wi-Fi 6, Wi-Fi 6E, Wi-Fi 7
- **Šířky kanálů:** 20, 40, 80, 160, 320 MHz
- **Zabezpečení:** WPA3, WPA2, WPA2/WPA3, OWE, WPA2-Enterprise, WPA3-Enterprise, Open

## Technické požadavky

- Android 12+ (API 31+)
- Oprávnění k poloze (pro Wi-Fi skenování)
- Oprávnění k blízkým zařízením (Android 13+)

---

## Lokální build (WSL/Linux)

Aplikaci lze zkompilovat lokálně bez GitHub Actions.

### Požadavky

1. **JDK 17+**
   ```bash
   # Ubuntu/Debian
   sudo apt install openjdk-17-jdk
   
   # Nastavení JAVA_HOME
   export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
   ```

2. **Android SDK**
   ```bash
   # Stáhněte Command Line Tools z:
   # https://developer.android.com/studio#command-tools
   
   # Instalace
   mkdir -p ~/Android/Sdk/cmdline-tools
   unzip commandlinetools-linux-*.zip -d ~/Android/Sdk/cmdline-tools/
   mv ~/Android/Sdk/cmdline-tools/cmdline-tools ~/Android/Sdk/cmdline-tools/latest
   
   # Instalace potřebných komponent
   ~/Android/Sdk/cmdline-tools/latest/bin/sdkmanager --install \
     'platform-tools' \
     'platforms;android-35' \
     'build-tools;35.0.0'
   
   # Nastavení proměnných prostředí (přidejte do ~/.bashrc)
   export ANDROID_HOME=$HOME/Android/Sdk
   export PATH=$PATH:$ANDROID_HOME/platform-tools
   ```

### Kompilace

```bash
# Spuštění build skriptu
./scripts/build-apk.sh
```

Skript automaticky:
1. Zkontroluje JDK a Android SDK
2. Spustí unit testy
3. Zkompiluje debug APK
4. Zkopíruje výsledek do `dist/wifi-analyzer-debug.apk`

### Ruční kompilace

```bash
# Pouze testy
./gradlew testDebugUnitTest

# Pouze build
./gradlew assembleDebug

# APK bude v: app/build/outputs/apk/debug/app-debug.apk
```

---

## Instalace na Pixel 10 Pro

### Varianta 1: Přes USB / cloud

1. Zkopírujte `dist/wifi-analyzer-debug.apk` na telefon
2. Na telefonu povolte instalaci z neznámých zdrojů:
   - **Nastavení → Aplikace → Speciální přístup aplikací → Instalovat neznámé aplikace**
   - Povolte pro správce souborů / prohlížeč
3. Otevřete APK a nainstalujte

### Varianta 2: Přes ADB

```bash
# Připojte telefon přes USB s povoleným USB debuggingem
adb install -r dist/wifi-analyzer-debug.apk
```

---

## Omezení skenování Wi-Fi (Throttling)

Android omezuje skenování Wi-Fi na **4 skeny za 2 minuty**. Pro rychlejší skenování:

1. Povolte **Možnosti pro vývojáře**:
   - Nastavení → O telefonu → 7× klepněte na "Číslo sestavení"

2. Vypněte omezení:
   - Nastavení → Systém → Možnosti pro vývojáře
   - Vypněte **Omezení vyhledávání Wi-Fi** (Wi-Fi scan throttling)

---

## Architektura

```
app/src/main/java/cz/wifianalyzer/
├── domain/                 # Doménová logika
│   ├── WifiModels.kt       # Datové modely
│   ├── FrequencyChannelMapper.kt  # Mapování frekvence/kanálu
│   ├── ChannelRecommendationEngine.kt  # Doporučení kanálů
│   └── OuiLookup.kt        # Vyhledávání výrobců podle MAC
├── data/                   # Datová vrstva
│   └── WifiRepository.kt   # WifiManager, ConnectivityManager
└── ui/                     # Prezentační vrstva (Jetpack Compose)
    ├── MainActivity.kt
    ├── WifiAnalyzerViewModel.kt
    ├── theme/              # Material 3 téma
    ├── components/         # Znovupoužitelné komponenty
    ├── networks/           # Obrazovka Sítě
    ├── channels/           # Obrazovka Kanály
    ├── signal/             # Obrazovka Signál
    └── connection/         # Obrazovka Připojení
```

## Unit testy

```bash
# Spuštění všech testů
./gradlew testDebugUnitTest

# Testy pokrývají:
# - FrequencyChannelMapperTest - mapování frekvencí a kanálů
# - ChannelRecommendationEngineTest - algoritmus doporučení
# - OuiLookupTest - vyhledávání výrobců
# - WifiModelsTest - datové modely a výpočty
```

---

## Licence

Tento projekt je určen pro osobní použití.
