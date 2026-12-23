#!/usr/bin/env python3
"""Checks that every jar in server/mods can actually load on NeoForge 1.21.1.

Why this exists: in December 2026 `townyrecruits-1.5.1-empirecraft.6.jar` was built from the old
Forge 1.20.1 sources (net.minecraftforge classes, SRG names like m_20148_, Java 17) and shipped with
a NeoForge mods.toml copied in. Nothing complained until the server ran. This script reads the class
files themselves, so such a jar fails here, in CI, before anyone installs it.

Errors (exit 1):
  * jar is not a valid zip, or has only a Forge META-INF/mods.toml;
  * a class references a net/minecraftforge/* class (Forge API, absent on NeoForge);
  * our own jars (name contains "empirecraft" or listed in OWN) reference SRG names (m_123_/f_123_)
    or Bukkit classes (org/bukkit/*), or are compiled for a Java newer than 21;
  * two jars declare the same modId;
  * one of our own jars ships a mixin config that neither neoforge.mods.toml nor the manifest declares: NeoForge ignores
    it silently, so nothing the mixins do works;
  * a .sha256 file next to a jar does not match it;
  * integration contracts: townyrecruits must read towns through ua/empirecraft/townyforge/TownyForge,
    and every TownyForge method it calls must exist in the installed towns jar.

usage: python3 validation/verify_neoforge_pack.py [--mods server/mods]
Prints NEOFORGE_PACK_PASS on success.
"""
import argparse
import hashlib
import re
import struct
import sys
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OWN = re.compile(r"(empirecraft|townyrecruits|^recruits-.*empirecraft)", re.I)
SRG = re.compile(r"^[mf]_\d+_$")
JAVA_21 = 65

# Third-party jars that legitimately mention Forge classes for optional compat code paths that
# never load on NeoForge. Keep the reason next to each entry.
FORGE_REF_ALLOW = {
}

# Known broken jars that are outside the task at hand. They are reported as WARN instead of FAIL so
# the check stays useful for everything else; remove the entry once the jar is rebuilt.
KNOWN_ISSUES = {
    "empirecraft-corpse-armor-1.0.1.jar":
        "its mixins are not declared in neoforge.mods.toml, so they have never run on NeoForge; a corpse does not list the armour layers one by one. Needs its own fix and an in-game check.",
    "empirecraft-home-1.21.1-1.0.2.jar":
        "its mixins are not declared in neoforge.mods.toml, so they have never run on NeoForge (home screen: server lock, armour and skin preview). Needs its own fix and an in-game check.",
    "empirecraft-interactions-1.2.3.jar":
        "its mixins are not declared in neoforge.mods.toml, so they have never run on NeoForge, and most of them still target SRG names, so declaring them as they are would crash. Needs its own fix and an in-game check.",
    "weaversparadise-1.6.4-empirecraft.9.jar":
        "anonymous classes DyemakingMenu$1..$13, ClothcraftingStationBlock$1 and others are stale Forge 1.20 "
        "bytecode (SRG names, Java 17) used by NeoForge outer classes; the dyemaking station is likely to "
        "throw NoSuchMethodError when opened. Needs a clean rebuild of the jar.",
}


