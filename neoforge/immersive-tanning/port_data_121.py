#!/usr/bin/env python3
"""Move an Immersive Tanning 1.21.1 jar's data pack from the 1.20 layout to the 1.21 one.

Renames recipes/advancements/tags/loot dirs, rewrites result.item -> result.id, moves
recipe conditions to neoforge:conditions, and maps forge: tag names onto the c: convention.
"""
import json
import re
import sys
import zipfile
from pathlib import Path

DIR_RENAMES = {
    "recipes/": "recipe/",
    "advancements/": "advancement/",
    "loot_tables/": "loot_table/",
    "tags/items/": "tags/item/",
    "tags/blocks/": "tags/block/",
    "tags/entity_types/": "tags/entity_type/",
}

TAG_RE = re.compile(r'"(forge|neoforge):([a-z0-9_/]+)"')
TAG_KEEP = {"forge:mod_loaded", "forge:conditional", "forge:not", "forge:and", "forge:or"}


def rename(name):
    if not name.startswith("data/"):
        return name
    parts = name.split("/")
    rest = "/".join(parts[2:])
    for old, new in DIR_RENAMES.items():
        if rest.startswith(old):
            rest = new + rest[len(old):]
            break
    if name.startswith("data/forge/loot_modifiers/"):
        rest = "data/neoforge/loot_modifiers/" + rest[len("loot_modifiers/"):]
        return rest
    return "/".join(parts[:2] + [rest]) if rest else "/".join(parts[:2])


def convert(data):
    if "conditions" in data and isinstance(data["conditions"], list):
        data["neoforge:conditions"] = data.pop("conditions")
    result = data.get("result")
    if isinstance(result, dict) and "item" in result:
        result["id"] = result.pop("item")
    icon = data.get("display", {}).get("icon") if isinstance(data.get("display"), dict) else None
    if isinstance(icon, dict) and "item" in icon:
        icon["id"] = icon.pop("item")
    for entry in data.get("results", []):
        if isinstance(entry, dict) and "item" in entry:
            entry["id"] = entry.pop("item")
    return data


def main():
    source, out = Path(sys.argv[1]), Path(sys.argv[2])
    with zipfile.ZipFile(source) as jar:
        entries = {name: jar.read(name) for name in jar.namelist()}

    renamed = {}
    for name, payload in entries.items():
        new = rename(name)
        if new.endswith(".json"):
            try:
                data = convert(json.loads(payload))
                payload = (json.dumps(data, indent=2, ensure_ascii=False) + "\n").encode()
            except json.JSONDecodeError:
                pass
        renamed[new] = payload

    text = 0
    for name, payload in list(renamed.items()):
        if not name.endswith(".json"):
            continue
        try:
            body = payload.decode()
        except UnicodeDecodeError:
            continue
        replaced = TAG_RE.sub(lambda m: m.group(0) if m.group(0)[1:] in TAG_KEEP
                              else f'"c:{m.group(2)}"', body)
        if replaced != body:
            renamed[name] = replaced.encode()
            text += 1

    changed = sum(1 for name in renamed if rename(name) != name)
    out.parent.mkdir(parents=True, exist_ok=True)
    order = sorted(renamed, key=lambda n: (n != "META-INF/MANIFEST.MF", n))
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as dst:
        for name in order:
            info = zipfile.ZipInfo(name, (2026, 12, 5, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            dst.writestr(info, renamed[name])
    print(f"PASS {out.name}: {changed} data paths renamed, {text} files retagged")


if __name__ == "__main__":
    main()
