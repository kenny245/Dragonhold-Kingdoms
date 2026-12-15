"""Compile six-phase P4 border towns. Run from source with python -B art/charters.py
[house ...] [--output folder]. Add --check to compare without writing any files.
DKF3 shares DKF2's column order and appends just the CityPlan.readPoints array.
"""
import argparse
from collections import Counter
from hashlib import sha256
from pathlib import Path
import re

from citycheck import SIDES, STEP, block, check, clear, flood, floor
from citypack import Writer
from cityplan import BorderPlan, Mark, NATIONS, make
from frontier import POST_PHASES
from livery import DATA
from marches import rotate, step

DEFAULT_HOUSES = (3, 7)  # Use range(1, 8) once all country modules provide border().
CROPS = {'wheat', 'carrots', 'potatoes', 'beetroots'}


def production(old, p):
    """Freeze the original Charter's targets before considering national decoration."""
    points = []
    for at, state in sorted(old.cells.items()):
        x, y, z = at
        name = block(state)
        if x < 0 and z >= 6 and name in CROPS:
            soil = x, y-1, z
            if block(old.cells[soil]) == 'water':
                # The original plot became a canal after planting. Only remove
                # those unsupported plants, never the water or new decorations.
                if block(p.get(*soil)) == 'water' and block(p.get(*at)) in CROPS:
                    p.set(*at, None)
                continue
            if block(p.get(*soil)) != 'farmland' or p.log[soil] > old.log[at]:
                raise ValueError(('missing farmland', p.h, soil))
            if not clear(p.get(x, y+1, z)):
                raise ValueError(('obstructed crop', p.h, at))
            profile = 'crop'
        elif x == 5 and 7 <= z <= 16 and y == 3 and name.endswith(('_log', '_wood')):
            profile = 'log'
        elif z == 17 and 11 < x <= 15 and y == 1 and name in ('cobblestone', 'sandstone'):
            profile = 'quarry'
        else:
            continue
        if p.cells.get(at) != state or p.log.get(at) != old.log[at]:
            raise ValueError(('lost production target', p.h, profile, at, state, p.get(*at)))
        key = f'work_{profile}_{x}_{y}_{z}'.replace('-', 'm')
        if key in p.markers:
            raise ValueError(('duplicate work id', p.h, key))
        # Work identifies the resource itself. Labour approaches it from the road.
        points.append(Mark('work', key, at, profile, at, 'work', old.log[at]))
    if Counter(m.profile for m in points) != {'crop': 18, 'log': 4, 'quarry': 4}:
        raise ValueError(('unexpected legacy production', p.h))
    return points


def fixtures(old, p, work):
    if (p.beds, p.cabin, p.posts) != (old.beds, old.cabin, old.posts):
        raise ValueError(('changed households or patrols', p.h))
    desks = {(a, y+1, b) for _, x, y, z, bx, bz, a, b in old.beds}
    for pos, state in old.cells.items():
        if pos in desks or block(state).endswith('_bed'):
            if p.cells.get(pos) != state or p.log.get(pos) != old.log[pos]:
                raise ValueError(('changed bed or workstation', p.h, pos, state))

    targets = {m.at for m in work}
    for m in p.markers.values():
        if m.at in targets or m.kind not in ('shop', 'loot') or not re.fullmatch('[A-Za-z0-9_]+', m.district):
            raise ValueError(('invalid border marker', p.h, m))
        targets.add(m.at)
        x, y, z = m.at
        dx, dy, dz = (a-b for a, b in zip(m.stand, m.at))
        state = p.get(*m.at)
        if dy or (dx, dz) not in SIDES:
            raise ValueError(('stand must be next to target', p.h, m))
        if m.kind == 'loot':
            props = dict(item.split('=') for item in state.split()[1:])
            if (block(state) != 'chest' or props.get('type', 'single') != 'single'
                    or not clear(p.get(x, y+1, z))):
                raise ValueError(('unusable single chest', p.h, m.id, m.at, state))
        elif not floor(state) or not any(
                rank <= m.phase and (x-a)**2+(y-b-1)**2+(z-c)**2 <= 100
                for rank, (_, a, b, c, *_) in zip(p.cabin, p.beds)):
            raise ValueError(('invalid counter or no nearby household', p.h, m))
    for pos, state in p.cells.items():
        # Unmarked attic props inherited from DKF2 carry no P4 reward.
        if block(state) == 'chest' and pos not in targets and old.cells.get(pos) != state:
            raise ValueError(('unmarked new chest', p.h, pos))
        if block(state).endswith('_door'):
            x, y, z = pos
            other = 'upper' if 'half=lower' in state else 'lower'
            pair = x, y+(1 if other == 'upper' else -1), z
            if ('half='+other not in p.get(*pair) or p.log.get(pair) != p.log[pos]
                    or p.get(*pair) != re.sub('half=(upper|lower)', 'half='+other, state)):
                raise ValueError(('incomplete door', p.h, pos, state))


