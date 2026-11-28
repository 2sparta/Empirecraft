#!/usr/bin/env python3
"""Add the Forge Towny adapters to the pinned pack JARs, keeping all other entries intact."""
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "work/forge-towny-consumers"
LIBS = ROOT / "server/libraries"
BRIDGE = "empirecraft-towny-journeymap-1.14.1.jar"
RULES = "empirecraft-world-rules-1.0.4.jar"
BASE = "36ef833cf5920f38d272bc858449312d60098adf"


def overlay(name, pinned, source, package, rules):
    relative = "server/mods/" + name
    raw = (ROOT / relative).read_bytes()
    if hashlib.sha256(raw).hexdigest() != pinned:
        raw = subprocess.check_output(["git", "show", f"{BASE}:{relative}"], cwd=ROOT)
    assert hashlib.sha256(raw).hexdigest() == pinned, relative
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        original = work / name
        original.write_bytes(raw)
        java = work / source.name
        text = source.read_text()
        for named, srg in rules:
            assert text.count(named) == 1, named
            text = text.replace(named, srg)
        java.write_text(text)
        classes = work / "classes"
        classes.mkdir()
        forge = "forge-1.20.1-47.4.28-server.jar"
        libs = sorted(LIBS.rglob("*.jar"), key=lambda p: (p.name != forge, p.as_posix()))
        subprocess.run(["javac", "--release", "17", "-encoding", "UTF-8", "-proc:none",
                        "-cp", os.pathsep.join(map(str, [original, *libs])), "-d", str(classes), str(java)], check=True)
        updates = {p.relative_to(classes).as_posix(): p.read_bytes() for p in classes.rglob("*.class")}
        prefix = f"{package}/{source.stem}"
        assert prefix + ".class" in updates
        with zipfile.ZipFile(original) as base, zipfile.ZipFile(OUTPUT / name, "w", zipfile.ZIP_DEFLATED) as out:
            assert prefix + ".class" in base.namelist()
            for entry in base.infolist():
                if entry.filename != prefix + ".class" and not entry.filename.startswith(prefix + "$"):
                    out.writestr(entry, base.read(entry))
            for path, data in sorted(updates.items()):
                out.writestr(zipfile.ZipInfo(path), data, zipfile.ZIP_DEFLATED)
        with zipfile.ZipFile(OUTPUT / name) as out:
            assert out.testzip() is None


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    assert (ROOT / "mods" / BRIDGE).read_bytes() == (ROOT / "server/mods" / BRIDGE).read_bytes()
    map_package = "ua/empirecraft/townymap"
    rules_package = "ua/empirecraft/worldrules"
    overlay(BRIDGE, "71deb99fa5da9981959559fe825d08bbc4fa9bb7214749a2801cc6e983ab38c6",
            ROOT / "bridge/src/main/java" / map_package / "TownyAccess.java", map_package,
            [("level.dimension().location()", "level.m_46472_().m_135782_()")])
    overlay(RULES, "59610923596104cb6bd4d8cc12a3ee726544f2b1cb9ee701d41a3df0e0abc9d5",
            ROOT / "world-rules/src/main/java" / rules_package / "TownyWilderness.java", rules_package, [])


if __name__ == "__main__":
    main()
