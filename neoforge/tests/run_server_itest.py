#!/usr/bin/env python3
"""Boot a throwaway copy of server/ with the jars under test plus the in-game test mod, twice.

usage: python3 neoforge/tests/run_server_itest.py [--jar PATH ...] [--keep DIR] [--timeout SEC]

Boot 1 plays the scenario in neoforge/tests/ingame (fake players, real commands, real chest menu).
Boot 2 checks that what boot 1 saved is still there. Each --jar replaces the jar of the same name
prefix in mods/ (for example empirecraft-towns-1.3.0.jar replaces empirecraft-towns-*.jar).
Without --jar the copy keeps server/mods as it is. Needs Java 21 and about 7 GB of memory.
Prints ITEST_PASS or ITEST_FAIL; exit code 0 only when both boots pass.
"""
import argparse
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
NEOFORGE = HERE.parent
SERVER = NEOFORGE.parent / "server"
SKIP = {"world", "logs", "crash-reports", "debug", "itest-phase1.done"}


def prepare(target, jars):
    shutil.copytree(SERVER, target, ignore=lambda d, names: [n for n in names if Path(d) == SERVER and n in SKIP])
    # unix_args.txt in the repository is written with Windows separators; the copy is for Linux.
    args = target / "unix_args.txt"
    args.write_text(args.read_text().replace(";", ":"))
    mods = target / "mods"
    for jar in jars:
        prefix = re.match(r"(.+?)-\d", jar.name).group(1)
        for old in list(mods.glob(prefix + "-*.jar")) + list(mods.glob(prefix + "-*.jar.sha256")):
            old.unlink()
        shutil.copy2(jar, mods / jar.name)
    itest = NEOFORGE / "dist" / "empirecraft-itest.jar"
    if not itest.exists():
        sys.exit("build the test mod first: python3 neoforge/build.py neoforge/tests/ingame")
    shutil.copy2(itest, mods / itest.name)


def boot(target, timeout, label):
    log = target / f"itest-{label}.out"
    with open(log, "w") as out:
        try:
            subprocess.run(["java", "-Xms2G", "-Xmx7G", "@unix_args.txt", "nogui"], cwd=target, stdout=out,
                           stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, timeout=timeout)
        except subprocess.TimeoutExpired:
            print(f"{label}: timed out after {timeout}s")
    text = (target / "logs" / "latest.log").read_text(errors="replace") if (target / "logs" / "latest.log").exists() else ""
    for line in text.splitlines():
        if "EmpireCraft/itest" in line and ("ITEST_" in line or " ok " in line or "FAIL" in line):
            print(f"{label}: {line.split(']: ', 1)[-1]}")
    if "ITEST_PASS" in text:
        return True
    if "ITEST_FAIL" not in text:
        print(f"{label}: no verdict; last lines of {log}:")
        print("\n".join(log.read_text(errors="replace").splitlines()[-25:]))
    return False


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", type=Path, action="append", default=[])
    parser.add_argument("--keep", type=Path, help="run in this directory and leave it for inspection")
    parser.add_argument("--timeout", type=int, default=600)
    options = parser.parse_args()
    target = options.keep or Path(tempfile.mkdtemp(prefix="empirecraft-itest-")) / "server"
    if target.exists():
        shutil.rmtree(target)
    prepare(target, [j.resolve() for j in options.jar])
    ok = boot(target, options.timeout, "boot1") and boot(target, options.timeout, "boot2")
    print("ITEST_PASS" if ok else "ITEST_FAIL", f"dir={target}")
    if ok and not options.keep:
        shutil.rmtree(target.parent, ignore_errors=True)
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
