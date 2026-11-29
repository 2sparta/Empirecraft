#!/usr/bin/env python3
"""Check the shipped Recruits JARs and run Forge's dependency sorter on each side."""

import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from build_recruits_compat import BASE_JAR, DESCRIPTOR, HERE, RELEASE_NAME, build


ROOT = HERE.parent
LIBRARIES = Path(os.environ.get('EMPIRECRAFT_SERVER_LIBRARIES', ROOT / 'server/libraries'))
def launch_libraries():
    args = list((LIBRARIES / "net/minecraftforge/forge").glob("*/unix_args.txt"))
    assert len(args) == 1, f"Expected one Forge server launch profile under {LIBRARIES}"
    arguments = args[0].read_text().splitlines()
    prefix = "-DlegacyClassPath="
    legacy = next(line.removeprefix(prefix) for line in arguments if line.startswith(prefix))
    classpath = []
    for entry in legacy.split(":"):
        assert entry.startswith("libraries/"), f"Unexpected Forge library path {entry}"
        jar = LIBRARIES / entry.removeprefix("libraries/")
        if not jar.is_file():
            raise FileNotFoundError(jar)
        classpath.append(str(jar))
    versions = [next(line.split()[1] for line in arguments if line.startswith(f"--fml.{key} "))
                for key in ("forgeVersion", "mcVersion", "mcpVersion", "forgeGroup")]
    profile = args[0].parent
    forge = profile / f"forge-{profile.name}-universal.jar"
    if not forge.is_file():
        raise FileNotFoundError(forge)
    return forge, os.pathsep.join(classpath), versions


def main():
    client = ROOT / 'mods' / RELEASE_NAME
    server = ROOT / 'server/mods' / RELEASE_NAME
    bridges = sorted((ROOT / 'mods').glob('empirecraft-towny-journeymap-*.jar'))
    assert len(bridges) == 1, 'Expected one installed bridge'
    bridge = bridges[0]
    journeymap = ROOT / 'mods/journeymap-forge-1.20.1-6.0.7.jar'
    forge, classpath, versions = launch_libraries()
    assert client.read_bytes() == server.read_bytes()
    with ZipFile(BASE_JAR) as original, ZipFile(client) as updated:
        assert original.namelist() == updated.namelist()
        assert [name for name in original.namelist() if original.read(name) != updated.read(name)] == [DESCRIPTOR]

    java = Path(os.environ['JAVA_HOME']) / 'bin/java' if 'JAVA_HOME' in os.environ else 'java'
    with TemporaryDirectory(prefix='recruits-compat-') as temp:
        work = Path(temp)
        rebuilt = work / RELEASE_NAME
        build(rebuilt)
        assert rebuilt.read_bytes() == client.read_bytes()
        # Only the Minecraft identity is needed for dependency sorting. All mod descriptors are shipped JARs.
        minecraft_version = versions[1]
        minecraft = work / f'minecraft-{minecraft_version}.jar'
        with ZipFile(minecraft, 'w') as fixture:
            fixture.writestr(DESCRIPTOR, 'modLoader="minecraft"\nloaderVersion="[1,)"\nlicense="All Rights Reserved"\n'
                             f'[[mods]]\nmodId="minecraft"\nversion="{minecraft_version}"\n')
        with ZipFile(journeymap) as archive:
            common_networking = work / 'common-networking-forge-1.0.6-1.20.1.jar'
            common_networking.write_bytes(archive.read(f'META-INF/jarjar/{common_networking.name}'))

        source = HERE / 'tools/ForgeRecruitsDependencyProbe.java'
        subprocess.run([java, 'com.sun.tools.javac.Main', '-source', '17', '-target', '17', '-proc:none', '-cp', classpath,
                        '-d', work, source], check=True)
        command = [java, '--add-opens', 'java.base/java.lang.invoke=ALL-UNNAMED',
                   '--add-opens', 'java.base/java.util.jar=ALL-UNNAMED', '-cp', f'{work}{os.pathsep}{classpath}',
                   'ForgeRecruitsDependencyProbe']
        for side, expected, recruits in (
            ('CLIENT', 'reject', BASE_JAR),
            ('DEDICATED_SERVER', 'accept', BASE_JAR),
            ('CLIENT', 'accept', client),
            ('DEDICATED_SERVER', 'accept', server),
        ):
            subprocess.run([*command, side, expected, *versions, minecraft, forge, journeymap, common_networking, bridge, recruits],
                           check=True)


if __name__ == '__main__':
    main()
