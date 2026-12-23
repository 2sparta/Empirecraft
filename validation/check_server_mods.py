#!/usr/bin/env python3
"""Перевіряє, що server/mods складається в робочий сервер NeoForge 1.21.1, і що server/resolve.json
з ним не суперечить. Нічого не завантажує й не запускає Minecraft: читає лише jar і JSON.

Навіщо: у грудні 2026 сервер не стартував, бо empirecraft-forging вимагав siegeworks у діапазоні,
у який встановлена бета-версія не входила (PR 275). Такі речі видно з neoforge.mods.toml ще до запуску.

Помилки (exit 1):
  * jar у server/mods не має META-INF/neoforge.mods.toml і не є відомою бібліотекою (LIBRARIES);
  * обов'язкова залежність (type="required" або застаріле mandatory=true; side не CLIENT) відсутня
    або її версія не входить у versionRange — з урахуванням модів усередині jar (jar-in-jar);
  * необов'язкова залежність є, але версія поза versionRange (NeoForge теж відмовляє);
  * встановлено мод, оголошений несумісним (type="incompatible") у потрібному діапазоні;
  * server/resolve.json не розбирається або має запис без "jar"/"kind";
  * мод, позначений у resolve.json як REMOVED (або з полем "removed"), повернувся в server/mods — за ім'ям
    jar (jar/mr_file/cf_file) або за modId з поля "key"; для REPLACED — лише старий jar, бо заміна
    може мати той самий modId.

Попередження (exit 0): type="discouraged"; jar у server/mods, які не описані в resolve.json
(з --strict-resolve це помилка).

Що тут свідомо НЕ перевіряється, бо це робить validation/verify_neoforge_pack.py (PR 276):
байт-код Forge/SRG/Bukkit, однакові modId у двох jar, файли .sha256.

usage: python3 validation/check_server_mods.py [--server server] [--strict-resolve]
Друкує SERVER_MODS_PASS у разі успіху.
"""
import argparse
import io
import json
import re
import sys
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Jar без neoforge.mods.toml, які NeoForge вантажить як бібліотеки. Причина — поруч.
LIBRARIES = {
    "kotlinforforge": "мовний адаптер Kotlin; власний loader, а не neoforge.mods.toml",
    "mezz_config": "standalone-бібліотека конфігів для JEI/Jade, лише класи",
}
SIDE_SKIPPED = "CLIENT"
# FML 4 (VersionSupportMatrix) на Minecraft 1.21.1 додатково приймає ці версії для старих діапазонів,
# тому моди з minecraft "[1.21]" або "[1.21,1.21.1)" на сервері 1.21.1 таки завантажуються.
SUPPORT_MATRIX = {"1.21.1": {"minecraft": ["1.21"], "neoforge": ["21.0.166"]}}
ANY_VERSION = "0.0NONE"  # FML вважає, що мод із такою версією задовольняє будь-який діапазон  # залежності, потрібні лише клієнту, на виділеному сервері не перевіряються

# ---------------------------------------------------------------------------------------------
# Версії й діапазони — як у Maven ComparableVersion / VersionRange, якими користується FML.

QUALIFIERS = ["alpha", "beta", "milestone", "rc", "snapshot", "", "sp"]
ALIASES = {"ga": "", "final": "", "release": "", "cr": "rc", "a": "alpha", "b": "beta", "m": "milestone"}


def _qualifier_key(word):
    word = ALIASES.get(word, word) if len(word) > 1 else word
    if word in QUALIFIERS:
        return (QUALIFIERS.index(word), "")
    return (len(QUALIFIERS), word)  # невідомі кваліфікатори — після відомих, за абеткою


def _is_null(item):
    if isinstance(item, int):
        return item == 0
    if isinstance(item, str):
        return _qualifier_key(item) == _qualifier_key("")
    return len(item) == 0


def _normalize(items):
    # Як ListItem.normalize у Maven: з кінця прибирає «нульові» елементи, минаючи непорожні підсписки.
    for i in range(len(items) - 1, -1, -1):
        if _is_null(items[i]):
            del items[i]
        elif not isinstance(items[i], list):
            break
    return items


