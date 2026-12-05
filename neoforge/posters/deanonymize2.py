"""Map SRG ids in the decompiled create-posters sources to mojmap names (unique ids only)."""
import pathlib
import re
from collections import defaultdict

BASE = pathlib.Path('/tmp/rev/Empirecraft/sails/build')
SRC = pathlib.Path('/tmp/rev/Empirecraft/neoforge/posters/src/main/java')

tsrg = {}
cur = None
for line in (BASE / 'joined.tsrg').read_text().splitlines():
    if not line.strip() or line.startswith('tsrg2'):
        continue
    if not line.startswith('\t'):
        cur = line.split()[0]
        tsrg.setdefault(cur, [])
    else:
        p = line.strip().split()
        if len(p) >= 4:
            tsrg[cur].append((p[0], p[2]))
        elif len(p) == 3:
            tsrg[cur].append((p[0], p[1]))

moj_class, moj_member = {}, {}
cur = None
for line in (BASE / 'client-mappings.txt').read_text().splitlines():
    if not line or line.startswith('#'):
        continue
    if not line.startswith(' '):
        m = re.match(r'^(\S+) -> (\S+):$', line)
        if m:
            cur = m.group(2)
    else:
        m = re.match(r'^\s+(?:\d+:\d+:)?\S+ (\S+) -> (\S+)$', line)
        if m:
            moj_member[(cur, m.group(2))] = m.group(1).split('(')[0]

names = defaultdict(set)
for obf, members in tsrg.items():
    for obf_m, srg_m in members:
        n = moj_member.get((obf, obf_m))
        if n:
            names[srg_m].add(n)

table = {k: next(iter(v)) for k, v in names.items() if len(v) == 1}

changed = 0
for p in SRC.rglob('*.java'):
    s = p.read_text()
    o = s
    s = re.sub(r'\b[mf]_\d+_\b', lambda m: table.get(m.group(0), m.group(0)), s)
    if s != o:
        p.write_text(s)
        changed += 1
left = set()
for p in SRC.rglob('*.java'):
    left |= set(re.findall(r'\b[mf]_\d+_\b', p.read_text()))
print('files', changed, 'unmapped ids', len(left))
