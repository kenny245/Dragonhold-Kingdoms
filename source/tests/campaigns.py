"""Replay recorded P4 capital centres with identical deterministic synthetic resources."""
from pathlib import Path
import argparse,csv,math,os,statistics
from quiet import QA,ROOT,CLASSPATH,J17,run,compile_to
from build import CACHE,JAR

args=argparse.ArgumentParser()
args.add_argument('--maps',type=int,default=100,choices=range(1,101),metavar='1..100')
args.add_argument('--watches',type=int,default=2000)
args.add_argument('--contours',type=Path,help='Use the recorded capital centres of a newer survey.')
options=args.parse_args()
if options.watches<500:
    raise SystemExit('Use at least 500 watches for the settlement sample.')
QA.mkdir(parents=True,exist_ok=True)
jar=CACHE/JAR
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
out=QA/'campaign-classes'
src=ROOT/'tests/logic'
layouts=src/'continent-100.csv'
if options.contours:
    before=list(csv.reader(layouts.read_text(encoding='utf8').splitlines()))
    after=list(csv.reader(options.contours.read_text(encoding='utf8').splitlines()))
    if len(before)!=101 or len(after)!=101:
        raise SystemExit('Expected 100 matching real planning samples.')
    original,changed=[],[]
    for row,other in zip(before[1:],after[1:]):
        if row[:2]!=other[:2]:
            raise SystemExit('The layout files describe different seeds.')
        old=[s.split('/') for s in row[9].split()]
        new=[s.split('/') for s in other[4:]]
        if len(new)!=7 or any(len(p)!=5 for p in new):
            raise SystemExit('Missing centre. Report this layout separately.')
        original.append([(int(x),int(z),turn,variant) for x,z,turn,variant in old])
        changed.append([(int(x),int(z),turn,variant) for x,y,z,turn,variant in new])
        row[9]=' '.join('/'.join(map(str,p)) for p in changed[-1])
    for h in (5,7):
        i=h-1
        print('house',h,'changed centre/rotation/variant',[
            sum(a[i][s]!=b[i][s] for a,b in zip(original,changed)) for s in (slice(2),2,3)])
        for sample in (original,changed):
            distances=[min(int(math.dist(c[i][:2],c[j%7][:2])) for j in (i-1,i+1)) for c in sample]
            print('nearest traditional rival, median and within 5700',statistics.median(distances),sum(n<=5700 for n in distances))
    layouts=QA/'campaign-centres.csv'
    with layouts.open('w',encoding='utf8',newline='') as dest:
        csv.writer(dest,lineterminator='\n').writerows(before)
compile_to([src/'CampaignChecks.java',src/'Provisioning.java'],out,[jar,gson])
data=run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-XX:-UsePerfData','-Xmx420M',
          '-cp',os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.CampaignChecks',
          layouts,str(options.maps),str(options.watches)]).stdout
name='campaigns-'+options.contours.stem if options.contours else 'campaigns'
file=QA/f'{name}-{options.maps}-{options.watches}.csv'
file.write_bytes(data)
rows=list(csv.DictReader(data.decode('utf-8').splitlines()))
assert len(rows)==options.maps
for key in ('fought','taken','abandoned','recovered','withdrawn','max_blocks','max_watches','departures_over_1470'):
    values=[int(r[key]) for r in rows]
    print(key,'worlds',sum(v>0 for v in values),'sum',sum(values),'range',min(values),statistics.median(values),max(values))

print('starts by period (1000, 5000, 10000, 15000, later)',
      [sum(int(row[key]) for row in rows) for key in ('first1000','next4000','next5000','next5000b','last5000')])
for n in (5000,10000):
    if options.watches>=n:
        print('no expedition over final',n,sum(int(r['last_campaign'])<=options.watches-n for r in rows))

if options.watches>500:
    for key in ('renewed_after_500','peace_after_500','hostile_turns_after_500','npc_appeal_lines_after_500'):
        series=[int(r[key]) for r in rows]
        print(key,'worlds',sum(v>0 for v in series),'total',sum(series),'range',min(series),statistics.median(series),max(series))
    if options.maps==100 and options.watches>=1000:
        assert sum(int(r['renewed_after_500'])>0 for r in rows)>=75, 'not enough worlds resumed conflict'
        assert sum(int(r['peace_after_500'])>0 for r in rows)>=75, 'not enough worlds made peace'
        assert all(int(r['npc_appeal_lines_after_500'])==0 for r in rows), 'routine NPC petition flooded global history'
