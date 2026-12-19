#!/usr/bin/env python3
"""Compile and run the town stats ledger tests (pure Java: grants, daily accrual, spending, limits, schema).

usage: python3 neoforge/tests/run_stats_tests.py [--towns JAR]
Needs neoforge/build/classpath.txt (python3 neoforge/sdk.py --local) for Gson. Defaults to the
towns jar installed in server/mods, so CI checks exactly what the server will load.
"""
import argparse
import os
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
NEOFORGE = HERE.parent
MODS = NEOFORGE.parent / "server" / "mods"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--towns", type=Path)
    options = parser.parse_args()
    towns = options.towns
    if towns is None:
        found = sorted(MODS.glob("empirecraft-towns-*.jar"))
        if not found:
            sys.exit("no empirecraft-towns-*.jar in server/mods")
        towns = found[-1]
    base = (NEOFORGE / "build" / "classpath.txt").read_text()
    out = NEOFORGE / "build" / "stats-tests"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    classpath = os.pathsep.join([str(out), str(towns), base])
    sources = sorted(str(p) for p in (HERE / "stats").rglob("*.java"))
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "--release", "21", "-d", str(out),
                    "-cp", classpath, *sources], check=True)
    result = subprocess.run(["java", "-cp", classpath, "ua.empirecraft.townyforge.stats.StatsBookTest"],
                            text=True, capture_output=True)
    print(result.stdout.strip(), result.stderr.strip(), sep="\n")
    print(f"towns={towns.name}")
    sys.exit(result.returncode)


if __name__ == "__main__":
    main()
