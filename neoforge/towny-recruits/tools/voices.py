#!/usr/bin/env python3
"""Writes sounds.json from the recordings in sounds/voice: <event>_<n>.ogg and <culture>/<event>_<n>.ogg."""
import json, pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/townyrecruits"


def main():
    events = {}
    for file in (ROOT / "sounds/voice").rglob("*.ogg"):
        path = file.relative_to(ROOT / "sounds/voice").with_suffix("")
        name, number = re.fullmatch(r"(.+)_(\d+)", path.as_posix()).groups()
        events.setdefault(name, []).append((int(number), path.as_posix()))
    known = json.loads((ROOT / "sounds.json").read_text(encoding="utf-8"))
    order = [key[6:] for key in known]
    out = {}
    for name in sorted(events, key=lambda n: (order.index(n) if n in order else 999, n)):
        out["voice." + name.replace("/", ".")] = {
            "subtitle": "subtitles.townyrecruits.voice." + name.split("/")[-1],
            "sounds": ["townyrecruits:voice/" + path for _, path in sorted(events[name])],
        }
    (ROOT / "sounds.json").write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(len(out), "events,", sum(len(v) for v in events.values()), "recordings")


main()
