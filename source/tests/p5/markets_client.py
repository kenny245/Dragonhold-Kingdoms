"""Opt-in graphical smoke test, private Windows desktop with a fresh world or published starter.
Run after build.py in an isolated Forge installation. No user credentials or save.
"""
import argparse, hashlib, json, os, shutil, sys, tempfile, zipfile
from pathlib import Path

if os.name!='nt':raise SystemExit('Private Windows desktop required')
ROOT=Path(__file__).resolve().parents[2]
sys.path[:0]=[str(ROOT/'tests'),str(ROOT)]
import quiet as q
from windows_client import isolated
from build import MC, INST, LIB, CACHE, ID, FORGE, MCP

def unpack(starter,desk):
    sys.path.insert(0,str(ROOT/'tools'))
    import package_hmcl as pkg
    sums=(ROOT.parent/'SHA256SUMS').read_text('utf8').splitlines()
    if f"{pkg.digest(starter.read_bytes())}  {pkg.OUTPUT}" not in sums:
        raise ValueError('Use the release starter verified by SHA256SUMS')
    with zipfile.ZipFile(starter) as z:
        members=pkg.checked(z)
        if f"{members[pkg.NEW]}  {q.JAR}" not in sums or z.read(pkg.NEW)!=(CACHE/q.JAR).read_bytes():
            raise ValueError('Expected the verified release JAR in the pack and local build')
        for key in members:
            if key==pkg.NEW or not key.startswith(('minecraft/mods/','minecraft/config/','minecraft/shaderpacks/',pkg.WORLD)):
                continue
            dest=desk/key.removeprefix('minecraft/')
            if not dest.resolve().is_relative_to(desk) or dest.exists():raise ValueError(key)
            dest.parent.mkdir(parents=True,exist_ok=True)
            dest.write_bytes(z.read(key))
    return Path(pkg.WORLD).name

def dependencies(starter,desk,royal=False):
    # A pinned release provides the other mods. Never extract worlds, profiles
    # or the old kingdom JAR into a candidate test.
    sys.path.insert(0,str(ROOT/'tools'))
    import package_hmcl as pkg
    old = '4dca31f4e2aaf87f0d58b09efba33f885d75b5989c670e07b50fa920f0b6f8de'
    with starter.open('rb') as stream:
        digest = hashlib.file_digest(stream,'sha256').hexdigest()
    if royal:
        if digest!='ba6efe5e6070547f3e22968f5435636c5f92099511741e0c42a1e26f612b5a24':
            raise ValueError('Expected the public 1.6.0 HMCL pack')
    elif digest not in (old,'0c6b046c9d9ebd7b91d0d06782d92f6b199add95571b7c363172afe41c405539'):
        raise ValueError('Expected the public 1.5.0 or 1.5.1 HMCL starter')
    with zipfile.ZipFile(starter) as pack:
        for key in pack.namelist():
            if not key.startswith(('minecraft/mods/','minecraft/config/','minecraft/shaderpacks/')) or key.endswith('/'):
                continue
            if key.startswith('minecraft/mods/DragonholdKingdoms-'):continue
            out=desk/key.removeprefix('minecraft/')
            if not out.resolve().is_relative_to(desk) or out.exists():raise ValueError('Ambiguous entry')
            out.parent.mkdir(exist_ok=True,parents=True)
            data=pack.read(key)
            out.write_bytes(pkg.replace_shader(data) if digest==old and key==pkg.SHADER else data)

def first_pack(starter,desk,snapshot):
    import uuid
    dependencies(starter,desk)
    if not snapshot:return '00000000000040008000000000000151'
    import nbtlib
    snapshot=snapshot.resolve(strict=True)
    if not (snapshot/'level.dat').is_file() or desk.is_relative_to(snapshot):
        raise ValueError('Expected a closed world folder')
    target=desk/'saves'/'Lab'
    for path in snapshot.rglob('*'):
        if path.is_symlink() or not path.resolve().is_relative_to(snapshot):raise ValueError('Linked source')
        if not path.is_file() or path.name=='session.lock':continue
        dest=target/path.relative_to(snapshot)
        dest.parent.mkdir(exist_ok=True,parents=True)
        shutil.copyfile(path,dest)
    raw=nbtlib.load(target/'level.dat')['Data']['Player']['UUID']
    return uuid.UUID(bytes=b''.join(int(n).to_bytes(4,'big',signed=True) for n in raw)).hex