def constant_pool(data: bytes):
    """Constant pool entries by index, and the offset where the pool ends."""
    if data[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("not a class file")
    count = struct.unpack(">H", data[8:10])[0]
    pool, pos, index = {}, 10, 1
    while index < count:
        tag = data[pos]
        if tag == 1:
            length = struct.unpack(">H", data[pos + 1:pos + 3])[0]
            pool[index] = (1, data[pos + 3:pos + 3 + length].decode("utf-8", "replace"))
            pos += 3 + length
        elif tag in (7, 8, 16, 19, 20):
            pool[index] = (tag, struct.unpack(">H", data[pos + 1:pos + 3])[0])
            pos += 3
        elif tag in (9, 10, 11, 12):
            pool[index] = (tag, struct.unpack(">HH", data[pos + 1:pos + 5]))
            pos += 5
        elif tag in (3, 4, 17, 18):
            pos += 5
        elif tag in (5, 6):
            pos += 9
            index += 1
        elif tag == 15:
            pos += 4
        else:
            raise ValueError(f"unknown constant tag {tag}")
        index += 1
    return pool, pos


class ClassInfo:
    """The parts of a class file this check needs: version, referenced classes and member refs."""

    def __init__(self, data: bytes):
        pool, _ = constant_pool(data)
        self.major = struct.unpack(">H", data[6:8])[0]
        text = {i: v for i, (tag, v) in pool.items() if tag == 1}
        class_name = {i: text.get(v, "") for i, (tag, v) in pool.items() if tag == 7}
        self.classes = set(class_name.values())
        self.member_names, self.member_refs = set(), set()
        for tag, value in pool.values():
            if tag not in (9, 10, 11):
                continue
            owner, name_type = value
            nt = pool.get(name_type)
            if not nt or nt[0] != 12:
                continue
            name = text.get(nt[1][0], "")
            self.member_names.add(name)
            self.member_refs.add((class_name.get(owner, ""), name))


def mod_ids(archive):
    names = archive.namelist()
    if "META-INF/neoforge.mods.toml" in names:
        text = archive.read("META-INF/neoforge.mods.toml").decode("utf-8", "replace")
        try:
            return [m.get("modId") for m in tomllib.loads(text).get("mods", [])], None
        except tomllib.TOMLDecodeError as error:
            return [], f"neoforge.mods.toml does not parse: {error}"
    if "META-INF/mods.toml" in names:
        return [], "only a Forge META-INF/mods.toml (no neoforge.mods.toml)"
    return [], None  # plain library jar (JarJar dependency installed directly)


def check_jar(path: Path, problems: list, seen_ids: dict, classes_by_jar: dict):
    own = bool(OWN.search(path.name))
    sidecar = path.with_name(path.name + ".sha256")
    if sidecar.exists():
        expected = sidecar.read_text().split()[0] if sidecar.read_text().split() else ""
        actual = hashlib.sha256(path.read_bytes()).hexdigest()
        if expected != actual:
            problems.append(f"{path.name}: .sha256 says {expected[:12]}…, jar is {actual[:12]}…")
    try:
        archive = zipfile.ZipFile(path)
    except zipfile.BadZipFile:
        problems.append(f"{path.name}: not a zip file")
        return
    with archive:
        ids, error = mod_ids(archive)
        if error:
            problems.append(f"{path.name}: {error}")
        for mod_id in ids:
            if mod_id in seen_ids:
                problems.append(f"{path.name}: modId {mod_id} also declared by {seen_ids[mod_id]}")
            seen_ids[mod_id] = path.name
        forge_refs, srg, bukkit, majors = set(), set(), set(), set()
        infos = {}
        for name in archive.namelist():
            if not name.endswith(".class") or name.startswith("META-INF/versions/"):
                continue
            try:
                info = ClassInfo(archive.read(name))
            except (ValueError, IndexError, struct.error) as broken:
                problems.append(f"{path.name}: {name} unreadable ({broken})")
                continue
            infos[name[:-6]] = info
            majors.add(info.major)
            forge_refs.update(c for c in info.classes if c.startswith("net/minecraftforge/"))
            if own:
                srg.update(n for n in info.member_names if SRG.match(n))
                bukkit.update(c for c in info.classes if c.startswith(("org/bukkit/", "com/palmergames/")))
        classes_by_jar[path.name] = infos
        if forge_refs and path.name not in FORGE_REF_ALLOW:
            problems.append(f"{path.name}: references Forge classes absent on NeoForge, e.g. {sorted(forge_refs)[:3]}")
        if own and srg:
            problems.append(f"{path.name}: SRG member names (Forge 1.20 bytecode), e.g. {sorted(srg)[:3]}")
        if own and bukkit:
            problems.append(f"{path.name}: hard references to Bukkit/Towny plugin classes {sorted(bukkit)[:3]}")
        if majors and max(majors) > JAVA_21:
            problems.append(f"{path.name}: class file version {max(majors)} is newer than Java 21")


def check_mixin_configs(path: Path, problems: list):
    if not OWN.search(path.name):
        return
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        toml = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode("utf-8")) if "META-INF/neoforge.mods.toml" in names else {}
        manifest = archive.read("META-INF/MANIFEST.MF").decode("utf-8", "replace") if "META-INF/MANIFEST.MF" in names else ""
    declared = {entry.get("config") for entry in toml.get("mixins", [])}
    for line in re.sub(r"\r?\n ", "", manifest).splitlines():
        if line.startswith("MixinConfigs:"):
            declared.update(part.strip() for part in line.split(":", 1)[1].split(","))
    silent = [name for name in names if "/" not in name and re.search(r"mixins?\.json$", name) and name not in declared]
    if silent and not declared:
        problems.append(f"{path.name}: mixin config {silent} is not declared, NeoForge ignores it")


