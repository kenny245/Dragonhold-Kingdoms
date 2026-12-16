"""Read-only 1:1 study. Invoke with python -B -m cities.stag.verify."""
from collections import defaultdict, deque
from hashlib import sha256
from itertools import chain, combinations
from math import hypot
from random import Random
from .layout import BROOK, EXTENSIONS, GATES, PLOTS, ROADS
from citycheck import STEP, block, check, clear, floor, flood
from citypack import joined, metadata, Writer
from marches import rotate, seq, stair, step
from .sample import OAK, RING, SPURS, section, trace


def lit(p):
    """Approximate night coverage through 14 transparent neighbours, without skylight."""
    seen = {q for q, v in p.cells.items() if block(v) in ('lantern', 'shroomlight')}
    todo = deque((q, 0) for q in sorted(seen))
    while todo:
        (x, y, z), depth = todo.popleft()
        if depth == 14:
            continue
        for q in ((x-1,y,z), (x+1,y,z), (x,y-1,z), (x,y+1,z), (x,y,z-1), (x,y,z+1)):
            if q in seen or q[1] < 1:
                continue
            v = p.get(*q)
            if clear(v) or v.endswith('_glass') or v == 'chain':
                seen.add(q)
                todo.append((q, depth+1))
    return seen


def route(p, points, lights=None):
    """Follow the prescribed treads in order. Never seek a shortcut or a jump."""
    x, y, z = points[0]
    steps = rise = 0
    for a, height, b in points[1:]:
        for i, j in list(trace(((x, z), (a, b))))[1:]:
            floor_state = p.get(x, y-1, z)
            target = p.get(i, y, j)
            if not clear(target):
                facing = next(k for k, v in STEP.items() if v == (i-x, j-z))
                assert target == stair('oak', facing), ('ascent', i, y, j, target)
                assert clear(p.get(x, y+2, z)), ('head', x, y+2, z)
                y += 1
                rise += 1
            elif not floor(p.get(i, y-1, j)):
                facing = next(k for k, v in STEP.items() if v == (x-i, z-j))
                assert floor_state == stair('oak', facing), ('descent', x, y, z, floor_state)
                assert clear(p.get(i, y+1, j)), ('head', i, y+1, j)
                y -= 1
            assert floor(p.get(i, y-1, j)), ('no floor', i, y, j)
            assert all(clear(p.get(i, h, j)) for h in (y, y+1)), ('blocked', i, y, j)
            if lights is not None:
                assert (i, y, j) in lights, ('unlit', i, y, j)
            x, z = i, j
            steps += 1
        assert (x, y, z) == (a, height, b), ('height', x, y, z, height)
    return steps, rise


def passage(p):
    with p.here(*OAK):
        for x, z in trace(RING):
            for a in seq(x-2, x+2):
                for b in seq(z-2, z+2):
                    assert floor(p.get(a, 0, b))
                    assert all(clear(p.get(a, y, b)) for y in range(1, 6)), ('cart', a, b)
        for spur in SPURS:
            for a, b in zip(spur, spur[1:]):
                for x, z in trace((a, b)):
                    for d in (-1, 0, 1):
                        i, j = (x+d, z) if a[0] == b[0] else (x, z+d)
                        assert floor(p.get(i, 0, j))
                        assert all(clear(p.get(i, y, j)) for y in range(1, 4)), ('spur', i, j)
        for x in (24, 25):
            for z in seq(6, 9):
                assert all(clear(p.get(x, y, z)) for y in (1, 2)), ('threshold', x, z)
        for turn in range(4):
            with p.here(0, 3*turn, 0, -turn):
                for x in seq(-5, 5):
                    y = min(3, max(0, x+2))
                    for z in seq(3, 5):
                        if -1 <= x <= 1:
                            assert p.get(x, y, z) == rotate(stair('oak', 'east'), (-turn) % 4)
                        assert floor(p.get(x, y, z))
                        assert all(clear(p.get(x, y+i, z)) for i in range(1, 4)), ('turn', turn, x, z)
        for x in seq(-21, -3):
            for z in seq(3, 5):
                assert floor(p.get(x, 12, z))
                assert all(clear(p.get(x, y, z)) for y in range(13, 16)), ('bridge', x, z)
        for z in seq(7, 18):
            for x in seq(-21, -19):
                y = 19-z
                assert p.get(x, y, z) == stair('oak', 'north')
                assert all(clear(p.get(x, y+i, z)) for i in range(1, 4)), ('return', x, z)


