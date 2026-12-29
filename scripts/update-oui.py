#!/usr/bin/env python3
"""
Download the public IEEE MA-L, MA-M and MA-S registries and write a compact
prefix -> vendor-name asset for offline lookup.

The generated file contains assignment prefixes and organization names only.
Organization postal addresses from the IEEE CSVs are discarded.

Usage:
  python3 scripts/update-oui.py
  python3 scripts/update-oui.py --from-dir /path/to/csvs
"""

from __future__ import annotations

import argparse
import csv
import gzip
import io
import struct
import sys
import urllib.request
from datetime import date, datetime, timezone
from pathlib import Path

IEEE_SOURCES = {
    "MA-L": "https://standards-oui.ieee.org/oui/oui.csv",
    "MA-M": "https://standards-oui.ieee.org/oui28/mam.csv",
    "MA-S": "https://standards-oui.ieee.org/oui36/oui36.csv",
}

CSV_NAMES = {
    "MA-L": "oui.csv",
    "MA-M": "mam.csv",
    "MA-S": "oui36.csv",
}

PREFIX_HEX_LEN = {"MA-L": 6, "MA-M": 7, "MA-S": 9}

MAGIC = b"WAOUI1\n"
FORMAT_VERSION = 1

ROOT = Path(__file__).resolve().parents[1]
ASSET_DIR = ROOT / "app" / "src" / "main" / "assets" / "oui"
# Keep a gzip payload, but do not use a .gz suffix: aapt unpacks *.gz assets
# and strips the extension, which would break AssetManager.open().
ASSET_PATH = ASSET_DIR / "oui.bin"
README_PATH = ASSET_DIR / "README.md"
NOTICE_PATH = ROOT / "NOTICE"


