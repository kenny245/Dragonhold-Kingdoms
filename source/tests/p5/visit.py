"""Run a 1.20.1 integration visit on a private Windows desktop and a disposable copy only."""
import os,sys,shutil,json,tempfile,zipfile,subprocess as sp
from pathlib import Path
here=Path(__file__).resolve().parent
root=here.parents[1]
sys.path[:0]=[str(root),str(root/'tests')]
from build import ROOT,JDK,MC,LIB,CACHE,JAR,put,remap,setup,INST,ID
from windows_client import isolated
import quiet
quiet.QA=CACHE/'checks'
quiet.QA.mkdir(parents=True,exist_ok=True)
pack=Path(sys.argv[1]).resolve(strict=True)
work=CACHE/'visits'
work.mkdir(exist_ok=True)
profile=ID
world='Northwind_Seven_1201'
def compile_visit(probe="PeopleVisit"):
    dev=CACHE/'main-dev.jar'
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
        d=Path(tmp)
        sources=[here/(probe+'.java')]
        if probe=='PeopleVisit':sources.append(here/'EvidenceEncoder.java')
        quiet.compile_to(sources,d/'classes',[dev,*setup()])
        quiet.pack(d/'classes',d/'visit-dev.jar')
        remap(d/'visit-dev.jar',CACHE/'visit.jar','named','srg',CACHE/'forge.jar',CACHE/'official.jar',dev)
def launch(mode,save):
    measured=mode in ('baseline','measure')
    source=Path(sys.argv[4]).resolve(strict=True) if mode=='baseline' else CACHE/JAR
    desk=Path(tempfile.mkdtemp(prefix='hidden-'+mode+'-',dir=work)).resolve()
    assert desk.parent==work
    (work/('last-'+mode)).write_text(str(desk))
    for name in ['mods','config','shaderpacks','resourcepacks']:
        if (pack/name).exists():shutil.copytree(pack/name,desk/name)
    dest=desk/'saves'/world
    if mode=='baseline':
        import hashlib
        if not (save/'.benchmark-only').is_file() or hashlib.sha256(source.read_bytes()).hexdigest()!='3ad1d9c58846d637504566677ca312ed36329c99e35697e16a48dbd5eba2b05b':
            raise ValueError('A marked pre-migration test copy and v1.2.54 Forge 1.20.1 JAR are required')
    elif not (save/'.dragonhold-p5-migration.json').is_file():raise ValueError('Use the verified test COPY only')
    if measured:(desk/'.test-only').touch()
    shutil.copytree(save,dest)
    jar=desk/'mods'/source.name
    probe_name='TownVisit' if measured else 'PeopleVisit'
    if list((desk/'mods').glob('DragonholdKingdoms*.jar')):raise ValueError('Test dependencies must not contain Dragonhold Kingdoms')
    shutil.copyfile(source,jar)
    assert jar.read_bytes()==source.read_bytes()
    with zipfile.ZipFile(jar,'a') as z,zipfile.ZipFile(CACHE/'visit.jar') as probe:
        for name in probe.namelist():
            assert name.startswith(('realm/kingdoms/'+probe_name,'realm/kingdoms/EvidenceEncoder')) and name not in z.namelist()
            put(z,name,probe.read(name))
    j=json.loads((INST/(profile+'.json')).read_text('utf8'))
    jars=[]
    for item in j['libraries']:
        art=item.get('downloads',{}).get('artifact')
        if not art:continue
        if ':natives-' in item['name'] and not item['name'].endswith(':natives-windows'):continue
        p=LIB/art['path']
        if p.is_file():jars.append(p)
    cp=os.pathsep.join(str(f) for f in dict.fromkeys(jars+[INST/(profile+'.jar')]))
    native=desk/'natives';native.mkdir()
    for f in jars:
        if f.name.endswith('natives-windows.jar'):
            with zipfile.ZipFile(f) as z:
                for name in z.namelist():
                    if name.endswith('.dll'):(native/Path(name).name).write_bytes(z.read(name))
    repl=dict(version_name=profile,primary_jar_name=profile+'.jar',natives_directory=native,library_directory=LIB,classpath_separator=';',launcher_name='DragonholdChecks',launcher_version='1.0',classpath=cp,game_directory=desk,assets_root=MC/'assets',assets_index_name=j['assets'],auth_player_name='NorthwindVisit',auth_uuid='00000000000040008000000000000017',auth_access_token='0',auth_xuid='0',clientid='0',user_type='legacy',version_type='release')
    def expand(v):
        for name,rep in repl.items():v=v.replace(chr(36)+'{'+name+'}',str(rep))
        if chr(36)+'{' in v:raise ValueError(v)
        return v.replace('\\','/')
    args=['-Ddk.sandbox='+desk.as_posix(),'-Ddk.stage='+mode,'-Xms384M','-Xmx3744M','-XX:ActiveProcessorCount=3','-Dfile.encoding=UTF-8','-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=info','-Djava.net.preferIPv4Stack=true','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9','-Dsun.net.client.defaultConnectTimeout=1600','-Dsun.net.client.defaultReadTimeout=1600']
    if mode in ('film','watch'):
        import imageio_ffmpeg
        args+=['-Drealm.encoder='+Path(imageio_ffmpeg.get_ffmpeg_exe()).as_posix(),'-Drealm.media='+desk.as_posix()]
    args+=[expand(x) for x in j['arguments']['jvm'] if isinstance(x,str)]
    args+=[j['mainClass']]+[expand(x) for x in j['arguments']['game'] if isinstance(x,str)]+['--width','1280','--height','720']
    (desk/'client.args').write_text('\n'.join('"'+x+'"'for x in args),encoding='utf8')
    options=dict(line.split(':',1) for line in (pack/'options.txt').read_text('utf8').splitlines() if ':' in line)
    options.update(fullscreen='false',pauseOnLostFocus='false',maxFps=35,renderDistance=7,simulationDistance=6,guiScale=3,soundCategory_master=0.0,enableVsync='false')
    (desk/'options.txt').write_text(''.join(str(k)+':'+str(v)+'\n' for k,v in options.items()))
    os.environ['ALSOFT_DRIVERS']='null'
    java=quiet.J17
    status=isolated(java,['@client.args'],desk,timeout_ms=1100000 if measured else 740000)
    lines=(desk/'client.log').read_text('utf8',errors='replace').splitlines()
    print('Exit',status,'directory',desk,flush=True)
    print('\n'.join(x[:400] for x in lines if 'DKP5 ' in x or 'TriuneWyverns/' in x)[-3000:])
    if status or not any('DKP5 PASS '+mode in x for x in lines):
        print('\n'.join(x[:230] for x in lines[-10:]))
        sys.exit(1)

if __name__=='__main__':
    mode=sys.argv[3] if len(sys.argv)>3 else 'visit'
    if mode not in ('visit','return','compile','ui','film','supply','evening','watch','outpost','campaign','audience','baseline','measure','compileMeasure'):raise ValueError(mode)
    compile_visit('TownVisit' if mode in ('baseline','measure','compileMeasure') else 'PeopleVisit')
    if mode not in ('compile','compileMeasure'):launch(mode,Path(sys.argv[2]).resolve(strict=True))
