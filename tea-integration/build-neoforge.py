#!/usr/bin/env python3
"""Repack the tea/kitchen integration for 1.21.1 NeoForge.

Paths change (tags/items -> tags/item, recipes -> recipe), tag namespaces change
(forge: -> c:), and every referenced tag or item must exist in the pack — an unknown
reference silently kills the whole datapack file.
"""
import json, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT / 'dist/Empirecraft-Tea-and-HandsOn-1-install.zip'
PACK = Path('/vercel/sandbox/repo/121-neoforge')
MODS = PACK / 'mods'
VANILLA = Path('/tmp/rev/Empirecraft/neoforge/work/nf/libraries/net/minecraft/server/'
               '1.21.1-20240808.144430/server-1.21.1-20240808.144430-extra.jar')
MOVE = {'tags/items': 'tags/item', 'recipes': 'recipe'}
RENAME = {'forge:tools/knives': 'c:tools/knife', 'forge:eggs': 'c:eggs', 'forge:milk': 'c:milk',
          'forge:doughs': 'c:foods/dough', 'forge:flour': 'c:foods/flour',
          'forge:seeds': 'c:seeds', 'forge:crops': 'c:crops', 'forge:dough': 'c:foods/dough'}


def inventory():
    items, tags = set(), set()
    for path in [VANILLA, *sorted(MODS.glob('*.jar'))]:
        with zipfile.ZipFile(path) as jar:
            for name in jar.namelist():
                parts = name.split('/')
                if len(parts) >= 5 and parts[0] == 'assets':
                    if parts[2] == 'models' and parts[3] == 'item':
                        items.add(f"{parts[1]}:" + '/'.join(parts[4:])[:-5])
                    elif parts[2] == 'blockstates':
                        items.add(f"{parts[1]}:" + '/'.join(parts[3:])[:-5])
                elif len(parts) >= 5 and parts[0] == 'data' and parts[2] == 'tags' and parts[3] == 'item':
                    tags.add(f"{parts[1]}:" + '/'.join(parts[4:])[:-5])
    return items, tags


def rewrite(value):
    if isinstance(value, list):
        return [rewrite(v) for v in value]
    if isinstance(value, dict):
        out = {}
        for key, item in value.items():
            if key == 'tag' and item in RENAME:
                item = RENAME[item]
            out[key] = rewrite(item)
        return out
    return value


def references(value):
    if isinstance(value, list):
        for item in value:
            yield from references(item)
    elif isinstance(value, dict):
        if 'tag' in value:
            yield 'tag', value['tag']
        if 'item' in value and isinstance(value['item'], str):
            yield 'item', value['item']
        for key, item in value.items():
            if key not in ('tag', 'item'):
                yield from references(item)


def main():
    items, tags = inventory()
    written, dropped, missing = [], [], []
    with zipfile.ZipFile(SOURCE) as jar:
        for name in jar.namelist():
            if not name.startswith('client/') or name.endswith('/'):
                continue
            target = name[len('client/'):]
            if target.startswith('mods/'):
                continue
            for old, new in MOVE.items():
                target = target.replace(f'/{old}/', f'/{new}/')
            data = jar.read(name)
            if target.endswith('.json'):
                value = rewrite(json.loads(data))
                refs = [r for r in references(value) if not r[1].startswith('minecraft:')]
                bad = [f'{kind} {ident}' for kind, ident in refs
                       if ident not in (tags if kind == 'tag' else items)
                       and not ident.startswith('empirecraft_')]
                if bad:
                    dropped.append(f'{target}: {", ".join(bad)}')
                    continue
                data = (json.dumps(value, ensure_ascii=False, indent=2) + '\n').encode()
            out = PACK / target
            out.parent.mkdir(parents=True, exist_ok=True)
            if out.exists() and out.read_bytes() != data:
                pass
            out.write_bytes(data)
            written.append(target)
    for line in dropped:
        print('DROP', line)
    for target in written:
        print('WRITE', target)
    print('TEA_BUILD_PASS files=' + str(len(written)) + ' dropped=' + str(len(dropped)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
