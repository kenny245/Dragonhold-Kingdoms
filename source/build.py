"""Dragonhold Kingdoms • local Forge 1.20.1 / Java 17 build. Output contains our classes and resources only."""
from pathlib import Path
import os,sys,zipfile,hashlib,urllib.request,subprocess as sp,json,tempfile
ROOT=Path(__file__).resolve().parent
CACHE=ROOT/'.build'
LIB=Path(os.environ.get("MC_HOME",ROOT.parent/'.minecraft')).resolve()/'libraries'
MC=LIB.parent
ID=os.environ.get('DK_INSTANCE','1.20.1-Forge-Dragonhold')
INST=MC/'versions'/ID
VERSION='1.6.0'
JAR='DragonholdKingdoms-'+VERSION+'-forge-1.20.1.jar'
JDK=Path(os.environ['JAVA_HOME'])/'bin' if os.environ.get('JAVA_HOME') else Path()
MCP='1.20.1-20230612.114412'
FORGE='1.20.1-47.4.23'
INPUTS=json.loads((ROOT/'build-inputs.json').read_text(encoding='utf8'))
CLASSPATH=[LIB/name for name in INPUTS['classpath']]

def check_inputs():
    expected={INST/(ID+'.jar'):INPUTS['clientJar']}
    for key in ('classpath','patches','extra'):
        expected.update({LIB/name:value for name,value in INPUTS[key].items()})
    mismatches=[str(p) for p,h in expected.items()
                if not p.is_file() or hashlib.sha256(p.read_bytes()).hexdigest()!=h]
    if mismatches:
        raise SystemExit('Missing or different reference inputs:\n'+'\n'.join(mismatches))
    print('Verified',len(expected),'Minecraft, Forge and library files against build-inputs.json')

def table(maps,zipmcp,target):
    raw=maps.read_text(encoding="utf8").splitlines()
    classes=dict(s.split(" -> ") for s in raw if s and s[0] not in ' #')
    prim=dict(zip("boolean byte char short int long float double void".split(),"ZBCSIJFDV"))
    def jvm(k):
        if k in prim:return prim[k]
        if k.endswith('[]'):return '['+jvm(k[:-2])
        return 'L'+classes.get(k,k).rstrip(':').replace('.','/')+';'
    lookup={}
    with zipfile.ZipFile(zipmcp) as z:
        for s in z.read('config/joined.tsrg').decode().splitlines()[1:]:
            a=s.split()
            if not s.startswith('\t'):owner=a[0]
            elif not s.startswith('\t\t'):
                if a[1].startswith('('):lookup[owner,a[0],a[1]]=a[2]
                else:lookup[owner,a[0],None]=a[1]
    rows=['tiny\t2\t0\tmoj\tnamed\tsrg']
    for line in raw:
        if not line or line.startswith('#'):continue
        a,b=line.strip().split(' -> ')
        if not line.startswith(' '):
            owner=b[:-1].replace('.','/')
            name=a.replace('.','/')
            rows.append('\t'.join(['c',owner,name,name]))
            continue
        ty,member=a.split(' ')
        if '(' in member:
            key,args=member.split('(')
            if key.startswith('<'):continue
            kind='m'
            desc='('+''.join(jvm(x) for x in args[:-1].split(',') if x)+')'+jvm(ty.split(':')[-1])
            srg=lookup.get((owner,b,desc),b)
        else:
            key,kind,desc=member,'f',jvm(ty)
            srg=lookup.get((owner,b,None),b)
        rows.append('\t'.join(['',kind,desc,b,key,srg]))
    target.write_text('\n'.join(rows)+'\n',encoding='utf8')
def put(z,name,data):
    z.writestr(zipfile.ZipInfo(name,(2026,12,13,0,0,0)),data,zipfile.ZIP_DEFLATED)
def remap(jar,dest,src,target,*deps):
    tool=CACHE/'tiny-remapper-0.10.4-fat.jar'
    if not tool.exists():
        req=urllib.request.Request('https://maven.fabricmc.net/net/fabricmc/tiny-remapper/0.10.4/tiny-remapper-0.10.4-fat.jar',headers={'User-Agent':'DragonholdKingdoms/1.0'})
        with urllib.request.urlopen(req,timeout=50) as r:
            data=r.read()
        tool.write_bytes(data)
    if hashlib.sha256(tool.read_bytes()).hexdigest()!='aff82c3e052d031be8cba33f97a5e4d1b0098f6a9e942f4457706f751b4032b2':raise ValueError("Remapper hash")
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
        out=Path(tmp)/'out'
        sp.run([JDK/'java','-XX:ActiveProcessorCount=2','-Djava.awt.headless=true','-Xmx1500M','-jar',tool,jar,out,CACHE/'forge.tiny',src,target,*deps,'--ignoreConflicts'],check=True)
        f=Path(tmp)/'game.jar'
        with zipfile.ZipFile(f,'w') as z:
            for x in sorted(out.rglob('*.class')):put(z,x.relative_to(out).as_posix(),x.read_bytes())
        f.replace(dest)
