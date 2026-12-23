#!/usr/bin/env python3
"""The home screen's buttons and character fit every supported GUI size. Needs only a JDK."""
import subprocess
import tempfile
from pathlib import Path

HOME = Path(__file__).resolve().parent.parent / "home"

with tempfile.TemporaryDirectory() as out:
    subprocess.run(["javac", "--release", "21", "-d", out, HOME / "src/main/java/ua/empirecraft/launcherclient/HomeLayout.java",
                    HOME / "tests/HomeLayoutTest.java"], check=True)
    subprocess.run(["java", "-cp", out, "HomeLayoutTest"], check=True)
