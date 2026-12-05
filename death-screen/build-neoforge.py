#!/usr/bin/env python3
"""Empirecraft overlay for the native 1.21.1 NeoForge death screen (no remapping: Mojang names)."""
import hashlib,json,os,shutil,subprocess,sys,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parent
REPO=Path('/vercel/sandbox/repo')
BASE=REPO/'121-neoforge/mods/epicdeathscreen-neoforge-1.21.1-1.1.0-beta.2.jar'
BASE_SHA=os.environ.get('EDS_SHA','')
NAME='epicdeathscreen-neoforge-1.21.1-1.1.0-beta.2-empirecraft.1.jar'
NEO=Path('/tmp/rev/Empirecraft/neoforge')
BUILD=ROOT/'build-neoforge'
EXPORTS=['--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
         '--add-exports=java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED']


def jar(path,entries):
    path.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(path,'w') as out:
        for name,data in sorted(entries.items()):
            entry=zipfile.ZipInfo(name,(2026,10,24,0,0,0))
            entry.compress_type=zipfile.ZIP_DEFLATED
            entry.external_attr=0o100644<<16
            out.writestr(entry,data)


def run(*args):
    subprocess.run(list(map(str,args)),check=True)


def main():
    digest=hashlib.sha256(BASE.read_bytes()).hexdigest()
    if BASE_SHA: assert digest==BASE_SHA, dig if (dig:=digest) else ''
    classpath=os.pathsep.join([str(BASE),*(NEO/'build/classpath.txt').read_text().split(':')])
    BUILD.mkdir(exist_ok=True)
    classes=BUILD/'classes';shutil.rmtree(classes,ignore_errors=True);classes.mkdir()
    sources=sorted(str(p) for p in (ROOT/'src-neoforge').rglob('*.java'))
    argfile=BUILD/'javac.args'
    argfile.write_text('\n'.join('"'+a+'"' for a in ['--release','21','-proc:none','-encoding','UTF-8',
        '-cp',classpath,'-d',str(classes),*sources]))
    run('javac','@'+str(argfile))

    patcher=BUILD/'patcher'
    run('javac',*EXPORTS,'-proc:none','-d',patcher,ROOT/'tools/Patch21.java')
    patched=BUILD/'patched';shutil.rmtree(patched,ignore_errors=True)
    run('java',*EXPORTS,'-cp',patcher,'Patch21',BASE,patched)
    with zipfile.ZipFile(BASE) as z:
        entries={n:z.read(n) for n in z.namelist() if not n.endswith('/')}
    for p in patched.rglob('*.class'):
        entries[p.relative_to(patched).as_posix()]=p.read_bytes()
    for p in classes.rglob('*.class'):
        if p.relative_to(classes).parts[0]=='com':
            entries[p.relative_to(classes).as_posix()]=p.read_bytes()
    for p in (ROOT/'resources').rglob('*'):
        if p.is_file():
            name=p.relative_to(ROOT/'resources').as_posix()
            if '/lang/' in name and name in entries:
                entries[name]=(json.dumps(json.loads(entries[name])|json.loads(p.read_bytes()),ensure_ascii=False,indent=2)+'\n').encode()
            else:
                entries[name]=p.read_bytes()
    sounds=json.loads(entries['assets/epicdeathscreen/sounds.json'])
    sounds.update(json.loads((ROOT/'sounds-added.json').read_text()))
    entries['assets/epicdeathscreen/sounds.json']=(json.dumps(sounds,ensure_ascii=False,indent=2)+'\n').encode()

    catalog=json.loads((ROOT/'catalog.json').read_text())
    rules=[]
    phrases={lang:entries['assets/epicdeathscreen/phrases/'+lang+'.txt'].decode().rstrip() for lang in ['en_us','uk_ua','ru_ru']}
    for row in catalog:
        for kind in ['damage','entity','block']:
            for identity in row.get(kind,[]):
                rules.append('\t'.join([kind,identity,row['cue']]))
                section=(('damage:empirecraft:falling_'+identity.replace(':','_')) if kind=='block' else kind+':'+identity)
                for lang in phrases:
                    phrases[lang]+='\n\n['+section+']\n'+'\n'.join(row[lang])
    entries['assets/epicdeathscreen/empirecraft/profiles.tsv']=('\n'.join(rules)+'\n').encode()
    for lang,text in phrases.items():
        entries['assets/epicdeathscreen/phrases/'+lang+'.txt']=(text+'\n').encode()

    toml='META-INF/neoforge.mods.toml'
    entries[toml]=entries[toml].replace(b'version="1.1.0-beta.2"',b'version="1.1.0-beta.2-empirecraft.1"')
    entries['META-INF/empirecraft-death-screen.json']=(json.dumps(dict(
        upstream_sha256=digest,client_only=True,rules=len(rules),cues=len({r['cue'] for r in catalog}),
        target='neoforge-21.1',source='death-screen/'),sort_keys=True)+'\n').encode()
    entries['AUDIO-CREDITS-Empirecraft.md']=(ROOT/'AUDIO-CREDITS.md').read_bytes()

    out=BUILD/NAME
    jar(out,entries)
    target=REPO/'121-neoforge/mods'/NAME
    shutil.copyfile(out,target)
    print('DEATH_SCREEN_BUILD_PASS',NAME,hashlib.sha256(target.read_bytes()).hexdigest(),'rules='+str(len(rules)))


if __name__=='__main__':
    sys.exit(main())