def support(p):
    stack = []
    for (x, y, z), v in p.cells.items():
        if y <= 0:
            stack.append((x, y, z))
        assert floor(p.get(x, 0, z)), ('no base', x, y, z)
        name = block(v)
        if name == 'lantern' or name.startswith('potted_') or name == 'gravel':
            h = y+1 if 'hanging=true' in v else y-1
            assert p.get(x, h, z) != 'air', ('fixture', x, y, z)
    remaining = set(p.cells).difference(stack)
    while stack:
        x, y, z = stack.pop()
        for q in ((x-1,y,z), (x+1,y,z), (x,y-1,z), (x,y+1,z), (x,y,z-1), (x,y,z+1)):
            if q in remaining:
                remaining.remove(q)
                stack.append(q)
    assert not remaining, ('detached', sorted(remaining)[:10])


def level_only(p):
    # Retain only head-clear surface cells. The common flood cannot hop
    # onto a counter, stair or bed in this restricted grid.
    cells = {q:state for q,state in p.cells.items() if q[1] == 0 and floor(state)
             and clear(p.get(q[0], 1, q[2])) and clear(p.get(q[0], 2, q[2]))}
    seen = flood(cells, p.markers['south'].stand)
    for m in p.markers.values():
        if m.stand[1] == 1:
            assert m.stand in seen, ('ground', m.id)
    for job, x, y, z, bx, bz, dx, dz in p.beds:
        for a, b in ((bx, bz), (dx, dz)):
            assert any((a+i, 1, b+j) in seen for i, j in STEP.values()), (job, a, b)
    return seen


def negative_controls(p):
    ground = level_only(p)
    cut = [(x, y, z) for x in seq(-15, -12) for y in seq(10, 16) for z in seq(2, 6)]
    for error, positions, replacement in (('ascent', [(-1, 1, 4)], stair('oak', 'west')),
                                          ('descent', cut, None)):
        with p.here(*OAK):
            saved = {q:p.get(*q) for q in positions if p.get(*q) != 'air'}
            for q in saved:
                p.set(*q, replacement)
        try:
            assert ground == level_only(p)
            route(p, p.routes['ground'])
            try:
                route(p, p.routes['canopy'])
            except AssertionError as failure:
                assert failure.args[0][0] == error, failure
            else:
                raise AssertionError(('missed bad tread', error))
        finally:
            with p.here(*OAK):
                for q, v in saved.items():
                    p.set(*q, v)


def state(v):
    name, *properties = v.split()
    return name, sorted(properties)


def seams(p):
    """Author each rotation, split a bed at a negative boundary, reconstruct by tile."""
    x0, _, z0 = OAK
    bed = p.markers['leaf_mapper'].at
    counts = []
    for turn in range(4):
        other = section(p.variant, turn)
        check(other, quota=False)

        def turn_at(q):
            x, y, z = q
            a, b = step(x-x0, z-z0, turn)
            return x0+a, y, z0+b

        for m in p.markers.values():
            assert other.markers[m.id].stand == turn_at(m.stand)
            assert other.markers[m.id].at == turn_at(m.at)
        for name, points in p.routes.items():
            assert other.routes[name] == list(map(turn_at, points))
            assert route(other, other.routes[name]) == route(p, points)
        hx, _, hz = turn_at(bed)
        fx, _, fz = turn_at((bed[0], bed[1], bed[2]+1))
        ox, oz = -4096-hx-int(fx > hx), -8192-hz-int(fz > hz)
        chunks = defaultdict(dict)
        for q, v in p.cells.items():
            x, y, z = turn_at(q)
            expected = rotate(joined(p, *q, v), turn)
            assert state(joined(other, x, y, z, other.get(x, y, z))) == state(expected)
            cx, lx = divmod(ox+x, 16)
            cz, lz = divmod(oz+z, 16)
            assert cx < 0 and cz < 0
            chunks[cx, cz][lx, y, lz] = rotate(v, turn)
        keys = sorted(chunks)
        head = (ox+hx)//16, (oz+hz)//16
        foot = (ox+fx)//16, (oz+fz)//16
        assert head != foot
        mixed = keys.copy()
        Random(400+turn).shuffle(mixed)
        for order in (keys, keys[::-1], mixed, [k for k in mixed if k != foot]+[foot]):
            got = {}
            for cx, cz in order:
                if (cx, cz) == foot and order[-1] == foot:
                    assert turn_at(bed) in got and (fx, 1, fz) not in got
                for (lx, y, lz), v in chunks[cx, cz].items():
                    q = cx*16+lx-ox, y, cz*16+lz-oz
                    assert q not in got
                    got[q] = v
            assert got == other.cells
        counts.append(len(keys))
    return counts


