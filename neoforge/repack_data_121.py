#!/usr/bin/env python3
"""Repack empirecraft jars whose data files still use the 1.20 layout."""
import json
import re
import sys
import zipfile
from pathlib import Path

JARS = [
    "empirecraft-no-end-1.1.0.jar",
    "hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar",
    "chineseweapons-neoforge-1.21.1-1.2.2.2.jar",
]

DIRS = {
    "recipes/": "recipe/",
    "advancements/": "advancement/",
    "loot_tables/": "loot_table/",
    "tags/items/": "tags/item/",
    "tags/blocks/": "tags/block/",
}
TAG_RE = re.compile(r'"(forge|neoforge):([a-z0-9_/]+)"')
KEEP = {"forge:mod_loaded", "forge:conditional", "forge:not", "forge:and", "forge:or"}


def rename(name):
    if not name.startswith("data/"):
        return name
    parts = name.split("/")
    rest = "/".join(parts[2:])
    if rest == "loot_modifiers/global_loot_modifiers.json" and parts[1] == "forge":
        return f"data/neoforge/{rest}"
    for old, new in DIRS.items():
        if rest.startswith(old):
            return "/".join(parts[:2] + [new + rest[len(old):]])
    return name


def convert(payload):
    try:
        data = json.loads(payload)
    except (json.JSONDecodeError, UnicodeDecodeError):
        return payload
    if isinstance(data, dict):
        if isinstance(data.get("conditions"), list):
            data["neoforge:conditions"] = data.pop("conditions")
        for key, value in list(data.items()):
            if key == "result" and isinstance(value, dict) and "item" in value:
                value["id"] = value.pop("item")
            if key == "results" and isinstance(value, list):
                for entry in value:
                    if isinstance(entry, dict) and "item" in entry:
                        entry["id"] = entry.pop("item")
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    return TAG_RE.sub(lambda m: m.group(0) if m.group(0)[1:] in KEEP else f'"c:{m.group(2)}"', text)


def main():
    root = Path(sys.argv[1])
    for name in JARS:
        src = root / "mods" / name
        with zipfile.ZipFile(src) as jar:
            entries = {n: jar.read(n) for n in jar.namelist()}
        out = {}
        moved = 0
        for path, payload in entries.items():
            new = rename(path)
            if new != path:
                moved += 1
            if new.endswith(".json"):
                payload = convert(payload)
                if isinstance(payload, str):
                    payload = payload.encode()
            out[new] = payload
        order = sorted(out, key=lambda n: (n != "META-INF/MANIFEST.MF", n))
        with zipfile.ZipFile(src, "w", zipfile.ZIP_DEFLATED) as dst:
            for path in order:
                info = zipfile.ZipInfo(path, (2026, 12, 5, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o100644 << 16
                dst.writestr(info, out[path])
        print(f"{name}: {moved} paths moved")


if __name__ == "__main__":
    main()
