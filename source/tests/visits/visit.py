"""Real Forge client visits. A test observer is added to a separate JAR
copy. All games, reports and images remain under .build/visits.
"""
from pathlib import Path
import hashlib,json,os,re,shutil,sys,tempfile,zipfile
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent))
from windows_client import isolated
import quiet
from build import CACHE,ID,INST,JAR,LIB,MC,put,remap,setup
H=CACHE/'visits'
H.mkdir(exist_ok=True,parents=True)
quiet.QA=H

def compile_visit():
 with tempfile.TemporaryDirectory(dir=H) as stage:
  p=Path(stage)/'classes'
  dev=CACHE/'main-dev.jar'
  quiet.compile_to(sorted(HERE.glob('*.java')),p,[dev]+setup())
  quiet.pack(p,H/'visit-dev.jar')
  remap(H/'visit-dev.jar',H/'visit.jar','named','srg',CACHE/'official.jar',CACHE/'forge.jar',dev)
def game():
 jar='DragonholdKingdoms-1.2.3-forge-1.18.2.jar' if os.environ.get("P4_LEGACY")=="true" else JAR
 root=Path(tempfile.mkdtemp(prefix='screen-',dir=H))
 (root/'mods').mkdir()
 profile=os.environ.get('P4_TERRAIN')
 if profile:
  if profile not in quiet.TERRAIN:raise SystemExit('Unknown test terrain '+profile)
  quiet.terrain_mods(profile,root/'mods')
 run=sys.argv[-1]
 if not re.fullmatch('[a-zA-Z0-9_-]+',run):raise ValueError('Expected a test name')
 op=HERE/(run+'.txt')
 if not op.is_file():op=H/(run+'.txt')
 if not op.is_file():raise FileNotFoundError(op)
 shutil.copyfile(op,root/'sequence.txt')
 prior=os.environ.get('P4_REOPEN','')
 resume=bool(prior)
 if prior:
    if not re.fullmatch('[a-zA-Z0-9_-]+',prior):raise ValueError('Only a previous test name can be reopened')
    base=Path((H/prior).read_text(encoding='utf8')).resolve()
    if base.parent!=H or not base.name.startswith('screen-'):raise ValueError('No external saves')
    old=next((base/'saves').glob('*/level.dat')).parent
    shutil.copytree(old,root/'saves'/'Realm')
 (H/run).write_text(str(root),encoding='utf8')
 print('PROBE',run,jar,hashlib.sha256((CACHE/jar).read_bytes()).hexdigest(),root,flush=True)
 f=root/'mods'/jar
 shutil.copyfile(CACHE/jar,f)
 with zipfile.ZipFile(f,'a') as dest,zipfile.ZipFile(H/'visit.jar') as z:
  for n in z.namelist():put(dest,n,z.read(n))
 j=json.loads((INST/(ID+'.json')).read_text('utf8'))
 files=[LIB/k['downloads']['artifact']['path'] for k in j['libraries'] if 'artifact' in k.get('downloads',{})]
 cp=os.pathsep.join(str(f)for f in dict.fromkeys(files+[INST/(ID+'.jar')])if f.exists())
 variables=dict(version_name=ID,primary_jar_name=ID+'.jar',natives_directory=(INST/'natives-windows-x86_64'),library_directory=LIB,classpath_separator=';',launcher_name='ForgeChecks',launcher_version='1.0',classpath=cp,game_directory=root,assets_root=MC/'assets',assets_index_name=j['assets'],auth_player_name='FrontierVisit',auth_uuid='00000000000040008000000000000017',auth_access_token='0',auth_xuid='0',clientid='0',user_type='legacy',version_type='release')
 def expand(v):
  for name,rep in variables.items():v=v.replace(chr(36)+'{'+name+'}',str(rep))
  return v.replace('\\','/')
 args=['-Xlog:gc:file=gc.log:uptime,level,tags','-Dcheck.legacy='+os.environ.get('P4_LEGACY','false'),'-Dcheck.quiet='+os.environ.get('P4_PEACEFUL','false'),'-Dcheck.width='+os.environ.get('P4_WIDTH','1408'),'-Dp4.seed='+os.environ.get('P4_SEED','42'),'-Dp4.view='+os.environ.get('P4_VIEW','9'),'-Dcheck.mode='+run,'-Dcheck.desktop='+root.as_posix(),'-Xms256M','-Xmx3072M','-XX:ActiveProcessorCount=4','-Dfile.encoding=UTF-8','-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=warn','-Djava.net.preferIPv4Stack=true','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9','-Dsun.net.client.defaultConnectTimeout=1300','-Dsun.net.client.defaultReadTimeout=1300']
 args+=['-Dcheck.reload='+str(resume).lower()]+[expand(x)for x in j['arguments']['jvm'] if type(x)==str]
 args+=[j['mainClass']]+[expand(x)for x in j['arguments']['game'] if type(x)==str]+['--width',os.environ.get('P4_WIDTH','1408'),'--height',os.environ.get('P4_HEIGHT','792')]
 (root/'client.args').write_text('\n'.join('"'+x+'"'for x in args),encoding='utf8')
 (root/'options.txt').write_text('version:2975\nlang:'+os.environ.get('P4_LANG','zh_cn')+'\nguiScale:'+os.environ.get('P4_SCALE','2')+'\nrenderDistance:'+os.environ.get('P4_VIEW','9')+'\nsimulationDistance:5\nrenderClouds:false\ngamma:0.5\npauseOnLostFocus:false\nmaxFps:40\nfullscreen:false\nsoundCategory_master:0.0\ntutorialStep:none\n',encoding='utf8')
 (H/'last').write_text(str(root),encoding='utf8')
 os.environ['ALSOFT_DRIVERS']='null'
 code=isolated(quiet.J17,['@client.args'],root,10800000)
 lines=(root/'client.log').read_text('utf8',errors='replace').splitlines()
 print('\n'.join(x for x in lines if 'VISIT' in x or 'PROBE' in x))
 if code or not any(' PASS ' in x for x in lines) or any('done=false' in x or 'passed=false' in x for x in lines if x.startswith('VISIT ')):
  print('\n'.join(lines[-12:]))
  raise SystemExit(1)
if __name__=='__main__':
 if sys.argv[1:]==['compile']:compile_visit()
 elif len(sys.argv)==3 and sys.argv[1]=='game':game()
 else:raise SystemExit('Use compile, then game <test name>.')
