"""Replay the compiled strategic model. Run from source/ after build.py."""
import csv, hashlib, os, statistics, subprocess, sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import QA,ROOT,CACHE,CLASSPATH,J17,compile_to

def main():
    n,turns,threads=(map(int,sys.argv[1:]) if len(sys.argv)>1 else (10000,1000,4))
    if not 1<=n<=10000 or turns<1 or threads<1:
        raise SystemExit('use 1..10000 distinct worlds, positive watches and threads')
    out=QA/'fiscal'
    out.mkdir(parents=True,exist_ok=True)
    deps=[CACHE/'main-dev.jar',next(p for p in CLASSPATH if p.name.startswith('gson-'))]
    cases=[ROOT/'tests/logic'/(case+'.java') for case in ['OldBehaviour','Provisioning','FiscalTrials']]
    compile_to(cases,out,deps)
    result=out/'worlds.csv'
    with result.open('wb') as f:
        subprocess.run([J17,'-XX:-UsePerfData','-Dfile.encoding=UTF-8','-Xmx1536m',
            '-XX:ActiveProcessorCount='+str(threads),'-cp',os.pathsep.join(map(str,[out,*deps,ROOT/'src/resources'])),
            'realm.kingdoms.FiscalTrials',str(n),str(turns),str(threads)],stdout=f,check=True)
    with result.open(encoding='utf8',newline='') as f:
        rows=list(csv.DictReader(f))
    if len(rows)!=n or len({r['seed'] for r in rows})!=n:
        raise RuntimeError('missing or repeated world')
    for kind in dict.fromkeys(r['kind'] for r in rows):
        group=[r for r in rows if r['kind']==kind]
        avg=lambda key:statistics.mean(int(r[key]) for r in group)
        print('Fiscal %s n=%d towns=%.2f active=%.2f estates=%.2f castles=%.2f' %
            (kind,len(group),avg('towns'),avg('active'),avg('estates'),avg('castles')))
    if turns>=1000 and any(int(r['expanded'])==0 for r in rows):
        raise RuntimeError('check expansion beyond the former 32-town ceiling')
    print('Fiscal worlds',n,'watches',turns,'SHA256',hashlib.sha256(result.read_bytes()).hexdigest())

if __name__=='__main__':
    main()