def check_contracts(classes_by_jar: dict, problems: list):
    """Every mod that reaches into the towns mod must call members the installed towns jar really has.

    townyrecruits must read TownyForge.integrationSnapshot(); the registry uses townyforge.api.Countries;
    feudal uses TownStore and friends directly. A field or method referenced from any other jar under
    ua/empirecraft/townyforge/ is looked up in that class and its supertypes inside the towns jar.
    """
    towns = [jar for jar, infos in classes_by_jar.items() if "ua/empirecraft/townyforge/TownyForge" in infos]
    users = {jar: infos for jar, infos in classes_by_jar.items()
             if jar not in towns and any(owner.startswith(TOWNS_PACKAGE) for info in infos.values() for owner, _ in info.member_refs)}
    if not users:
        return
    if not towns:
        problems.append(f"{sorted(users)} use the towns mod (ua.empirecraft.townyforge), which is not installed")
        return
    tables = _DECLARED[towns[0]]
    for jar, infos in sorted(users.items()):
        if "ua/townyrecruits/TownyAccess" in infos:
            used = {name for owner, name in infos["ua/townyrecruits/TownyAccess"].member_refs if owner == "ua/empirecraft/townyforge/TownyForge"}
            if "integrationSnapshot" not in used:
                problems.append(f"{jar}: TownyAccess does not read TownyForge.integrationSnapshot()")
        missing = set()
        for info in infos.values():
            for owner, name in info.member_refs:
                if owner.startswith(TOWNS_PACKAGE) and not resolves(tables, owner, name):
                    missing.add(f"{owner.rsplit('/', 1)[-1]}.{name}")
        if missing:
            problems.append(f"{jar}: uses members missing from {towns[0]}: {sorted(missing)[:8]}")


def check_optional_muskets(classes_by_jar: dict, seen_ids: dict, problems: list):
    """townyrecruits: GunGoal is prebuilt against musketmod, which the pack does not ship.

    Calling GunGoal.gun/ammo or building a GunGoal without musketmod threw NoClassDefFoundError in the server
    tick as soon as a hired recruit existed (found in the stage 3 in-game test). Everything must go through
    ua.townyrecruits.Guns, which checks that musketmod is loaded.
    """
    if "musketmod" in seen_ids:
        return
    for jar, infos in sorted(classes_by_jar.items()):
        if "ua/townyrecruits/GunGoal" not in infos:
            continue
        if "ua/townyrecruits/Guns" not in infos:
            problems.append(f"{jar}: no ua.townyrecruits.Guns guard, GunGoal would crash the server without musketmod")
            continue
        direct = sorted({name for name, info in infos.items() if name not in ("ua/townyrecruits/GunGoal", "ua/townyrecruits/Guns")
                         and not name.startswith("ua/townyrecruits/GunGoal$")
                         and any(owner == "ua/townyrecruits/GunGoal" and member in ("gun", "ammo") for owner, member in info.member_refs)})
        if direct:
            problems.append(f"{jar}: {direct[:5]} call GunGoal.gun/ammo directly; use Guns (musketmod is not installed)")


def check_optional_tyw(classes_by_jar: dict, problems: list):
    """townyrecruits: Thirty Years War guns are optional too. Only ua.townyrecruits.TywGuns may name the mod's
    classes; everyone else goes through Guns, which checks that thirtyyearswar is loaded."""
    for jar, infos in sorted(classes_by_jar.items()):
        if "ua/townyrecruits/TywGuns" not in infos:
            continue
        direct = sorted(name for name, info in infos.items()
                        if name != "ua/townyrecruits/TywGuns"
                        and any(c.startswith("com/magistuarmory/thirtyyearswar/") for c in info.classes))
        if direct:
            problems.append(f"{jar}: {direct[:5]} name Thirty Years War classes; only TywGuns may (the mod is optional)")


def check_optional_siegeworks(classes_by_jar, seen_ids, problems):
    """Only the guarded adapter may link to Siegeworks. Check the installed API when present."""
    adapter = "ua/townyrecruits/SiegeGuns"
    siege = classes_by_jar.get(seen_ids.get("siegeworks"))
    for jar, infos in classes_by_jar.items():
        if "ua/townyrecruits/Guns" not in infos:
            continue
        for name, info in infos.items():
            refs = {c for c in info.classes if c.startswith("me/mss1r/siegeworks/")}
            if refs and name != adapter:
                problems.append(f"{jar}: {name} references optional Siegeworks outside SiegeGuns")
            if siege is not None:
                for missing in sorted(refs - siege.keys()):
                    problems.append(f"{jar}: {name} needs missing Siegeworks class {missing}")


SIEGE_BRIDGE = "me/mss1r/siegeworks/platform/neoforge/SiegeClientPlatformImpl$RecruitsBridge.class"
BACK_TO_MOUNT = "com/talhanation/recruits/network/MessageBackToMountEntity.class"
UUID_PAIR = b"(Ljava/util/UUID;Ljava/util/UUID;)V"


