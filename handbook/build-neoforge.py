#!/usr/bin/env python3
"""Repackage the reviewed handbook for NeoForge 21.1 without rewriting its text."""
import hashlib, json, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT / 'dist/empirecraft-handbook-1.0.9.jar'
OUT = ROOT / 'dist/empirecraft-handbook-1.0.9-neoforge.jar'
PACK = Path('/vercel/sandbox/repo/121-neoforge/mods') / OUT.name
VERSION = '1.0.9-neoforge'

TOML = '''modLoader="javafml"
loaderVersion="[4,)"
license="CC-BY-4.0"
[[mods]]
modId="empirecraft_guidebook"
version="{version}"
displayName="Empirecraft Handbook"
description="Detailed Ukrainian guide to this modpack."
[[dependencies.empirecraft_guidebook]]
modId="patchouli"
type="required"
versionRange="[1.21.1-93,)"
ordering="AFTER"
side="BOTH"
'''


def main():
    with zipfile.ZipFile(SOURCE) as jar:
        entries = {n: jar.read(n) for n in jar.namelist() if not n.endswith('/')}
    entries.pop('META-INF/mods.toml', None)
    entries['META-INF/neoforge.mods.toml'] = TOML.format(version=VERSION).encode()

    recipe = json.loads(entries.pop('data/empirecraft_guidebook/recipes/handbook.json'))
    result = recipe.pop('result')
    recipe['result'] = {'id': result['item'], 'count': result.get('count', 1),
                        'components': result['nbt']}
    entries['data/empirecraft_guidebook/recipe/handbook.json'] = (
        json.dumps(recipe, ensure_ascii=False, indent=2) + '\n').encode()

    meta = json.loads(entries['pack.mcmeta'])
    meta['pack']['pack_format'] = 34
    entries['pack.mcmeta'] = (json.dumps(meta, ensure_ascii=False, indent=2) + '\n').encode()

    with zipfile.ZipFile(OUT, 'w') as jar:
        for name, raw in sorted(entries.items()):
            info = zipfile.ZipInfo(name, (2026, 11, 12, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            jar.writestr(info, raw)
    PACK.write_bytes(OUT.read_bytes())
    print('HANDBOOK_BUILD_PASS', OUT.name, hashlib.sha256(PACK.read_bytes()).hexdigest(),
          'files=' + str(len(entries)))


if __name__ == '__main__':
    sys.exit(main())
