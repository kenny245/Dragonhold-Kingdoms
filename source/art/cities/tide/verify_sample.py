"""Run python -B -m cities.tide.verify_sample with source/art on PYTHONPATH.

In-memory geometry only. The outer eleven rows are an interface fixture, not
a substitute for compiling a complete capital or inspecting generated terrain.
"""
from collections import defaultdict, deque

from citycheck import STEP, block, check, clear, floor
from citypack import apron
from cityplan import CityPlan
from .sample import study


def go(p, *points):
    """Trace specified straight legs. Height changes require facing steps."""
    def rising(x, y, z):
        state = p.get(x, y, z)
        if block(state).endswith('_stairs') and 'half=top' not in state:
            return STEP[dict(kv.split('=') for kv in state.split()[1:])['facing']]

    x, y, z = points[0]
    trail = [(x,y,z)]
    for a, b in points[1:]:
        assert a == x or b == z, ('diagonal turn', trail[-1], (a,b))
        dx, dz = (a > x)-(a < x), (b > z)-(b < z)
        while (x,z) != (a,b):
            i, k = x+dx, z+dz
            if rising(i, y, k) == (dx,dz):
                assert clear(p.get(x,y+2,z)), ('low stair opening', (x,y+2,z))
                y += 1
            elif rising(x, y-1, z) == (-dx,-dz):
                assert clear(p.get(i,y+1,k)), ('low stair opening', (i,y+1,k))
                y -= 1
            x, z = i, k
            assert floor(p.get(x,y-1,z)), ('no floor', (x,y,z))
            assert clear(p.get(x,y,z)) and clear(p.get(x,y+1,z)), ('obstacle', (x,y,z))
            trail.append((x,y,z))
    return trail


def promenade(p):
    climb = [(-30,257), (-30,263), (-23,263), (-23,262), (-19,262),
             (-19,257), (-15,257)]
    trail = go(p, (-11,1,275), (-11,257), (-21,257), (-21,255), (-21,257),
               *climb, *reversed(climb[:-1]), (-40,257), (-40,240), (21,240),
               (21,245), (11,245), (11,257), (11,218), (-11,218), (-11,275))
    cursor = 0
    for stop in p.routes['study']:
        cursor = trail.index(stop, cursor)+1
    assert trail[0] == trail[-1]
    assert max(y for _,y,_ in trail) == 7
    work = go(p, (-19,7,257), (-20,257), (-20,252), (-21,252), (-21,250))
    assert p.markers['net_mender'].stand in work
    # Freight aisles run below the crossover and through the warehouse, not over stairs.
    def freight(x, z):
        assert floor(p.get(x,0,z)) and all(p.get(x,y,z)=='air' for y in range(1,6)), (x,z)
    for d in range(-2,3):
        for side in (-1,1):
            for z in range(215,293):
                freight(11*side+d, z)
        for x in range(-41,-8):
            freight(x, 257+d)
        if p.variant == 'B':
            for z in range(251,293):
                freight(d, z)
    return len(trail)-1


