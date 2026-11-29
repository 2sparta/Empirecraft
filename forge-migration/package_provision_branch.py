import hashlib
import json
import runpy
import shutil
import time
import tomllib
import zipfile
from pathlib import Path

def save(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

def sha(data):
    return hashlib.sha256(data).hexdigest()

entries = [
    ("empirecraft_towny", Path("work/forge-migration/empirecraft-towny-forge-0.6.0.jar"), ["server"]),
    ("empirecraft_town_menus", Path("town-menus/build/libs/empirecraft-town-menus-1.2.0.jar"), ["client", "server"]),
]
lock_path = Path("modpack-lock.json")
release_path = Path("validation/installed-releases-2026-11-01.json")
adm_path = Path("server/config/admanticheat/idfile/admanticheat_id_list.json")
lock = json.loads(lock_path.read_text())
manifest = json.loads(release_path.read_text())
adm = json.loads(adm_path.read_text())
integrity = runpy.run_path("ship-cannons/release.py")["integrity"]
assert integrity(adm) == adm["integrityHash"]
assert sum(row["id"] == "empirecraft_town_menus" for row in lock["mods"]) == 1
assert sum(row["id"] == "empirecraft_towny" for row in lock["mods"]) == 1
for mod_id, built, sides in entries:
    raw = built.read_bytes()
    with zipfile.ZipFile(built) as archive:
        assert archive.testzip() is None
        meta = tomllib.loads(archive.read("META-INF/mods.toml").decode())["mods"]
        assert len(meta) == 1 and meta[0]["modId"] == mod_id
    version = meta[0]["version"]
    row = next((x for x in lock["mods"] if x["id"] == mod_id), None)
    if row is None:
        row = dict(id=mod_id, source="local:town-menus", added=True, updated=True)
        lock["mods"].append(row)
        lock["updated_mod_count"] += 1
        lock["client_jar_count"] += 1
        lock["server_jar_count"] += 1
    old_name = row.get("file")
    if old_name and old_name != built.name:
        for side in sides:
            old = Path("mods" if side == "client" else "server/mods") / old_name
            old.unlink()
            old.with_suffix(".jar.sha256").unlink()
    row.update(file=built.name, version=version, sides=sides, sha256=sha(raw),
               sha512=hashlib.sha512(raw).hexdigest(), size=len(raw),
               git_sha=hashlib.sha1(f"blob {len(raw)}\0".encode() + raw).hexdigest())
    destinations = [Path("mods" if side == "client" else "server/mods") / built.name for side in sides]
    for dest in destinations:
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(built, dest)
        dest.with_suffix(".jar.sha256").write_text(f"{row['sha256']}  {built.name}\n", encoding="ascii")
    release = dict(row, artifact=destinations[0].as_posix())
    old = next((x for x in manifest["releases"] if x["id"] == mod_id), None)
    if old is None: manifest["releases"].append(release)
    else: manifest["releases"][manifest["releases"].index(old)] = release
    if "client" in sides:
        existing = [entry for entry in adm["modIds"] if entry["id"] == mod_id]
        assert len(existing) == 1
        existing[0].update(version=version, sha256=row["sha256"], filePresent=True)
    print(mod_id, built.name, sha(raw))

manifest.update({key: lock[key] for key in ("client_jar_count", "server_jar_count")})
adm["lastUpdated"] = int(time.time() * 1000)
adm["integrityHash"] = integrity(adm)
for dest, data in [(lock_path, lock), (release_path, manifest), (adm_path, adm)]:
    save(dest, data)
