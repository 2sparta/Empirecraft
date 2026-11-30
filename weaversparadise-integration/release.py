#!/usr/bin/env python3
"""Build both installable jars and update their modpack pins."""
import hashlib
import json
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path
from runpy import run_path

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent
MOD_ID = "weaversparadise"
VERSION = "1.6.4.1-empirecraft.3"
NAME = f"{MOD_ID}-{VERSION}.jar"
PREVIOUS = "weaversparadise-1.6.4.1-empirecraft.2.jar"
UPSTREAM = ROOT / "upstream/weaversparadise_1.6.4.1.jar"


def update_row(path, rows, values):
    data = json.loads(path.read_text())
    row = next(entry for entry in data[rows] if entry["id"] == MOD_ID)
    # Change only this row; preserve other entries and the document's formatting.
    original = json.dumps(row, ensure_ascii=False, indent=2)
    row.update(values)
    updated = json.dumps(row, ensure_ascii=False, indent=2)

    def indent(text):
        return "\n".join(("    " if i else "") + line for i, line in enumerate(text.splitlines()))

    text = path.read_text()
    assert indent(original) in text, f"Unexpected formatting in {path}"
    text = text.replace(indent(original), indent(updated), 1)
    if rows == "modIds":
        integrity = run_path(str(REPO / "ship-cannons/release.py"))["integrity"]
        previous_hash = json.dumps({"integrityHash": data["integrityHash"]})[1:-1]
        current_hash = json.dumps({"integrityHash": integrity(data)})[1:-1]
        assert previous_hash in text, f"Missing ADM checksum in {path}"
        text = text.replace(previous_hash, current_hash, 1)
    path.write_text(text)


def main():
    jar = REPO / "mods" / NAME
    subprocess.run([sys.executable, str(ROOT / "patch_upstream.py"), "--upstream", str(UPSTREAM),
                    "--out", str(jar), *sys.argv[1:]], check=True)
    content = jar.read_bytes()
    sha256 = hashlib.sha256(content).hexdigest()
    for mods in (REPO / "mods", REPO / "server/mods"):
        if mods != jar.parent:
            shutil.copyfile(jar, mods / NAME)
        (mods / (NAME + ".sha256")).write_text(f"{sha256}  {NAME}\n")
        for old in (PREVIOUS, PREVIOUS + ".sha256"):
            (mods / old).unlink(missing_ok=True)

    update_row(REPO / "modpack-lock.json", "mods", {
        "file": NAME, "version": VERSION, "sha256": sha256, "sha512": hashlib.sha512(content).hexdigest(),
        "size": len(content), "git_sha": hashlib.sha1(f"blob {len(content)}\0".encode() + content).hexdigest(),
    })
    update_row(REPO / "server/config/admanticheat/idfile/admanticheat_id_list.json", "modIds",
               {"version": VERSION, "sha256": sha256})

    with zipfile.ZipFile(jar) as archive:
        for lang in ("uk_ua", "ru_ru"):
            path = f"assets/weaversparadise/patchouli_books/weavers_manual/{lang}/entries"
            for file in ("learning_the_basics", "dye_types", "dyeing"):
                name = f"{path}/dyemaking/{file}.json"
                (REPO / "translations/pack" / name).write_bytes(archive.read(name))
            (REPO / "translations/pack" / path / "other/pride_flags.json").unlink(missing_ok=True)


if __name__ == "__main__":
    main()
