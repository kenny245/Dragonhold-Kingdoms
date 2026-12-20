"""Isolated Windows client checks. Temporary Northwind fixture, offline test
identity, null audio and a separate hidden desktop. No player save or installed
mod is opened for writing. Outputs stay inside .build/p5-ui.
"""
from pathlib import Path
import sys,os,shutil,zipfile,json,tempfile
TEST=Path(__file__).resolve().parents[1]
H=TEST.parent/'.build'/'p5-ui'
H.mkdir(parents=True,exist_ok=True)
sys.path.insert(0,str(TEST))
import quiet
quiet.QA=H
from build import *
from windows_client import isolated
def compile_visit():
    with tempfile.TemporaryDirectory(dir=H) as stage:
        p=Path(stage)/'classes'
        dev=CACHE/'main-dev.jar'
        quiet.compile_to([TEST/'p5/EnglishVisit.java'],p,[dev]+setup())
        quiet.pack(p,H/'visit-dev.jar')
        remap(H/'visit-dev.jar',H/'visit.jar','named','srg',CACHE/'official.jar',CACHE/'forge.jar',dev)

def game(run,width,height,lang,scale):
    root=Path(tempfile.mkdtemp(prefix='screen-',dir=H))
    (root/'mods').mkdir()
    import runpy
    world=root/'saves/Realm'
    (world/'data').mkdir(parents=True)
    source=runpy.run_path(str(ROOT.parent/'make_starter.py'))
    (world/'level.dat').write_bytes(source['world']())
    (world/'data/dragonhold.guard').write_bytes(bytes(672*672//8))
    f=root/'mods'/JAR
    shutil.copyfile(CACHE/JAR,f)
    with zipfile.ZipFile(f,'a') as dest,zipfile.ZipFile(H/'visit.jar') as z:
        for name in z.namelist():
            assert name.startswith('realm/kingdoms/EnglishVisit') and name not in dest.namelist()
            put(dest,name,z.read(name))
    j=json.loads((INST/(ID+'.json')).read_text('utf8'))
    files=[LIB/k['downloads']['artifact']['path'] for k in j['libraries'] if 'artifact' in k.get('downloads',{})]
    cp=os.pathsep.join(str(f)for f in dict.fromkeys(files+[INST/(ID+'.jar')])if f.exists())
    variables=dict(version_name=ID,primary_jar_name=ID+'.jar',natives_directory=(INST/'natives-windows-x86_64'),library_directory=LIB,classpath_separator=';',launcher_name='ForgeChecks',launcher_version='1.0',classpath=cp,game_directory=root,assets_root=MC/'assets',assets_index_name=j['assets'],auth_player_name='FrontierVisit',auth_uuid='00000000000040008000000000000017',auth_access_token='0',auth_xuid='0',clientid='0',user_type='legacy',version_type='release')
    def expand(v):
     for name,rep in variables.items():v=v.replace(chr(36)+'{'+name+'}',str(rep))
     return v.replace('\\','/')
    args=['-Dcheck.mode='+run,'-Dcheck.desktop='+root.as_posix(),'-Xms256M','-Xmx2350M','-XX:ActiveProcessorCount=3','-Dfile.encoding=UTF-8','-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=warn','-Djava.net.preferIPv4Stack=true','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9','-Dsun.net.client.defaultConnectTimeout=1300','-Dsun.net.client.defaultReadTimeout=1300']
    args+=['-Dcheck.width='+str(width),'-Dcheck.height='+str(height),'-Dcheck.scale='+str(scale)]+[expand(x)for x in j['arguments']['jvm'] if type(x)==str]
    args+=[j['mainClass']]+[expand(x)for x in j['arguments']['game'] if type(x)==str]+['--width',str(width),'--height',str(height)]
    (root/'client.args').write_text('\n'.join('"'+x+'"'for x in args),encoding='utf8')
    (root/'options.txt').write_text(f'version:2975\nlang:{lang}\nguiScale:{scale}\nrenderDistance:5\nsimulationDistance:5\npauseOnLostFocus:false\nmaxFps:35\nfullscreen:false\nsoundCategory_master:0.0\ntutorialStep:none\n',encoding='utf8')
    (H/'last').write_text(str(root),encoding='utf8')
    os.environ['ALSOFT_DRIVERS']='null'
    code=isolated(quiet.J17,['@client.args'],root)
    lines=(root/'client.log').read_text('utf8',errors='replace').splitlines()
    print('\n'.join(x for x in lines if 'VISIT' in x))
    if code or not any(' PASS ' in x for x in lines):
     print('\n'.join(lines[-12:]))
     raise SystemExit(1)
if __name__=='__main__':
    compile_visit()
    if 'compile' not in sys.argv:game('en',1100,680,'en_us',2)
