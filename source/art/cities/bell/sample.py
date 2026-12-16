"""Offline assembly of two study pieces only. Run python -B -m cities.bell.sample.

The temporary paving, bridge end rail and south marker belong to this fixture.
They must not be emitted by a capital builder.
"""
from collections import defaultdict, deque
import json
from math import floor as integer
from random import Random

from citycheck import STEP, block, check, clear, floor
from cityplan import CityPlan
from marches import rotate, step
from .portal import GATE_Z, INDIGO, LAMP, LEVELS, QUARTZ, STONE, approach, approach_height, portal
from .tower import BRIDGE, DECK, TOWER_Z, tower


def assembly(variant, turn=0):
    p = CityPlan(2, 'capital', variant)
    low, level = LEVELS[variant]
    with p.here(0, 0, 0, turn):
        p.mark('gate', 'south', (0, low+1, 60), district='bazaar')
        approach(p, variant)
        # A narrow strip stands in for the unbuilt courtyard.
        p.line(-4, level, TOWER_Z+14, 4, GATE_Z-7, STONE)
        p.line(0, level, TOWER_Z+14, 0, GATE_Z-7, QUARTZ)
        p.set(0, level, 0, INDIGO)
        for z in range(TOWER_Z+15, GATE_Z-6, 9):
            for x in (-3, 3):
                p.set(x, level, z, LAMP)
        with p.here(0, level, GATE_Z):
            portal(p)
        with p.here(0, level, TOWER_Z):
            tower(p)
            p.line(16, BRIDGE+1, -3, 16, 3, 'dark_oak_fence')
        p.route('trial', *itinerary(variant))
    return p


def itinerary(variant):
    """Fixed corners. The height of each run is checked against geometry separately."""
    low, level = LEVELS[variant]
    y = level+1
    yield 0, low+1, 60
    for x in (0, 12, -12, 0):
        yield x, y, GATE_Z
    for rise, corners in (
        (0, [(0,12), (0,4), (-5,4), (-5,0), (-6,0), (-5,0), (-5,-4), (7,-4),
             (7,-6), (10,-6)]),
        (10, [(10,5), (3,5), (-6,5), (-6,-4), (-6,5), (-7,5), (-7,7), (6,7), (6,10)]),
        (20, [(-5,10), (-5,3), (4,3), (4,0), (15,0), (4,0), (4,3), (-5,3),
              (-5,7), (-7,7), (-7,6), (-10,6)]),
        (30, [(-10,-5), (5,-5), (5,0), (5,-5), (-5,-5), (-5,-7), (-6,-7), (-6,-10)]),
        (40, [(5,-10), (7,-10), (7,12), (0,12)]),
    ):
        for x, z in corners:
            yield x, y+rise, z+TOWER_Z


def walk(cells, corners):
    """Follow one specified line in each direction, without inferring a detour or jump."""
    trail = [corners[0]]
    for target in corners[1:]:
        x, y, z = trail[-1]
        a, b, c = target
        n = abs(a-x)+abs(c-z)
        assert n and (x == a or z == c), ('not a straight segment', trail[-1], target)
        dx, dz = (a-x)//n, (c-z)//n
        for _ in range(n):
            lower = cells.get((x, y-1, z), 'air')
            ahead = cells.get((x+dx, y, z+dz), 'air')
            climb = 0
            if not clear(ahead):
                assert uphill(ahead) == (dx, dz), ('step up', (x, y, z), ahead)
                assert clear(cells.get((x, y+2, z), 'air')), ('lintel', x, y, z)
                climb = 1
            elif not floor(cells.get((x+dx, y-1, z+dz), 'air')):
                assert uphill(lower) == (-dx, -dz), ('step down', (x, y, z), lower)
                assert clear(cells.get((x+dx, y+1, z+dz), 'air'))
                climb = -1
            x, y, z = x+dx, y+climb, z+dz
            assert floor(cells.get((x, y-1, z), 'air')), ('hole', x, y, z)
            assert all(clear(cells.get((x, y+i, z), 'air')) for i in (0, 1)), ('headroom', x, y, z)
            trail.append((x, y, z))
        assert trail[-1] == target, (trail[-1], target)
    return trail


def uphill(state):
    name, *props = state.split()
    if name.endswith('_stairs') and 'half=top' not in props:
        return STEP[dict(pair.split('=') for pair in props)['facing']]


def adjacent(q):
    x, y, z = q
    yield x, y+1, z
    yield x, y-1, z
    for dx, dz in STEP.values():
        yield x+dx, y, z+dz


def supported(p):
    """Trace from known paving levels, including the low road under the bridge seat."""
    high = LEVELS[p.variant][1]
    bases = {}
    for (x, y, z), state in p.cells.items():
        bases[x, z] = min(y, bases.get((x, z), y))
        name = block(state)
        if name in ('lantern', 'bell', 'lightning_rod', 'chest'):
            height = y+1 if 'hanging=true' in state or 'attachment=ceiling' in state else y-1
            support = p.get(x, height, z)
            assert support == 'chain' or floor(support) and not (
                '_slab' in support and ('type=top' in support) == (height > y)), (state, x, y, z, support)
    for (x, z), y in bases.items():
        limit = approach_height(p.variant, z) if z > GATE_Z+6 else high
        assert y <= limit and floor(p.get(x, y, z)), ('floating base', x, y, z, limit)
    stack = [(x, y, z) for (x, z), y in bases.items()]
    loose = set(p.cells).difference(stack)
    while stack:
        for q in adjacent(stack.pop()):
            if q in loose:
                loose.remove(q)
                stack.append(q)
    assert not loose, ('disconnected', len(loose), sorted(loose)[:8])
    return len(bases)