def digest(p):
    stream = Writer()
    metadata(stream, p)
    for q, v in sorted(p.cells.items()):
        stream.put('3h', *q)
        stream.text(joined(p, *q, v))
    return sha256(stream.getvalue()).hexdigest()


def gap(x, z, line):
    distances = []
    for (a, b), (c, d) in zip(line, line[1:]):
        i, j = c-a, d-b
        t = min(1, max(0, ((x-a)*i + (z-b)*j)/(i*i + j*j)))
        distances.append(hypot(x-a-t*i, z-b-t*j))
    return min(distances)


def reservations():
    """2D checks on future envelopes only. Actual entrances and heights come in CP6."""
    lots = list(chain.from_iterable(PLOTS.values()))
    assert len({k for k, *_ in lots}) == len(lots)
    for (s, x, z, r), (t, a, b, q) in combinations(lots, 2):
        assert hypot(x-a, z-b) >= r+q+4, ('roof conflict', s, t)
    for k, x, z, r in lots:
        assert max(abs(x), abs(z)) + r <= 292
        assert gap(x, z, BROOK) >= r+6, ('wet footprint', k)
        for name, line in ROADS.items():
            apron = 1 if k == 'court' and name in ('court', 'brook') else 5
            assert gap(x, z, line) >= r+apron, ('eave over road', k, name)
        assert min(gap(x, z, line) for line in ROADS.values()) <= r+21, ('spur too long', k)
    for x, z in EXTENSIONS.values():
        assert min(gap(x, z, line) for line in ROADS.values()) >= 16
        assert all(hypot(x-a, z-b) >= q+14 for _, a, b, q in lots)
    for k, pos in GATES.items():
        assert gap(*pos, ROADS[k]) == 0
    reached = set(ROADS['south'])
    for _ in ROADS:
        for line in ROADS.values():
            if reached.intersection(line):
                reached.update(line)
    assert reached == set(chain.from_iterable(ROADS.values())), 'detached public route'
    print('reserved districts', len(PLOTS), 'plots', len(lots), 'roads', len(ROADS))


def inspect(variant):
    p = section(variant)
    check(p, quota=False)
    support(p)
    passage(p)
    negative_controls(p)
    lights = lit(p)
    assert all(m.stand in lights for m in p.markers.values())
    paths = {}
    for name, points in p.routes.items():
        assert points[0] == points[-1]
        paths[name] = route(p, points, lights)
        assert paths[name] == route(p, points[::-1], lights)
    tiles = seams(p)
    hash_value = digest(p)
    assert hash_value == digest(section(variant))
    print(variant, 'blocks', len(p.cells), 'ground', len(level_only(p)), 'paths', paths,
          'tiles', tiles, 'sha256', hash_value)
    return p


if __name__ == '__main__':
    if not __debug__:
        raise SystemExit('Run with assertions enabled')
    reservations()
    a, b = (inspect(v) for v in 'AB')
    assert (a.markers, a.routes, a.beds) == (b.markers, b.routes, b.beds)
