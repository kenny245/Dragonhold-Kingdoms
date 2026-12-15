"""Replay recorded P4 capital centres with identical deterministic synthetic resources."""
from pathlib import Path
import argparse,csv,os,statistics
from quiet import QA,ROOT,CLASSPATH,J17,run,compile_to
from build import CACHE,JAR

args=argparse.ArgumentParser()
args.add_argument('--maps',type=int,default=100,choices=range(1,101),metavar='1..100')
args.add_argument('--watches',type=int,default=2000)
options=args.parse_args()
if options.watches<500:
    raise SystemExit('Use at least 500 watches for the settlement sample.')
QA.mkdir(parents=True,exist_ok=True)
jar=CACHE/JAR
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
out=QA/'campaign-classes'
src=ROOT/'tests/logic'
compile_to([src/'CampaignChecks.java'],out,[jar,gson])
data=run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx420M',
          '-cp',os.pathsep.join(map(str,[out,jar,gson])),'realm.kingdoms.CampaignChecks',
          src/'continent-100.csv',str(options.maps),str(options.watches)]).stdout
file=QA/f'campaigns-{options.maps}-{options.watches}.csv'
file.write_bytes(data)
rows=list(csv.DictReader(data.decode('utf-8').splitlines()))
assert len(rows)==options.maps
for key in ('fought','taken','abandoned','recovered','withdrawn','max_blocks','max_watches','departures_over_1470'):
    values=[int(r[key]) for r in rows]
    print(key,'worlds',sum(v>0 for v in values),'sum',sum(values),'range',min(values),statistics.median(values),max(values))