def water(p):
    seaward = p.variant == 'A'
    end = 292 if seaward else 249
    wet = {(x,z) for (x,y,z),state in p.cells.items() if y == -1 and state == 'water'}
    assert wet == {(x,z) for x in range(-6,7) for z in range(220,end+1)}
    q = deque()
    distances = {}
    for x,z in wet:
        assert p.get(x,-3,z)=='prismarine_bricks' and p.get(x,-2,z)=='water'
        for dx,dz in STEP.values():
            if (x+dx,z+dz) in wet or seaward and z+dz == 293:
                continue
            for y in (-2,-1):
                assert p.get(x+dx,y,z+dz)==p.stone, ('bank leak', x+dx,y,z+dz)
        if abs(x) <= 3:
            assert all(p.get(x,h,z)=='air' for h in range(5)), ('overhead', x,z)
        if abs(x)==6 and p.get(x+x//6,0,z)=='air':
            side = x//6
            path = go(p, (7*side,0,z), (11*side,z))
            assert path[-1]==(11*side,1,z)
            distances[x,z] = 0
            q.append((x,z))
    # Upper bound on the distance to egress from every water cell.
    while q:
        x,z = q.popleft()
        for dx,dz in STEP.values():
            nxt = x+dx,z+dz
            if nxt in wet and nxt not in distances:
                distances[nxt] = distances[x,z]+1
                q.append(nxt)
    assert distances.keys() == wet
    docks = {m.profile:m for m in p.markers.values() if m.kind=='dock'}
    if seaward:
        assert set(docks) == {'inlet','berth'}
        assert (docks['inlet'].at,docks['inlet'].stand) == ((0,-1,292),(7,1,292))
        assert docks['berth'].stand == (-7,0,257)
    else:
        assert not docks and 'pack_train' in p.markers
    return len(wet), max(distances.values())


def foundations(p):
    lowest = {}
    for x,y,z in p.cells:
        lowest[x,z] = min(y, lowest.get((x,z), y))
    bases = set()
    for (x,z), y in lowest.items():
        assert y <= 0 and floor(p.get(x,y,z)), ('missing ground', x,y,z)
        bases.add((x,y,z))
    # Water cannot support a light, an arch or a wall.
    remaining = {pos for pos,state in p.cells.items() if state!='water'} - bases
    stack = list(bases)
    while stack:
        x,y,z = stack.pop()
        for pos in ((x+1,y,z), (x-1,y,z), (x,y+1,z), (x,y-1,z), (x,y,z+1), (x,y,z-1)):
            if pos in remaining:
                remaining.remove(pos)
                stack.append(pos)
    assert not remaining, ('detached', sorted(remaining)[:4])
    return len(bases)


def seam(p):
    """Exercise the original apron and the proposed extension as separate inputs."""
    columns = defaultdict(list)
    for (x,y,z),state in sorted(p.cells.items()):
        columns[x,z].append((y,state,0))
    baseline = columns.copy()
    apron(baseline, 303, 'sandstone')
    current = {(x,z) for x in range(-6,7) for z in range(293,304)
               if not any(state=='water' for _,state,_ in baseline[x,z])}
    # A controlled comparison with hand-authored expected rows. The real encoder
    # and the exterior water check belong to the common integration branch.
    for x in range(-7,8):
        col = ([(-3,'prismarine_bricks',0), (-2,'water',0), (-1,'water',0)]
               if abs(x) <= 6 else [(y,p.stone,0) for y in range(-3,1)])
        assert columns[x,292] == col
        for z in range(293,304):
            columns[x,z] = col.copy()
    apron(columns, 303, 'sandstone')
    for z in range(292,304):
        for x in range(-7,8):
            assert columns[x,z] == columns[x,292]
    assert max(z for x,z in columns) == 303
    # Both fixtures meet the old depth probes at 204, 268 and 308. One has a
    # sand bar immediately outside the protected boundary.
    def link(terrain):
        return all(terrain[x,z] <= 63-2 for x in range(-2,3) for z in range(304,309))
    depths = {(x,z):60 for x in range(-2,3) for z in (204,268,304,305,306,307,308)}
    assert link(depths)
    depths.update({(x,305):63 for x in range(-2,3)})
    assert all(depths[0,z] <= 63-2 for z in (204,268,308)) and not link(depths)
    print('A apron alone:', len(current), 'water columns missing of 143')
    print('A expected 15 x 11 outlet kept; shore fixture accepted, sand bar rejected')


def controls(p):
    for inspect, pos, state in (
            (promenade, (-14,5,255), 'smooth_sandstone_stairs facing=north half=top'),
            (promenade, (-27,6,263), 'jungle_planks'),
            (water, (7,-1,233), None),
            (water, (0,4,240), 'stone')):
        original = p.cells.get(pos)
        p.set(*pos,state)
        try:
            inspect(p)
        except AssertionError:
            pass
        else:
            raise AssertionError(('negative control accepted', pos))
        finally:
            p.set(*pos,original)


def verify(variant):
    p = study(CityPlan(5, variant=variant))
    check(p, quota=False)
    for turn in (1,2,3):
        turned = CityPlan(5, variant=variant)
        with turned.here(0,0,0,turn):
            study(turned)
        check(turned, quota=False)
        assert len(turned.cells)==len(p.cells)
        with turned.here(0,0,0,turn):
            for name,m in p.markers.items():
                assert turned.markers[name].at==turned.at(*m.at)
                assert turned.markers[name].stand==turned.at(*m.stand)
    area, swim = water(p)
    print(variant, len(p.cells), 'blocks,', foundations(p), 'columns,',
          promenade(p), 'walking steps,', area, 'water columns,',
          swim, 'max steps in water to the nearest sill, four rotations')
    controls(p)
    if variant == 'A':
        seam(p)


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Run without -O so the geometry assertions are active')
    for v in 'AB':
        verify(v)