def illumination(cells, points):
    """Conservative block-light proxy, ignoring daylight. No Forge light engine here."""
    emitters = {q for q, state in cells.items() if block(state) in ('sea_lantern', 'lantern')}
    queue = deque((pos, 0) for pos in emitters)
    seen = emitters.copy()
    missing = set(points)
    while queue and missing:
        pos, distance = queue.popleft()
        missing.discard(pos)
        if distance < 14:
            for q in adjacent(pos):
                if q in seen:
                    continue
                seen.add(q)
                state = cells.get(q, 'air')
                if clear(state) or block(state).endswith('_glass') or state == 'chain':
                    queue.append((q, distance+1))
    assert not missing, ('no lamp path', sorted(missing)[:8])
    return distance


def views(p):
    low, high = LEVELS[p.variant]

    def sight(eye, target):
        assert target in p.cells, ('missing feature', target)
        for i in range(1024):
            q = tuple(integer(start+(end+0.5-start)*i/1024) for start, end in zip(eye, target))
            if q == target:
                return
            state = p.get(*q)
            assert clear(state) or block(state).endswith('_glass'), ('blocked view', eye, target, q, state)
        raise AssertionError(('missed target', target))

    # Look through the arch to the finial and both shoulders. From above, read the
    # courtyard centre and the gold-lit spandrels on the back of the gate.
    for x, y, z in ((0, 65, 0), (-7, 54, 5), (7, 54, 5)):
        sight((0.5, low+2.62, 60.5), (x, high+y, TOWER_Z+z))
    for x, y, z in ((0, 0, 0), (-9, 20, GATE_Z-5), (9, 20, GATE_Z-5)):
        sight((0.5, high+DECK+2.62, TOWER_Z+12.5), (x, high+y, z))


def widths(p):
    level = LEVELS[p.variant][1]
    for x in range(-4, 5):
        for z in range(TOWER_Z+14, 61):
            y = approach_height(p.variant, z)
            assert floor(p.get(x, y, z)) and all(clear(p.get(x, y+i, z)) for i in range(1, 6)), (
                'road', x, y, z)
            if y > approach_height(p.variant, z+1):
                assert uphill(p.get(x, y, z)) == (0, -1)
    for r in range(4):
        with p.here(0, level+10*r, TOWER_Z, (2+r)%4):
            for x in range(-11, -8):
                walk(p.cells, [p.at(x, 1, 6), p.at(x, 11, -5)])
                walk(p.cells, [p.at(x, 11, -5), p.at(x, 1, 6)])
    for z in range(-2, 3):
        walk(p.cells, [(8, level+BRIDGE+1, TOWER_Z+z), (15, level+BRIDGE+1, TOWER_Z+z)])


def pieces(cells, turn):
    """Reassemble explicit cells across negative 16x16 boundaries in four schedules."""
    pages = defaultdict(list)
    for (x, y, z), state in cells.items():
        a, b = step(x, z, turn)
        cx, dx = divmod(a-4113, 16)
        cz, dz = divmod(b-8193, 16)
        pages[cx, cz].append((dx, y, dz, rotate(state, turn)))
    order = sorted(pages)
    if turn == 1:
        order.reverse()
    elif turn > 1:
        Random(2026).shuffle(order)
    joined = {}
    for idx, (cx, cz) in enumerate(order):
        if turn == 3 and idx == len(order)//2:
            snapshot = json.dumps(list(joined.items()))
            joined = {tuple(q): state for q, state in json.loads(snapshot)}
        for dx, y, dz, state in pages[cx, cz]:
            pos = cx*16+dx+4113, y, cz*16+dz+8193
            assert pos not in joined
            joined[pos] = state
    return joined, len(order)


def mutations(p):
    """Deliberate failures are made on independent cells, never on a live template."""
    high = LEVELS[p.variant][1]
    for name, pos, state, inspect in (
        ('step up', (0, high, 48), 'quartz_stairs facing=south',
         lambda plan: walk(plan.cells, plan.routes['trial'])),
        ('blocked view', (0, high+64, TOWER_Z+1), STONE, views),
        ('disconnected', (4, high+30, 0), STONE, supported),
    ):
        test = assembly(p.variant)
        test.set(*pos, state)
        try:
            inspect(test)
        except AssertionError as failure:
            assert failure.args[0][0] == name, (pos, failure)
        else:
            raise AssertionError(('fault missed', name, pos))


def survey(variant):
    p = assembly(variant)
    cols = supported(p)
    widths(p)
    views(p)
    mutations(p)
    tile_counts = []
    for r in range(4):
        rotated = p if r == 0 else assembly(variant, r)
        check(rotated, quota=False)
        cells, n = pieces(p.cells, r)
        assert cells == rotated.cells, ('rotated tile mismatch', r)
        tile_counts.append(n)
        corners = rotated.routes['trial']
        trail = walk(cells, corners)
        assert walk(cells, corners[::-1]) == trail[::-1]
        targets = {m.stand for m in rotated.markers.values()}
        assert targets <= set(trail), ('marker bypassed', targets.difference(trail))
        if not r:
            distance = illumination(cells, trail)
    print(variant, len(p.cells), 'blocks', cols, 'columns', tile_counts, 'tiles',
          len(trail)-1, 'steps each way', distance, 'max lamp distance')


if __name__ == '__main__':
    for variant in LEVELS:
        survey(variant)
