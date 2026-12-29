"""Compare completed first-visit runs. Input folders never need to be uploaded."""
import argparse
import csv
import math
import re
from pathlib import Path


def read(folder):
    text=(folder/'client.log').read_text('utf8',errors='replace')
    assert 'DK151 PASS' in text and 'DK151 FAIL' not in text,folder
    view=re.search(r'DK151 view=(\d+) simulation=(\d+)',text)
    landing=re.search(r'DK151 arrival ms=(\d+)',text)
    paid=re.search(r'DK151 first-purchase-ms=(\d+)',text)
    assert view and view[2]=='6' and landing and paid,folder
    args=(folder/'client.args').read_text('utf8')
    seed=re.search(r'-Ddk.seed=(-?\d+)',args)
    assert seed and '-Ddk.measure=true' in args and '-Ddk.copy=' not in args,folder
    kind='reference' if '-Ddk.reference=true' in args else 'candidate'
    effective=re.search(r'DK151 effective=(\d+) server view=(\d+) server simulation=(\d+)',text)
    if effective:
        assert effective[1]==effective[2]==view[1] and effective[3]=='6','View distance mismatch'
    steady='-Ddk.steady=true' in args
    if steady:
        check=re.search(r'DK151 settled in (\d+) ms loaded=(\d+) ticks=(\d+)',text)
        assert check and int(check[3])>=200,'Incomplete warm-up'
        print(f'{kind} view={view[1]} warm-up={check[1]} ms at {check[2]} loaded chunks')
    opts=(folder/'options.txt').read_text(encoding='utf8')
    language=re.search(r'(?m)^lang:([^\n]+)$',opts)[1]
    profile=(steady,'-Ddk.timings=true' in args,language)
    data={key:[] for key in ('opening','landing','walking','court')}
    with (folder/'ticks.csv').open(encoding='utf8') as source:
        for sample in csv.DictReader(source):
            row={k:int(v) for k,v in sample.items() if k!='section'}
            assert row['ns']>0 and row['tick']>0,folder
            data[sample['section']].append(row)
    for section,rows in data.items():
        assert len(rows)>=(100 if section in ('walking','court') else 1),(folder,section)
        assert all(b['tick']==a['tick']+1 for a,b in zip(rows,rows[1:])),(folder,section)
    if (folder/'events.log').is_file():
        trace=(folder/'events.log').read_text(encoding='utf8',errors='replace')
        pauses=[(int(end),float(ms)) for end,ms in re.findall(r'\[(\d+)ms\]\[gc[^]]*\].*?Pause[^\n]*?([0-9.]+)ms',trace)]
        for label in ('court','walking'):
            slow=sorted(data[label],key=lambda r:-r['ns'])[:10]
            hits=[(r['tick'],round(ms,1)) for r in slow for end,ms in pauses
                  if r['uptime_ms']-r['ns']/1e6-2<=end<=r['uptime_ms']+2]
            print(f'{kind} view={view[1]} {label}: collector pauses near slow ticks {hits} (included)')
    return kind,int(view[1]),seed[1],int(landing[1]),int(paid[1]),data,profile


def stats(rows):
    times=sorted(r['ns']/1e6 for r in rows)
    def rank(pct):
        return times[math.ceil(len(times)*pct/100)-1]
    return {**{f'p{q}':rank(q) for q in (50,95,99,100)},'n':len(times),
            **{k:max(r[k] for r in rows) for k in ('forced','arrival','steward','loaded')}}


def compare(folders):
    groups={}
    profiles={}
    seed=None
    for folder in folders:
        kind,radius,key,arrival,purchase,rows,profile=read(folder)
        if seed is None:seed=key
        assert key==seed,'Use the same world seed in every run'
        profiles.setdefault((radius,kind),[]).append(profile)
        groups.setdefault((radius,kind),[]).append(rows)
        print(f'view {radius} {kind}: confirmed in {arrival} ms, map to first purchase {purchase} ms')
    passed=True
    for radius in sorted({k[0] for k in groups}):
        a=groups[radius,'reference']
        b=groups[radius,'candidate']
        assert sorted(profiles[radius,'reference'])==sorted(profiles[radius,'candidate']), 'Match warm-up, locale and instrumentation'
        assert len(set(p[0] for p in profiles[radius,'candidate']))==1,'Keep streaming and settled runs separate'
        assert len(a)==len(b),'Use equal numbers of trial and reference runs'
        for section in a[0]:
            baseline,trial=(stats([r for data in group for r in data[section]]) for group in (a,b))
            change={p:trial[p]-baseline[p] for p in ('p95','p99')}
            for kind,values in [('reference',baseline),('candidate',trial)]:
                print(radius,section,kind,' '.join(f'{k}={v:.3f}' if isinstance(v,float) else f'{k}={v}'
                                                   for k,v in values.items()))
            idle=section in ('court','walking')
            ok=not idle or (change['p95']<=2 and change['p99']<=5 and trial['forced']<=baseline['forced']
                            and trial['arrival']==trial['steward']==0)
            print(f"delta p95={change['p95']:+.3f} ms p99={change['p99']:+.3f} ms",
                  ('PASS' if ok else 'REVIEW') if idle else 'startup')
            passed &= ok
    return passed


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('visits',type=Path,nargs='+',help='Folders from paired --measure visits')
    raise SystemExit(0 if compare(parser.parse_args().visits) else 1)
