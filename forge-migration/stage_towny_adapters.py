"""Stage and verify the two Forge Towny adapters in the Empirecraft pack."""

import hashlib
import json
from pathlib import Path
import runpy
import time
import zipfile

from build_towny_consumers import BRIDGE, OUTPUT, ROOT, RULES

LOCK = ROOT / "modpack-lock.json"
RELEASES = ROOT / "validation/installed-releases-2026-11-01.json"
ADM = ROOT / "server/config/admanticheat/idfile/admanticheat_id_list.json"


def save(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def verify_overlay(original, rebuilt, adapter):
    with zipfile.ZipFile(original) as base, zipfile.ZipFile(rebuilt) as patched:
        assert patched.testzip() is None
        def unchanged(jar):
            return {name for name in jar.namelist()
                    if name != adapter + ".class" and not name.startswith(adapter + "$")}
        assert unchanged(base) == unchanged(patched), rebuilt
        for name in unchanged(base):
            assert base.read(name) == patched.read(name), name
        assert b"ua.empirecraft.townyforge.TownyForge" in patched.read(adapter + ".class"), adapter


def update_archive(id_, filename, adapter, sides, lock, releases):
    installed = ROOT / "server/mods" / filename
    rebuilt = OUTPUT / filename
    verify_overlay(installed, rebuilt, adapter)
    old = installed.read_bytes()
    raw = rebuilt.read_bytes()
    digest = hashlib.sha256(raw).hexdigest()
    info = {
        "size": len(raw), "sha256": digest, "sha512": hashlib.sha512(raw).hexdigest(),
        "git_sha": hashlib.sha1(f"blob {len(raw)}\0".encode() + raw).hexdigest(),
    }
    for rows in [lock["mods"], releases["releases"]]:
        row = next(row for row in rows if row["id"] == id_)
        assert row["file"] == filename and row["sides"] == sides, row
        assert row["sha256"] == hashlib.sha256(old).hexdigest(), row
        row.update(info)
    for folder in (["mods", "server/mods"] if sides == ["client", "server"] else ["server/mods"]):
        path = ROOT / folder / filename
        assert path.read_bytes() == old, path
        path.write_bytes(raw)
        path.with_suffix(".jar.sha256").write_text(f"{digest}  {filename}\n", encoding="utf-8")
    print(filename, digest)
    return digest


def main():
    lock, releases, adm = (json.loads(path.read_text(encoding="utf-8")) for path in (LOCK, RELEASES, ADM))
    integrity = runpy.run_path(ROOT / "ship-cannons/release.py")["integrity"]
    assert adm["integrityHash"] == integrity(adm)
    digest = update_archive("empirecraft_townymap", BRIDGE, "ua/empirecraft/townymap/TownyAccess",
                            ["client", "server"], lock, releases)
    update_archive("empirecraft_world_rules", RULES, "ua/empirecraft/worldrules/TownyWilderness",
                   ["server"], lock, releases)
    next(row for row in adm["modIds"] if row["id"] == "empirecraft_townymap")["sha256"] = digest
    adm["lastUpdated"] = int(time.time() * 1000)
    adm["integrityHash"] = integrity(adm)
    for path, data in ((LOCK, lock), (RELEASES, releases), (ADM, adm)):
        save(path, data)
    print("PASS server/client parity and Forge adapter pack metadata")


if __name__ == "__main__":
    main()
