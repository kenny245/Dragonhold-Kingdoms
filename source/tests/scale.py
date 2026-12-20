"""Repeatable strategic cost and serialized frontier size. Compare against a pinned release or CP2 JAR."""
from pathlib import Path
import hashlib,os,sys,statistics,re
from quiet import QA,ROOT,CLASSPATH,J17,run,compile_to
from build import CACHE,JAR

QA.mkdir(parents=True,exist_ok=True)
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
jars=[CACHE/JAR]
if sys.argv[1:]:
    reference=Path(sys.argv[1]).resolve()
    if hashlib.sha256(reference.read_bytes()).hexdigest() not in {
        '71a1011c4b2cd3ecbf28f3d5fdbbdcf026d37bb6553d986ceafdb3d7e9d035f7',
        'd6a95ba76b4ae1d7e69d50151d5647970fb9446a6314927a5e079ac085522f42',
        '8327397e99e2f1f1ffa03100391dadfc72cfd91db3996d88ba82fa583622c223'}:
        raise SystemExit('Expected 1.2.2, 1.2.3 or the P4 CP2 build.')
    jars.insert(0,reference)
out=QA/'scale-classes'
compile_to([ROOT/'tests/logic'/name for name in ('OldBehaviour.java','ScaleChecks.java')],out,[jars[0],gson])
compile_to([ROOT/'tests/logic'/name for name in ('Provisioning.java','SuppliedScale.java')],out,[out,jars[-1],gson])
samples={j:[] for j in jars}
labels={j:('candidate' if j==jars[-1] else 'reference')+' '+j.name for j in jars}
for i in range(5):
    for jar in (jars if i%2==0 else reversed(jars)):
        print(labels[jar],'run',i+1,flush=True)
        entry='SuppliedScale' if jar==jars[-1] else 'ScaleChecks'
        output=run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xms240M','-Xmx420M',
            '-cp',os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.'+entry]).stdout
        values=re.search(rb'median_us=([.0-9]+) p95_us=([.0-9]+)',output)
        samples[jar].append(tuple(float(q) for q in values.groups()))
for jar,data in samples.items():
    print(labels[jar],'median of five (us/watch, p95 of 100-watch means)',[statistics.median(s) for s in zip(*data)])
