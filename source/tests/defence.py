from pathlib import Path
import sys,os
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from build import CACHE,JAR
from quiet import run,QA,compile_to,ROOT,J17,CLASSPATH
QA.mkdir(exist_ok=True,parents=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
jar=CACHE/JAR
out=QA/'defence'
# P5 has no passive yields. Recreate each archived battle with the exact
# pre-P5 producer, then run the candidate resolver on those same inputs.
import tempfile
from p5.baseline import at, refs, java, assets
controls=refs[-1]
flags=[J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M','-cp']
logic=ROOT/'tests/logic'
with tempfile.TemporaryDirectory(dir=QA) as work:
    tmp=Path(work);data=tmp/'realm/kingdoms';data.mkdir(parents=True)
    for name in ('crowns.json','northwind.tsv','surveys.bin'):
        (data/name).write_bytes(at(controls,assets+name))
    files=[logic/'OldBehaviour.java',ROOT/'tests/p5/CaptureSieges.java']
    # This exact pre-P5 tree predates StatusNote. The candidate below still
    # loads its own contemporary classes directly from the production JAR.
    types=('Justice Crown Survey LandGrid Geography Convoys Outworks Expanse Mandate Peerage '
           'Manors Accounts Decree Writ Development Petition Service Succession Annals Diplomacy')
    for name in types.split():
        path=tmp/(name+'.java');path.write_bytes(at(controls,java+path.name));files.append(path)
    print('Historical inputs',controls,flush=True)
    compile_to(files,tmp,[gson])
    samples=(tmp/'direct.gz',tmp/'autonomous.gz')
    run([*flags,os.pathsep.join(map(str,[tmp,gson])),'realm.kingdoms.CaptureSieges',*samples])
    compile_to([logic/'OldBehaviour.java',logic/'DefenceCases.java'],out,[jar,gson])
    run([*flags,os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.DefenceCases',*samples])
