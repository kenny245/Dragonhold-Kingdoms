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
if not all(valid(b.LIB/n,digest) for n,digest in files.items()):
    url=forge+'net/minecraftforge/forge/'+b.FORGE+'/forge-'+b.FORGE+'-installer.jar'
    jar=read(url)
    assert hashlib.sha1(jar).hexdigest()==read(url+'.sha1').decode().strip().split()[0]
    installer=home/'installer.jar';installer.write_bytes(jar)
    for attempt in range(3):
        with (home/'setup.log').open('w') as log:
            r=subprocess.run(['java','-Djava.awt.headless=true','-jar',str(installer),'--installClient',str(home)],cwd=home,stdout=log,stderr=subprocess.STDOUT)
        if r.returncode==0:break
        print((home/'setup.log').read_text(errors='replace')[-1800:],flush=True)
        if attempt<2:time.sleep(3)
    else:raise SystemExit(f"Forge installer failed three times, last exit {r.returncode}")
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

# The previous releases and optional registry are read-only GameTest inputs,
# separate from the mod classpath, the game installation and uploaded jars.
if '--market-fixtures' in sys.argv:
    fixtures=b.CACHE/'market-fixtures'
    base='https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/'
    for version,digest in [('1.3.9','bbe7b105d7468043cc5c3c15fb1b7ccb66ca6cecba942b4b69f29634f86677a7'),
                           ('1.3.10','cda747d498a1f6a22e3e374a2361a36e5c96331097c629fa0e740d38cc36b0aa'),
                           ('1.4.0','f77c55343ffffbbc646618f8fb35da777df634bc02dd4e2ceec34b20dae35f0a'),
                           ('1.5.1','92b0c04472aff1270c9413a743eed1ec768b5126cebad88da06057a5c2ee24b9')]:
        name=f'DragonholdKingdoms-{version}-forge-1.20.1.jar'
        checked(fixtures/name,[f'{base}v{version}/{name}'],digest)
    name='FarmersDelight-1.20.1-1.3.4.jar'
    checked(fixtures/name,['https://cdn.modrinth.com/data/R2OftAxM/versions/SiIpcZzM/'+name],
            '34f03eb671ea1ca579b00c98e4541404cb96d1a292014aed9cc5eb45ad8afbce')
    # Optional mods are test-only runtime inputs. No compile classpath changes.
    for binary,route,checksum in (
        ('iceandfire-2.1.13-1.20.1-beta-5.jar','LVnvHVBp/versions/EzN8KQYF','2b80245fc9b7d6fdc61d71f9892f4c6114eb7f303f65634845aaab25f84d1e82'),
        ('citadel-2.6.3-1.20.1.jar','jJfV67b1/versions/lTAAe4sZ','56c7ab87348a5292583aac787b6cf11b5193e77f02af1d17ea75a96f8640b3ce')):
        checked(b.INST/'mods'/binary,['https://cdn.modrinth.com/data/'+route+'/'+binary],checksum)
    print("Verified historical saves and optional Farmer's Delight, Ice and Fire, Citadel test inputs")