def setup():
    CACHE.mkdir(exist_ok=True)
    patch=LIB/'net/minecraftforge/forge'/FORGE/('forge-'+FORGE+'-client.jar')
    mapping=LIB/'net/minecraft/client'/MCP/('client-'+MCP+'-mappings.txt')
    if not (CACHE/'forge.tiny').exists():
        table(mapping,LIB/'de/oceanlabs/mcp/mcp_config'/MCP/('mcp_config-'+MCP+'.zip'),CACHE/'forge.tiny')
    base=CACHE/'official.jar'
    if not base.exists():remap(INST/(ID+'.jar'),base,'moj','named')
    game=CACHE/'forge.jar'
    if not game.exists():
        with zipfile.ZipFile(CACHE/'joined.jar','w') as z:
            seen=set()
            for f in [patch]+[LIB/name for name in INPUTS['patches']]:
                with zipfile.ZipFile(f) as sub:
                    for key in sub.namelist():
                        if key.startswith('META-INF/') or not key.endswith('.class') or key in seen or key=='module-info.class':continue
                        z.writestr(key,sub.read(key))
                        seen.add(key)
        remap(CACHE/'joined.jar',game,'srg','named')
    cp=[game,base]+CLASSPATH
    return list(dict.fromkeys(cp))
def assemble():
    cp=setup()
    source=ROOT/'src'
    files=sorted((source/'java').rglob('*.java'))
    if not files:raise ValueError('No sources')
    dest=CACHE/JAR
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
        d=Path(tmp)
        args=['--release','17','-encoding','UTF-8','-proc:none','-g:source,lines','-Xlint:unchecked','-cp',os.pathsep.join(map(str,cp)),'-d',d/'classes',*files]
        (d/'args.txt').write_text('\n'.join('"'+str(i).replace('\\','/')+'"' for i in args),encoding='utf8')
        sp.run([JDK/'javac','-J-Dfile.encoding=UTF-8','-J-XX:ActiveProcessorCount=2','-J-Djava.awt.headless=true','@'+str(d/'args.txt')],check=True)
        dev=CACHE/'main-dev.jar'
        with zipfile.ZipFile(dev,'w') as z:
            for f in sorted((d/'classes').rglob('*.class')):put(z,f.relative_to(d/'classes').as_posix(),f.read_bytes())
        remap(dev,d/'mod.jar','named','srg',CACHE/'forge.jar',CACHE/'official.jar')
        with zipfile.ZipFile(d/'dest.jar','w') as z,zipfile.ZipFile(d/'mod.jar') as sub:
            mixin='MixinConfigs: dragonkingdoms.mixins.json,dragonkingdoms.compat.mixins.json\r\n'
            put(z,'META-INF/MANIFEST.MF',('Manifest-Version: 1.0\r\nImplementation-Version: '+VERSION+'\r\n'+mixin+'\r\n').encode())
            put(z,'META-INF/LICENSE',(ROOT/'LICENSE').read_bytes())
            for entry in sorted(sub.namelist()):
                if not entry.startswith('realm/kingdoms/'):raise ValueError(entry)
                put(z,entry,sub.read(entry))
            for f in sorted((source/'resources').rglob('*')):
                if f.is_file():
                    b=f.read_bytes()
                    if f.suffix in ('.json','.mcmeta'):json.loads(b)
                    if f.suffix=='.toml':b=b.replace(b'@VERSION@',VERSION.encode())
                    put(z,f.relative_to(source/'resources').as_posix(),b)
        validate(d/'dest.jar')
        (d/'dest.jar').replace(dest)
    print(dest.name,len(files),'sources',dest.stat().st_size,hashlib.sha256(dest.read_bytes()).hexdigest(),flush=True)

