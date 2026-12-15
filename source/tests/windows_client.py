"""Run one isolated Windows test client on a separate, noninteractive desktop."""
import ctypes as ct
import ctypes.wintypes as wt
import msvcrt
import os
import subprocess as sp
import uuid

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
def isolated(exe,args,cwd,timeout_ms=720000):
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
    if K.WaitForSingleObject(result.hProcess,timeout_ms)!=0:
     K.TerminateProcess(result.hProcess,100)
     raise TimeoutError()
    status=wt.DWORD()
    if not K.GetExitCodeProcess(result.hProcess,ct.byref(status)):raise ct.WinError(ct.get_last_error())
    return status.value
   finally:K.CloseHandle(result.hProcess)
 finally:USER.CloseDesktop(desk)
