#!/usr/bin/env python3
"""Run the station and translation precedence checks on Forge 1.20.1."""
import argparse
import os
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent
LIBRARIES = REPO / "server/libraries"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--with-flora", action="store_true")
    parser.add_argument("--tfc-jar", type=Path, help="Use an upstream TFC jar for the standalone integration probe")
    parser.add_argument("--jdk", type=Path, help="JDK 17 directory")
    args = parser.parse_args()
    jdk = args.jdk or (Path(os.environ["JAVA_HOME"]) if "JAVA_HOME" in os.environ else None)

    def tool(name):
        return str(jdk.resolve() / "bin" / name) if jdk else name

    with tempfile.TemporaryDirectory(prefix="weavers-forge-") as directory:
        work = Path(directory)
        mods = work / "mods"
        mods.mkdir()
        (work / "libraries").symlink_to(LIBRARIES, target_is_directory=True)
        (work / "eula.txt").write_text("eula=true\n")
        (work / "server.properties").write_text(
            "online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\n"
            "generate-structures=false\nview-distance=2\nsimulation-distance=2\nlevel-type=minecraft:flat\n"
            'generator-settings={"layers":[{"block":"minecraft:stone","height":64}],"biome":"minecraft:plains"}\n'
        )
        patterns = ("weaversparadise-*-empirecraft.3.jar", "curios-forge-*.jar", "vortylib-forge-*.jar",
                    "Patchouli-*-FORGE.jar", "gardentrails-forge-*.jar")
        if args.with_flora:
            patterns += ("floraexpansion-*.jar",)
            tfc = args.tfc_jar.resolve() if args.tfc_jar else next((REPO / "server/mods").glob("TerraFirmaCraft-Forge-*.jar"))
            (mods / tfc.name).symlink_to(tfc)
            if not args.tfc_jar:
                patterns += (
                    "empirecraft-seasonal-leaves-*.jar", "empirecraft-calendar-*.jar",
                    "moonlight-*.jar", "supplementaries-*.jar", "empirecraft-no-end-*.jar",
                    "SereneSeasons-*.jar", "GlitchCore-*.jar",
                    "empirecraft-tfc-integration-*.jar", "naturalist-*.jar", "geckolib-*.jar",
                    "tfc_muskets-*.jar", "*Epic*Knight*.jar", "legendarysurvivaloverhaul-*.jar",
                    "empirecraft-equine-*.jar", "DragNs_*.jar", "create-1*.jar",
                    "BrewinAndChewin-*.jar", "letsdo-vinery-*.jar",
                )
        for pattern in patterns:
            file = next((REPO / "server/mods").glob(pattern))
            (mods / file.name).symlink_to(file)
        with zipfile.ZipFile(REPO / "pack-fixes/inputs/Empirecraft-Translations-uk-ru-1.2.0.zip") as archive:
            for path in archive.namelist():
                if path == "pack.mcmeta" or (path.startswith("assets/weaversparadise/") and path.endswith(".json")):
                    archive.extract(path, work / "legacy-translations")

        classes = work / "classes"
        metadata = classes / "META-INF"
        metadata.mkdir(parents=True)
        shutil.copyfile(ROOT / "test/mods.toml", metadata / "mods.toml")
        (classes / "pack.mcmeta").write_text('{"pack":{"description":"Station probe","pack_format":15}}\n')
        classpath = os.pathsep.join(map(str, [
            *mods.glob("*.jar"),
            *[jar for jar in LIBRARIES.rglob("*.jar")
              if not jar.name.endswith(("-slim.jar", "-unpacked.jar"))],
        ]))
        subprocess.run([tool("javac"), "--release", "17", "-proc:none", "-classpath", classpath, "-d",
                        str(classes), str(ROOT / "test/StationProbe.java")], check=True)
        subprocess.run([tool("jar"), "--create", "--file", str(mods / "stationprobe.jar"),
                        "-C", str(classes), "."], check=True)

        argfile = LIBRARIES / "net/minecraftforge/forge/1.20.1-47.4.28/unix_args.txt"
        log = work / "server.log"
        with log.open("w") as stdout:
            result = subprocess.run([tool("java"), "-XX:ActiveProcessorCount=2", "-Xmx2G", "@" + str(argfile),
                                     "nogui"], cwd=work, stdin=subprocess.DEVNULL,
                                    stdout=stdout, stderr=subprocess.STDOUT, timeout=180)
        output = log.read_text(errors="replace")
        errors = [line for line in output.splitlines()
                  if "ERROR" in line and any(name in line for name in ("floraexpansion", "linen", "SeasonalLitter"))]
        if errors:
            raise SystemExit(output[-30000:])
        marker = next((line for line in output.splitlines() if line.startswith("WEAVERS_PROBE_PASS")), None)
        if result.returncode or not marker:
            raise SystemExit("\n".join(output.splitlines()[-70:]))
        print(marker)


if __name__ == "__main__":
    main()