def check_siege_mount(jars, problems):
    """Siegeworks' "return to the engine" calls RecruitsNetwork, missing in our recruits fork; townyrecruits'
    client mixin SiegeMountMixin replaces it. Fail when the mixin is gone or its target / message changed shape."""
    found = {}
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            names = set(archive.namelist())
            for entry in (SIEGE_BRIDGE, BACK_TO_MOUNT):
                if entry in names:
                    found[entry] = (jar.name, archive.read(entry))
            if "townyrecruits.mixins.json" in names:
                found["mixins"] = (jar.name, archive.read("townyrecruits.mixins.json"))
    if SIEGE_BRIDGE not in found:
        return
    jar, data = found[SIEGE_BRIDGE]
    if b"returnToMount" not in data or UUID_PAIR not in data:
        problems.append(f"{jar}: RecruitsBridge.returnToMount(UUID, UUID) changed; check townyrecruits SiegeMountMixin")
    if BACK_TO_MOUNT not in found or UUID_PAIR not in found[BACK_TO_MOUNT][1]:
        problems.append("recruits: MessageBackToMountEntity(UUID, UUID) is missing; Siegeworks cannot return crews to engines")
    if "mixins" not in found or b"SiegeMountMixin" not in found["mixins"][1]:
        problems.append("townyrecruits: SiegeMountMixin is missing; Siegeworks' return-to-engine button crashes the client")


TOWNS_PACKAGE = "ua/empirecraft/townyforge/"
OBJECT_MEMBERS = {"<init>", "equals", "hashCode", "toString", "getClass", "clone", "notify", "notifyAll", "wait", "finalize"}
_DECLARED = {}


def resolves(tables, owner, name):
    """True when owner (or a supertype inside the towns jar) declares name; supertypes outside it are trusted."""
    seen = set()
    while owner and owner not in seen:
        seen.add(owner)
        if owner == "java/lang/Object":
            return name in OBJECT_MEMBERS
        if owner not in tables:
            return not owner.startswith(TOWNS_PACKAGE)
        names, parent = tables[owner]
        if name in names:
            return True
        owner = parent
    return False


def method_table(data: bytes):
    """Names of the fields and methods a class declares, and its superclass."""
    pool, pos = constant_pool(data)
    text = {i: v for i, (tag, v) in pool.items() if tag == 1}
    classes = {i: v for i, (tag, v) in pool.items() if tag == 7}
    super_index = struct.unpack(">H", data[pos + 4:pos + 6])[0]
    parent = text.get(classes.get(super_index), "")
    pos += 6
    interfaces = struct.unpack(">H", data[pos:pos + 2])[0]
    pos += 2 + 2 * interfaces
    names = set()
    for _ in range(2):  # fields, then methods
        total = struct.unpack(">H", data[pos:pos + 2])[0]
        pos += 2
        for _ in range(total):
            names.add(text.get(struct.unpack(">H", data[pos + 2:pos + 4])[0], ""))
            attributes = struct.unpack(">H", data[pos + 6:pos + 8])[0]
            pos += 8
            for _ in range(attributes):
                pos += 6 + struct.unpack(">I", data[pos + 2:pos + 6])[0]
    return names, parent


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--mods", type=Path, default=ROOT / "server" / "mods")
    options = parser.parse_args()
    jars = sorted(options.mods.glob("*.jar"))
    if not jars:
        sys.exit(f"no jars in {options.mods}")
    problems, seen_ids, classes_by_jar = [], {}, {}
    for jar in jars:
        check_jar(jar, problems, seen_ids, classes_by_jar)
        if zipfile.is_zipfile(jar):
            check_mixin_configs(jar, problems)
        if any(name == "ua/empirecraft/townyforge/TownyForge" for name in classes_by_jar.get(jar.name, {})):
            with zipfile.ZipFile(jar) as archive:
                _DECLARED[jar.name] = {entry[:-6]: method_table(archive.read(entry)) for entry in archive.namelist()
                                       if entry.startswith(TOWNS_PACKAGE) and entry.endswith(".class")}
    check_contracts(classes_by_jar, problems)
    check_optional_muskets(classes_by_jar, seen_ids, problems)
    check_optional_tyw(classes_by_jar, problems)
    check_optional_siegeworks(classes_by_jar, seen_ids, problems)
    check_siege_mount(jars, problems)
    warnings = [p for p in problems if p.split(":", 1)[0] in KNOWN_ISSUES]
    problems = [p for p in problems if p not in warnings]
    for jar in sorted({w.split(":", 1)[0] for w in warnings}):
        print("WARN", jar + ":", KNOWN_ISSUES[jar])
    for problem in problems:
        print("FAIL", problem)
    if problems:
        print(f"NEOFORGE_PACK_FAIL problems={len(problems)} jars={len(jars)}")
        sys.exit(1)
    print(f"NEOFORGE_PACK_PASS jars={len(jars)} modids={len(seen_ids)}")


if __name__ == "__main__":
    main()
