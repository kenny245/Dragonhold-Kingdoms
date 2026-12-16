"""Isolated Windows client checks. Temporary Northwind fixture, offline test
identity, null audio and a separate hidden desktop. No player save or installed
mod is opened for writing. Outputs stay inside .build/market-ui.
"""
from pathlib import Path
import sys,os,subprocess as sp,ctypes as ct,ctypes.wintypes as wt,msvcrt,shutil,zipfile,json,tempfile,time,uuid
TEST=Path(__file__).resolve().parent
H=TEST.parent/'.build'/'market-ui'
H.mkdir(parents=True,exist_ok=True)
sys.path.insert(0,str(TEST))
import quiet
quiet.QA=H
from build import *
USER=ct.WinDLL("user32",use_last_error=True)
K=ct.WinDLL("kernel32",use_last_error=True)
class Startup(ct.Structure):
 _fields_=[('cb',wt.DWORD),('lpReserved',wt.LPWSTR),('lpDesktop',wt.LPWSTR),('lpTitle',wt.LPWSTR),
 ('dwX',wt.DWORD),('dwY',wt.DWORD),('dwXSize',wt.DWORD),('dwYSize',wt.DWORD),
 ('dwXCountChars',wt.DWORD),('dwYCountChars',wt.DWORD),('dwFillAttribute',wt.DWORD),('dwFlags',wt.DWORD),
 ('wShowWindow',wt.WORD),('cbReserved2',wt.WORD),('lpReserved2',ct.c_void_p),
 ('hStdInput',wt.HANDLE),('hStdOutput',wt.HANDLE),('hStdError',wt.HANDLE)]
class Process(ct.Structure):
 _fields_=[('hProcess',wt.HANDLE),('hThread',wt.HANDLE),('pid',wt.DWORD),('tid',wt.DWORD)]
USER.CreateDesktopW.restype=wt.HANDLE
USER.CreateDesktopW.argtypes=[wt.LPCWSTR,wt.LPCWSTR,ct.c_void_p,wt.DWORD,wt.DWORD,ct.c_void_p]
USER.CloseDesktop.argtypes=[wt.HANDLE]
K.CreateProcessW.argtypes=[wt.LPCWSTR,wt.LPWSTR,ct.c_void_p,ct.c_void_p,wt.BOOL,wt.DWORD,ct.c_void_p,wt.LPCWSTR,ct.POINTER(Startup),ct.POINTER(Process)]
K.WaitForSingleObject.argtypes=[wt.HANDLE,wt.DWORD]
K.GetExitCodeProcess.argtypes=[wt.HANDLE,ct.POINTER(wt.DWORD)]
K.CloseHandle.argtypes=[wt.HANDLE]
K.TerminateProcess.argtypes=[wt.HANDLE,wt.UINT]
def isolated(exe,args,cwd):
 name='DragonholdChecks'+uuid.uuid4().hex
 desk=USER.CreateDesktopW(name,None,None,0,0x00ff,None)
 if not desk:raise ct.WinError(ct.get_last_error())
 try:
  with (cwd/'client.log').open('wb') as out,open(os.devnull,'rb') as inp:
   h,l=msvcrt.get_osfhandle(out.fileno()),msvcrt.get_osfhandle(inp.fileno())
   os.set_handle_inheritable(h,True);os.set_handle_inheritable(l,True)
   si=Startup(cb=ct.sizeof(Startup),lpDesktop=name,dwFlags=0x101,wShowWindow=0,hStdInput=l,hStdOutput=h,hStdError=h)
   result=Process()
   command=ct.create_unicode_buffer(sp.list2cmdline([str(exe)]+args))
   if not K.CreateProcessW(str(exe),command,None,None,True,sp.CREATE_NO_WINDOW|sp.BELOW_NORMAL_PRIORITY_CLASS,None,str(cwd),ct.byref(si),ct.byref(result)):raise ct.WinError(ct.get_last_error())
   print('Detached desktop',result.pid,cwd,flush=True)
   K.CloseHandle(result.hThread)
   try:
    if K.WaitForSingleObject(result.hProcess,720000)!=0:
     K.TerminateProcess(result.hProcess,100)
     raise TimeoutError()
    status=wt.DWORD()
    if not K.GetExitCodeProcess(result.hProcess,ct.byref(status)):raise ct.WinError(ct.get_last_error())
    return status.value
   finally:K.CloseHandle(result.hProcess)
 finally:USER.CloseDesktop(desk)
def compile_visit():
 with tempfile.TemporaryDirectory(dir=H) as stage:
  p=Path(stage)/'classes'
  dev=CACHE/'main-dev.jar'
  # Add just the fixture location after the ordinary world and loaded-chunk
  # checks. Keep the live desk API, including hints, duties and treaty policy.
  counters=Path(stage)/'Counters.java'
  source=(ROOT/'src/java/realm/kingdoms/Counters.java').read_text(encoding='utf8')
  anchor='        if(court==null||!Watch.loaded(court.world,pos,0))return null;'
  if source.count(anchor)!=1:raise RuntimeError('Review the market fixture insertion point in Counters.find')
  lookup='        var fixture=TradeVisit.stall(p,pos);if(fixture!=null)return fixture;'
  counters.write_text(source.replace(anchor,anchor+'\n'+lookup),encoding='utf8')
  quiet.compile_to([TEST/'desktop/TradeVisit.java',counters],p,[dev]+setup())
  quiet.pack(p,H/'visit-dev.jar')
  remap(H/'visit-dev.jar',H/'visit.jar','named','srg',CACHE/'official.jar',CACHE/'forge.jar',dev)
def game(run,width,height,lang,scale):
 jar=JAR
 root=Path(tempfile.mkdtemp(prefix='screen-',dir=H))
 (root/'mods').mkdir()
 import runpy
 fixture=runpy.run_path(str(ROOT.parent/'make_starter.py'))
 world=root/'saves'/'Realm'
 if run=='reload':
  original=Path((H/'zh').read_text(encoding='utf8')).resolve()
  assert original.parent==H and original.name.startswith('screen-')
  assert ' PASS zh ' in (original/'client.log').read_text(encoding='utf8',errors='replace')
  shutil.copytree(original/'saves'/'Realm',world)
 else:
  (world/'data').mkdir(parents=True)
  (world/'level.dat').write_bytes(fixture['world']())
  (world/'data/dragonhold.guard').write_bytes(bytes(672*672//8))
 (H/run).write_text(str(root),encoding='utf8')
 f=root/'mods'/jar
 # Only the temporary client receives the extra stall.
 with zipfile.ZipFile(CACHE/jar) as source,zipfile.ZipFile(f,'w') as dest,zipfile.ZipFile(H/'visit.jar') as z:
  if set(source.namelist()).intersection(z.namelist())!={'realm/kingdoms/Counters.class'}:
   raise RuntimeError('Unexpected market fixture classes')
  for member in source.infolist():
   if member.filename!='realm/kingdoms/Counters.class':
    dest.writestr(member,source.read(member))
  for n in z.namelist():put(dest,n,z.read(n))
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
 profiles={'zh':(1100,680,'zh_cn',2),'reload':(1100,680,'zh_cn',2),'en':(1920,1080,'en_us',3),'large':(1920,1080,'zh_cn',4)}
 selected=sys.argv[1:] or list(profiles)
 if not all(arg in profiles for arg in selected):raise SystemExit('Choose zh, en or large')
 compile_visit()
 for name in selected:game(name,*profiles[name])
