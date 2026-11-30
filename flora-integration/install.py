#!/usr/bin/env python3
"""Install both pack jars and update the modpack and ADM inventories."""
import argparse
import hashlib
import json
import shutil
import subprocess
import sys
from pathlib import Path
from runpy import run_path

from build import NAME, REPO, VERSION, build


def install(upstream, jdk):
    for folder in ("mods", "server/mods"):
        (REPO / folder).mkdir(exist_ok=True, parents=True)
    jar = REPO / "mods" / NAME
    build(upstream, jar, jdk)
    shutil.copyfile(jar, REPO / "server/mods" / NAME)
    content = jar.read_bytes()
    checksum = hashlib.sha256(content).hexdigest()
    for folder in ("mods", "server/mods"):
        (REPO / folder / (NAME + ".sha256")).write_text(f"{checksum}  {NAME}\n")

    subprocess.run([sys.executable, str(REPO / "weaversparadise-integration/release.py"), "--jdk", str(jdk)],
                   check=True, cwd=REPO)

    id_ = "floraexpansion"
    path = REPO / "modpack-lock.json"
    lock = json.loads(path.read_text())
    rows = lock["mods"]
    previously_installed = any(row["id"] == id_ for row in rows)
    rows[:] = [row for row in rows if row["id"] != id_]
    rows.append(dict(id=id_, file=NAME, version=VERSION, sides=["client", "server"],
                     sha256=checksum, sha512=hashlib.sha512(content).hexdigest(), size=len(content),
                     git_sha=hashlib.sha1(f"blob {len(content)}\0".encode() + content).hexdigest(),
                     source="local:flora-integration", updated=True))
    if not previously_installed:
        for side in ("client", "server"):
            lock[side + "_jar_count"] += 1
    lock["updated_mod_count"] = sum(bool(row.get("updated")) for row in rows)
    path.write_text(json.dumps(lock, ensure_ascii=False, indent=2) + "\n")

    adm_path = REPO / "server/config/admanticheat/idfile/admanticheat_id_list.json"
    adm = json.loads(adm_path.read_text())
    adm["modIds"] = [row for row in adm["modIds"] if row["id"] != id_]
    adm["modIds"].append(dict(id=id_, version=VERSION, sha256=checksum, filePresent=True))
    adm["integrityHash"] = run_path(str(REPO / "ship-cannons/release.py"))["integrity"](adm)
    adm_path.write_text(json.dumps(adm, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("upstream", type=Path)
    parser.add_argument("--jdk", type=Path, required=True)
    args = parser.parse_args()
    install(args.upstream.resolve(), args.jdk.resolve())
