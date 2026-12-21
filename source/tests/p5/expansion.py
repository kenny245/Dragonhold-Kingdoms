"""Run packet round trips against the named Forge build from build.py."""
import os,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import QA,CACHE,J17,setup,compile_to,run
QA.mkdir(parents=True,exist_ok=True)
out=QA/'expansion'
# A standalone JVM has no Forge launch transformer. Use the fully named
# vanilla classes ahead of partially patched SRG game classes.
classpath=list(dict.fromkeys([CACHE/'main-dev.jar',CACHE/'official.jar',*setup()]))
compile_to([Path(__file__).with_name('ExpansionCodecChecks.java')],out,classpath)
run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx384M',
     '-cp',os.pathsep.join(map(str,[out,*classpath])),'realm.kingdoms.ExpansionCodecChecks'])
