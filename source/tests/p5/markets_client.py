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

def run(delight,lang,tour=False,hmcl=None,founding=False,ice=False,dominion=False,siege=False):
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
        source=Path(__file__).with_name('markets')/'client'/'MarketVisit.java'
        dev=CACHE/'main-dev.jar'
        q.compile_to([source],d/'classes',[dev,*q.setup()])
        q.pack(d/'classes',d/'visit-dev.jar')
        q.remap(d/'visit-dev.jar',d/'visit.jar','named','srg',CACHE/'forge.jar',CACHE/'official.jar',dev)
        jar=mods/q.JAR
        shutil.copyfile(CACHE/q.JAR,jar)
        with zipfile.ZipFile(jar,'a') as z,zipfile.ZipFile(d/'visit.jar') as probe:
            for name in probe.namelist():
                assert name.startswith('realm/kingdoms/MarketVisit') and name not in z.namelist()
                q.put(z,name,probe.read(name))
        with zipfile.ZipFile(jar) as z,zipfile.ZipFile(CACHE/q.JAR) as original:
            assert all(z.read(n)==original.read(n) for n in original.namelist())
    if ice and not hmcl:
        for prefix in ('iceandfire-','citadel-'):
            source,=(INST/'mods').glob(prefix+'*.jar')
            shutil.copyfile(source,mods/source.name)
    if delight:
        with zipfile.ZipFile(delight) as z:assert b'farmersdelight' in z.read('META-INF/mods.toml')
        shutil.copyfile(delight,mods/delight.name)
    assert not (desk/'saves').exists()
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
    args=['-Ddk.sandbox='+desk.as_posix(),'-Ddk.delight='+str(bool(delight or hmcl)).lower(),
          '-Xms320M','-Xmx5G' if hmcl else '-Xmx3100M','-XX:ActiveProcessorCount=3','-Dfile.encoding=UTF-8',
          '-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=warn','-Dforge.disableVersionCheck=true',
          '-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9',
          '-Dsun.net.client.defaultConnectTimeout=1500','-Dsun.net.client.defaultReadTimeout=1500',
          '-Duser.home='+desk.as_posix(),'-Djava.io.tmpdir='+native.as_posix()]
    if siege:args.append('-Ddk.siege=true')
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
        '--uuid','00000000000040008000000000000140','--accessToken','0','--clientId','0','--xuid','0',
        '--userType','legacy','--versionType','release','--launchTarget','forgeclient',
        '--fml.forgeVersion',FORGE.split('-')[1],'--fml.mcVersion','1.20.1','--fml.forgeGroup','net.minecraftforge',
        '--fml.mcpVersion',MCP.split('-')[1],'--width','1280','--height','720']
    (desk/'client.args').write_text('\n'.join('"'+x+'"' for x in args)+'\n',encoding='utf8')
    settings=dict(version=3465,lang=lang,fullscreen='false',pauseOnLostFocus='false',maxFps=30,
        renderDistance=6,simulationDistance=5,guiScale=2,soundCategory_master=0.0,soundCategory_music=0.0,
        enableVsync='false',tutorialStep='none',skipMultiplayerWarning='true',onboardAccessibility='false',
        graphicsMode=1,entityDistanceScaling=1.0,bobView='false',viewBobbing='false')
    (desk/'options.txt').write_text(''.join(str(k)+':'+str(v)+'\n' for k,v in settings.items()),encoding='utf8')
    os.environ['ALSOFT_DRIVERS']='null'
    os.environ.pop('JAVA_TOOL_OPTIONS',None)
    java=q.J17.with_name('javaw.exe')
    assert java.is_file()
    print('Candidate SHA-256',hashlib.sha256((CACHE/q.JAR).read_bytes()).hexdigest(),flush=True)
    code=isolated(java,['@client.args'],desk,timeout_ms=1200000 if tour else 720000)
    log=(desk/'client.log').read_text('utf8',errors='replace').splitlines()
    print('Exit',code,desk,flush=True)
    print('\n'.join(s[:300] for s in log if 'DK140 ' in s)[-3000:])
    if code!=0 or not any('DK140 PASS' in line for line in log):
        print('\n'.join(l[:260] for l in log[-18:]))
        raise SystemExit(1)

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    mode=parser.add_mutually_exclusive_group()
    mode.add_argument('--delight',type=Path)
    mode.add_argument('--hmcl',type=Path,help='Run the signed-off HMCL starter with pack mods, config and shaders')
    parser.add_argument('--lang',choices=['zh_cn','en_us'],default='zh_cn')
    parser.add_argument('--tour',action='store_true',help='Visit all fourteen new villages and outposts in a fresh world')
    parser.add_argument('--siege',action='store_true',help='Assemble two armies in a real market, hold a standard and reload')
    parser.add_argument('--dominion',action='store_true',help='Survey, sign and construct a camp in a new 1.5 world')
    parser.add_argument('--founding',action='store_true',help='Choose Goldgrain, check a replay and reload the new charter')
    parser.add_argument('--ice',action='store_true',help='Include the isolated installation’s Ice and Fire and Citadel')
    args=parser.parse_args()
    run(args.delight,args.lang,args.tour,args.hmcl,args.founding,args.ice,args.dominion,args.siege)
