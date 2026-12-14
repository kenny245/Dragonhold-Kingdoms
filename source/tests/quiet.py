"""Offline Java/Forge checks. All processes inherit the no-window flag and low priority.
No client main, public port, credentials, display surface or user saves are used."""
import sys,json,shutil,zipfile,os,time,tempfile,subprocess as sp
from pathlib import Path
from types import SimpleNamespace
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT))
from build import JDK,LIB,FORGE,CACHE,INST,JAR,setup,remap,put,ID,CLASSPATH,reference
QA=CACHE/'checks'
J17=Path(os.environ['DK_JAVA17_HOME'])/'bin'/'java.exe' if os.environ.get('DK_JAVA17_HOME') else JDK/'java.exe'
WIN_FLAGS=sp.CREATE_NO_WINDOW|sp.BELOW_NORMAL_PRIORITY_CLASS
def run(args,**kw):
 job=sp.run(args,stdout=sp.PIPE,stderr=sp.STDOUT,creationflags=WIN_FLAGS,**kw)
 if job.stdout:print(job.stdout.decode('utf-8',errors='replace'),end='',flush=True)
 job.check_returncode()
 return job
def compile_to(srcs,output,classpath):
 flags=['--release','17','-encoding','UTF-8','-proc:none','-g:source,lines','-cp',os.pathsep.join(str(p)for p in classpath),'-d',output,*srcs]
 (QA/'javac.txt').write_text('\n'.join('"'+str(x).replace('\\','/')+'"'for x in flags),encoding='utf8')
 run([JDK/'javac','-J-Dfile.encoding=UTF-8','-J-Djava.awt.headless=true','-J-XX:ActiveProcessorCount=2','@'+str(QA/'javac.txt')])
def pack(directory,file,spi=False):
 with zipfile.ZipFile(file,'w') as z:
  for f in sorted(directory.rglob('*.class')):put(z,f.relative_to(directory).as_posix(),f.read_bytes())
  if spi:
   put(z,'META-INF/MANIFEST.MF',b'Manifest-Version: 1.0\r\nAutomatic-Module-Name: dragonhold.tests\r\n\r\n')
   put(z,'META-INF/services/cpw.mods.modlauncher.api.ILaunchHandlerService',b'dragonhold.test.TestTarget\n')
def assemble_tests():
 QA.mkdir(exist_ok=True,parents=True)
 libs=setup()
 dev=CACHE/'main-dev.jar'
 with tempfile.TemporaryDirectory(dir=QA) as tmp:
  folder=Path(tmp)
  compile_to([ROOT/'tests/TestTarget.java'],folder/'tools',libs)
  pack(folder/'tools',QA/'tests.jar',True)
  compile_to(sorted((ROOT/'tests/forge').rglob('*.java')),folder/'suite',[dev]+libs)
  pack(folder/'suite',QA/'suite.jar')
  remap(QA/'suite.jar',QA/'suite-srg.jar','named','srg',CACHE/'official.jar',CACHE/'forge.jar',dev)
