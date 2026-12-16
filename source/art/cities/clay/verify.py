"""Static sample only. From the checkout, set PYTHONPATH=source/art and run
python -B -m cities.clay.verify. No export or worlds are involved.
"""
from collections import defaultdict, deque
from itertools import pairwise
from random import Random

from citycheck import STEP, block, check, clear, defects, floor
from cityplan import CityPlan
from marches import rotate, step
from .courts import workshops


# Exact turns, including both ends of each change in elevation. The survey
# walks the indicated path, never a shorter detour around a failing segment.
ENTRY = (5, 1, 17)
TOWER = ((-15,8,-4), (-15,8,-9), (-16,8,-9), (-23,15,-9), (-24,15,-9),
         (-24,15,-6), (-17,15,-6))
CIRCUIT = (ENTRY, (5,1,10), (-4,1,10), (-4,1,6), (-13,1,6), (-13,1,1),
           (-13,1,6), (-19,1,6), (-19,1,5), (-19,8,-2), (-19,8,-4),
           *TOWER, *TOWER[-2::-1], (14,8,-4), (14,8,0), (16,8,0), (16,8,4),
           (18,8,4), (25,1,4), (25,1,5), (29,1,5), (25,1,5), (25,1,0),
           (26,1,0), (26,1,-4), (26,1,-2), (23,1,-2), (23,1,-3), (22,1,-3),
           (22,1,-5), (14,1,-5),
           (14,1,-3), (14,1,1), (13,1,1), (13,1,5), (5,1,5), ENTRY)
BANKS = (ENTRY, (5,1,-17), (5,1,-11), (-4,1,-11), (-4,1,10), (5,1,10), ENTRY)
DISPATCH = ((29,1,5), (25,1,5), (25,1,7), (22,1,7), (22,1,15))
COMMUTES = (((-4,1,-8), (-19,1,-8), (-19,1,-10), (-19,1,-9), (-24,1,-9)),
            ((14,1,1), (16,1,1), (16,1,5), (17,1,5), (17,1,10)))


def sample(variant, turn=0):
    p = CityPlan(6, variant=variant)
    with p.here(0, 0, 0, turn):
        workshops(p, variant)
        # Only this isolated test substitutes the approach for a city gate.
        p.mark('gate', 'south', ENTRY)
        p.route('circuit', *CIRCUIT)
        p.route('banks', *BANKS)
        p.route('dispatch', *DISPATCH)
    return p


