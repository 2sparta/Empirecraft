#!/usr/bin/env python3
"""Compile and run the cross-mod contract tests against the built jars.

usage: python3 neoforge/tests/run_contract_tests.py [--towns JAR] [--recruits JAR]
Needs neoforge/build/classpath.txt (python3 neoforge/sdk.py --local). Defaults to the jars
installed in server/mods, so CI checks exactly what the server will load.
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


def newest(pattern):
    found = sorted(MODS.glob(pattern))
    if not found:
        sys.exit(f"no {pattern} in server/mods")
    return found[-1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--towns", type=Path)
    parser.add_argument("--recruits", type=Path)
    options = parser.parse_args()
    towns = options.towns or newest("empirecraft-towns-*.jar")
    recruits = options.recruits or newest("townyrecruits-*.jar")
    base = (NEOFORGE / "build" / "classpath.txt").read_text()
    out = NEOFORGE / "build" / "contract-tests"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    classpath = os.pathsep.join([str(out), str(towns), str(recruits), base])
    sources = sorted(str(p) for p in (HERE / "contract").rglob("*.java"))
    # The fixture lives in townyforge's package to reach package-private constructors; the test lives
    # in townyrecruits' package for TownyAccess.parse. --patch-module is not needed on the classpath.
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "--release", "21", "-d", str(out),
                    "-cp", classpath, *sources], check=True)
    result = subprocess.run(["java", "-cp", classpath, "ua.townyrecruits.SnapshotContractTest"],
                            text=True, capture_output=True)
    print(result.stdout.strip(), result.stderr.strip(), sep="\n")
    print(f"towns={towns.name} recruits={recruits.name}")
    sys.exit(result.returncode)


if __name__ == "__main__":
    main()
