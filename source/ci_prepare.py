"""Install an isolated Forge client toolchain. No game launch or user profile."""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import hashlib, json, os, subprocess, sys, time, urllib.request, zipfile
sys.path.insert(0,str(Path.cwd()))
import build as b
def read(url,tries=3):
    for attempt in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent':'Dragonhold-ci/1.3.4'}),timeout=45) as r:
                return r.read()
        except Exception:
            if attempt==tries-1: raise
            time.sleep(attempt+1)
def sha(data):return hashlib.sha256(data).hexdigest()
def valid(p,digest):return p.is_file() and sha(p.read_bytes())==digest
def checked(p,urls,digest):
    if valid(p,digest):return
    for u in urls:
        try:
            data=read(u,2)
            if sha(data)!=digest:raise ValueError('checksum '+sha(data))
            p.parent.mkdir(parents=True,exist_ok=True)
            p.write_bytes(data)
            return
        except Exception as e: reason=str(e)
    raise RuntimeError(str(p)+' '+reason)
mc=b.FORGE.split('-')[0]
forge='https://maven.minecraftforge.net/'
home=b.MC
home.mkdir(parents=True,exist_ok=True)
(home/'launcher_profiles.json').write_text('{"profiles":{}}')
client=home/'versions'/mc/(mc+'.jar')
if not valid(client,b.INPUTS['clientJar']):
    manifest=json.loads(read('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))
    version=next(v for v in manifest['versions'] if v['id']==mc)
    info=read(version['url'])
    assert hashlib.sha1(info).hexdigest()==version['sha1']
    checked(client,[json.loads(info)['downloads']['client']['url']],b.INPUTS['clientJar'])
    client.with_suffix('.json').write_bytes(info)
b.INST.mkdir(parents=True,exist_ok=True)
(b.INST/(b.ID+'.jar')).write_bytes(client.read_bytes())
files={**b.INPUTS['classpath'],**b.INPUTS['patches'],**b.INPUTS['extra']}
def fetch(item):
    name,digest=item
    if name.startswith('net/minecraft/client/') or name.endswith('-client.jar'):return
    bases=[forge,'https://libraries.minecraft.net/','https://repo.maven.apache.org/maven2/']
    if name.startswith(('com/mojang/','net/minecraft/','org/lwjgl/')):bases[0],bases[1]=bases[1],bases[0]
    try:checked(b.LIB/name,[url+name for url in bases],digest)
    except Exception as e:print('Not preloaded:',e,flush=True)
with ThreadPoolExecutor(10) as pool:list(pool.map(fetch,files.items()))
print('Preparing',b.FORGE,flush=True)
if not all((b.LIB/n).exists() for n in files):
    url=forge+'net/minecraftforge/forge/'+b.FORGE+'/forge-'+b.FORGE+'-installer.jar'
    jar=read(url)
    assert hashlib.sha1(jar).hexdigest()==read(url+'.sha1').decode().strip().split()[0]
    installer=home/'installer.jar';installer.write_bytes(jar)
    for attempt in range(3):
        with (home/'setup.log').open('w') as log:
            r=subprocess.run(['java','-Djava.awt.headless=true','-jar',str(installer),'--installClient',str(home)],cwd=home,stdout=log,stderr=subprocess.STDOUT)
        if r.returncode==0:break
        print((home/'setup.log').read_text(errors='replace')[-1800:],flush=True)
        time.sleep(3)
with ThreadPoolExecutor(10) as pool:list(pool.map(fetch,files.items()))
for n,digest in files.items():
    if not valid(b.LIB/n,digest):print('DIFF',n,sha((b.LIB/n).read_bytes()) if (b.LIB/n).exists() else 'missing',flush=True)
b.check_inputs()
# Recreate the launcher's merged classpath for the existing isolated GameTestServer.
profiles=[p for p in (home/'versions').glob('*/*.json') if 'forge' in p.name.lower()]
assert len(profiles)==1,profiles
profile=json.loads(profiles[0].read_text())
profile['libraries']=[{'downloads':{'artifact':{'path':n}}} for n in b.INPUTS['classpath']]
print('Launch:',profile['mainClass'],profile['arguments']['jvm'])
(b.INST/(b.ID+'.json')).write_text(json.dumps(profile))
profile['arguments']['jvm']+=['-cp','${classpath}']
if mc=='1.20.1':
    profile['arguments']['jvm']=[s.replace('jna-5.10.0.jar,jna-platform-5.10.0.jar','jna-5.12.1.jar,jna-platform-5.12.1.jar') for s in profile['arguments']['jvm']]
(b.INST/(b.ID+'.json')).write_text(json.dumps(profile))
