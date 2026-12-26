#!/usr/bin/env python3
"""Apply the mixins of our own jars to the real classes of the pack, client ones included, without a game.

usage: python3 neoforge/tests/run_mixin_tests.py [--jar JAR ...]
Needs neoforge/build/classpath.txt (python3 neoforge/sdk.py --local). Defaults to every
empirecraft-*/townyrecruits-* jar in server/mods. Minecraft's own client classes are not in the
repository, so mixins into them are listed as SKIP: only a real client can check those.
"""
import argparse
import os
import shutil
import subprocess
import sys
import tomllib
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
NEOFORGE = HERE.parent
MODS = NEOFORGE.parent / "server" / "mods"


def configs(jar):
    with zipfile.ZipFile(jar) as z:
        if "META-INF/neoforge.mods.toml" not in z.namelist():
            return []
        toml = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
        found = [m["config"] for m in toml.get("mixins", [])]
        manifest = z.read("META-INF/MANIFEST.MF").decode() if "META-INF/MANIFEST.MF" in z.namelist() else ""
        for line in manifest.splitlines():  # townyrecruits names its config here
            if line.startswith("MixinConfigs:"):
                found += [c for c in line.split(":", 1)[1].strip().split(",") if c not in found]
        return found


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", type=Path, action="append")
    options = parser.parse_args()
    jars = options.jar or sorted([*MODS.glob("empirecraft-*.jar"), *MODS.glob("townyrecruits-*.jar")])
    jars = [j.resolve() for j in jars]
    out = NEOFORGE / "build" / "mixin-tests"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    base = (NEOFORGE / "build" / "classpath.txt").read_text()
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "--release", "21", "-d", str(out), "-cp", base,
                    *map(str, sorted((HERE / "mixins").rglob("*.java")))], check=True)
    shutil.copytree(HERE / "mixins" / "META-INF", out / "META-INF")
    # Create's classes extend those of Ponder and Catnip, which it carries inside.
    nested = []
    for create in MODS.glob("create-1.21.1-*.jar"):
        with zipfile.ZipFile(create) as z:
            for name in z.namelist():
                if name.startswith("META-INF/jarjar/ponder") and name.endswith(".jar"):
                    nested.append(out / Path(name).name)
                    nested[-1].write_bytes(z.read(name))
    # The jars under test first: they may be newer than the ones already in the pack.
    classpath = os.pathsep.join([str(out), *map(str, jars), base, *map(str, sorted(MODS.glob("*.jar"))), *map(str, nested)])
    args = out / "java.args"
    args.write_text(f'-cp "{classpath}"\n')
    named = [f"{j}={','.join(found)}" for j in jars if (found := configs(j))]
    sys.exit(subprocess.run(["java", f"@{args}", "ua.empirecraft.mixintest.Main", *named]).returncode)


if __name__ == "__main__":
    main()