def parse_version(text):
    """Розбирає версію на вкладені списки так само, як Maven ComparableVersion."""
    text = text.lower()
    root = []
    stack = [root]
    current = root
    token = ""
    digit = None

    def push(tok, is_digit):
        if tok == "" and not is_digit:
            current.append(0)
        else:
            current.append(int(tok) if is_digit else tok)

    i = 0
    while i < len(text):
        ch = text[i]
        if ch == ".":
            push(token, bool(digit)) if token else current.append(0)
            token, digit = "", None
        elif ch == "-":
            push(token, bool(digit)) if token else current.append(0)
            token, digit = "", None
            sub = []
            current.append(sub)
            stack.append(sub)
            current = sub
        elif ch.isdigit():
            if digit is False and token:
                push(token, False)
                token = ""
                sub = []
                current.append(sub)
                stack.append(sub)
                current = sub
            digit = True
            token += ch
        else:
            if digit is True and token:
                push(token, True)
                token = ""
                sub = []
                current.append(sub)
                stack.append(sub)
                current = sub
            digit = False
            token += ch
        i += 1
    if token:
        push(token, bool(digit))
    for lst in reversed(stack):
        _normalize(lst)
    return root


def _cmp_item(a, b):
    """Порівняння двох елементів версії; None означає «елементу немає»."""
    if a is None and b is None:
        return 0
    if a is None:
        return -_cmp_item(b, None)
    if isinstance(a, int):
        if b is None:
            return 0 if a == 0 else 1
        if isinstance(b, int):
            return (a > b) - (a < b)
        return 1  # число > рядок і > список
    if isinstance(a, str):
        if b is None:
            ka, kb = _qualifier_key(a), _qualifier_key("")
            return (ka > kb) - (ka < kb)
        if isinstance(b, int):
            return -1
        if isinstance(b, str):
            ka, kb = _qualifier_key(a), _qualifier_key(b)
            return (ka > kb) - (ka < kb)
        return -1  # рядок < список
    # a — список
    if b is None:
        if not a:
            return 0
        return _cmp_item(a[0], None)
    if isinstance(b, int):
        return -1
    if isinstance(b, str):
        return 1
    for x, y in zip(a + [None] * (len(b) - len(a)), b + [None] * (len(a) - len(b))):
        r = _cmp_item(x, y)
        if r:
            return r
    return 0


def compare_versions(a, b):
    return _cmp_item(parse_version(a), parse_version(b))


def version_in_range(version, spec):
    """True, якщо версія входить у Maven-діапазон spec («[1,2)», «(,3]», «[1.0]», «*», «1.0»)."""
    spec = (spec or "").strip()
    if spec in ("", "*"):
        return True
    if spec[0] not in "[(":
        return True  # голий номер — «рекомендована» версія, підходить будь-яка (як у FML)
    ranges = re.findall(r"[\[(][^\])]*[\])]", spec)
    if not ranges or "".join(ranges).replace(" ", "") != re.sub(r"\s|,(?=[\[(])", "", spec):
        raise ValueError(f"незрозумілий versionRange: {spec!r}")
    for part in ranges:
        lo_inc, hi_inc = part[0] == "[", part[-1] == "]"
        body = part[1:-1]
        if "," not in body:
            if compare_versions(version, body.strip()) == 0 and lo_inc and hi_inc:
                return True
            continue
        lo, hi = (s.strip() for s in body.split(",", 1))
        if lo:
            c = compare_versions(version, lo)
            if c < 0 or (c == 0 and not lo_inc):
                continue
        if hi:
            c = compare_versions(version, hi)
            if c > 0 or (c == 0 and not hi_inc):
                continue
        return True
    return False


# ---------------------------------------------------------------------------------------------
# Читання модів.

def _manifest_version(archive):
    if "META-INF/MANIFEST.MF" not in archive.namelist():
        return None
    text = archive.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
    match = re.search(r"^Implementation-Version:\s*([^\r\n]+)", text, re.M)
    return match[1].strip() if match else None


def dependency_type(dep):
    kind = dep.get("type")
    if kind is not None:
        return str(kind).lower()
    if dep.get("mandatory") is False:
        return "optional"
    return "required"


