#!/usr/bin/env python3
"""Port the Empirecraft Immersive Crafts data pack from 1.20 to 1.21.1 conventions."""
import json
import re
import sys
import zipfile
from pathlib import Path

TAG_RE = re.compile(r'(#?)"forge:([a-z0-9_/]+)"')
ID_MAP = {"magistuarmory:silver_ingot": "tfc:metal/ingot/silver"}


def move(name):
    if name.startswith("data/forge/tags/items/"):
        return "data/c/tags/item/" + name[len("data/forge/tags/items/"):]
    m = re.match(r"data/([a-z0-9_]+)/tags/items/(.*)", name)
    if m:
        return f"data/{m.group(1)}/tags/item/{m.group(2)}"
    m = re.match(r"data/([a-z0-9_]+)/recipes/(.*)", name)
    if m:
        return f"data/{m.group(1)}/recipe/{m.group(2)}"
    return name


def rewrite(value):
    if isinstance(value, str):
        return ID_MAP.get(value, value)
    if isinstance(value, list):
        return [rewrite(v) for v in value]
    if isinstance(value, dict):
        out = {}
        for key, item in value.items():
            if key == "conditions":
                out["neoforge:conditions"] = rewrite(item)
                continue
            if key == "result" and isinstance(item, dict):
                entry = {("id" if k == "item" else k): rewrite(v) for k, v in item.items() if k != "nbt"}
                if item.get("nbt"):
                    entry["components"] = {"minecraft:custom_data": {"immersive_jewelry": {
                        "Metal": "forge:silver", "Fallback": 1}}}
                out[key] = entry
                continue
            out[key] = rewrite(item)
        return out
    return value


def main():
    source, out = Path(sys.argv[1]), Path(sys.argv[2])
    with zipfile.ZipFile(source) as jar:
        entries = {n: jar.read(n) for n in jar.namelist() if n.startswith("data/")}

    renamed = {}
    for name, payload in entries.items():
        data = json.loads(payload)
        text = json.dumps(rewrite(data), indent=2, ensure_ascii=False) + "\n"
        text = TAG_RE.sub(lambda m: f'{m.group(1)}"c:{m.group(2)}"', text)
        renamed[move(name)] = text.encode()

    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as dst:
        for name in sorted(renamed):
            info = zipfile.ZipInfo(name, (2026, 12, 5, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            dst.writestr(info, renamed[name])
    print(f"PASS {out.name}: {len(renamed)} data files")


if __name__ == "__main__":
    main()
