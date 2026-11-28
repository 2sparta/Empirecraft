"""Start the shipped Towny JAR on the shipped Forge runtime in an isolated world."""

import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
SERVER = ROOT / "server"
TOWNY = "empirecraft-towny-forge-0.6.0.jar"


def main():
    with tempfile.TemporaryDirectory(prefix="empirecraft-towny-smoke-") as tmp:
        work = Path(tmp)
        (work / "libraries").symlink_to(SERVER / "libraries", target_is_directory=True)
        shutil.copyfile(SERVER / "unix_args.txt", work / "forge-args.txt")
        (work / "mods").mkdir()
        shutil.copyfile(SERVER / "mods" / TOWNY, work / "mods" / TOWNY)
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
                output, _ = server.communicate("town list\nt list\nnation list\nstop\n", timeout=120)
            except subprocess.TimeoutExpired:
                server.kill()
                output, _ = server.communicate()
                raise AssertionError(output[-12000:]) from None
            if (server.returncode != 0 or output.count("Міста •") != 2 or "Нації •" not in output
                    or "Empirecraft Feudal Forge ready" not in output
                    or not (work / "smoke-world/empirecraft/towny-state.json").is_file()):
                raise AssertionError(output[-16000:])
            print("PASS installed Forge Towny registers /town, /t and /nation; Feudal and the Towny store start")


if __name__ == "__main__":
    main()
