#!/usr/bin/env python3
"""Start Forge with the installed Garden Trails release and run registry and recipe checks."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from release import NAME, REPO, ROOT


def smoke(jdk):
    libraries = REPO / "server/libraries"
    jar = REPO / "server/mods" / NAME
    forge = libraries / "net/minecraftforge/forge/1.20.1-47.4.28"

    def tool(name):
        return jdk / "bin" / name

    with TemporaryDirectory(prefix="garden-forge-") as scratch:
        run = Path(scratch)
        mods = run / "mods"
        mods.mkdir()
        (mods / jar.name).symlink_to(jar)
        (run / "libraries").symlink_to(libraries, target_is_directory=True)
        (run / "eula.txt").write_text("eula=true\n")
        (run / "server.properties").write_text(
            "online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\n"
            "generate-structures=false\nview-distance=2\nsimulation-distance=2\nlevel-type=minecraft:flat\n"
        )
        classes = run / "classes"
        meta = classes / "META-INF"
        meta.mkdir(parents=True)
        (meta / "mods.toml").write_text(
            'modLoader="javafml"\nloaderVersion="[47,)"\nlicense="MIT"\n'
            '[[mods]]\nmodId="gardenprobe"\nversion="1.0"\n'
        )
        (classes / "pack.mcmeta").write_text('{"pack":{"description":"Garden Trails probe","pack_format":15}}\n')
        compile_jars = [jar, *sorted(forge.glob("*.jar"))]
        compile_jars.extend(file for file in sorted(libraries.rglob("*.jar"))
                            if "1.20.1-47.4.23" not in file.parts
                            and file.parent != forge and not file.name.endswith(("-slim.jar", "-unpacked.jar")))
        classpath = os.pathsep.join(map(str, compile_jars))
        subprocess.run([tool("javac"), "--release", "17", "-proc:none", "-cp", classpath,
                        "-d", classes, ROOT / "test/GardenProbe.java"], check=True)
        subprocess.run([tool("jar"), "--create", "--file", mods / "gardenprobe.jar", "-C", classes, "."], check=True)
        args = forge / "unix_args.txt"
        with (run / "server.log").open("w") as log:
            result = subprocess.run([tool("java"), "-XX:ActiveProcessorCount=2", "-Xmx2G", "@" + str(args), "nogui"],
                                    cwd=run, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT, timeout=180)
        log = (run / "server.log").read_text(errors="replace")
        marker = next((line for line in log.splitlines() if line.startswith("GARDEN_PROBE_PASS")), None)
        errors = [line for line in log.splitlines() if "ERROR" in line and "gardentrails" in line]
        if result.returncode or not marker or errors:
            raise SystemExit("\n".join([*errors, *log.splitlines()[-100:]]))
        print(marker)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jdk", type=Path, required=True)
    smoke(parser.parse_args().jdk.resolve())
