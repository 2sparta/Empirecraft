#!/usr/bin/env python3
"""Install the wardrobe build and keep every shared audit pin in step."""
import argparse,hashlib,io,json,zipfile
from pathlib import Path
import build
ROOT=build.ROOT;REPO=build.REPO;NAME=build.NAME;OLD='empirecraft-layered-armor-1.0.4.jar'
VERSION='1.0.5'
def encode(d):return json.dumps(d,ensure_ascii=False,indent=2)+'\n'
def main():
    parser=argparse.ArgumentParser();parser.add_argument('--apply',action='store_true');args=parser.parse_args()
    raw=(ROOT/'dist'/NAME).read_bytes();sha=hashlib.sha256(raw).hexdigest()
    assert raw==(REPO/'mods'/NAME).read_bytes()==(REPO/'server/mods'/NAME).read_bytes()
    version=__import__('tomllib').loads(zipfile.ZipFile(io.BytesIO(raw)).read('META-INF/mods.toml').decode())['mods'][0]['version']
    assert version==VERSION,version
    git_sha=hashlib.sha1(b'blob '+str(len(raw)).encode()+b'\0'+raw).hexdigest()
    for rel,side in [('seasonal-calendar/installed-mods.json','server/mods'),('forging-balance/installed-client-mods.json','mods')]:
        path=REPO/rel;data=json.loads(path.read_text());found,=[r for r in data if r['name'].startswith('empirecraft-layered-armor-')]
        found.update(name=NAME,path=side+'/'+NAME,size=len(raw),sha=git_sha);path.write_text(encode(data))
    path=REPO/'seasonal-calendar/audit/coverage.json';data=json.loads(path.read_text());data['jar_sha256'].pop(OLD,None);data['jar_sha256'][NAME]=sha;path.write_text(encode(data))
    path=REPO/'kitchen-fixes/audit/parity.json';data=json.loads(path.read_text());data['shared']['empirecraft_armor'].update(file=NAME,sha256=sha,version=VERSION);path.write_text(encode(data))
    path=REPO/'native-content/inputs.json';data=json.loads(path.read_text())
    for side in ['mods','server/mods']:data.pop(side+'/'+OLD,None);data[side+'/'+NAME]=sha
    path.write_text(encode(data))
    path=REPO/'native-content/retained-code.json';data=json.loads(path.read_text());data.pop(OLD,None)
    with zipfile.ZipFile(io.BytesIO(raw)) as z:data[NAME]={n:hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist() if n.endswith('.class')}
    path.write_text(encode(data))
    print('WARDROBE_RELEASE_PASS',sha)
if __name__=='__main__':main()