def launch(ice=False,phase='full',saved=None):
 scene=QA/(phase if phase!='full' else 'ice' if ice else 'vanilla')
 assert scene.resolve().parent==QA
 scene.mkdir(parents=True,exist_ok=True)
 mods=scene/'mods';mods.mkdir(exist_ok=True)
 f=mods/'check.jar'
 source=CACHE/JAR
 if phase in ('capital120','empty120','unclear120'):source=reference('1.2.0')
 if phase=='capitalOld':source=reference('1.2.1-cp4')
 if phase=='priorTown':source=reference('1.2.1-cp5')
 if phase=='priorClaims':source=reference('1.2.1-cp6')
 if phase=='claimsOld':source=reference('1.2.1-cp6')
 if phase=='priorNotice':source=reference('1.2.1-cp7')
 if phase=='priorAudit1':source=reference('1.2.1-cp8')
 if phase=='priorAudit2':source=reference('1.2.1-cp8-fix1')
 if phase=='oldOrphan':source=reference('1.2.1-cp8-fix1')
 if phase=='base121':source=reference('1.2.1')
 if phase=='priorLoss':source=reference('1.2.1-cp1')
 if phase=='priorTypes':source=reference('1.2.1-cp2')
 if phase in ('priorCrew','crewBefore'):source=reference('1.2.1-cp3')
 if phase=='priorCargo':source=reference('1.2.1-cp2-fix1')
 if phase=='legacy':source=reference('1.1.0')
 if phase in ('before','previous'):source=reference('1.2.0')
 # GameTestServer reports no integrated owner. Only the named, headless
 # ownership fixture injects a host, in its disposable check.jar.
 host=phase in ('ownerOrders','ownerOrdersice')
 if host:
  with zipfile.ZipFile(source) as original,zipfile.ZipFile(f,'w') as copy:
   for member in original.infolist():
    content=original.read(member)
    if member.filename=='dragonkingdoms.mixins.json':
     mix=json.loads(content)
     assert mix['package']=='realm.kingdoms.mixin' and 'FixtureHost' not in mix['mixins']
     mix['mixins'].append('FixtureHost')
     content=json.dumps(mix).encode()
    copy.writestr(member,content)
 else:shutil.copyfile(source,f)
 with zipfile.ZipFile(f,'a') as z,zipfile.ZipFile(QA/'suite-srg.jar') as tests:
  for n in tests.namelist():
   if not host and n.endswith('/FixtureHost.class'):continue
   if phase=='legacy' and not n.endswith(('/OldWorld.class','/ForgeCheck.class')):continue
   put(z,n,tests.read(n))
 if ice:
  for pat in ['iceandfire*.jar','citadel*.jar','DragonholdWard*.jar','higan*.jar']:
   options=list((INST/'mods').glob(pat))
   if not options and pat in ('DragonholdWard*.jar','higan*.jar'):continue
   if len(options)!=1:raise ValueError('Expected one test mod matching '+pat)
   src=options[0];shutil.copyfile(src,mods/src.name)
 j=json.loads((INST/(ID+'.json')).read_text('utf-8'))
 files=[LIB/k['downloads']['artifact']['path'] for k in j['libraries'] if 'artifact' in k.get('downloads',{})]
 cp=os.pathsep.join(str(f)for f in dict.fromkeys([QA/'tests.jar']+files+[INST/(ID+'.jar')])if f.exists())
 variables=dict(version_name=ID,primary_jar_name=ID+'.jar',natives_directory=(QA/'no-natives'),library_directory=LIB,classpath_separator=';',launcher_name='ForgeChecks',launcher_version='1.0',classpath=cp)
 def expand(v):
  for name,rep in variables.items():v=v.replace(chr(36)+'{'+name+'}',str(rep))
  return v.replace('\\','/')
 sandbox=saved if saved else tempfile.TemporaryDirectory(prefix="world-",dir=scene)
 args=['-Dcheck.phase='+phase,'-Dcheck.sandbox='+Path(sandbox.name).as_posix(),'-Xms256M','-Xmx1830M','-XX:ActiveProcessorCount=2','-XX:+UseSerialGC','-Djava.awt.headless=true',
  '-Dfile.encoding=UTF-8','-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=warn','-Djava.net.preferIPv4Stack=true',
  '-Dsun.net.client.defaultConnectTimeout=2300','-Dsun.net.client.defaultReadTimeout=2300','-Dcheck.where='+scene.as_posix(),'-Dcheck.ice='+str(ice).lower()]
 args+=[expand(x)for x in j['arguments']['jvm'] if type(x)==str]
 args+=[j['mainClass'],'--launchTarget','dragonholdchecks','--gameDir',scene.as_posix(),'--fml.mcVersion','1.18.2','--fml.forgeVersion','40.3.12','--fml.forgeGroup','net.minecraftforge','--fml.mcpVersion','20220404.173914']
 assert j['mainClass']=='cpw.mods.bootstraplauncher.BootstrapLauncher' and args[args.index('--launchTarget')+1]=='dragonholdchecks' and not any(x=='forgeclient'for x in args)
 (scene/'verify.args').write_text('\n'.join('"'+x+'"'for x in args),encoding='utf-8')
 out=scene/'Check.log'
 t=time.monotonic()
 env=os.environ.copy();env['ALSOFT_DRIVERS']='null'
 with out.open('wb') as log:
  proc=sp.Popen([str(J17),'@verify.args'],cwd=scene,env=env,creationflags=WIN_FLAGS,stdout=log,stderr=sp.STDOUT)
  print('HEADLESS tests',proc.pid,scene,flush=True)
  try:status=proc.wait(timeout=530)
  except sp.TimeoutExpired:proc.terminate();proc.wait();status=124
 if not saved:sandbox.cleanup()
 rows=out.read_text('utf8',errors='replace').splitlines()
 print('Exit',status,'time',round(time.monotonic()-t));print('\n'.join([x for x in rows if 'CHECK 'in x][-13:]))
 if status or not any('CHECK FINISHED'in x for x in rows):
  print('\n'.join(rows[-13:]))
  raise SystemExit(1)