def run(delight,lang,tour=False,hmcl=None,founding=False,ice=False,dominion=False,siege=False,
        first=None,seed=None,snapshot=None,radius=32,interrupt=False,place_egg=False,
        reference=None,measure=False,seat=5,tour_court=False,diagnose=False,steady=False,walk_to=None,remap_keys=False,
        wyverns=None,guardian=None,siege_pack=None):
    original = reference or CACHE/q.JAR
    if reference:
        expected=('dbfd685b2d33aa84034e3bd851ef5c404580d32d6599750a7d6da4fcf574e08e' if siege else
                  '92b0c04472aff1270c9413a743eed1ec768b5126cebad88da06057a5c2ee24b9')
        if hashlib.sha256(reference.read_bytes()).hexdigest()!=expected:
            raise ValueError('Expected official 1.6.0 siege reference' if siege else 'Expected the official 1.5.1 reference JAR')
    home=CACHE/'market-visits';home.mkdir(parents=True,exist_ok=True)
    desk=Path(tempfile.mkdtemp(prefix='pack-' if hmcl else 'delight-' if delight else 'plain-',dir=home)).resolve()
    assert desk.parent==home.resolve()
    q.QA=desk
    mods=desk/'mods';mods.mkdir()
    native=desk/'native';native.mkdir()
    (desk/'sandbox').touch()
    (home/'last').write_text(str(desk),encoding='utf8')
    print('Private fixture',desk,flush=True)
    with tempfile.TemporaryDirectory(dir=desk) as tmp:
        d=Path(tmp)
        source=Path(__file__).with_name('markets')/'client'/('FirstVisit.java' if first else 'MarketVisit.java')
        dev=CACHE/'main-dev.jar'
        q.compile_to([source],d/'classes',[dev,*q.setup()])
        q.pack(d/'classes',d/'visit-dev.jar')
        q.remap(d/'visit-dev.jar',d/'visit.jar','named','srg',CACHE/'forge.jar',CACHE/'official.jar',dev)
        jar=mods/original.name
        shutil.copyfile(original,jar)
        with zipfile.ZipFile(jar,'a') as z,zipfile.ZipFile(d/'visit.jar') as probe:
            for name in probe.namelist():
                assert name.startswith('realm/kingdoms/client/FirstVisit' if first else 'realm/kingdoms/MarketVisit') and name not in z.namelist()
                q.put(z,name,probe.read(name))
        with zipfile.ZipFile(jar) as z,zipfile.ZipFile(original) as source_jar:
            assert all(z.read(n)==source_jar.read(n) for n in source_jar.namelist())
    offline='00000000000040008000000000000140'
    if first:
        offline=first_pack(first,desk,snapshot)
        ice=True
    if siege_pack:
        dependencies(siege_pack,desk,royal=True)
    elif ice and not hmcl and not first:
        for prefix in ('iceandfire-','citadel-'):
            source,=(INST/'mods').glob(prefix+'*.jar')
            shutil.copyfile(source,mods/source.name)
        if wyverns:
            with zipfile.ZipFile(wyverns) as z:assert b'triunewyverns' in z.read('META-INF/mods.toml')
            shutil.copyfile(wyverns,mods/wyverns.name)
    if delight:
        with zipfile.ZipFile(delight) as z:assert b'farmersdelight' in z.read('META-INF/mods.toml')
        shutil.copyfile(delight,mods/delight.name)
    assert snapshot or not (desk/'saves').exists()
    world=unpack(hmcl,desk) if hmcl else None
    j=json.loads((INST/(ID+'.json')).read_bytes())
    assert j['mainClass']=='cpw.mods.bootstraplauncher.BootstrapLauncher'
    jars=[]
    for lib in j['libraries']:
        entry=lib.get('downloads',{}).get('artifact')
        if not entry:continue
        path=LIB/entry['path']
        if not path.is_file() or 'natives-' in path.name and not path.name.endswith('natives-windows.jar'):continue
        jars.append(path)
        if path.name.endswith('natives-windows.jar'):
            with zipfile.ZipFile(path)as z:
                for name in z.namelist():
                    if name.endswith('.dll'):(native/Path(name).name).write_bytes(z.read(name))
    cp=os.pathsep.join(str(p) for p in dict.fromkeys(jars+[INST/(ID+'.jar')]))
    args=['-Ddk.sandbox='+desk.as_posix(),'-Ddk.delight='+str(bool(delight or hmcl or first or siege_pack)).lower(),
          '-Xms320M','-Xmx5G' if hmcl or first or siege_pack else '-Xmx3100M','-XX:ActiveProcessorCount=3','-Dfile.encoding=UTF-8',
          '-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=warn','-Dforge.disableVersionCheck=true',
          '-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9',
          '-Dsun.net.client.defaultConnectTimeout=1500','-Dsun.net.client.defaultReadTimeout=1500',
          '-Duser.home='+desk.as_posix(),'-Djava.io.tmpdir='+native.as_posix()]
    if first:
        args.remove('-XX:ActiveProcessorCount=3')
        args.extend(['-Ddk.seed='+str(seed or 0),'-Ddk.radius='+str(radius)])
        args.append('-Ddk.seat='+str(seat))
        if reference:args.append('-Ddk.reference=true')
        if measure:args.append('-Ddk.measure=true')
        if steady:args.append('-Ddk.steady=true')
        if remap_keys:args.append('-Ddk.keys=true')
        if diagnose:args.extend(['-Ddk.timings=true','-Xlog:gc,safepoint:file=events.log:uptimemillis,tags'])
        if tour_court:args.append('-Ddk.court=true')
        if walk_to:
            import re
            assert re.fullmatch(r'-?\d+,-?\d+,-?\d+(;-?\d+,-?\d+,-?\d+){1,63}',walk_to)
            args.append('-Ddk.walkTo='+walk_to)
        if snapshot:args.append('-Ddk.copy=true')
        if interrupt:args.append('-Ddk.interrupt=true')
        if place_egg:args.append('-Ddk.placeEgg=true')
    if siege:args.append('-Ddk.siege=true')
    if guardian:args.append('-Ddk.guardian='+str(('fire','ice','lightning').index(guardian)+1))
    if dominion:args.append('-Ddk.dominion=true')
    if founding:args.append('-Ddk.founding=true')
    if ice or hmcl:args.append('-Ddk.ice=true')
    if tour:args.append('-Ddk.tour=true')
    if world and not (founding or dominion or siege):args.append('-Ddk.starter='+world)
    replacements=dict(version_name=ID,primary_jar_name=ID+'.jar',natives_directory=native,library_directory=LIB,
                      classpath_separator=';',launcher_name='MarketChecks',launcher_version='1.0',classpath=cp)
    for value in j['arguments']['jvm']:
        if not isinstance(value,str):continue
        for name,replacement in replacements.items():value=value.replace(chr(36)+'{'+name+'}',str(replacement))
        assert chr(36)+'{' not in value
        if value.startswith(('-Djava.library.path=','-Djna.tmpdir=','-Dorg.lwjgl.system.SharedLibraryExtractPath=','-Dio.netty.native.workdir=')):
            value=value.split('=',1)[0]+'='+native.as_posix()
        args.append(value.replace(chr(92),'/'))
    args += [j['mainClass'],'--username','MarketGuest','--version',ID,'--gameDir',desk.as_posix(),
        '--assetsDir',(MC/'assets').as_posix(),'--assetIndex',j.get('assets','5'),
        '--uuid',offline,'--accessToken','0','--clientId','0','--xuid','0',
        '--userType','legacy','--versionType','release','--launchTarget','forgeclient',
        '--fml.forgeVersion',FORGE.split('-')[1],'--fml.mcVersion','1.20.1','--fml.forgeGroup','net.minecraftforge',
        '--fml.mcpVersion',MCP.split('-')[1],'--width','1280','--height','720']
    (desk/'client.args').write_text('\n'.join('"'+x+'"' for x in args)+'\n',encoding='utf8')
    settings=dict(version=3465,lang=lang,fullscreen='false',pauseOnLostFocus='false',maxFps=30,
        renderDistance=radius if first else 6,simulationDistance=6 if first else 5,guiScale=2,soundCategory_master=0.0,soundCategory_music=0.0,
        enableVsync='false',tutorialStep='none',skipMultiplayerWarning='true',onboardAccessibility='false',
        graphicsMode=1,entityDistanceScaling=1.0,bobView='false',viewBobbing='false')
    (desk/'options.txt').write_text(''.join(str(k)+':'+str(v)+'\n' for k,v in settings.items()),encoding='utf8')
    os.environ['ALSOFT_DRIVERS']='null'
    os.environ.pop('JAVA_TOOL_OPTIONS',None)
    java=q.J17.with_name('javaw.exe')
    assert java.is_file()
    print('Reference SHA-256' if reference else 'Candidate SHA-256',hashlib.sha256(original.read_bytes()).hexdigest(),flush=True)
    code=isolated(java,['@client.args'],desk,timeout_ms=1200000 if tour else 720000)
    log=(desk/'client.log').read_text('utf8',errors='replace').splitlines()
    print('Exit',code,desk,flush=True)
    tag='DK151' if first else 'DK140'
    print('\n'.join(s[:300] for s in log if tag+' ' in s)[-5000:])
    if code!=0 or not any(tag+' PASS' in line for line in log):
        print('\n'.join(l[:260] for l in log[-18:]))
        raise SystemExit(1)

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    mode=parser.add_mutually_exclusive_group()
    mode.add_argument('--delight',type=Path)
    mode.add_argument('--hmcl',type=Path,help='Run the signed-off HMCL starter with pack mods, config and shaders')
    mode.add_argument('--siege-pack',type=Path,help='Test a candidate with the pinned 1.6.0 mods, config and shaders in a fresh siege')
    parser.add_argument('--lang',choices=['zh_cn','en_us'],default='zh_cn')
    parser.add_argument('--tour',action='store_true',help='Visit all fourteen new villages and outposts in a fresh world')
    parser.add_argument('--siege',action='store_true',help='Assemble two armies in a real market, hold a standard and reload')
    parser.add_argument('--dominion',action='store_true',help='Survey, sign and construct a camp in a new 1.5 world')
    parser.add_argument('--founding',action='store_true',help='Choose Goldgrain, check a replay and reload the new charter')
    parser.add_argument('--ice',action='store_true',help='Include the isolated installation’s Ice and Fire and Citadel')
    parser.add_argument('--wyverns',type=Path,help='Exercise the optional Triune Wyverns renderer in a siege')
    parser.add_argument('--guardian',choices=['fire','ice','lightning'],help='Exercise this royal egg in a fresh siege')
    mode.add_argument('--first-pack',type=Path,help='New ruler/first trade, with dependencies from a pinned 1.5.0 or 1.5.1 pack')
    parser.add_argument('--seed',type=int,help='New survival map seed')
    parser.add_argument('--snapshot',type=Path,help='Read-only input. Copy a closed test world to a unique private directory')
    parser.add_argument('--radius',type=int,choices=range(2,33),default=32)
    parser.add_argument('--interrupt',action='store_true',help='Exit after signature, before receipt, and resume')
    parser.add_argument('--place-egg',action='store_true',help='After checking the reload, place a fresh ice egg and verify the owner tip')
    parser.add_argument('--reference',type=Path,help='Compare against the official 1.5.1 court or 1.6.0 siege JAR')
    parser.add_argument('--measure',action='store_true',help='Record server tick samples for arrival, walking and a stationary court visit')
    parser.add_argument('--seat',type=int,choices=range(8),default=5,help='Country index, zero for the wilderness')
    parser.add_argument('--tour-court',action='store_true',help='Visit the court, civil works and delegation screens')
    parser.add_argument('--diagnose',action='store_true',help='Write JVM collection and safepoint timings beside tick samples')
    parser.add_argument('--steady',action='store_true',help='Wait for 200 unchanged loaded-chunk counts before the measured stationary visit')
    parser.add_argument('--walk-to',help='New test world only. Walk a surveyed route x,y,z;x,y,z and point at the last lot')
    parser.add_argument('--remap-keys',action='store_true',help='Exercise the HUD and court after rebinding the three configurable keys in the private instance')
    args=parser.parse_args()
    if args.siege_pack:
        if args.wyverns or args.founding or args.dominion or args.tour:
            parser.error('The siege pack supplies its own renderer and scenario')
        args.siege=args.ice=True
    royal=args.siege and args.ice and not (args.first_pack or args.hmcl or args.founding or args.dominion or args.tour)
    if (args.wyverns or args.guardian) and not royal:
        parser.error('Guardian options require --siege --ice without a pack or other scenario')
    if args.remap_keys and (not args.tour_court or args.reference or args.snapshot):
        parser.error('Rebinding requires a new candidate world and a court tour')
    if args.walk_to and (args.seed is None or args.reference or args.measure or args.tour_court or args.snapshot):
        parser.error('--walk-to requires a separate new world without other tours')
    if args.steady and not args.measure:parser.error('--steady requires --measure')
    if args.diagnose and not args.measure:parser.error('--diagnose requires --measure')
    if (args.reference and not royal or args.measure or args.seat!=5 or args.tour_court) and not args.first_pack:
        parser.error('Court and comparison runs require the pinned pack')
    if args.reference and args.tour_court:
        parser.error('Only the new court has these controls')
    if (args.interrupt or args.place_egg) and not (args.first_pack and args.seed is not None):
        parser.error('Interruption and egg placement require a new world')
    if args.first_pack:
        if (args.seed is None)==(args.snapshot is None) or args.tour or args.siege or args.founding or args.dominion:
            parser.error('--first-pack needs either --seed or --snapshot, without other test modes')
    elif args.snapshot or args.seed is not None:
        parser.error('Use --first-pack with --seed or --snapshot')
    run(args.delight,args.lang,args.tour,args.hmcl,args.founding,args.ice,args.dominion,args.siege,args.first_pack,args.seed,args.snapshot,args.radius,args.interrupt,args.place_egg,args.reference,args.measure,args.seat,args.tour_court,args.diagnose,args.steady,args.walk_to,args.remap_keys,args.wyverns,args.guardian,args.siege_pack)
