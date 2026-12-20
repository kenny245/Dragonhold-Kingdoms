"""Report the identical live client path. Never infer frame times from TPS.
python -B tests/p5/town_timings.py .build/visits/hidden-baseline-* .build/visits/hidden-measure-*
Use the individual directories (one for each successful run) in PowerShell.
"""
import argparse, gzip, json, re, statistics
from pathlib import Path


def summary(values):
    n = len(values)
    v = sorted(values)
    return dict(n=n, p50=v[n//2], p95=v[n*95//100], p99=v[n*99//100], worst=v[-1],
                over50ms=sum(x > 50_000_000 for x in v), over100ms=sum(x > 100_000_000 for x in v))


def capture(desk):
    lines = (desk/'client.log').read_text('utf8', errors='replace').splitlines()
    mode, = [s.split('DKP5 PASS ')[1] for s in lines if 'DKP5 PASS ' in s]
    if mode not in ('baseline', 'measure'):
        raise ValueError('Use a completed TownVisit directory')
    samples = [s.split('DKP5 ')[1] for s in lines if 'DKP5 tick=' in s]
    if len(samples) != 12 or any('alive=true' not in s for s in samples):
        raise ValueError('Inconsistent player trace')
    positions = [re.search(r'position=BlockPos\{([^}]+)\}',s)[1] for s in samples]
    wall, = [int(s.split('DKP5 elapsed_ms=')[1]) for s in lines if 'DKP5 elapsed_ms=' in s]
    raw = {k: [int(x) for x in (desk/(k+'.ns')).read_text().splitlines()] for k in ('server','frame')}
    if len(raw['server'])!=12000 or not raw['frame'] or min(map(min,raw.values()))<1:
        raise ValueError('Incomplete measurements')
    return mode, positions, dict(elapsed_ms=wall, trace=samples, **{k:summary(v) for k,v in raw.items()}), raw


def compare(inputs, out):
    out.mkdir(parents=True, exist_ok=True)
    measures = {'baseline':[], 'measure':[]}
    route = None
    for folder in inputs:
        mode, positions, result, raw = capture(folder)
        if route is None:
            route = positions
        if route != positions:
            raise ValueError('Routes differ')
        measures[mode].append(result)
        label = mode+'-'+str(len(measures[mode]))
        for part,values in raw.items():
            data = ('\n'.join(map(str,values))+'\n').encode('ascii')
            (out/(label+'-'+part+'.ns.gz')).write_bytes(gzip.compress(data,mtime=0))
    medians = {}
    for name,rows in measures.items():
        if not rows:
            continue
        medians[name] = {part: {q:statistics.median(row[part][q] for row in rows)
                                 for q in ('p50','p95','p99','worst')} for part in ('server','frame')}
    report = dict(unit='ns', samples=measures, medians=medians)
    (out/'timing.json').write_text(json.dumps(report,indent=2)+'\n','utf8')
    print(json.dumps(medians))


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directories',nargs='+',type=Path)
    parser.add_argument('--output',type=Path,default=Path('.build/town-timings'))
    args=parser.parse_args()
    compare(args.directories,args.output)
