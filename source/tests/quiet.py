"""Offline Java/Forge checks. All processes inherit the no-window flag and low priority.
No client main, public port, credentials, display surface or user saves are used."""
import sys,json,shutil,zipfile,os,time,tempfile,hashlib,subprocess as sp
from pathlib import Path
from types import SimpleNamespace
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT))
from build import JDK,LIB,FORGE,MCP,CACHE,INST,JAR,setup,remap,put,ID,CLASSPATH
QA=CACHE/'checks'
J17=(Path(os.environ['DK_JAVA17_HOME'])/'bin' if os.environ.get('DK_JAVA17_HOME') else JDK)/('java.exe' if os.name=='nt' else 'java')
WIN_FLAGS=(sp.CREATE_NO_WINDOW|sp.BELOW_NORMAL_PRIORITY_CLASS) if os.name=='nt' else 0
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
  compile_to([ROOT/'tests/legacy/PriorWorld.java',ROOT/'tests/forge/Household.java',ROOT/'tests/forge/NoiseWorld.java'],folder/'prior',libs)
  pack(folder/'prior',QA/'prior.jar')
  remap(QA/'prior.jar',QA/'prior-srg.jar','named','srg',CACHE/'official.jar',CACHE/'forge.jar')
  compile_to(sorted((ROOT/'tests/forge').rglob('*.java')),folder/'suite',[dev]+libs)
  pack(folder/'suite',QA/'suite.jar')
  remap(QA/'suite.jar',QA/'suite-srg.jar','named','srg',CACHE/'official.jar',CACHE/'forge.jar',dev)
TERRAIN={'terralith':('terralith','cristel-lib'),'biomesoplenty':('biomes-o-plenty','terrablender'),
         'regions_unexplored':('regions-unexplored','terrablender')}
def terrain_mods(profile,mods):
 records=json.loads((ROOT/'tests/terrain-inputs.json').read_text(encoding='utf8'))
 for key in TERRAIN[profile]:
  entry=records[key]
  artifact=CACHE/'compat'/entry['jar']
  if not artifact.is_file() or hashlib.sha256(artifact.read_bytes()).hexdigest()!=entry['sha256']:
   raise SystemExit('Provide '+str(artifact)+' from '+entry['page'])
  print('Verified',artifact.name,flush=True)
  shutil.copyfile(artifact,mods/artifact.name)
