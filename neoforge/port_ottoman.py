#!/usr/bin/env python3
"""Repack hamzabus_ottoman_mod for NeoForge 21.1 with Empirecraft steel aliases."""
import json
import os
import re
import shutil
import subprocess
import zipfile
from pathlib import Path

NF = Path('/tmp/rev/Empirecraft/neoforge')
ROOT = NF / 'ottoman'
PACK = Path('/vercel/sandbox/repo/121-neoforge/mods')
SRC = ROOT / 'src'
UPSTREAM = PACK / 'hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar'
OUT = PACK / 'hamzabus_ottoman_mod-1.0.5-neoforge-empirecraft.1.jar'
NS = 'hamzabus_ottoman_mod'
PREFIX = 'net/mcreator/hamzabusottomanmod/'

build = ROOT / 'build'
shutil.rmtree(build, ignore_errors=True)
(build / 'classes').mkdir(parents=True)
(build / 'tools').mkdir()

cp = (NF / 'build/classpath.txt').read_text().strip()
cp = os.pathsep.join([cp, str(UPSTREAM), *[str(x) for x in sorted((NF / 'libs').glob('*.jar'))]])
asm = sorted(Path('/tmp/nf21/libraries/org/ow2/asm').rglob('9.10.1/*.jar'))


def run(args, label):
    r = subprocess.run([str(a) for a in args], capture_output=True, text=True)
    (build / f'{label}.log').write_text(r.stdout + r.stderr)
    if r.returncode:
        raise SystemExit(label + '\n' + (r.stdout + r.stderr)[-4000:])


run(['javac', '--release', '21', '-proc:none', '-encoding', 'UTF-8', '-cp', cp,
     '-d', build / 'classes', *sorted(SRC.rglob('*.java'))], 'compile')

with zipfile.ZipFile(UPSTREAM) as z:
    files = {n: z.read(n) for n in z.namelist() if not n.endswith('/')}

files.update({p.relative_to(build / 'classes').as_posix(): p.read_bytes()
              for p in (build / 'classes').rglob('*.class')})

run(['javac', '-cp', os.pathsep.join(map(str, asm)), '-d', build / 'tools',
     Path("/tmp/rev/Empirecraft/neoforge/ottoman/tools/Patch.java")], 'patch-compile')


def patch(name, kind):
    src = build / 'in.class'
    out = build / 'out.class'
    src.write_bytes(files[PREFIX + name + '.class'])
    run(['java', '-cp', os.pathsep.join(map(str, [build / 'tools', *asm])),
         'Patch', kind, src, out], f'{kind}-{name.rsplit("/", 1)[-1]}')
    files[PREFIX + name + '.class'] = out.read_bytes()


patch('init/HamzabusOttomanModModItems', 'items')
patch('procedures/OttomanShieldBlockingItemInInventoryTickProcedure', 'noop')

ALIAS = {'hamzabus_ottoman_mod:steel_ingot': 'tfc:metal/ingot/steel',
         'hamzabus_ottoman_mod:steel_nugget': 'empirecraft_armory:steel_nugget',
         'hamzabus_ottoman_mod:ottoman_shield_blocking': 'hamzabus_ottoman_mod:ottoman_shield'}
rewritten = 0
for n, raw in list(files.items()):
    if not n.endswith('.json'):
        continue
    text = raw.decode('utf-8', 'ignore')
    new = text
    for a, b in ALIAS.items():
        new = new.replace(a, b)
    if new != text:
        files[n] = new.encode()
        rewritten += 1
print('json rewritten', rewritten)

for n in list(files):
    if n.endswith(('.SF', '.RSA', '.DSA')):
        del files[n]

with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
    for n, raw in sorted(files.items()):
        z.writestr(n, raw)
print('PASS', OUT.name, len(files))