if __name__=='__main__':
 if 'reuse' not in sys.argv:assemble_tests()
 if any(opt in sys.argv for opt in ('editRepair','editWave','netherHomes','claimsRestart','claimsUpgrade','townRestart','capitalRace','capital','capitalEvidence','priorCapital','books','sites','baseline','settlement','cargoRestart','crewRestart','crewUpgrade')):
  batches=[]
  if 'editRepair' in sys.argv:batches.append(('oldOrphan','orphanAfter',))
  if 'editWave' in sys.argv:batches.append(('editsBefore','editsAfter','editsClosed',))
  if 'netherHomes' in sys.argv:batches.append(('vacancyStart','vacancyDue','vacancyClosed',))
  if 'claimsRestart' in sys.argv:batches.append(('claimsLight','claimsUndo','claimsFree','claimsClosed',))
  if 'claimsUpgrade' in sys.argv:batches.append(('claimsOld','claimsRead','claimsRead',))
  if 'townRestart' in sys.argv:batches.append(('obstruct','resumeTown','completedTown',))
  if 'capitalRace' in sys.argv:batches.append(('capital120','capitalRace'))
  if 'capital' in sys.argv:batches.append(('capital120','capitalRead','capitalWait','capitalAgain'))
  if 'capitalEvidence' in sys.argv:batches.extend([('empty120','capitalEmpty'),('unclear120','capitalUnclear','capitalUnclear')])
  if 'priorCapital' in sys.argv:batches.append(('capital120','capitalOld',))
  if 'crewUpgrade' in sys.argv:batches.append(('crewBefore','crewRead'))
  if 'crewRestart' in sys.argv:batches.append(('departed','returned','arrive','arrived'))
  if 'cargoRestart' in sys.argv:batches.append(('cut','sign','deliver','receipt'))
  if 'settlement' in sys.argv:batches.append(('debit','verdict','closed'))
  if 'books' in sys.argv:batches.extend([('guard0','guard1','guard2'),('all0',),('noBackup0',)])
  if 'sites' in sys.argv:batches.append(('sites0','sites1','sites2'))
  if 'baseline' in sys.argv:batches.append(('base121','read121','continue121'))
  for batch in batches:
   with tempfile.TemporaryDirectory(prefix='checkpoint-',dir=QA) as arena:
    for part in batch:
     launch('ice' in sys.argv,part,SimpleNamespace(name=arena))
     if part.startswith(('guard','all','noBackup')):
      samples=list(Path(arena).glob('*.expected'))
      assert len(samples)==3
      for original in samples:
       persisted=Path(arena)/'court'/'data'/(original.stem+'.dat')
       if original.read_bytes()!=persisted.read_bytes():
        raise AssertionError('Shutdown rewrote '+persisted.name)
      print('CHECK CP1 post-exit identical',part,flush=True)
 elif 'upgrade' in sys.argv:
  with tempfile.TemporaryDirectory(prefix='compatibility-',dir=QA) as arena:
   for part in ['legacy','upgrade','resume']:launch(False,part,SimpleNamespace(name=arena))
 elif 'cold' in sys.argv:
  with tempfile.TemporaryDirectory(prefix='old-world-',dir=QA) as arena:
   for phase in ['previous','modern','reread']:launch(False,phase,SimpleNamespace(name=arena))
 elif 'capitalFresh' in sys.argv:launch('ice' in sys.argv,'capitalFresh')
 elif 'capitalBeds' in sys.argv:launch(False,'capitalBeds')
 elif 'capitalTravel' in sys.argv:launch('ice' in sys.argv,'capitalTravelice' if 'ice' in sys.argv else 'capitalTravel')
 elif 'priorTown' in sys.argv:launch(False,'priorTown')
 elif 'towns' in sys.argv:launch('ice' in sys.argv,'townsice' if 'ice' in sys.argv else 'towns')
 elif 'priorClaims' in sys.argv:launch(False,'priorClaims')
 elif 'claims' in sys.argv:launch('ice' in sys.argv,'claimsice' if 'ice' in sys.argv else 'claims')
 elif 'priorNotice' in sys.argv:launch(False,'priorNotice')
 elif 'notices' in sys.argv:launch('ice' in sys.argv,'noticesice' if 'ice' in sys.argv else 'notices')
 elif 'ownerOrders' in sys.argv:launch('ice' in sys.argv,'ownerOrdersice' if 'ice' in sys.argv else 'ownerOrders')
 elif 'priorAudit1' in sys.argv:launch(False,'priorAudit1')
 elif 'netherBorder' in sys.argv:launch('ice' in sys.argv,'netherBorderice' if 'ice' in sys.argv else 'netherBorder')
 elif 'priorAudit2' in sys.argv:launch(False,'priorAudit2')
 elif 'auditSites' in sys.argv:launch('ice' in sys.argv,'auditSitesice' if 'ice' in sys.argv else 'auditSites')
 elif 'walls' in sys.argv:launch('ice' in sys.argv,'wallsice' if 'ice' in sys.argv else 'walls')
 elif 'routes' in sys.argv:launch('ice' in sys.argv,'routesice' if 'ice' in sys.argv else 'routes')
 elif 'priorCrew' in sys.argv:launch(False,'priorCrew')
 elif 'crew' in sys.argv:launch('ice' in sys.argv,'crewice' if 'ice' in sys.argv else 'crew')
 elif 'cargo' in sys.argv:launch('ice' in sys.argv,'cargoice' if 'ice' in sys.argv else 'cargo')
 elif 'priorCargo' in sys.argv:launch(False,'priorCargo')
 elif 'priorTypes' in sys.argv:launch(False,'priorTypes')
 elif 'types' in sys.argv:launch(False,'types')
 elif 'priorLoss' in sys.argv:launch(False,'priorLoss')
 elif 'loss' in sys.argv:launch('ice' in sys.argv,'lossice' if 'ice' in sys.argv else 'loss')
 elif 'before' in sys.argv:launch(False,'before')
 elif 'border' in sys.argv:launch('ice' in sys.argv,'borderice' if 'ice' in sys.argv else 'border')
 elif 'compile' not in sys.argv:launch('ice' in sys.argv)