def launch(ice=False,phase='full',saved=None):
 terrain=phase.startswith('worldMod') or phase=='terrainControl'
 profile=os.environ.get('DK_TERRAIN','') if terrain else ''
 if terrain and profile not in TERRAIN:raise SystemExit('Set DK_TERRAIN to one of '+', '.join(TERRAIN))
 # The control includes the terrain profile but no Dragonhold registry or mixins.
 if phase=='terrainControl':phase='beforeWorld'
 # Isolate optional mods by folder. The game receives the original scenario
 # name, so world checks take the same branch with either mod set.
 name=phase+('ice' if ice else '')
 if phase=='full':name='ice' if ice else 'vanilla'
 scene=QA/((profile+'-' if profile else '')+name)
 assert scene.resolve().parent==QA
 scene.mkdir(parents=True,exist_ok=True)
 mods=scene/'mods';mods.mkdir(exist_ok=True)
 f=mods/'check.jar'
 source=CACHE/JAR
 # GameTestServer reports no integrated owner. Only the named, headless
 # ownership fixture injects a host, in its disposable check.jar.
 host=phase in ('ownerOrders','ownerOrdersice') or phase.startswith(('world','crown'))
 if phase=='beforeWorld':
  # A minimal writer with no Dragonhold code, data, features or registry entries.
  with zipfile.ZipFile(QA/'prior-srg.jar') as prior,zipfile.ZipFile(f,'w') as z:
   for name in prior.namelist():put(z,name,prior.read(name))
   put(z,'META-INF/LICENSE',(ROOT/'LICENSE').read_bytes())
   put(z,'META-INF/mods.toml',b'modLoader="javafml"\nloaderVersion="[40,)"\nlicense="MITNC-1.0"\n[[mods]]\nmodId="priorworld"\nversion="1"\n')
 else:
  if host:
   with zipfile.ZipFile(source) as original,zipfile.ZipFile(f,'w') as copy:
    for member in original.infolist():
     content=original.read(member)
     if member.filename=='dragonkingdoms.mixins.json':
      mix=json.loads(content)
      assert mix['package']=='realm.kingdoms.mixin' and 'FixtureHost' not in mix['mixins']
      mix['mixins'].append('FixtureHost')
      if phase=='worldSlices':mix['mixins'].extend(['PageTimer','FeatureTimer'])
      if phase in ('crownTradeBag','crownTradeHorse','crownTradeRoom'):mix['mixins'].append('TradeCut')
      content=json.dumps(mix).encode()
     copy.writestr(member,content)
  else:shutil.copyfile(source,f)
  with zipfile.ZipFile(f,'a') as z,zipfile.ZipFile(QA/'suite-srg.jar') as tests:
   for n in tests.namelist():
    if not host and n.endswith('/FixtureHost.class'):continue
    put(z,n,tests.read(n))
 if phase=='sovereignty':
  # Test the exact optional manifest in a server JVM; eye textures are client-only.
  with zipfile.ZipFile(f) as launched:
   optional=json.loads(launched.read('dragonkingdoms.compat.mixins.json'))
   assert optional['mixins']==['SurfaceSpacing','DragonSeat'] and optional['client']==['DragonEyes','DragonJaw']
   assert optional['required'] is False and optional['plugin']=='realm.kingdoms.mixin.CompatMixinPlugin'
 if profile:terrain_mods(profile,mods)
 if ice:
  for pat in ['iceandfire*.jar','citadel*.jar','DragonholdWard*.jar','higan*.jar']:
   options=list((INST/'mods').glob(pat))
   if not options and pat in ('DragonholdWard*.jar','higan*.jar'):continue
   if len(options)!=1:raise ValueError('Expected one test mod matching '+pat)
   src=options[0];shutil.copyfile(src,mods/src.name)
 j=json.loads((INST/(ID+'.json')).read_text('utf-8'))
 files=[LIB/k['downloads']['artifact']['path'] for k in j['libraries'] if 'artifact' in k.get('downloads',{})]
 cp=os.pathsep.join(str(f)for f in dict.fromkeys([QA/'tests.jar']+files+[INST/(ID+'.jar')])if f.exists())
 variables=dict(version_name=ID,primary_jar_name=ID+'.jar',natives_directory=(QA/'no-natives'),library_directory=LIB,classpath_separator=os.pathsep,launcher_name='ForgeChecks',launcher_version='1.0',classpath=cp)
 def expand(v):
  for name,rep in variables.items():v=v.replace(chr(36)+'{'+name+'}',str(rep))
  return v.replace('\\','/')
 sandbox=saved if saved else tempfile.TemporaryDirectory(prefix="world-",dir=scene)
 args=['-Dcheck.profile='+profile,'-Dcheck.land='+os.environ.get('DK_TEST_LAND','sea'),'-Dcheck.seed='+str(int(os.environ.get('DK_TEST_SEED','42'))),'-Dcheck.phase='+phase,'-Dcheck.sandbox='+Path(sandbox.name).as_posix(),'-Xms256M','-Xmx1830M','-XX:ActiveProcessorCount=2','-XX:+UseSerialGC','-Djava.awt.headless=true',
  '-Dfile.encoding=UTF-8','-Dfml.earlyprogresswindow=false','-Dforge.logging.console.level=warn','-Djava.net.preferIPv4Stack=true',
  '-Dsun.net.client.defaultConnectTimeout=2300','-Dsun.net.client.defaultReadTimeout=2300','-Dcheck.where='+scene.as_posix(),'-Dcheck.ice='+str(ice).lower()]
 args+=[expand(x)for x in j['arguments']['jvm'] if type(x)==str]
 args+=[j['mainClass'],'--launchTarget','dragonholdchecks','--gameDir',scene.as_posix(),'--fml.mcVersion',FORGE.split('-')[0],'--fml.forgeVersion',FORGE.split('-')[1],'--fml.forgeGroup','net.minecraftforge','--fml.mcpVersion',MCP.split('-')[1]]
 assert j['mainClass']=='cpw.mods.bootstraplauncher.BootstrapLauncher' and args[args.index('--launchTarget')+1]=='dragonholdchecks' and not any(x=='forgeclient'for x in args)
 (scene/'verify.args').write_text('\n'.join('"'+x+'"'for x in args),encoding='utf-8')
 out=scene/'Check.log'
 t=time.monotonic()
 env=os.environ.copy();env['ALSOFT_DRIVERS']='null'
 with out.open('wb') as log:
  proc=sp.Popen([str(J17),'@verify.args'],cwd=scene,env=env,creationflags=WIN_FLAGS,stdout=log,stderr=sp.STDOUT)
  print('HEADLESS tests',proc.pid,scene,flush=True)
  try:status=proc.wait(timeout=1200 if phase=="worldGrid" else 530)
  except sp.TimeoutExpired:proc.terminate();proc.wait();status=124
 if not saved:sandbox.cleanup()
 rows=out.read_text('utf8',errors='replace').splitlines()
 print('Exit',status,'time',round(time.monotonic()-t))
 checks=[x for x in rows if 'CHECK 'in x]
 print('\n'.join(checks if profile else checks[-13:]))
 if phase in ('crownTradePrep','crownTradeBag','crownTradeReceipt','crownTradeHorse','crownTradeRoom','crownTradeHorseFile'):
  if status!=86 or not any('CHECK EXPECTED CUT '+phase in x for x in rows):
   print('\n'.join(rows[-24:]))
   raise SystemExit('Did not reach intended transaction cut')
  return
 if status or not any('CHECK FINISHED'in x for x in rows):
  print('\n'.join(rows[-13:]))
  raise SystemExit(1)
