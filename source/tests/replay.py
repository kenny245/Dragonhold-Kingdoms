from pathlib import Path
import sys,os
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import run,QA,compile_to,ROOT,J17,CLASSPATH,reference
QA.mkdir(exist_ok=True,parents=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
for v in (sys.argv[1:] or ['1.1.0','1.2.0']):
 jar=reference(v)
 out=QA/'record'
 compile_to([ROOT/'tests/logic/OldBehaviour.java'],out,[jar,gson])
 print('Replay',v,flush=True)
 run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M','-cp',os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.OldBehaviour','cases',str(QA/'replays'/v)])
