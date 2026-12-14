from pathlib import Path
import sys,os
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from build import CACHE,JAR
from quiet import run,QA,compile_to,ROOT,J17,CLASSPATH
QA.mkdir(exist_ok=True,parents=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
jar=CACHE/JAR
out=QA/'defence'
compile_to([ROOT/'tests/logic/OldBehaviour.java',ROOT/'tests/logic/DefenceCases.java'],out,[jar,gson])
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M','-cp',os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.DefenceCases'])