def download(url: str) -> bytes:
    request = urllib.request.Request(
        url,
        headers={"User-Agent": "wifi-analyzer-oui-updater/1.1.0"},
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def parse_csv(raw: bytes, registry: str) -> list[tuple[str, str]]:
    text = raw.decode("utf-8-sig")
    reader = csv.DictReader(io.StringIO(text))
    expected_len = PREFIX_HEX_LEN[registry]
    rows: list[tuple[str, str]] = []
    seen: set[str] = set()
    for row in reader:
        assignment = (row.get("Assignment") or "").strip().upper().replace("-", "").replace(":", "")
        name = " ".join((row.get("Organization Name") or "").split())
        if len(assignment) != expected_len or not name:
            continue
        if any(ch not in "0123456789ABCDEF" for ch in assignment):
            continue
        if assignment in seen:
            continue
        seen.add(assignment)
        rows.append((assignment, name))
    rows.sort(key=lambda item: item[0])
    return rows


def encode_asset(
    mal: list[tuple[str, str]],
    mam: list[tuple[str, str]],
    mas: list[tuple[str, str]],
) -> bytes:
    vendors: list[str] = []
    vendor_index: dict[str, int] = {}

    def intern(name: str) -> int:
        index = vendor_index.get(name)
        if index is None:
            index = len(vendors)
            vendor_index[name] = index
            vendors.append(name)
        return index

    def pack_entries(rows: list[tuple[str, str]], prefix_bytes: int) -> bytes:
        chunks = [struct.pack(">I", len(rows))]
        for assignment, name in rows:
            raw = bytes.fromhex(assignment if len(assignment) % 2 == 0 else assignment + "0")
            if len(raw) < prefix_bytes:
                raw = raw + b"\x00" * (prefix_bytes - len(raw))
            chunks.append(raw[:prefix_bytes])
            chunks.append(struct.pack(">I", intern(name)))
        return b"".join(chunks)

    body = io.BytesIO()
    body.write(MAGIC)
    body.write(struct.pack(">I", FORMAT_VERSION))
    # Vendor table is written after we intern every name, so pack entries first.
    mal_blob = pack_entries(mal, 3)
    mam_blob = pack_entries(mam, 4)
    mas_blob = pack_entries(mas, 5)

    body.write(struct.pack(">I", len(vendors)))
    for name in vendors:
        encoded = name.encode("utf-8")
        if len(encoded) > 65535:
            encoded = encoded[:65535]
        body.write(struct.pack(">H", len(encoded)))
        body.write(encoded)
    body.write(mal_blob)
    body.write(mam_blob)
    body.write(mas_blob)
    return body.getvalue()


def write_readme(retrieved: str, counts: dict[str, int], compressed_bytes: int) -> None:
    README_PATH.write_text(
        f"""# IEEE OUI vendor data

This directory contains a compact offline lookup table derived from the public
IEEE Registration Authority MAC address block listings:

- MA-L (24-bit OUI): {IEEE_SOURCES["MA-L"]}
- MA-M (28-bit): {IEEE_SOURCES["MA-M"]}
- MA-S / OUI-36 (36-bit): {IEEE_SOURCES["MA-S"]}

Retrieval date: **{retrieved}**

The generated asset `oui.bin` is gzip-compressed and stores assignment prefixes
and organization names only. Postal addresses from the IEEE CSV files are not
included. The file is not named `.gz` because Android unpacks `.gz` assets.

| Registry | Entries |
| --- | ---: |
| MA-L | {counts["MA-L"]} |
| MA-M | {counts["MA-M"]} |
| MA-S | {counts["MA-S"]} |

Compressed asset size: {compressed_bytes} bytes.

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
""",
        encoding="utf-8",
    )


def write_notice(retrieved: str) -> None:
    NOTICE_PATH.write_text(
        f"""Wi-Fi Analyzer
Copyright (c) 2026 Pavel Rypien

This product includes software licensed under the MIT License. See LICENSE.

---

IEEE OUI vendor data
--------------------

The file app/src/main/assets/oui/oui.bin is derived from the public IEEE
Registration Authority listings:

  MA-L: {IEEE_SOURCES["MA-L"]}
  MA-M: {IEEE_SOURCES["MA-M"]}
  MA-S: {IEEE_SOURCES["MA-S"]}

Retrieved: {retrieved}

This data is not covered by the MIT license. It is provided as-is under the
terms of the IEEE Registration Authority. Organization names are used only to
label Wi-Fi BSSIDs in the app. See app/src/main/assets/oui/README.md.
""",
        encoding="utf-8",
    )


def load_registry(registry: str, from_dir: Path | None) -> bytes:
    if from_dir is not None:
        return (from_dir / CSV_NAMES[registry]).read_bytes()
    print(f"Downloading {registry} from {IEEE_SOURCES[registry]}", file=sys.stderr)
    return download(IEEE_SOURCES[registry])


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--from-dir",
        type=Path,
        help="Read oui.csv, mam.csv and oui36.csv from this directory instead of downloading",
    )
    parser.add_argument(
        "--date",
        default=date.today().isoformat(),
        help="Retrieval date written into README/NOTICE (YYYY-MM-DD)",
    )
    args = parser.parse_args()

    retrieved = args.date
    try:
        datetime.strptime(retrieved, "%Y-%m-%d")
    except ValueError:
        print("error: --date must be YYYY-MM-DD", file=sys.stderr)
        return 2

    parsed = {
        registry: parse_csv(load_registry(registry, args.from_dir), registry)
        for registry in ("MA-L", "MA-M", "MA-S")
    }
    blob = encode_asset(parsed["MA-L"], parsed["MA-M"], parsed["MA-S"])
    compressed = gzip.compress(blob, compresslevel=9, mtime=0)

    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    ASSET_PATH.write_bytes(compressed)
    counts = {key: len(value) for key, value in parsed.items()}
    write_readme(retrieved, counts, len(compressed))
    write_notice(retrieved)

    print(
        f"Wrote {ASSET_PATH.relative_to(ROOT)} "
        f"({len(compressed)} bytes gzip, {len(blob)} bytes raw) "
        f"MA-L={counts['MA-L']} MA-M={counts['MA-M']} MA-S={counts['MA-S']} "
        f"retrieved={retrieved} utc={datetime.now(timezone.utc).isoformat()}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
