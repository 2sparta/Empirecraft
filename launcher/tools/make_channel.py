#!/usr/bin/env python3
"""Робить launcher/channel/neoforge.json: список файлів гравця з розміром, SHA-256 і адресами.

python3 launcher/tools/make_channel.py [--commit SHA] [--out FILE] [--exe launcher/dist/EmpireCraft.exe]
Моди беруться з server/mods, їхні адреси: Modrinth, якщо там лежить той самий файл, і GitHub цього ж коміту.
"""
import argparse, fnmatch, hashlib, json, subprocess, time, tomllib, urllib.request
from pathlib import Path
from urllib.parse import quote

ROOT = Path(__file__).resolve().parents[2]
RAW = "https://raw.githubusercontent.com/2sparta/Empirecraft"


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], check=True, capture_output=True, text=True).stdout


def modrinth(hashes):
    """sha1 -> посилання на той самий файл; без мережі або відповіді лишається GitHub."""
    body = json.dumps({"hashes": hashes, "algorithm": "sha1"}).encode()
    request = urllib.request.Request("https://api.modrinth.com/v2/version_files", body,
                                     {"Content-Type": "application/json", "User-Agent": "empirecraft-launcher-channel"})
    for attempt in range(3):
        try:
            found = json.load(urllib.request.urlopen(request, timeout=40))
            break
        except OSError as error:
            print("Modrinth:", error)
            time.sleep(3)
    else:
        return {}
    links = {}
    for version in found.values():
        for file in version["files"]:
            if file["url"].startswith("https://cdn.modrinth.com/"):
                links[file["hashes"]["sha1"]] = file
    return links


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--commit", help="коміт, з якого гравці качатимуть файли (типово HEAD)")
    parser.add_argument("--out", type=Path, default=ROOT / "launcher/channel/neoforge.json")
    parser.add_argument("--exe", type=Path, default=ROOT / "launcher/dist/EmpireCraft.exe")
    args = parser.parse_args()
    commit = git("rev-parse", args.commit or "HEAD").strip()
    pack = json.loads((ROOT / "launcher/channel/pack.json").read_text(encoding="utf-8"))
    skip = pack["config_skip"]
    tracked = set(git("-c", "core.quotepath=off", "ls-tree", "-r", "--name-only", commit, "server", "launcher/dist").split("\n"))

    files, jars = [], []

    def add(source, path, keep=False):
        data = (ROOT / source).read_bytes()
        entry = {"path": path, "size": len(data), "sha256": hashlib.sha256(data).hexdigest(),
                 "urls": [f"{RAW}/{commit}/{quote(source)}"]}
        if keep:
            entry["keep"] = True  # налаштування: зміни гравця не затираємо
        files.append(entry)
        return entry, data

    for source in sorted(tracked):
        name = source.rsplit("/", 1)[-1]
        if source.startswith("server/mods/") and name.endswith(".jar"):
            if any(name.startswith(p) for p in pack["server_only"]) or any(name.startswith(m["jar"]) for m in pack["manual"]):
                continue
            entry, data = add(source, "mods/" + name)
            for manual in pack["manual"]:
                if any(name.startswith(p) for p in manual["needed_by"]):
                    entry["needs"] = manual["id"]
            jars.append((entry, hashlib.sha1(data).hexdigest()))
        elif source.startswith("server/config/"):
            path = source.removeprefix("server/config/")
            if not any(fnmatch.fnmatch(path, p) for p in skip):
                add(source, "config/" + path, keep=True)
        elif source.startswith("server/kubejs/") and name != "README.txt" and not source.endswith("web_server.json"):
            add(source, source.removeprefix("server/"))
        elif source.startswith("server/tacz/") and name.endswith(".zip"):
            add(source, source.removeprefix("server/"))

    links = modrinth([sha1 for _, sha1 in jars] + [c["sha1"] for c in pack["client_only"]])
    for entry, sha1 in jars:
        if sha1 in links and links[sha1]["size"] == entry["size"]:
            entry["urls"].insert(0, links[sha1]["url"])
    for client in pack["client_only"]:
        link = links.get(client["sha1"]) or {}
        if not link:
            raise SystemExit(f"Немає {client['file']} на Modrinth")
        data = urllib.request.urlopen(link["url"], timeout=60).read()
        if hashlib.sha1(data).hexdigest() != client["sha1"]:
            raise SystemExit(f"Інший файл: {client['file']}")
        files.append({"path": "mods/" + client["file"], "size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "urls": [link["url"]]})

    manual = []
    for item in pack["manual"]:
        jar = next((s for s in tracked if s.startswith("server/mods/" + item["jar"]) and s.endswith(".jar")), None)
        if jar:  # сервер його має: гравцеві потрібна та сама версія; адреси навмисно немає
            manual.append({"id": item["id"], "name": item["name"], "note": item["note"], "file": jar.rsplit("/", 1)[-1],
                           "sha256": hashlib.sha256((ROOT / jar).read_bytes()).hexdigest()})

    installer = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{pack['neoforge']}/neoforge-{pack['neoforge']}-installer.jar"
    data = urllib.request.urlopen(installer, timeout=60).read()
    channel = {
        "schema": 2, "sequence": int(git("show", "-s", "--format=%ct", commit).split()[-1]), "commit": commit,
        "minecraft": pack["minecraft"], "neoforge": pack["neoforge"],
        "installer": {"size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "urls": [installer]},
        "server": {"name": pack["server_name"], "address": pack["server_address"]},
        "news": json.loads((ROOT / "launcher/channel/news.json").read_text(encoding="utf-8")),
        "manual": manual, "files": files,
    }
    if args.exe.is_file() and args.exe.relative_to(ROOT).as_posix() in tracked:
        exe = args.exe.read_bytes()
        version = tomllib.loads((ROOT / "launcher/app/Cargo.toml").read_text(encoding="utf-8"))["package"]["version"]
        channel["launcher"] = {"version": version, "size": len(exe), "sha256": hashlib.sha256(exe).hexdigest(),
                               "urls": [f"{RAW}/{commit}/launcher/dist/EmpireCraft.exe"]}
    args.out.write_text(json.dumps(channel, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    mods = [f for f in files if f["path"].startswith("mods/")]
    print(f"CHANNEL_PASS файлів {len(files)}, модів {len(mods)}, Modrinth {sum('modrinth' in f['urls'][0] for f in mods)}, "
          f"{sum(f['size'] for f in files) / 1e6:.0f} МБ, коміт {commit[:9]}")


if __name__ == "__main__":
    main()
