#!/usr/bin/env python3
"""Transform actual Minecraft client/server classes with all production armor Mixins."""
import os,shlex,subprocess
from pathlib import Path
import build

def run(args,log):
    result=subprocess.run(list(map(str,args)),capture_output=True,text=True)
    log.write_text(result.stdout+result.stderr);print(result.stdout,end='');print(result.stderr,end='')
    if result.returncode:raise SystemExit(result.returncode)
def main():
    root=build.ROOT;repo=build.REPO;folder=build.BUILD/'test-classes';folder.mkdir(parents=True,exist_ok=True)
    java=Path(os.environ.get('JAVA_HOME','/usr'))/'bin/java';javac=java.with_name('javac')
    flags=shlex.split((build.SDK/'javac.args').read_text())
    namedcp=os.pathsep.join(map(str,[build.BUILD/'mod-classes',build.SDK/'runtime-named.jar',build.SDK/'client-named.jar']))+os.pathsep+flags[flags.index('-cp')+1]
    run([javac,'--release','17','-proc:none','-encoding','UTF-8','-cp',namedcp,'-d',folder,root/'tests/ArmorLanguageTest.java'],build.BUILD/'language-compile.log')
    run([java,'-ea','-cp',str(folder)+os.pathsep+namedcp,'ArmorLanguageTest',root/'dist'/build.NAME],build.BUILD/'language.log')
    api=build.BUILD/'client-api-srg.jar'
    inputs=[build.SDK/'client-named.jar',build.SDK/'named-srg.tiny',build.SDK/'runtime-named.jar']
    import hashlib,json
    identity={path.name:hashlib.sha256(path.read_bytes()).hexdigest() for path in inputs}
    stamp=build.BUILD/'client-api-inputs.json'
    if not api.exists() or not stamp.exists() or json.loads(stamp.read_text())!=identity:
        asm=sorted((repo/'server/libraries/org/ow2/asm').rglob('*.jar'))
        cp=os.pathsep.join(map(str,[build.SDK/'tiny-remapper.jar',build.SDK/'mapping-io.jar',*asm]))
        run([java,'-Xmx1G','-cp',cp,'dev.architectury.tinyremapper.Main',inputs[0],api,inputs[1],'named','srg',inputs[2],'--ignoreConflicts'],build.BUILD/'client-api.log')
        stamp.write_text(json.dumps(identity,indent=2)+'\n')
    import io,zipfile
    nested=build.BUILD/'test-nested';nested.mkdir(exist_ok=True)
    vs=next((repo/'mods').glob('valkyrienskies-*.jar'))
    curios=next((repo/'mods').glob('curios-forge-*.jar'))
    with zipfile.ZipFile(vs) as outer:
        extras,= [name for name in outer.namelist() if Path(name).name.startswith('mixinextras-forge-') and name.endswith('.jar')]
        with zipfile.ZipFile(io.BytesIO(outer.read(extras))) as archive:
            for name in archive.namelist():
                if name.endswith('.jar'):
                    (nested/Path(name).name).write_bytes(archive.read(name))
    jars=sorted(set((repo/'server/libraries').rglob('*.jar'))|set(nested.glob('*.jar')))
    def order(path):
        text=str(path)
        if '/org/ow2/asm/' in text:
            parts=text.split('/org/ow2/asm/')[1].split('/')
            try: version=tuple(int(x) for x in parts[2].split('.'))
            except (IndexError,ValueError): version=(0,)
            return (0,tuple(-v for v in version),text)
        if 'mixinextras' in path.name.lower() and ('0.4' in path.name or '0.5' in path.name): return (1,(),text)
        if path.name=='forge-1.20.1-47.4.23-server.jar': return (2,(),text)
        return (3,(),text)
    jars.sort(key=order)
    cp=os.pathsep.join(map(str,[root/'dist'/build.NAME,api,build.SDK/'runtime-srg.jar',curios,*jars]))
    harness=repo/'seasonal-leaves/tests/guardtest'
    run([javac,'--release','17','-proc:none','-cp',cp,'-d',folder,harness/'OfflineMixinService.java',harness/'OfflineProperties.java',root/'tests/guardtest/ArmorMixinTest.java'],build.BUILD/'mixin-compile.log')
    services=folder/'META-INF/services';services.mkdir(parents=True,exist_ok=True)
    (services/'org.spongepowered.asm.service.IMixinService').write_text('guardtest.OfflineMixinService\n')
    (services/'org.spongepowered.asm.service.IGlobalPropertyService').write_text('guardtest.OfflineProperties\n')
    run([java,'-ea','-cp',str(folder)+os.pathsep+cp,'guardtest.ArmorMixinTest',root/'dist'/build.NAME],build.BUILD/'mixins.log')
if __name__=='__main__':main()
