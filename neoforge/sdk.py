#!/usr/bin/env python3
"""Prepare a compile-only NeoForge 21.1 SDK.

Downloads the NeoForge installer, unpacks the server distribution and writes
`build/classpath.txt` — a single classpath that exposes Minecraft 1.21.1 with
official (mojmap) names plus the NeoForge and FancyModLoader APIs. No Gradle,
no network after the first run.

usage: python3 sdk.py [--version 21.1.268] [--dir work/nf]
"""
import argparse
import os
import subprocess
import sys
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge"


def proxy_args():
    """Installers honour these; the workspace reaches the internet through a proxy."""
    args = []
    for key, prop in (("HTTPS_PROXY", "https"), ("HTTP_PROXY", "http")):
        url = os.environ.get(key) or os.environ.get(key.lower())
        if not url:
            continue
        rest = url.split("://", 1)[-1].split("@")[-1]
        host, _, port = rest.partition(":")
        args += [f"-D{prop}.proxyHost={host}", f"-D{prop}.proxyPort={port or '80'}"]
    return args


def fetch(url, target):
    if target.exists() and target.stat().st_size:
        return
    print(f"download {url}")
    with urllib.request.urlopen(url, timeout=300) as response:
        target.write_bytes(response.read())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", default="21.1.268")
    parser.add_argument("--dir", default=str(HERE / "work" / "nf"))
    options = parser.parse_args()
    root = Path(options.dir).resolve()
    root.mkdir(parents=True, exist_ok=True)

    installer = root / f"neoforge-{options.version}-installer.jar"
    fetch(f"{MAVEN}/{options.version}/neoforge-{options.version}-installer.jar", installer)

    marker = root / "libraries" / "net" / "neoforged" / "neoforge" / options.version
    if not marker.is_dir():
        print("install server distribution")
        command = ["java", *proxy_args(), "-jar", str(installer), "--installServer", str(root)]
        result = subprocess.run(command, cwd=root, text=True, capture_output=True)
        if not marker.is_dir():
            print(result.stdout[-4000:], result.stderr[-4000:], sep="\n")
            sys.exit(f"installer did not produce {marker}")

    jars = sorted(str(path) for path in (root / "libraries").rglob("*.jar"))
    if not jars:
        sys.exit("no jars in libraries/")
    # NeoForge patches Minecraft classes in place (LevelChunk implements attachments, ItemStack
    # gains data components). Its jar has to win over the plain Minecraft one on the classpath.
    patched = [jar for jar in jars if f"neoforge-{options.version}-server.jar" in jar]
    jars = patched + [jar for jar in jars if jar not in patched]
    build = HERE / "build"
    build.mkdir(exist_ok=True)
    classpath = build / "classpath.txt"
    classpath.write_text(os.pathsep.join(jars))
    print(f"PASS SDK {options.version}: {len(jars)} jars -> {classpath}")


if __name__ == "__main__":
    main()