def walk(p, route, height=2):
    points = [route[0]]
    for (x,y,z), (a,b,c) in pairwise(route):
        dx, dy, dz = a-x, b-y, c-z
        length = abs(dx)+abs(dz)
        assert not dx*dz and length and abs(dy) in (0, length)
        points.extend((x+dx*i//length, y+dy*i//length, z+dz*i//length)
                      for i in range(1, length+1))
    for x, y, z in points:
        assert floor(p.get(x, y-1, z)), ('floor', x, y, z)
        for t in range(y, y+height):
            assert clear(p.get(x, t, z)), ('headroom', x, t, z, p.get(x, t, z))
    for here, there in pairwise(points):
        if here[1] == there[1]:
            continue
        (x,y,z), (a,b,c) = sorted((here, there), key=lambda q: q[1])
        state = p.get(a, y, c)
        assert '_stairs ' in state and 'half=top' not in state, ('step', a, y, c, state)
        props = dict(t.split('=') for t in state.split()[1:])
        assert STEP[props['facing']] == (a-x, c-z), ('reversed', a, y, c, state)
        assert clear(p.get(x, y+height, z)), ('step ceiling', x, y+height, z)
    return points


def lanes(p):
    for x in range(3, 9):
        walk(p, ((x,1,17), (x,1,-17)), 5)
    for x in range(-6, -2):
        walk(p, ((x,1,17), (x,1,-17)), 4)
    for z in (-11, 10):
        for d in (-1, 0, 1):
            walk(p, ((-4,1,z+d), (5,1,z+d)), 3)
    for dx, dz, face in ((-1,0,'west'), (1,0,'east'), (0,-1,'north'), (0,1,'south')):
        tread = 'smooth_sandstone_stairs facing='+face
        assert p.get(2*dx, 0, 17*dz) == tread
        if p.variant == 'B':
            assert p.get(dx, -1, 16*dz) == tread
    for d in (-1, 0, 1):
        walk(p, ((-19+d,1,5), (-19+d,8,-2), (-19+d,8,-4)))
        walk(p, ((-16,8,-9+d), (-23,15,-9+d), (-24,15,-9+d)))
        walk(p, ((-13,8,-4+d), (13,8,-4+d)))
        walk(p, ((17,8,4+d), (18,8,4+d), (25,1,4+d)))


def neighbours(q):
    x, y, z = q
    for dx, dz in STEP.values():
        yield x+dx, y, z+dz
    yield x, y-1, z
    yield x, y+1, z


def structure(p):
    bases = set()
    upper = set()
    water = -1 if p.variant == 'A' else -2
    for (x, y, z), state in p.cells.items():
        name = block(state)
        if name == 'water':
            assert y == water
            assert p.get(x, y-1, z) == 'cyan_terracotta'
            for dx, dz in STEP.values():
                assert p.get(x+dx, y, z+dz) in ('water', 'stone_bricks', 'cut_sandstone'), (
                    'bank', x+dx, y, z+dz)
            continue
        if name == 'lantern':
            other = y+(1 if 'hanging=true' in state else -1)
            assert floor(p.get(x, other, z)), ('lamp', x, y, z)
        if name.endswith(('_carpet', '_bed')) or name in ('flower_pot', 'chest'):
            assert floor(p.get(x, y-1, z)), ('prop', x, y, z)
        (upper if y > 0 else bases).add((x, y, z))
    assert {(x,z) for x,y,z in upper} <= {(x,z) for x,y,z in bases}
    assert sum(s == 'water' for s in p.cells.values()) == 99
    for x in range(-1, 2):
        for z in range(-16, 17):
            assert p.get(x, water, z) == 'water'
    stack = list(bases)
    while stack:
        for q in neighbours(stack.pop()):
            if q in upper:
                upper.remove(q)
                stack.append(q)
    assert not upper, ('detached', sorted(upper)[:10])


def lights(p, route):
    """Bounded transparency approximation. This deliberately excludes daylight."""
    queue = deque(q for q, v in p.cells.items() if block(v) in ('lantern', 'shroomlight'))
    level = dict.fromkeys(queue, 15)
    while queue:
        pos = queue.popleft()
        if level[pos] <= 1:
            continue
        for nxt in neighbours(pos):
            if nxt in level or not clear(p.get(*nxt)):
                continue
            level[nxt] = level[pos]-1
            queue.append(nxt)
    dark = sorted(set(route)-level.keys())
    assert not dark, ('no light source in range', len(dark), dark[:16])
    return min(level[q] for q in route)



def slices(base, turn):
    """Read source cells in four tile orders with a split bed, stair and canal."""
    p = sample(base.variant, turn)
    check(p, quota=False)
    def transform(q):
        a, y, b = q
        x, z = step(a, b, turn)
        return x, y, z
    assert p.cells == {transform(q): rotate(v, turn) for q, v in base.cells.items()}
    assert {k: (m.at, m.stand) for k,m in p.markers.items()} == {
        k: (transform(m.at), transform(m.stand)) for k,m in base.markers.items()}
    assert p.routes == {k: list(map(transform, path)) for k,path in base.routes.items()}
    for route in p.routes.values():
        walk(p, route)

    hx, _, hz = p.markers['weaver'].at
    dx, dz = step(-1, 0, turn)
    ox = -4096-(hx+int(dx < 0) if dx else 0)
    oz = -4112-(hz+int(dz < 0) if dz else 0)

    def key(q):
        x, _, z = q
        return (ox+x)//16, (oz+z)//16

    head = hx, 1, hz
    foot = hx-dx, 1, hz-dz
    assert key(head) != key(foot)
    for name, positions in (
            ('water', [(0,-1 if p.variant=='A' else -2,z) for z in range(-1,2)]),
            ('smooth_sandstone_stairs', [(-19,5-z,z) for z in range(-1,2)])):
        assert all(block(p.cells[transform(q)])==name for q in positions)
        assert len({key(transform(q)) for q in positions})==2, ('expected seam', turn, name)

    groups = defaultdict(list)
    for (x,y,z), state in p.cells.items():
        groups[key((x,y,z))].append(((ox+x)%16, y, (oz+z)%16, state))
    ordered = sorted(groups)
    shuffled = ordered.copy()
    Random(600+turn).shuffle(shuffled)
    resume = [key(head)] + [k for k in shuffled if k != key(head)]
    for order in (ordered, ordered[::-1], shuffled, resume):
        restored = {}
        for i, (a,b) in enumerate(order):
            for x,y,z,state in groups[a,b]:
                pos = 16*a+x-ox, y, 16*b+z-oz
                assert pos not in restored
                restored[pos] = state
            if order is resume and i == 0:
                assert head in restored and foot not in restored
                restored = dict(restored)
        assert restored == p.cells
    return len(groups)


def regressions():
    p = sample('A')
    p.fill(-23, 15, -10, -17, 15, -8, 'terracotta')
    assert any(err[:2] == ('unreachable', 'sun_swatch') for err in defects(p, quota=False))
    p = sample('A')
    p.set(-19, 2, 3, 'smooth_sandstone_stairs facing=south')
    try:
        walk(p, CIRCUIT)
    except AssertionError as e:
        assert e.args[0][0] == 'reversed', e
    else:
        raise AssertionError('accepted reversed riser')
    p = sample('B')
    p.set(2, -2, 3, None)
    try:
        structure(p)
    except AssertionError as e:
        assert e.args[0] == ('bank', 2, -2, 3), e
        return
    raise AssertionError('accepted an open bank')


def verify(variant):
    p = sample(variant)
    check(p, quota=False)
    structure(p)
    lanes(p)
    paths = [walk(p, route) for route in (CIRCUIT, BANKS, DISPATCH, *COMMUTES)]
    assert DISPATCH[0] in paths[0]
    public = set(paths[0]+paths[1]+paths[2])
    for m in p.markers.values():
        if m.kind != 'home':
            assert m.stand in public, m.id
    for path, (job,x,y,z,bx,bz,jx,jz) in zip(paths[3:], p.beds, strict=True):
        assert path[0] in public and (x,y+1,z) in path
        assert (bx,y+1,bz) in neighbours(path[-1]), job
        assert (jx,y+1,jz) in neighbours((x,y+1,z)), job
    minimum = lights(p, sum(paths, []))
    tiles = [slices(p, r) for r in range(4)]
    print(variant, 'blocks', len(p.cells), 'columns', len({(x,z) for x,y,z in p.cells}),
          'walks', [len(r)-1 for r in paths], 'min light estimate', minimum,
          'tiles per rotation', tiles, 'markers excl. gate', len(p.markers)-1)


if __name__ == '__main__':
    if not __debug__:
        raise SystemExit('Run without -O so that geometry assertions are active')
    for variant in 'AB':
        verify(variant)
    regressions()
    print('Rejected a sealed stairwell, a reversed riser and a breached canal.')