def starter(arena):
 import runpy
 fixture=runpy.run_path(str(ROOT.parent/'make_starter.py'))
 target=Path(arena)/'court';(target/'data').mkdir(parents=True)
 (target/'level.dat').write_bytes(fixture['world']())
 (target/'data/dragonhold.guard').write_bytes(bytes(672*672//8))

def missing_plan(ice,arena):
 # Leave the writer's original intact. Restore only the omitted directory
 # after two attempts to open the same incomplete backup.
 target=arena/'partial'
 charts='dragonkingdoms_continent'
 data=arena/'court'/'data'
 shutil.copytree(data.parent,target/'court',ignore=shutil.ignore_patterns(charts))
 shutil.copy2(arena/'locations.txt',target)
 ledger=target/'court'/'data'/'dragonkingdoms_frontier.dat'
 original=(data/ledger.name).read_bytes()
 copy=SimpleNamespace(name=str(target))
 for phase in ('worldMapMissing','worldMapMissingAgain'):
  launch(ice,phase,copy)
  if ledger.read_bytes()!=original:
   raise SystemExit('Changed the frontier ledger while the continental map was absent')
 shutil.copytree(data/charts,ledger.parent/charts)
 launch(ice,'worldMapReopen',copy)

if __name__=='__main__':
 # All scenarios run against the current build. Reject unknown names before launching Forge.
 batches={
  **{f'border{h}':[tuple(f'worldBorder{h}Step{i}' for i in range(1,9))] for h in range(1,8)},
  'homeTradeRestart':[('homeTrade','homeTradeBack')],
  'marketRestart':[('crownTradePrep','crownTradePrepBack'),('crownTradeBag','crownTradeBagBack','crownTradeBagAgain'),
                   ('crownTradeReceipt','crownTradeReceiptBack','crownTradeReceiptAgain')],
  'supplyStops':[(f'worldSupply{h}',f'worldSupplyBack{h}') for h in range(1,11)],
  'circuit':[(f'worldCircuit{h}',f'worldCircuitBack{h}') for h in range(1,8)],
  'horseReturn':[('worldServices7','worldServicesMount7')],
  'horseNether':[('worldServicesNether','worldServicesNetherBack','worldServicesNetherAgain')],
  'horseJournal':[('crownTradeHorseFile','crownTradeHorseFileBack','crownTradeHorseFileAgain')],
  'serviceCuts':[(f'crownTrade{name}',f'crownTrade{name}Back',f'crownTrade{name}Again') for name in ('Horse','Room')],
  'serviceLoss':[('worldServices7','worldServicesLost','worldServicesLostAgain')],
  'workshopReturn':[tuple(f'worldWorkshop{i}' for i in range(1,6))],
  'cityServices':[(f'worldServices{h}',) for h in range(1,8)],
  'capitalYards':[(f'worldYardStart{h}',f'worldYardResume{h}',f'worldYardBack{h}') for h in range(1,8)],
  'shelfReturn':[('worldGrain','worldIron','worldLamp','worldRevisit','worldRevisitAgain')],
  'treatyRoad':[('worldGrain','worldIron','worldLamp','worldTreaty','worldTreatyReturn','worldTreatyEnd','worldTreatyFlag','worldTreatyFlagBack')],
  'grainRoad':[('worldGrain','worldIron','worldLamp')],
  'convoys':[('worldRoute','worldRouteDue','worldRouteReturn')],
  'markets':[('worldCity','worldCityReopen')],
  'marketShifts':[(f'worldDuty{h}',) for h in range(1,8)],
  'woodlandOrders':[('worldWoodlandNorth','worldWoodland'),('worldWoodlandSouth','worldWoodland')],
  'pilotGates':[('worldMapPilot',)],
  'sevenGates':[('worldMapGates',)],
  'waystops':[('worldSupplyStops','worldSupplyBackStops')],
  'ridgeSite':[('worldMapRidgeNew',)],
  'continental':[('worldMap','worldMapReopen')],
  'missingPlan':[('worldMap',)],
  'diplomacy':[('crownPact','crownTruce','crownPeace')],
  'throne':[('crownVacancy','crownDeputy','crownAccession','crownReopen')],
  'terrainMod':[('worldModTour','worldModReturn')],
  'settings':[('worldFlat',),('worldNoStructures',),('worldLarge',),('worldSingle',)],
  'original':[('beforeWorld','worldExistingOriginal')],
  'fixedAdoption':[('beforeWorld','worldExistingBuild','worldExistingWriter','worldExistingWait','worldExistingAccept','worldExistingCheck')],
  'adopt':[('beforeWorld','worldExistingWait','worldExistingAccept','worldExistingCheck')],
  'remoteAdoption':[('beforeWorld','worldExistingRemote','worldExistingReturn')],
  'adoptionCut':[('beforeWorld','worldExistingCut','worldExistingResume','worldExistingCheck')],
  'random':[('worldSurvey','worldVoyage','worldBuild','worldFinish','worldReturn')],
  'starter':[('worldLegacy','worldLegacyBack')],
  'northwind':[('worldFresh','worldDeparted','worldBuilt')],
  'editWave':[('editsBefore','editsAfter','editsClosed')],
  'netherHomes':[('vacancyStart','vacancyDue','vacancyClosed')],
  'claimsRestart':[('claimsLight','claimsUndo','claimsFree','claimsClosed')],
  'townRestart':[('obstruct','resumeTown','completedTown')],
  'crewRestart':[('departed','returned','arrive','arrived')],
  'cargoRestart':[('cut','sign','deliver','receipt')],
  'settlement':[('debit','verdict','closed')],
  'books':[('guard0','guard1','guard2'),('all0',),('noBackup0',)],
  'sites':[('sites0','sites1','sites2')]
 }
 single={'crownTradePair','crownWorks','crownTalk','crownMine','crownHarvest','crownStores','living','terrainControl','crownDesk','worldCampaigns','crownTrade','crownTradeWalk','cityAssets','discoveries','worldSpacing','worldWoodland','worldSurface','worldCitySky','worldGrid','worldBaseline','worldSlope','worldProfile','worldSlices','worldTerrain','full','scale','atlas','yielding','royals','crownLand','crownTax','crownWrits','crownService','regicide','crownPlayer',
         'crownReview','capitalFresh','capitalBeds','capitalTravel','towns','claims','notices','ownerOrders',
         'netherBorder','auditSites','walls','routes','crew','cargo','types','loss','border','homeTrade','compile'}
 args=[arg for arg in sys.argv[1:] if arg not in ('ice','reuse')] or ['full']
 ice='ice' in sys.argv
 if not (all(arg in batches for arg in args) or len(args)==1 and args[0] in single):
  raise SystemExit('Choose a current test or restart group: '+', '.join(sorted(single|set(batches))))
 if 'reuse' not in sys.argv:assemble_tests()
 for name in args:
  if name=='original' and os.environ.get('DK_TEST_SEED')!='26751987':
   raise SystemExit('The protected historical seed check requires DK_TEST_SEED=26751987')
  if name in single:
   if name=='compile':continue
   launch(ice,name)
   continue
  for batch in batches[name]:
   with tempfile.TemporaryDirectory(prefix='checkpoint-',dir=QA) as arena:
    if batch[0]=='worldLegacy':
     starter(arena)
    for part in batch:
     launch(ice,part,SimpleNamespace(name=arena))
     if part.startswith(('guard','all','noBackup')):
      samples=list(Path(arena).glob('*.expected'))
      assert len(samples)==3
      for original in samples:
       persisted=Path(arena)/'court'/'data'/(original.stem+'.dat')
       if original.read_bytes()!=persisted.read_bytes():
        raise AssertionError('Shutdown rewrote '+persisted.name)
      print('CHECK CP1 post-exit identical',part,flush=True)
    if name=='missingPlan':missing_plan(ice,Path(arena))