def districts(z,files,complete=True):
    """Verify each registered city has exactly one matching asset bundle."""
    base='realm/kingdoms/cities/'
    names=z.read(base+'index.txt').decode('ascii').splitlines()
    expected_plans=[f'{h}-{t}-{v}' for h in range(1,8) for t in range(3)
                    for v in ('ABC' if t==0 and h==7 else 'AB')]
    if (complete and names!=expected_plans) or set(names)-set(expected_plans):
        raise ValueError('Unexpected district set '+str(sorted(set(names)^set(expected_plans))))
    for h in {int(name[0]) for name in names}:
        if z.read(f'realm/kingdoms/border/{h}-1.dkf')[:4]!=b'DKF3':
            raise ValueError(f'Invalid charter {h}')
    for h in range(8):
        if z.read(f'realm/kingdoms/border/{h}-2.dkf')[:4]!=b'DKF3':
            raise ValueError(f'Invalid market charter {h}')
    listed=[]
    for f in sorted(files):
        if not f.startswith(base) or not f.endswith('.json'):continue
        h=int(Path(f).stem)
        for record in json.loads(z.read(f)):
            slot=('capital','village','keep').index(record['site'])
            key=f"{h}-{slot}-{record['variant']}"
            listed.append(key)
            expected={key+'.dki',key+'.dks'}
            if h!=record['house'] or set(record['files'])!=expected:
                raise ValueError('Mismatched metadata '+key)
            for resource,sha in record['files'].items():
                if hashlib.sha256(z.read(base+resource)).hexdigest()!=sha:
                    raise ValueError('Stale city data '+resource)
            if f'realm/kingdoms/streets/{key}.dkr' not in files or \
                    f'assets/dragonkingdoms/textures/gui/streets/{key.lower()}.png' not in files:
                raise ValueError('Missing navigation '+key)
    if not listed or sorted(listed)!=names or len(set(names))!=len(names):
        raise ValueError('Mismatched city index')
    for ext in ('.dki','.dks'):
        if {p for p in files if p.startswith(base) and p.endswith(ext)}!={base+k+ext for k in names}:
            raise ValueError('Orphan district asset '+ext)
    return len(names)


