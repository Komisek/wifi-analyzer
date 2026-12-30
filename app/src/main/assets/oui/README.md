# IEEE OUI vendor data

This directory contains a compact offline lookup table derived from the public
IEEE Registration Authority MAC address block listings:

- MA-L (24-bit OUI): https://standards-oui.ieee.org/oui/oui.csv
- MA-M (28-bit): https://standards-oui.ieee.org/oui28/mam.csv
- MA-S / OUI-36 (36-bit): https://standards-oui.ieee.org/oui36/oui36.csv

Retrieval date: **2026-12-29**

The generated asset `oui.bin` is gzip-compressed and stores assignment prefixes
and organization names only. Postal addresses from the IEEE CSV files are not
included. The file is not named `.gz` because Android unpacks `.gz` assets.

| Registry | Entries |
| --- | ---: |
| MA-L | 40793 |
| MA-M | 6766 |
| MA-S | 7374 |

Compressed asset size: 566274 bytes.

## License

This vendor data is **not** covered by the MIT license that applies to the
Wi-Fi Analyzer source code. It is provided as-is from the IEEE Registration
Authority listings and remains subject to IEEE terms.

IEEE, the IEEE logo, and related marks are trademarks of the Institute of
Electrical and Electronics Engineers, Incorporated.

Regenerate the asset with:

```bash
python3 scripts/update-oui.py
```

The gzip header is written with `mtime=0`, so the same CSV inputs produce the same `oui.bin`. IEEE updates the live listings over time, so a later download will not recreate an older committed file. For a reproducible rebuild, keep the three CSV files and run:

```bash
python3 scripts/update-oui.py --from-dir /path/to/csvs --date 2026-12-29
```

F-Droid should treat the committed `oui.bin` as a data asset (`scanignore`). See [docs/fdroid/SUBMITTING.md](../../../../../docs/fdroid/SUBMITTING.md).
