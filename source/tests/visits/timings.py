"""Read completed visit.py tours and compare equal-length profile steps.

No game classes, saves or installed instances are used. See TIMINGS.md for
the two comparison designs and for what the different clocks measure.
"""
import argparse
import csv
from pathlib import Path
import re
from statistics import median
from struct import unpack
from typing import NamedTuple
from zipfile import ZipFile, ZIP_DEFLATED

VISITS = Path(__file__).resolve().parents[2]/'.build/visits'
RAW = ('sequence.txt', 'frame.tsv', 'server.tsv')


class Tour(NamedTuple):
    folder: Path
    meta: dict
    commands: list
    rows: list
    observations: list


def statistics(times):
    """Match Tour.append, including its upper median and zero-based indices."""
    values = sorted(times)
    n = len(values)
    if not n or values[0] < 0:
        raise ValueError('Missing or negative timing samples')
    return dict(n=n, p50_us=values[n//2], p95_us=values[n*95//100],
                p99_us=values[n*99//100], max_us=values[-1])


def samples(folder, stream, events):
    rows = {}
    pending = {s for s in events if s.startswith(stream+' ')}
    with (folder/(stream+'.tsv')).open(encoding='utf8') as f:
        for line in f:
            name, *fields = line.split()
            values = list(map(int, fields))
            stats = statistics(values)
            n, mid, p95, p99, peak = stats.values()
            check = f'{stream} {name} n={n} med={mid} p95={p95} p99={p99} max={peak} us'
            if name in rows or check not in pending:
                raise ValueError(f'{folder.name} duplicate or inconsistent samples: {check}')
            pending.remove(check)
            stats['sum_us'] = sum(values)
            stats['over50ms'] = sum(v > 50_000 for v in values)
            rows[name] = {stream+'_'+k: v for k, v in stats.items()}
    if pending:
        raise ValueError(f'{folder.name} missing {stream} samples: {sorted(pending)}')
    return rows


def original_hash(folder, tag, jar):
    # A test observer has already been added to the JAR in screen-*/mods.
    # Only the pre-instrumentation PROBE from this exact directory is usable.
    for directory in (folder.parent, folder.parent.parent/'p4'):
        report = directory/(tag+'.log')
        if report.is_file():
            with report.open(encoding='utf-8-sig', errors='replace') as f:
                for line in f:
                    if line.startswith(f'PROBE {tag} {jar} '):
                        _, _, _, digest, path = line.strip().split(maxsplit=4)
                        if Path(path).resolve() == folder and re.fullmatch('[0-9a-f]{64}', digest):
                            return digest
    return ''


def settings(folder):
    args = [s.strip('"') for s in (folder/'client.args').read_text('utf8').splitlines()]
    opts = dict(line.split(':', 1) for line in (folder/'options.txt').read_text('utf8').splitlines() if ':' in line)
    result = {k: opts[k] for k in ('renderDistance', 'simulationDistance', 'renderClouds',
                                  'maxFps', 'gamma', 'lang', 'guiScale')}
    for flag in ('Xms', 'Xmx', 'XX:ActiveProcessorCount=', 'Dcheck.quiet=', 'Dcheck.reload=', 'Dp4.view='):
        result[flag.rstrip('=')] = next(s[len(flag)+1:] for s in args if s.startswith('-'+flag))
    for flag in ('width', 'height'):
        result[flag] = args[args.index('--'+flag)+1]
    log = (folder/'logs/latest.log').read_text('utf8', errors='replace')
    for field, pattern in [('java', r'starting: java version (.+)'), ('forge', r'Forge mod loading, version (.+)')]:
        found = re.search(pattern, log)
        result[field] = found[1] if found else ''
    return result


def read_run(root, tag):
    if not re.fullmatch('[a-zA-Z0-9_-]+', tag):
        raise ValueError('Specify the visit name, not a path')
    folder = Path((root/tag).read_text('utf8').strip()).resolve()
    if folder.parent != root or not folder.name.startswith('screen-'):
        raise ValueError('Only isolated visit.py outputs are supported')
    events = [m[1] for m in re.finditer(r'^VISIT '+tag+r' \d+ (.+)$',
              (folder/'client.log').read_text('utf8', errors='replace'), re.M)]
    if f'PASS {tag}' not in events or any('done=false' in s or 'passed=false' in s for s in events):
        raise ValueError(f'{tag} did not finish successfully')
    worlds = [s.split()[1].split('=')[1] for s in events if s.startswith('world seed=')]
    if not worlds:
        raise ValueError(f'{tag} missing seed')
    commands = [s.split() for s in (folder/'sequence.txt').read_text('utf8').splitlines()
                if s.strip() and not s.startswith('#')]
    names = [c[1] for c in commands]
    finishes = {m[1]: (int(m[2]), m[3]) for s in events
                if (m := re.fullmatch(r'finish (\S+) ms=(\d+) player=(.+)', s))}
    if len(set(names)) != len(names) or list(finishes) != names:
        raise ValueError(f'{tag} missing, reordered or duplicate step names')
    jar, = folder.glob('mods/DragonholdKingdoms-*.jar')
    header = dict(run=tag, screen=folder.name, jar=jar.name, sha256=original_hash(folder, tag, jar.name))
    header.update(seeds=' '.join(worlds), **settings(folder))
    frames = samples(folder, 'frame', events)
    ticks = samples(folder, 'server', events)
    if not (frames.keys() | ticks.keys()) <= set(names):
        raise ValueError(f'{tag} contains unexpected step samples')
    obs = [dict(run=tag, step=s.split()[1], **dict(part.split('=', 1) for part in s.split()[2:] if '=' in part))
           for s in events if s.startswith('OBS ')]
    if [o['step'] for o in obs] != [s[1] for s in commands if s[0] == 'observe']:
        raise ValueError(f'{tag} missing or reordered OBS snapshots')
    rows = []
    for op, name, *args in commands:
        wall, at = finishes[name]
        row = dict(run=tag, step=name, action=op, wall_ms=wall, final_position=at,
                   **frames.get(name, {}), **ticks.get(name, {}))
        if op == 'profile':
            with (folder/(name+'.png')).open('rb') as image:
                width, height = unpack('>II', image.read(24)[16:])
            row['pixels'] = f'{width}x{height}'
            row['target_s'] = int(args[2])
            row['five_min'] = (int(args[2]) >= 300 and wall >= 300_000 and
                               row.get('frame_sum_us', 0) >= 300_000_000 and name in ticks)
        if name in ticks:
            row['server_p95_over50ms'] = row['server_p95_us'] > 50_000
        if op == 'walk':
            end = next(s for s in events if s.startswith('walk end '+name+' OK '))
            row['walk_ms'] = int(re.search(r' elapsed=(\d+)ms', end)[1])
            row['walk_route'] = end.split()[4]
        elif op in ('serve', 'trade'):
            sale = [s for s in events if s.startswith('Sale '+name+' ')]
            row['use_attempts'] = sum(' use attempt ' in s for s in sale)
            row['verified'] = any(' verified ' in s for s in sale)
        elif op in ('boat', 'horse'):
            end = next(s for s in events if s.startswith('ride end '+name+' passed=true '))
            row['ride_m'] = float(re.search(r' moved=(\S+)', end)[1])
        rows.append(row)
    return Tour(folder, header, commands, rows, obs)


def access_rows(tour):
    """One clock from the approach to the client's first verified receipt."""
    path = tour.folder/'access.tsv'
    if not path.is_file():
        return []  # Earlier observers did not record these events.
    marks = {}
    last = -1
    for step, event, stamp in csv.reader(path.read_text('ascii').splitlines(), delimiter='\t'):
        now = int(stamp)
        if now < last:
            raise ValueError(f'{path} non-monotonic clock at {step}')
        last = now
        marks.setdefault(step, {}).setdefault(event, []).append(now)

    rows = []
    for i, cmd in enumerate(tour.commands):
        action, name, h, kind = cmd[:4]
        if action not in ('trade', 'serve'):
            continue
        first, mode = name, action
        # Only associate the directly preceding approach to the same counter.
        # Other sales (e.g. from a saved position) have no known arrival time.
        if action == 'trade' and i:
            prev = tour.commands[i-1]
            if prev[2:4] == [h, kind]:
                if prev[0] == 'reach' and prev[4] == cmd[4]:
                    first, mode = prev[1], 'reach'
                elif prev[0] == 'walk' and prev[4] == 'morning' and cmd[4] == 'market':
                    first, mode = prev[1], 'morning'
        arrival, sale = marks[first], marks[name]
        order = tour.rows[i]
        clicks = sale['use']
        retries = len(sale.get('retry', []))
        if not order['verified'] or len(clicks) != order['use_attempts'] or retries != len(clicks)-1:
            raise ValueError(f'Checkout observations do not match the sale log for {name}')

        start = arrival['start'][0]
        events = {key: values[0] for key, values in (arrival | sale).items()}
        events.update(trade=sale['start'][0], first_use=clicks[0], last_use=clicks[-1])
        required = ['first_use', 'last_use', 'open', 'quote', 'confirm', 'receipt', 'verified']
        if mode == 'morning':
            required = ['steady', 'outside', 'gate', 'inside', 'counter', 'trade'] + required
        elif mode == 'reach':
            required = ['counter', 'trade'] + required
        elif mode == 'serve':
            required = ['steady'] + required
        times = [events[k] for k in required]
        if times != sorted(times):
            raise ValueError(f'Unexpected access event order for {name}')

        row = dict(run=tour.meta['run'], house=h, kind=kind, mode=mode, start_step=first,
                   step=name, counter=cmd[4], product=cmd[5], uses=len(clicks), retries=retries,
                   aim_lost=len(sale.get('aim_lost', [])))
        # Offsets include any screen capture, settling and scripted waits.
        for key in ('clear', 'steady', 'outside', 'gate', 'inside', 'counter', 'trade',
                    'first_use', 'last_use', 'open', 'quote', 'confirm', 'receipt', 'verified'):
            if key in events:
                row[key+'_ms'] = (events[key]-start)/1000
        for begin, end in [('counter', 'open'), ('first_use', 'open'), ('last_use', 'open'),
                           ('confirm', 'receipt'), ('counter', 'receipt')]:
            if begin in events:
                row[begin+'_to_'+end+'_ms'] = (events[end]-events[begin])/1000
        rows.append(row)
    return rows


def compare(baseline, current):
    if len(baseline) != len(current) or len(current) < 3:
        raise ValueError('Use at least three distinct matched runs on each side')
    common = baseline[0].meta
    ignore = {'run', 'screen', 'jar', 'sha256'}
    for group in (baseline, current):
        for sample in group:
            meta = sample.meta
            if sample.commands != group[0].commands or meta['sha256'] != group[0].meta['sha256']:
                raise ValueError('Keep one package and sequence within each set of repeats')
            if not (meta['sha256'] and meta['java'] and meta['forge']):
                raise ValueError(f"Missing PROBE or runtime for {meta['run']}")
            if meta['Dcheck.reload'] != 'false' or ' ' in meta['seeds']:
                raise ValueError('Compare freshly opened, single-world tours')
            mismatch = [k for k in common if k not in ignore and meta[k] != common[k]]
            if mismatch:
                raise ValueError(f"Unmatched settings {meta['run']} {mismatch}")
    results = []
    for i, (a, b) in enumerate(zip(baseline[0].commands, current[0].commands, strict=True)):
        # Day/night street views have different local positions in the two releases.
        # Absolute controls must match exactly, including the camera coordinates.
        if a != b and not (a[0] == b[0] == 'look' and a[:4] == b[:4] and a[7:] == b[7:]):
            raise ValueError(f'Unmatched commands {a} and {b}')
        if a[0] != 'profile':
            continue
        old = [r.rows[i] for r in baseline]
        new = [r.rows[i] for r in current]
        if {r['pixels'] for r in old+new} != {common['width']+'x'+common['height']}:
            raise ValueError(f'Capture size differs from requested resolution for {a[1]}')
        if not all(r['five_min'] for r in old+new):
            raise ValueError(f'Incomplete five-minute interval for {a[1]}')
        for left, right in zip(old, new):
            results.append(change(a[1], left['run'], right['run'], [left], [right]))
        results.append(change(a[1], 'median', 'median', old, new))
    if not results:
        raise ValueError('No profile intervals')
    return results


def change(name, base, run, old, new):
    before, after = (median(r['frame_p95_us'] for r in group) for group in (old, new))
    prior, server = (median(r['server_p95_us'] for r in group) for group in (old, new))
    return dict(step=name, baseline=base, candidate=run, baseline_frame_p95_us=before,
                frame_p95_us=after, change_pct=round((after/before-1)*100, 3),
                frame_alert=after*10 >= before*13, baseline_server_p95_us=prior,
                server_p95_us=server, server_alert=server > 50_000)


def csv_file(path, rows):
    fields = dict.fromkeys(k for row in rows for k in row)
    with path.open('w', encoding='utf-8-sig', newline='') as f:
        writer = csv.DictWriter(f, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('runs', nargs='+')
    parser.add_argument('--baseline', nargs='+', default=[])
    parser.add_argument('--root', type=Path, default=VISITS)
    parser.add_argument('--out', type=Path, required=True)
    options = parser.parse_args()
    tours = [read_run(options.root.resolve(), k) for k in options.baseline+options.runs]
    if len({item.folder for item in tours}) != len(tours):
        raise ValueError('A tour cannot be counted more than once')
    n = len(options.baseline)
    comparison = compare(tours[:n], tours[n:]) if n else []
    access = [item for tour in tours for item in access_rows(tour)]
    output = options.out
    output.mkdir(parents=True, exist_ok=True)
    csv_file(output/'runs.csv', [item.meta for item in tours])
    csv_file(output/'steps.csv', [row for run in tours for row in run.rows])
    csv_file(output/'observations.csv', [row for run in tours for row in run.observations])
    csv_file(output/'comparison.csv', comparison)
    csv_file(output/'access.csv', access)
    with ZipFile(output/'samples.zip', 'w', ZIP_DEFLATED) as bundle:
        for run in tours:
            tag = run.meta['run']
            for name in RAW:
                bundle.write(run.folder/name, tag+'/'+name)
            if (run.folder/'access.tsv').is_file():
                bundle.write(run.folder/'access.tsv', tag+'/access.tsv')
            print(tag, run.meta['sha256'] or 'missing PROBE', len(run.rows), 'steps',
                  len(run.observations), 'snapshots')
    for row in comparison:
        if row['candidate'] == 'median' or row['frame_alert'] or row['server_alert']:
            print(row)


if __name__ == '__main__':
    main()
