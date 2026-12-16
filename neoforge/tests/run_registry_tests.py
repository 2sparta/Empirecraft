#!/usr/bin/env python3
"""Compile and run the registry rule tests (pure Java: catalog, rules, ledger, bandit names).

usage: python3 neoforge/tests/run_registry_tests.py [--registry JAR]
Needs neoforge/build/classpath.txt (python3 neoforge/sdk.py --local) for Gson. Defaults to the
registry jar installed in server/mods, so CI checks exactly what the server will load.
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
    parser.add_argument("--registry", type=Path)
    options = parser.parse_args()
    registry = options.registry
    if registry is None:
        found = sorted(MODS.glob("empirecraft-registry-*.jar"))
        if not found:
            sys.exit("no empirecraft-registry-*.jar in server/mods")
        registry = found[-1]
    base = (NEOFORGE / "build" / "classpath.txt").read_text()
    out = NEOFORGE / "build" / "registry-tests"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    classpath = os.pathsep.join([str(out), str(registry), base])
    sources = sorted(str(p) for p in (HERE / "registry").rglob("*.java"))
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "--release", "21", "-d", str(out),
                    "-cp", classpath, *sources], check=True)
    result = subprocess.run(["java", "-cp", classpath, "ua.empirecraft.registry.core.RegistryRulesTest"],
                            text=True, capture_output=True)
    print(result.stdout.strip(), result.stderr.strip(), sep="\n")
    print(f"registry={registry.name}")
    sys.exit(result.returncode)


if __name__ == "__main__":
    main()
