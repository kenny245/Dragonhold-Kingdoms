import sys,os
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import QA,run,compile_to,ROOT,J17,INST,ID,CACHE,LIB,JAR
from build import MCP,CLASSPATH
QA.mkdir(exist_ok=True,parents=True)
libs=CLASSPATH
asm=[f for f in libs if 'org/ow2/asm' in f.as_posix()]
compile_to([ROOT/'tests/VerifyLinks.java'],QA/'link',asm)
file=INST/'mods'/JAR if 'installed' in sys.argv else CACHE/JAR
run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx350M','-cp',os.pathsep.join(map(str,[QA/'link',*asm])),'VerifyLinks',file,CACHE/'joined.jar',LIB/'net/minecraft/client'/MCP/('client-'+MCP+'-srg.jar'),*[f for f in libs if f.is_file()]])
