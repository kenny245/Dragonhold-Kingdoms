"""CP0. Compile historical sources from immutable git objects, with no checkout or save access."""
from pathlib import Path
import os, re, subprocess, sys, tempfile
root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / 'tests'))
from quiet import QA, CLASSPATH, J17, compile_to, run
gson = next(p for p in CLASSPATH if p.name.startswith('gson-'))
refs = ('f14043204ac73dbf81198d5cd32506afb851f38c',
        '66a808919a5aab33a64c68516b8c0547ede443ec',
        'c135eb6d455d224946ccd16f528ca6efca59fd4b')
java = 'source/src/java/realm/kingdoms/'
assets = 'source/src/resources/realm/kingdoms/'
def at(ref, name):
    return subprocess.check_output(['git', 'show', ref + ':' + name], cwd=root.parent)

def census(ref):
    files = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', ref, java],
                                    cwd=root.parent, text=True).splitlines()
    # Location list, deliberately also includes readers for auditing.
    patterns = {
        "person": r'\b(?:Retainer|Pioneer|AbstractVillager|Villager|VILLAGER|HOME|JOB_SITE|Dragonhold\w+|RETAINER|PIONEER|MerchantMenu)\b|\.discard\(|\.addFreshEntity\(',
        "assets": r'\b(?:grain|wood|stone|treasury|receive|trim|pay|deposit|harvested|restock|LocalLoad|repay|transfer|withdraw|supply|deliver|settle|journey|levy|reserve|drop|dropAllDeathLoot|spawnAtLocation|refund|settlement|deliveries|cargo|carriage|royalty|settled|pending|trade|confirm|mint|stock|orders|shelves|offers)\b',
        "orders": r'\b(?:muster|issue|claim|RECALL|canOrder|authorize|permit|send|found|mobilize|campaign|Battle|validWar|preview|decree|render|attest)\b'
    }
    rows = ['group\tfile\tline\tsource']
    for f in files:
        for i, line in enumerate(at(ref, f).decode().splitlines(), 1):
            for group, rx in patterns.items():
                if re.search(rx, line):
                    rows.append(f'{group}\t{f[len(java):]}\t{i}\t{line.strip()}')
    out = QA / 'p5-baseline.tsv'
    out.write_bytes(('\n'.join(rows)+'\n').encode())
    print(len(rows)-1, 'references in', out)

if __name__ == '__main__':
    QA.mkdir(exist_ok=True, parents=True)
    for ref in refs:
        with tempfile.TemporaryDirectory(dir=QA) as d:
            tmp = Path(d)
            resources = tmp/'realm/kingdoms'
            resources.mkdir(parents=True)
            for name in ('crowns.json','northwind.tsv','surveys.bin'):
                (resources/name).write_bytes(at(ref, assets+name))
            src = [Path(__file__).with_name('IdleEconomyProbe.java')]
            model = ('Justice Crown Survey LandGrid Geography Convoys Outworks Expanse Mandate Peerage '
                     'Manors Accounts Decree Writ Development Petition Service Succession Annals Diplomacy')
            for name in model.split():
                f = tmp/(name+'.java')
                f.write_bytes(at(ref, java+f.name))
                src.append(f)
            print(ref, flush=True)
            compile_to(src, tmp, [gson])
            run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx200M',
                 '-cp',os.pathsep.join(map(str,(tmp,gson))),'realm.kingdoms.IdleEconomyProbe'])
    census(refs[-1])