def read_mods(archive, label, errors, nested_out, depth=0):
    """Моди з одного архіву; моди з META-INF/jarjar додаються в nested_out."""
    names = set(archive.namelist())
    mods = []
    if "META-INF/neoforge.mods.toml" in names:
        try:
            data = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        except (tomllib.TOMLDecodeError, UnicodeDecodeError) as exc:
            errors.append(f"{label}: neoforge.mods.toml не розбирається: {exc}")
            data = {}
        jar_version = _manifest_version(archive)
        for mod in data.get("mods", []):
            version = str(mod.get("version", "0"))
            if "${file.jarVersion}" in version:
                version = version.replace("${file.jarVersion}", jar_version or "0")
            deps = data.get("dependencies", {}).get(mod.get("modId"), [])
            mods.append({"modId": mod.get("modId"), "version": version, "deps": deps, "source": label})
    if "META-INF/jarjar/metadata.json" in names and depth < 4:
        try:
            meta = json.loads(archive.read("META-INF/jarjar/metadata.json"))
        except ValueError as exc:
            errors.append(f"{label}: META-INF/jarjar/metadata.json не розбирається: {exc}")
            meta = {}
        for entry in meta.get("jars", []):
            path = entry.get("path")
            if path not in names:
                errors.append(f"{label}: jarjar посилається на відсутній {path}")
                continue
            try:
                with zipfile.ZipFile(io.BytesIO(archive.read(path))) as inner:
                    nested_out.extend(read_mods(inner, f"{label}!{path}", errors, nested_out, depth + 1))
            except zipfile.BadZipFile:
                errors.append(f"{label}!{path}: вкладений jar пошкоджений")
    return mods


def platform_versions(server):
    found = sorted((server / "libraries/net/neoforged/neoforge").glob("*/"), key=lambda p: p.name)
    if len(found) != 1:
        raise SystemExit(f"очікувалась одна версія NeoForge у {server}/libraries/net/neoforged/neoforge, є {len(found)}")
    neoforge = found[0].name
    major, minor = neoforge.split(".")[:2]
    minecraft = f"1.{major}.{minor}" if minor != "0" else f"1.{major}"
    return {"neoforge": neoforge, "minecraft": minecraft}


def check_dependencies(server, errors, warnings):
    mods_dir = server / "mods"
    top, nested = [], []
    for jar in sorted(mods_dir.glob("*.jar")):
        try:
            with zipfile.ZipFile(jar) as archive:
                found = read_mods(archive, jar.name, errors, nested)
        except zipfile.BadZipFile:
            errors.append(f"{jar.name}: не zip-архів")
            continue
        if not found and not any(jar.name.lower().startswith(lib) for lib in LIBRARIES):
            errors.append(f"{jar.name}: немає META-INF/neoforge.mods.toml і це не відома бібліотека (LIBRARIES)")
        top.extend(found)

    available = {}
    for mod in nested:  # з jar-in-jar NeoForge обирає найновішу версію
        old = available.get(mod["modId"])
        if old is None or compare_versions(mod["version"], old["version"]) > 0:
            available[mod["modId"]] = mod
    for mod in top:  # окремий jar у mods/ має перевагу над вкладеним
        available[mod["modId"]] = mod
    platform = platform_versions(server)
    for mod_id, version in platform.items():
        available[mod_id] = {"modId": mod_id, "version": version, "source": "server/libraries"}
    matrix = SUPPORT_MATRIX.get(platform["minecraft"], {})

    def satisfies(dep_id, target, spec):
        """Як ModSorter.modVersionNotContained у FML 4, з VersionSupportMatrix."""
        if target["version"] == ANY_VERSION or version_in_range(target["version"], spec):
            return True
        return any(version_in_range(extra, spec) for extra in matrix.get(dep_id, []))

    checked = 0
    for mod in top + nested:
        if available.get(mod["modId"]) is not mod:
            continue  # цю копію NeoForge не завантажить — її залежності не важливі
        for dep in mod["deps"]:
            dep_id, kind = dep.get("modId"), dependency_type(dep)
            if str(dep.get("side", "BOTH")).upper() == SIDE_SKIPPED:
                continue
            spec = dep.get("versionRange", "")
            target = available.get(dep_id)
            where = f"{mod['source']} ({mod['modId']} {mod['version']})"
            checked += 1
            try:
                ok = target is not None and satisfies(dep_id, target, spec)
            except ValueError as exc:
                errors.append(f"{where}: {exc}")
                continue
            have = f"встановлено {target['version']} з {target['source']}" if target else "не встановлено"
            if kind == "required" and not ok:
                errors.append(f"{where}: потрібен {dep_id} {spec or '*'}, {have}")
            elif kind == "optional" and target is not None and not ok:
                errors.append(f"{where}: необов'язковий {dep_id} має бути {spec}, {have}")
            elif kind == "incompatible" and ok:
                errors.append(f"{where}: несумісний з {dep_id} {spec or '*'}, {have}")
            elif kind == "discouraged" and ok:
                warnings.append(f"{where}: не рекомендовано разом з {dep_id} {spec or '*'} ({have})")
            elif kind not in ("required", "optional", "incompatible", "discouraged"):
                errors.append(f"{where}: невідомий type={dep.get('type')!r} для {dep_id}")
    return top, nested, available, checked