def routes(p, work, turn):
    """Follow Charter's ground tasks. Untouched terrain cannot bridge a missing path."""
    def world(x, y, z):
        a, b = step(x, z, turn)
        return a-96, y, b-160  # a negative survey cell centred on a chunk corner

    phases = [[] for _ in range(7)]
    paving = {}
    for q, state in p.cells.items():
        x, y, z = world(*q)
        if not (-8 <= x >> 4 < -4 and -12 <= z >> 4 < -8):
            raise ValueError(('outside four by four holding', p.h, turn, q))
        state = rotate(state, turn)
        phases[p.log[q]].append(((x, y, z), state))
        if y == 0 and block(state) != 'water':
            paving[x, z] = state

    def require(q, label):
        if world(*q) not in seen:
            raise ValueError(('unreachable', p.h, 'phase', n, 'turn', turn, label, q))

    cells = {}
    fallback = 'sandstone' if p.h in (5, 6) else 'stone_bricks'
    for n in range(1, 7):
        for (x, y, z), state in phases[n]:
            cells.setdefault((x, 0, z), paving.get((x, z), fallback))
            cells[x, y, z] = state
        seen = flood(cells, world(0, 1, 1))
        require((0, 1, 6 if n == 1 else 19 if n < 5 else 27), 'south road')
        for rank, (job, x, y, z, bx, bz, jx, jz) in zip(p.cabin, p.beds):
            if rank <= n:
                require((x, y+1, z), job)
                for a, b in ((bx, bz), (jx, jz)):
                    if not any(world(a+dx, y+1, b+dz) in seen for dx, dz in SIDES):
                        raise ValueError(('blocked household', p.h, n, turn, job, a, b))
        for rank, (_, x, y, z, a, b) in zip(POST_PHASES, p.posts):
            if rank <= n:
                require((x, y+1, z), 'post')
                require((a, y+1, b), 'patrol')
        for m in p.markers.values():
            if m.phase <= n:
                require(m.stand, m.id)
                x, y, z = world(*m.at)
                if not floor(cells.get((x, y-1, z), 'air')):
                    raise ValueError(('unsupported', p.h, n, m.id, m.at))
                if m.kind == 'loot' and m.phase == n:
                    props = dict(item.split('=') for item in cells[x, y, z].split()[1:])
                    facing = STEP.get(props['facing']) if 'facing' in props else step(0, -1, turn)
                    a, _, b = world(*m.stand)
                    if facing != (a-x, b-z):
                        raise ValueError(('chest facing away from stand', p.h, turn, m.id, m.at))
        if n >= 2:
            require((0, 1, 4), 'handoff')
            require((-3, 1, 0), 'grain store')
        if n >= 3:
            require((3, 1, 0), 'yard store')
        for m in work:
            if m.phase <= n:
                x, _, z = m.at
                # Match Labour.collect's working faces, including the outside of the quarry.
                aim = {'crop': (-2, 1, z), 'log': (4, 1, z), 'quarry': (x, 1, 18)}
                require(aim[m.profile], m.id)


def encode(old, p):
    if p.log.keys() != p.cells.keys() or set(p.log.values()) != set(range(1, 7)):
        raise ValueError(('invalid construction phases', p.h))
    work = production(old, p)
    fixtures(old, p, work)
    counts = check(p)
    if counts['loot'] > 4 or not any(m.kind == 'shop' and m.phase == 4 for m in p.markers.values()):
        raise ValueError(('expected 2-4 chests and a phase-four shop', p.h))
    for turn in range(4):
        routes(p, work, turn)
    out = Writer()
    p.write(out, b'DKF3')
    points = [*p.markers.values(), *work]
    out.put('H', len(points))
    for m in points:
        for s in (m.kind, m.id, m.profile, m.district):
            out.text(s)
        out.put('6hB', *m.at, *m.stand, m.phase)
    return out.getvalue()


def compile_house(h):
    old = BorderPlan(h)
    legacy = Writer()
    old.write(legacy)
    if legacy.getvalue() != (DATA/'border'/f'{h}.dkf').read_bytes():
        raise ValueError(('legacy DKF2 drift', h))
    return encode(old, make(h, 'border'))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('houses', type=int, nargs='*', choices=NATIONS)
    parser.add_argument('--output', type=Path, default=DATA/'border')
    parser.add_argument('--check', action='store_true', help='fail on missing or stale DKF3 files')
    args = parser.parse_args()
    try:
        files = {args.output/f'{h}-1.dkf': compile_house(h) for h in sorted(set(args.houses or DEFAULT_HOUSES))}
    except (ValueError, ModuleNotFoundError) as error:
        parser.error(str(error))
    for path, data in files.items():
        if args.check:
            if not path.is_file() or path.read_bytes() != data:
                parser.error(f'missing or stale charter {path}')
        else:
            path.parent.mkdir(exist_ok=True, parents=True)
            path.write_bytes(data)
        print(path.name, len(data), 'bytes', sha256(data).hexdigest())
