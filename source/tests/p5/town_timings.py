"""Report the identical live client path. Never infer frame times from TPS.
python -B tests/p5/town_timings.py .build/visits/hidden-baseline-* .build/visits/hidden-measure-*
Use the individual directories (one for each successful run) in PowerShell.
"""
import argparse, gzip, json, math, re, statistics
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
    positions = [tuple(map(int,re.search(r'position=BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\}',s).groups()))
                 for s in samples]
    wall, = [int(s.split('DKP5 elapsed_ms=')[1]) for s in lines if 'DKP5 elapsed_ms=' in s]
    raw = {k: [int(x) for x in (desk/(k+'.ns')).read_text().splitlines()] for k in ('server','frame')}
    if len(raw['server'])!=12000 or not raw['frame'] or min(map(min,raw.values()))<1:
        raise ValueError('Incomplete measurements')
    world = desk/'saves/Northwind_Seven_1201'
    saved = dict(total=sum(p.stat().st_size for p in world.rglob('*') if p.is_file()),
                 ledgers={p.name:p.stat().st_size for p in sorted((world/'data').glob('dragonkingdoms*.dat'))})
    return mode, positions, dict(elapsed_ms=wall, trace=samples, saved_bytes=saved,
                                  **{k:summary(v) for k,v in raw.items()}), raw


def compare(inputs, out):
    out.mkdir(parents=True, exist_ok=True)
    measures = {'baseline':[], 'measure':[]}
    # TownVisit sends the same five absolute waypoints every time. A crowd
    # can nudge the observer while standing there. Keep every reading and
    # expose the displacement rather than silently dropping the slower run.
    stops = [(9,71,9),(-113,71,93),(-251,71,124),(-171,13,-27),(9,71,9)]
    planned = [stops[0]]*4 + [p for p in stops[1:] for _ in range(2)]
    for folder in inputs:
        mode, positions, result, raw = capture(folder)
        distances = [math.dist(a,b) for a,b in zip(positions,planned)]
        result['max_displacement_in_blocks'] = round(max(distances),3)
        if max(distances) > 16:
            raise ValueError('Observer left the test district, check the raw trace')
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
    (out/'timing.json').write_bytes((json.dumps(report,indent=2)+'\n').encode('utf8'))
    print(json.dumps(medians))


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directories',nargs='+',type=Path)
    parser.add_argument('--output',type=Path,default=Path('.build/town-timings'))
    args=parser.parse_args()
    compare(args.directories,args.output)
