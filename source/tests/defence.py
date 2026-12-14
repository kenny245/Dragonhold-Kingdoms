from pathlib import Path
import sys,os
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from build import CACHE,JAR
from quiet import run,QA,compile_to,ROOT,J17,CLASSPATH,reference
QA.mkdir(exist_ok=True,parents=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
for name,jar in [('control',reference('1.2.1-cp8')),('previous',reference('1.2.1-cp8-fix2')),('candidate',CACHE/JAR)]:
 out=QA/('defence-'+name)
 compile_to([ROOT/'tests/logic/OldBehaviour.java',ROOT/'tests/logic/DefenceCases.java'],out,[jar,gson])
 run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M','-cp',os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.DefenceCases',name])
