import hashlib
import json
from pathlib import Path
import runpy
import shutil
import zipfile

builder = runpy.run_path('pack-fixes/build.py')
integrity = runpy.run_path('ship-cannons/release.py')['integrity']
jar_name = builder['NAME']
archives = [Path(folder) / jar_name for folder in ('pack-fixes/dist', 'mods', 'server/mods')]
zip_name = 'Empirecraft-Translations-uk-ru-1.2.0.zip'
source = Path('pack-fixes/inputs') / zip_name
result = Path('translations/dist') / zip_name
digest = lambda data: hashlib.sha256(data).hexdigest()
old_zip_hash = digest(source.read_bytes())
old = archives[0].read_bytes()
assert all(path.read_bytes() == old for path in archives)
name = 'assets/empirecraft_client_debug/lang/ru_ru.json'
with zipfile.ZipFile(source) as a, zipfile.ZipFile(result) as b:
    old_assets = {entry for entry in a.namelist() if entry.startswith('assets/')}
    new_assets = {entry for entry in b.namelist() if entry.startswith('assets/')}
    assert new_assets - old_assets == {name}
    assert all(a.read(entry) == b.read(entry) for entry in old_assets)
    raw = b.read(name)
    assert len(json.loads(raw)) == 10
with zipfile.ZipFile(archives[0]) as jar:
    original = {entry: jar.read(entry) for entry in jar.namelist()}
target = 'builtin/translations/' + name
assert target not in original
builder['archive'](archives[0], original | {target: raw})
with zipfile.ZipFile(archives[0]) as jar:
    assert jar.testzip() is None and len(jar.namelist()) == len(original) + 1
    assert jar.read(target) == raw and all(jar.read(entry) == data for entry, data in original.items())
for path in archives[1:]:
    shutil.copyfile(archives[0], path)
shutil.copyfile(result, source)
for path in [source, *archives]:
    path.with_suffix(path.suffix + '.sha256').write_text(f'{digest(path.read_bytes())}  {path.name}\n')
build_script = Path('pack-fixes/build.py')
text = build_script.read_text()
assert text.count(old_zip_hash) == 1
build_script.write_text(text.replace(old_zip_hash, digest(result.read_bytes())))
jar = archives[0].read_bytes()
for path, key in [
    (Path('modpack-lock.json'), 'mods'),
    (Path('validation/installed-releases-2026-11-01.json'), 'releases'),
    (Path('server/config/admanticheat/idfile/admanticheat_id_list.json'), 'modIds'),
]:
    data = json.loads(path.read_text())
    rows = [row for row in data[key] if row['id'] == 'empirecraft_pack_fixes']
    assert len(rows) == 1 and rows[0]['sha256'] == digest(old), path
    if key == 'modIds':
        assert data['integrityHash'] == integrity(data)
    row = rows[0]
    row['sha256'] = digest(jar)
    if key == 'modIds':
        data['integrityHash'] = integrity(data)
    else:
        row.update(
            sha512=hashlib.sha512(jar).hexdigest(), size=len(jar),
            git_sha=hashlib.sha1(f'blob {len(jar)}\0'.encode() + jar).hexdigest(),
        )
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')
print('PACK_TRANSLATIONS_PASS', jar_name, digest(jar))