def validate(jar):
    """Check the closed production archive and cross-check the survey, roster and heraldry."""
    with zipfile.ZipFile(jar) as z:
        files=set(z.namelist())
        if len(files)!=len(z.namelist()) or z.testzip() is not None:
            raise ValueError('Corrupt archive')
        if any(n.endswith('.class') and not n.startswith('realm/kingdoms/') for n in files):
            raise ValueError('Unexpected class')
        if not {'realm/kingdoms/Kingdoms.class','META-INF/mods.toml','dragonkingdoms.mixins.json','dragonkingdoms.compat.mixins.json','pack.mcmeta'}<=files:
            raise ValueError('Incomplete mod')
        import re
        slots=re.compile(r'%%|%(?:([0-9]+)[$])?[-+#0,]*[0-9]*(?:[.][0-9]+)?([sdf])')
        def signature(text):
            order=0
            result=[]
            for slot in slots.finditer(text):
                index,kind=slot.groups()
                if not kind:continue  # escaped percent
                if index is None:order+=1
                result.append((order if index is None else int(index),kind))
            return sorted(result)
        def messages(lang):
            strings=json.loads(z.read(f'assets/dragonkingdoms/lang/{lang}.json'))
            return {key:signature(text) for key,text in strings.items()}
        if messages('zh_cn')!=messages('en_us'):
            raise ValueError('Inconsistent language keys or message arguments')
        reader=lambda n:z.read('realm/kingdoms/'+n).decode('utf8')
        entries=json.loads(reader('crowns.json'))
        sites=[list(map(int,l.split())) for l in reader('northwind.tsv').splitlines() if l.strip() and not l.startswith('#')]
        original={(i,k) for i in range(11) for k in range(3 if 1<=i<=7 else 1)}
        if [len(c['places']) for c in entries]!=[1]+[3]*10:raise ValueError('Invalid site catalogue')
        if len(entries)!=11 or len(sites)!=len(original) or {(h,t) for h,t,*_ in sites}!=original:
            raise ValueError('Incomplete chart')
        people=[s.split(' ',5) for s in reader('people.txt').splitlines()]
        if len(people)!=84 or len({s[0] for s in people})!=84 or any(not 0<=int(v[1])<12 for v in people):
            raise ValueError('Mismatched resident identity')
        if any(len(row)!=6 for row in people) or len({tuple(map(int,row[2:5])) for row in people})!=84:
            raise ValueError('Missing or duplicate Dragonhold workstations')
        for i,c in enumerate(entries):
            if 'assets/dragonkingdoms/textures/gui/seal_%d.png'%i not in files:
                raise ValueError('Missing crest')
            for f in c['enemies']:
                if f==i or i not in entries[f]['enemies']:raise ValueError('Non-reciprocal relation')
        if len([f for f in files if '/textures/folk/' in f and f.endswith('.png')])!=348:
            raise ValueError('Missing wardrobe')
        for h in (8,9,10):
            for t in (1,2):
                if z.read(f'realm/kingdoms/plans/{h}_{t}.dk')[:4]!=b'DHK1' or \
                   z.read(f'realm/kingdoms/streets/{h}-{t}-L.dkr')[:4]!=b'DKR1' or \
                   f'assets/dragonkingdoms/textures/gui/streets/{h}-{t}-l.png' not in files:
                    raise ValueError('Missing wayside plan')
        for h,t,x,y,south,r in sites:
            if h==0:continue
            plan=z.read(f'realm/kingdoms/plans/{h}_{t}.dk')
            if plan[:4]!=b'DHK1' or not 0<=r<4:raise ValueError('Invalid plan')
        # Verify the staged building stream and survey before touching a live profile.
        import struct
        grid=z.read('realm/kingdoms/surveys.bin')
        mark,count=struct.unpack('>4sI',grid[:8])
        if mark!=b'DHS1' or count!=814 or len(grid)!=8+11*count:raise ValueError('Frontier survey mismatch')
        cells=list(struct.iter_unpack('>hhBBBBBBB',grid[8:]))
        if len(set(row[:2] for row in cells))!=count:raise ValueError('Duplicate terrain tile')
        for i in range(8):
            plan=z.read(f'realm/kingdoms/border/{i}.dkf')
            if plan[:4]!=b'DKF2' or plan[4]!=5 or plan[40]!=6:
                raise ValueError('Missing town occupants '+str(i))
        print('Verified',districts(z,files),'city, village and keep bundles')
        fixtures={x.stem for x in (ROOT/'tests'/'forge').glob('*.java')}|{'TestTarget','ForgeCheck','Scenario','FrontierWorld','BeforeFrontier','ColdFrontier'}
        for group in ('legacy','visits','desktop','p5/crowns','p5/markets/client','p5/markets/current','p5/realm'):
            fixtures.update(x.stem for x in (ROOT/'tests'/group).glob('*.java'))
        if any(n.startswith('realm/kingdoms/tests/') or n.rsplit('/',1)[-1].split('$')[0].split('.')[0] in fixtures for n in files if n.endswith('.class')):
            raise ValueError('Test entry in mod')
        mixins=json.loads(z.read('dragonkingdoms.mixins.json'))
        compat=json.loads(z.read('dragonkingdoms.compat.mixins.json'))
        if mixins.get('required') is not True or mixins.get('injectors',{}).get('defaultRequire')!=1:
            raise ValueError('Runtime hooks must be required')
        if compat.get('required') is not False or compat.get('injectors',{}).get('defaultRequire')!=0:
            raise ValueError('Optional hooks must stay optional')
        if fixtures.intersection(mixins['mixins']) or fixtures.intersection(compat['mixins']):raise ValueError('Test hook in production manifest')
        if set(mixins['mixins'])!={'CourtPrice','LocalGossip','TradeCheck','VillageSites','StreetCover','MilitaryVehicle'}:
            raise ValueError('Missing or misplaced runtime hooks')
        if (compat['mixins']!=['SurfaceSpacing','DragonSeat'] or compat.get('client')!=['DragonEyes','DragonJaw'] or
            compat.get('plugin')!='realm.kingdoms.mixin.CompatMixinPlugin'):
            raise ValueError('Invalid optional compatibility manifest')
        for hook in mixins['mixins']+compat['mixins']+compat['client']:
            if 'realm/kingdoms/mixin/'+hook+'.class' not in files:raise ValueError('Missing hook '+hook)
        if 'realm/kingdoms/mixin/CompatMixinPlugin.class' not in files:
            raise ValueError('Missing compatibility mixin plugin')
        if ('version="'+VERSION+'"') not in z.read('META-INF/mods.toml').decode():raise ValueError('Wrong release version')
        if any(n.startswith(('com/github/alexthe666/','vectorwing/farmersdelight/')) for n in files):
            raise ValueError('Optional dependency packaged in the mod')
        for c in ('Accession','Dominion','Aerie','WarAlarm','WarMounts','BattleFlag','BannerSiege',
                  'client/FoundingScreen','client/BorderLayer','client/WarRoom','client/SandTable',
                  'Court','Justice','CourtBook','Reputation','Response','GuardOrder','Quote','Market','Territory',
                  'mixin/CourtPrice','mixin/LocalGossip','mixin/TradeCheck','Mandate','client/Standing','BookIO','Chronicle','Charter','Expanse','Watch','Ledger','Masonry','Causeway','People','Labour','Frontier','Muster','Claims','ResidentIndex','Census','Landmarks','Human','client/FrontierBook',
                  'Steward','Stewardship','ShopGuide','DepotJournal','HaulPath','CivicWire','client/GateSurvey','client/NearRoad','client/Regency'):
            if f'realm/kingdoms/{c}.class' not in files:raise ValueError('Missing '+c)
        if 'assets/dragonkingdoms/textures/gui/marches.png' not in files:raise ValueError('Missing regional chart')
    print('Verified 11 flags, 24 original sites, 814 terrain tiles, 8 progressive towns, 84 identities and 348 outfits')

if __name__=='__main__':
    if sys.argv[1:]==['setup']:setup()
    elif sys.argv[1:]==['inputs']:check_inputs()
    elif sys.argv[1:]==['verify']:validate(INST/'mods'/JAR)
    elif not sys.argv[1:]:assemble()
    else:raise SystemExit('python -B build.py [setup | inputs | verify]')
