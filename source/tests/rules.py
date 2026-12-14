"""Headless deterministic logic tests. No Minecraft classes or native client libraries are loaded."""
import subprocess as sp,os,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import compile_to,QA,ROOT,CLASSPATH,J17,run
QA.mkdir(exist_ok=True,parents=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
out=QA/'rules'
src=ROOT/'src/java/realm/kingdoms'
compile_to([src/(n+'.java') for n in ('Justice','Crown','Survey','Expanse','Mandate')]+sorted((ROOT/'tests/logic').glob('*.java')),out,[gson])
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx350M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.RuleChecks'])

cases=QA/'replays/1.2.0'
if not all((cases/('before-%d.json'%t)).exists() for t in [154,500]):
 run([sys.executable,'-B','-X','utf8',ROOT/'tests/replay.py','1.2.0'])
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.FrontierChecks',str(cases)])
