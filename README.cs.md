# Wi-Fi Analyzer

[English](README.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-green.svg)](https://developer.android.com/about/versions/12)
[![Release](https://img.shields.io/github/v/release/Komisek/wifi-analyzer)](https://github.com/Komisek/wifi-analyzer/releases)

Nativní Android aplikace pro přehled okolních Wi-Fi sítí, obsazenosti kanálů a aktuálního připojení. Je zdarma a open source pod [licencí MIT](LICENSE).

Rozhraní se řídí jazykem systému. Výchozí je **angličtina**, součástí je i **čeština**. Jazyk aplikace lze zvolit také v nastavení Androidu.

<!-- TODO: doplňte snímky obrazovky do docs/screenshots/ a vložte je sem. -->

## Funkce

Aplikace má čtyři záložky a Historii v horní liště:

### Sítě
- Živé skenování Wi-Fi pomocí `WifiManager`
- Ruční sken, pull-to-refresh a volitelné automatické skenování
- Filtry pásem 2,4 GHz, 5 GHz a 6 GHz
- Vyhledávání podle SSID nebo BSSID
- Řazení podle síly signálu, kanálu nebo názvu
- Filtry podle typu zabezpečení a minimální síly signálu
- Volitelné seskupení přístupových bodů se stejným SSID
- Uložení snímku měření a export aktuálního skenu do CSV nebo JSON
- U každé sítě: SSID, BSSID, RSSI (dBm), pásmo, kanál, frekvence, šířka kanálu, Wi-Fi standard, zabezpečení, výrobce (IEEE OUI včetně MA-M a MA-S)

### Kanály
- Graf obsazenosti kanálů v Jetpack Compose Canvas
- Překrývající se křivky podle šířky kanálu a síly signálu
- Barevná legenda sítí seřazená podle síly signálu, včetně připojené sítě
- Doporučené kanály s hodnocením 0–100, vyhodnocené vůči připojené síti a jejímu aktuálnímu kanálu
- Nepřekrývající se kanály 1 / 6 / 11 v pásmu 2,4 GHz
- DFS kanály v 5 GHz a PSC kanály v 6 GHz

Jak skóre vzniká: [docs/channel-recommendations.md](docs/channel-recommendations.md).

### Signál
- Síla signálu v čase
- Sledování připojené sítě a vybraných sítí ze skenu
- Aktuální / min / průměr / max dBm
- Detekce roamingu při změně BSSID

### Připojení
- Detaily aktuálního Wi-Fi připojení
- SSID, BSSID, RSSI, frekvence, kanál, šířka kanálu
- Živý graf síly signálu se statistikami a značkami roamingu
- TX/RX rychlost a maximální podporované rychlosti
- IPv4/IPv6 adresy, brána, DNS servery
- Wi-Fi standard a typ zabezpečení
- Uložení snímku nebo nahrávání RSSI připojené sítě do Historie
- Test kvality sítě: zpoždění, jitter a ztrátovost k bráně, 1.1.1.1 a vlastnímu hostiteli

### Historie
- Uložené snímky, nahrávky RSSI a výsledky testu kvality
- Detail měření, porovnání dvou měření, smazání a export
- Uchování 7, 30 nebo 90 dní

## Podporované technologie

- **Pásma:** 2,4 GHz, 5 GHz, 6 GHz
- **Standardy:** Wi-Fi 4, Wi-Fi 5, Wi-Fi 6, Wi-Fi 6E, Wi-Fi 7
- **Šířky kanálů:** 20, 40, 80, 160, 320 MHz
- **Zabezpečení:** WPA3, WPA2, WPA2/WPA3, OWE, WPA2-Enterprise, WPA3-Enterprise, Open

## Požadavky

- Android 12 nebo novější (`minSdk` 31)
- Oprávnění k poloze (Android ho vyžaduje pro výsledky Wi-Fi skenu)
- Oprávnění k blízkým zařízením na Androidu 13+
- Zapnuté služby určování polohy (Android je vyžaduje pro výsledky skenu)

## Instalace

- **F-Droid:** připravujeme
- **Google Play:** připravujeme
- **GitHub Releases:** [github.com/Komisek/wifi-analyzer/releases](https://github.com/Komisek/wifi-analyzer/releases)

### Instalace z GitHub Releases

1. Otevřete [GitHub Releases](https://github.com/Komisek/wifi-analyzer/releases) a stáhněte nejnovější `wifi-analyzer-X.Y.Z.apk`.
2. V telefonu povolte instalaci z prohlížeče nebo správce souborů:
   **Nastavení → Aplikace → Speciální přístup aplikací → Instalovat neznámé aplikace**.
3. Otevřete APK a nainstalujte ho.
4. Při výzvě povolte polohu (a na Androidu 13+ blízká zařízení).

Instalace přes USB s povoleným laděním:

```bash
adb install -r wifi-analyzer-1.1.1.apk
```

### Rychlejší skenování

Android omezuje Wi-Fi skeny na **4 skeny za 2 minuty**. Pro častější skenování:

1. Zapněte **Možnosti pro vývojáře**: Nastavení → O telefonu → 7× klepněte na **Číslo sestavení**.
2. Otevřete Nastavení → Systém → Možnosti pro vývojáře.
3. Vypněte **Omezení vyhledávání Wi-Fi**.

## Soukromí

Výsledky skenu, údaje o připojení, historie měření a výsledky testu kvality zůstávají v zařízení. Aplikace nemá analytiku. Test kvality posílá sondy jen na hostitele uvedené níže.

Oprávnění `INTERNET` se použije jen tehdy, když spustíte ping nebo TCP test kvality. Test kontaktuje výchozí bránu, `1.1.1.1` a hostitele, kterého zadáte (výchozí je `example.com`).

Oprávnění k poloze se používá jen proto, že Android za ním schovává výsledky Wi-Fi skenu a neredigované SSID/BSSID. Aplikace nečte GPS souřadnice.

Úplné zásady: [PRIVACY.md](PRIVACY.md).

Názvy výrobců pocházejí z veřejných výpisů IEEE Registration Authority MA-L, MA-M a MA-S. Na tato data se **nevztahuje** licence MIT. Viz [NOTICE](NOTICE) a [app/src/main/assets/oui/README.md](app/src/main/assets/oui/README.md).

## Sestavení ze zdrojáků

Potřebujete:

- JDK 17
- Android SDK s platformou 36 a build-tools 36.0.0

Debug APK (nejprve unit testy, potom build):

```bash
./scripts/build-apk.sh
```

Debug APK se zkopíruje do `dist/wifi-analyzer-debug.apk`.

Podepsané release APK:

```bash
cp keystore.properties.example keystore.properties
# vyplňte cestu k úložišti klíčů a hesla
./scripts/build-release.sh
```

Podepsané APK se zkopíruje do `dist/wifi-analyzer-<versionName>.apk`.

Podepsaný balíček pro Play:

```bash
./scripts/build-bundle.sh
```

Podepsané AAB se zkopíruje do `dist/wifi-analyzer-<versionName>.aab`. Vydání v obchodech: [docs/google-play.md](docs/google-play.md) a [docs/fdroid/SUBMITTING.md](docs/fdroid/SUBMITTING.md).

Ruční příkazy:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

Podrobnosti: [docs/building.md](docs/building.md). Postup vydání: [docs/releasing.md](docs/releasing.md).

Na ARM64 Linuxu nebo Windows on ARM (včetně některých WSL prostředí) jsou linuxové build-tools od Googlu binárky pro x86-64 a potřebují emulaci. Viz [docs/building.md](docs/building.md).

## Struktura projektu

```
app/src/main/java/cz/wifianalyzer/
├── domain/                 # Mapování kanálů, skóre, filtry, export, modely
├── data/                   # Wi-Fi API, historie Room, DataStore, OUI, ping
└── ui/                     # Obrazovky Jetpack Compose (MVVM)
docs/                       # Architektura, formát exportu, skóre, build, vydání
scripts/                    # Lokální buildy a generátor IEEE OUI
```

Poznámky k architektuře: [docs/architecture.md](docs/architecture.md).

## Přispívání

Issues a pull requesty jsou vítané. Viz [CONTRIBUTING.md](CONTRIBUTING.md). Před otevřením PR spusťte `./gradlew testDebugUnitTest`.

## Licence

Projekt je licencován pod [licencí MIT](LICENSE). Copyright (c) 2026 Pavel Rypien.

Přibalená tabulka výrobců IEEE OUI je oddělená od zdrojového kódu pod licencí MIT. Viz [NOTICE](NOTICE).