# ---------------------------------------------------------------------------------------------
# server/resolve.json

def check_resolve(server, available, errors, warnings, strict):
    path = server / "resolve.json"
    try:
        entries = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as exc:
        errors.append(f"{path.relative_to(ROOT) if path.is_relative_to(ROOT) else path}: {exc}")
        return
    if not isinstance(entries, list):
        errors.append("server/resolve.json: очікувався список записів")
        return
    jars = {p.name for p in (server / "mods").glob("*.jar")}
    installed_ids = {mod_id.lower() for mod_id in available}
    described = set()
    for index, row in enumerate(entries):
        if not isinstance(row, dict) or not isinstance(row.get("jar"), str) or not row.get("kind"):
            errors.append(f"server/resolve.json[{index}]: потрібні поля \"jar\" і \"kind\"")
            continue
        files = {row.get(k) for k in ("jar", "mr_file", "cf_file") if isinstance(row.get(k), str)}
        described |= files & jars
        resolution = row.get("resolution")
        if resolution == "REPLACED":
            # mr_file/cf_file тут — це заміна, а заміна може мати той самий modId (форк), тож
            # перевіряється лише сам старий jar.
            files, key = {row["jar"]}, ""
        elif resolution == "REMOVED" or "removed" in row:
            key = str(row.get("key") or "").lower()
        else:
            continue
        back = sorted(files & jars)
        if back:
            errors.append(f"server/resolve.json: {row['jar']} позначено {row.get('resolution') or 'removed'}, "
                          f"але в server/mods є {', '.join(back)}")
        elif key and key in installed_ids:
            errors.append(f"server/resolve.json: {row['jar']} позначено {row.get('resolution') or 'removed'}, "
                          f"але мод {key} знову встановлено ({available_source(available, key)})")
    # Описаним вважається і jar, чий sha256 записано в resolve.json.
    by_sha = {row.get("sha256") for row in entries if isinstance(row, dict) and row.get("sha256")}
    if by_sha:
        import hashlib
        for name in jars - described:
            if hashlib.sha256((server / "mods" / name).read_bytes()).hexdigest() in by_sha:
                described.add(name)
    missing = sorted(jars - described)
    if missing:
        message = f"server/resolve.json не описує {len(missing)} jar із server/mods: {', '.join(missing)}"
        (errors if strict else warnings).append(message)


def available_source(available, key):
    for mod_id, mod in available.items():
        if mod_id.lower() == key:
            return mod["source"]
    return "?"


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--server", type=Path, default=ROOT / "server")
    parser.add_argument("--strict-resolve", action="store_true",
                        help="jar, не описані в resolve.json, — помилка, а не попередження")
    args = parser.parse_args(argv)
    server = args.server.resolve()

    errors, warnings = [], []
    top, nested, available, checked = check_dependencies(server, errors, warnings)
    check_resolve(server, available, errors, warnings, args.strict_resolve)

    for line in warnings:
        print(f"WARN {line}")
    for line in errors:
        print(f"FAIL {line}")
    print(f"mods: {len(top)} у jar, {len(nested)} вкладених; перевірено залежностей: {checked}; "
          f"помилок: {len(errors)}, попереджень: {len(warnings)}")
    if errors:
        return 1
    print("SERVER_MODS_PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
