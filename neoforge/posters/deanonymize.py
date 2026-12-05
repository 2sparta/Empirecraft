import pathlib
import re

BASE = pathlib.Path('/tmp/rev/Empirecraft/sails/build')
SRC = pathlib.Path('/tmp/rev/Empirecraft/neoforge/posters/src/main/java')

# tsrg2 (Forge): "obf srg id" class header, "\tobf desc srg id" members.
members = []          # (obf_class, obf_member, srg_member)
cur = None
for line in (BASE / 'joined.tsrg').read_text().splitlines():
    if not line.strip() or line.startswith('tsrg2'):
        continue
    if not line.startswith('\t'):
        parts = line.split()
        cur = parts[0]
    else:
        parts = line.strip().split()
        if len(parts) >= 4:
            members.append((cur, parts[0], parts[2]))
        elif len(parts) == 3:
            members.append((cur, parts[0], parts[1]))

# Official (Mojang) mappings: "mojmap.Class -> obf:" and "  type obfName -> mojName"
moj = {}
cur_obf = None
for line in (BASE / 'client-mappings.txt').read_text().splitlines():
    if not line or line.startswith('#'):
        continue
    if not line.startswith(' '):
        m = re.match(r'^(\S+) -> (\S+):$', line)
        if m:
            cur_obf = m.group(2)
            moj[cur_obf + '#'] = m.group(1)
    else:
        m = re.match(r'^\s+(?:\d+:\d+:)?\S+ (\S+) -> (\S+)$', line)
        if m:
            moj[f'{cur_obf}#{m.group(2)}'] = m.group(1).split('(')[0]

table = {}
for obf_class, obf_member, srg_member in members:
    name = moj.get(f'{obf_class}#{obf_member}')
    if name:
        table[srg_member] = name

print('mapped', len(table), 'of', len(members))

changed = 0
for p in SRC.rglob('*.java'):
    s = p.read_text()
    o = s
    s = re.sub(r'\b[mf]_\d+_\b', lambda m: table.get(m.group(0), m.group(0)), s)
    if s != o:
        p.write_text(s)
        changed += 1
print('files rewritten', changed)
