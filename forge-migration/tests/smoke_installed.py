"""Start the shipped Towny JAR on the shipped Forge runtime in an isolated world."""

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
SERVER = ROOT / "server"
MODS = (
    "empirecraft-towny-forge-0.6.0.jar",
    "empirecraft-towny-journeymap-1.14.1.jar",
    "journeymap-forge-1.20.1-6.0.7.jar",
    "empirecraft-world-rules-1.0.4.jar",
    "combatlog-2.8.4-forge+1.20.1.jar",
    "empirecraft-no-end-1.0.2.jar",
    "valkyrienskies-120-2.4.11-empirecraft.1.jar",
    "kotlinforforge-4.12.0-all (1).jar",
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--towny", type=Path)
    parser.add_argument("--menus", type=Path)
    args = parser.parse_args()
    if (args.towny is None) != (args.menus is None):
        parser.error("Pass both --towny and --menus to verify the native menu build.")
    mods = (args.towny, args.menus) if args.menus else tuple(SERVER / "mods" / mod for mod in MODS)
    with tempfile.TemporaryDirectory(prefix="empirecraft-towny-smoke-") as tmp:
        work = Path(tmp)
        (work / "libraries").symlink_to(SERVER / "libraries", target_is_directory=True)
        shutil.copyfile(SERVER / "unix_args.txt", work / "forge-args.txt")
        (work / "mods").mkdir()
        for mod in mods:
            shutil.copyfile(mod, work / "mods" / mod.name)
        if not args.menus:
            (work / "config").mkdir()
            config = "empirecraft_world_rules-common.toml"
            shutil.copyfile(SERVER / "config" / config, work / "config" / config)
        (work / "eula.txt").write_text("eula=true\n")
        (work / "server.properties").write_text(
            "server-ip=127.0.0.1\nserver-port=0\nonline-mode=true\n"
            "level-name=smoke-world\nlevel-type=minecraft:flat\nview-distance=2\nsimulation-distance=2\n"
        )
        with subprocess.Popen(
            ["java", "-Xmx2G", "-XX:ActiveProcessorCount=2", "@forge-args.txt", "nogui"],
            cwd=work, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace",
            env={**os.environ, "NO_COLOR": "1"},
        ) as server:
            try:
                # Minecraft's console starts reading stdin before server startup ends.
                commands = "town list\nt list\nnation list\n"
                if args.menus:
                    commands += "help guild\nhelp town provisions\nhelp town provishion\nt provisions\nt provishion\n"
                output, _ = server.communicate(commands + "stop\n", timeout=120)
            except subprocess.TimeoutExpired:
                server.kill()
                output, _ = server.communicate()
                raise AssertionError(output[-12000:]) from None
            if (server.returncode != 0 or output.count("Міста •") != 2 or "Нації •" not in output
                    or "Empirecraft Feudal Forge ready" not in output
                    or args.menus and (not all(command in output for command in ("/guild", "/town provisions", "/town provishion"))
                                      or output.count("A player is required to run this command here") != 2)
                    or "Towny bridge could not read Towny" in output
                    or "Natural renewal paused: claim status is unavailable" in output
                    or not (work / "smoke-world/empirecraft/towny-state.json").is_file()):
                raise AssertionError(output[-16000:])
            print("PASS /guild, /t provisions and Towny commands with both release JARs" if args.menus
                  else "PASS /town, /t and /nation on Forge with JourneyMap and World Rules installed")


if __name__ == "__main__":
    main()
