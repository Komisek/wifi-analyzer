# Privacy Policy

**Wi-Fi Analyzer** (`cz.wifianalyzer`)  
Last updated: 30 December 2026

This policy describes how the Android app Wi-Fi Analyzer handles information. It is based on the current source code in this repository.

## Summary

- No user accounts
- No advertising
- No analytics or crash-reporting SDK
- Scan results, connection details, measurement history, and quality-test results stay on the device unless you export or share them yourself
- The app does not read GPS coordinates
- Network access is used only when you start a ping or TCP quality test

## Who is responsible

The app is published by Pavel Rypien. Source code: [https://github.com/Komisek/wifi-analyzer](https://github.com/Komisek/wifi-analyzer).

## What the app does on the device

Wi-Fi Analyzer uses Android Wi-Fi APIs to list nearby networks, show channel occupancy, track signal strength, and display details of the current connection.

If you save a snapshot, record connected RSSI, or save a quality-test result, the app stores that measurement in a local Room database (`wifi_analyzer_history.db`). Stored fields can include timestamp, optional label, SSID, BSSID, channel, RSSI, frequency, link speeds, the scan snapshot, RSSI samples, and quality-test results. A retention setting deletes sessions older than 7, 30, or 90 days. You can also delete sessions yourself.

Filter, sort, grouping, history retention, and the custom quality-test host are stored in on-device DataStore preferences.

The app looks up access-point vendor names from an offline IEEE OUI table bundled in the APK. That lookup does not contact the network.

## Location permission

Android requires location permission to return Wi-Fi scan results and unredacted SSID/BSSID. On Android 13 and newer the app also requests nearby Wi-Fi devices permission. Location services must be turned on, otherwise scans are empty.

The app uses `LocationManager` only to check whether a location provider is enabled. It does **not** call APIs that read latitude, longitude, or GPS fixes. Location permission is not used to build a location history, and coordinates are not stored or sent.

SSID and BSSID values from scans can themselves be sensitive. They stay on the device unless you export or share them.

## Network access

The `INTERNET` permission is declared so a quality test can run. The app does not use the network for analytics, ads, updates, or uploading history.

When you tap **Start test** on the Connection tab, the app measures latency, jitter, and packet loss to:

1. the current Wi-Fi gateway, if Android reports one
2. `1.1.1.1`
3. the custom host you enter, or the default host `example.com` if the field is empty

The test uses ICMP ping (`/system/bin/ping`) when available, and otherwise a TCP connect to ports 443, 80, or 53. Those targets, and the network path to them, can see the device IP address and the fact that a probe occurred. The app does not send scan results, history, or identifiers in those probes.

Opening the project link in the About dialog hands the URL to the browser or another app. That is a user action, not an upload of Wi-Fi data.

## Export and sharing

CSV and JSON export happens only when you choose Export or Share. Files go to a destination you pick with the Storage Access Framework, or to another app through the Android share sheet. The developer does not receive those files.

## Android backup

The manifest currently sets `android:allowBackup="true"`. If you have Android backup enabled, the operating system may copy app-private data (including history and preferences) to your Google account or a device-to-device transfer. That copy is controlled by Android and your backup settings, not by a server operated for this app. You can turn backup off in system settings.

## Children

The app is a utility for inspecting Wi-Fi networks. It is not directed at children and does not collect personal information to create a profile.

## Changes

If the app’s data practices change, this policy will be updated in the repository.

## Contact

Open an issue at [https://github.com/Komisek/wifi-analyzer/issues](https://github.com/Komisek/wifi-analyzer/issues).

---

# Zásady ochrany soukromí

**Wi-Fi Analyzer** (`cz.wifianalyzer`)  
Poslední aktualizace: 30. prosince 2026

Tyto zásady popisují, jak Android aplikace Wi-Fi Analyzer nakládá s informacemi. Vycházejí z aktuálního zdrojového kódu v tomto repozitáři.

## Shrnutí

- Žádné uživatelské účty
- Žádné reklamy
- Žádná analytika ani SDK pro hlášení pádů
- Výsledky skenu, údaje o připojení, historie měření a výsledky testu kvality zůstávají v zařízení, dokud je sami neexportujete nebo nesdílíte
- Aplikace nečte GPS souřadnice
- Síť se použije jen tehdy, když spustíte ping nebo TCP test kvality

## Kdo odpovídá

Aplikaci vydává Pavel Rypien. Zdrojový kód: [https://github.com/Komisek/wifi-analyzer](https://github.com/Komisek/wifi-analyzer).

## Co aplikace dělá v zařízení

Wi-Fi Analyzer používá Wi-Fi API Androidu k výpisu okolních sítí, zobrazení obsazenosti kanálů, sledování síly signálu a detailů aktuálního připojení.

Když uložíte snímek, nahrajete RSSI připojené sítě nebo uložíte výsledek testu kvality, aplikace měření zapíše do místní databáze Room (`wifi_analyzer_history.db`). Ukládat se může čas, volitelný popisek, SSID, BSSID, kanál, RSSI, frekvence, rychlosti linky, snímek skenu, vzorky RSSI a výsledky testu kvality. Nastavení uchování maže měření starší než 7, 30 nebo 90 dní. Měření můžete smazat i sami.

Filtry, řazení, seskupení, doba uchování historie a vlastní hostitel testu kvality se ukládají v DataStore v zařízení.

Názvy výrobců přístupových bodů se hledají v offline tabulce IEEE OUI přibalené v APK. Toto vyhledávání se nepřipojuje k síti.

## Oprávnění k poloze

Android vyžaduje oprávnění k poloze, aby vrátil výsledky Wi-Fi skenu a neredigované SSID/BSSID. Na Androidu 13 a novějším aplikace žádá také oprávnění k blízkým Wi-Fi zařízením. Služby určování polohy musí být zapnuté, jinak je sken prázdný.

Aplikace používá `LocationManager` jen ke zjištění, zda je zapnutý poskytovatel polohy. **Nevolá** API, která čtou zeměpisnou šířku, délku nebo GPS. Oprávnění k poloze neslouží k historii polohy a souřadnice se neukládají ani neodesílají.

SSID a BSSID ze skenu mohou být samy o sobě citlivé. Zůstávají v zařízení, dokud je neexportujete nebo nesdílíte.

## Přístup k síti

Oprávnění `INTERNET` je deklarované kvůli testu kvality. Aplikace síť nepoužívá pro analytiku, reklamy, aktualizace ani nahrávání historie.

Když na záložce Připojení klepnete na **Spustit test**, aplikace měří zpoždění, jitter a ztrátovost k:

1. aktuální Wi-Fi bráně, pokud ji Android vrátí
2. `1.1.1.1`
3. vlastnímu hostiteli, kterého zadáte, nebo výchozímu hostiteli `example.com`, pokud je pole prázdné

Test používá ICMP ping (`/system/bin/ping`), pokud je dostupný, jinak TCP spojení na porty 443, 80 nebo 53. Tyto cíle a síťová cesta k nim mohou vidět IP adresu zařízení a to, že sonda proběhla. Aplikace v těchto sondách neodesílá výsledky skenu, historii ani identifikátory.

Odkaz na projekt v dialogu O aplikaci předá URL prohlížeči nebo jiné aplikaci. Jde o akci uživatele, ne o odeslání Wi-Fi dat.

## Export a sdílení

Export CSV a JSON proběhne jen tehdy, když zvolíte Export nebo Sdílet. Soubory jdou do cíle, který vyberete přes Storage Access Framework, nebo do jiné aplikace přes systémové sdílení. Vývojář tyto soubory nedostává.

## Záloha Androidu

Manifest má `android:allowBackup="true"`. Pokud máte zapnutou zálohu Androidu, systém může zkopírovat soukromá data aplikace (včetně historie a předvoleb) do vašeho účtu Google nebo při přenosu do jiného zařízení. Tuto kopii řídí Android a vaše nastavení záloh, ne server provozovaný pro tuto aplikaci. Zálohu lze vypnout v nastavení systému.

## Děti

Aplikace je nástroj pro kontrolu Wi-Fi sítí. Není určená dětem a neshromažďuje osobní údaje za účelem vytvoření profilu.

## Změny

Pokud se změní nakládání s daty, tyto zásady se aktualizují v repozitáři.

## Kontakt

Založte issue na [https://github.com/Komisek/wifi-analyzer/issues](https://github.com/Komisek/wifi-analyzer/issues).
