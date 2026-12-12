#!/usr/bin/env python3
"""Build the Empirecraft stamina mod for NeoForge 1.21.1."""
import hashlib
import os
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
PACK = Path("/vercel/sandbox/repo/121-neoforge")
NEOFORGE = ROOT.parent
NAME = "empirecraft-stamina-1.4.5.jar"


def build(output):
    universal = NEOFORGE / "libs/neoforge-21.1.268-universal.jar"
    classpath = os.pathsep.join([
        (NEOFORGE / "build/classpath.txt").read_text().strip(),
        str(NEOFORGE / "libs/neoforge-21.1.268-merged.jar"), str(universal),
        *(str(jar) for jar in sorted((NEOFORGE / "libs").glob("*.jar"))),
        str(PACK / "mods/voicechat-neoforge-1.21.1-2.6.27.jar"),
    ])
    sources = sorted(str(path) for path in (ROOT / "src/main/java").rglob("*.java"))
    with tempfile.TemporaryDirectory(prefix="stamina-") as scratch:
        classes = Path(scratch)
        subprocess.run(["javac", "--release", "21", "-proc:none", "-implicit:none", "-cp", classpath,
                        "-d", classes, *sources], check=True)
        payload = {path.relative_to(classes).as_posix(): path.read_bytes() for path in (classes / "ua").rglob("*.class")}
    for path in (ROOT / "src/main/resources").rglob("*"):
        if path.is_file():
            payload[path.relative_to(ROOT / "src/main/resources").as_posix()] = path.read_bytes()
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as jar:
        for name, content in sorted(payload.items()):
            info = zipfile.ZipInfo(name, (2026, 12, 5, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            jar.writestr(info, content)
    content = output.read_bytes()
    return hashlib.sha256(content).hexdigest(), len(content)


if __name__ == "__main__":
    target = PACK / "mods" / NAME
    digest, size = build(target)
    print(f"{NAME}: {size} bytes, sha256 {digest}")
