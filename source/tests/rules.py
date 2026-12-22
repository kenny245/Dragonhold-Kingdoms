"""Headless deterministic logic tests. No Minecraft classes or native client libraries are loaded."""
import subprocess as sp,os,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import compile_to,QA,ROOT,CLASSPATH,J17,run
QA.mkdir(exist_ok=True,parents=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
out=QA/'rules'
src=ROOT/'src/java/realm/kingdoms'
model=('Justice','Crown','Survey','LandGrid','Geography','Convoys','Outworks','Expanse','Warehouse','Outfarm','Mandate','Peerage','StatusNote','Manors','Accounts','Decree',
       'Writ','Development','Petition','Service','Succession','Annals','Diplomacy','Army','Expedition','Stewardship','Fiscal','TownWork','Cooperative','People','Memories','Body','Temper')
compile_to([src/(n+'.java') for n in model]+sorted((ROOT/'tests/logic').glob('*.java')),out,[gson])
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx128M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.ArmyChecks'])
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx350M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.RuleChecks'])

run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx250M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.GeographyChecks'])

run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx265M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.ConvoyChecks'])
run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx265M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.YardRules'])

run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx250M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.PlanChecks'])

# Fixed battle inputs keep the two defended towns reproducible without old game binaries.
cases=ROOT/'tests/logic/sieges'
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M','-cp',os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.FrontierChecks',str(cases)])
