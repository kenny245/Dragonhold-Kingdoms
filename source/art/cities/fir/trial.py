"""Offline joinery study, deliberately outside cityplan.make and the asset index.
Run from the repository with PYTHONPATH=source/art and python -B -m cities.fir.trial.
"""
from collections import defaultdict
from dataclasses import replace
from random import Random

from citycheck import block, check, clear, floor
from cityplan import CityPlan
from marches import lamp, rotate, step
from .timber import gallery, hall_frame, hearth, level, trading_bays, winter_road


def section(variant, turn=0):
    """Bring two otherwise separate cuts together for a short trial walk."""
    p = CityPlan(1, 'capital', variant)
    with p.here(0, 0, 0, turn):
        hall_frame(p)
        gallery(p)
        hearth(p)
        winter_road(p, 55, 11)
        p.line(6, 0, 11, 20, 13, 'stone_bricks')
        p.line(6, 0, 29, 8, 32, 'stone_bricks')
        for x, z in ((-5, 36), (5, 44), (-5, 52)):
            y = level(variant, z)
            p.post(x, z, y+1, y+2, 'polished_andesite')
            p.set(x, y+3, z, lamp(False))
        with p.here(0, 0, 21):
            trading_bays(p)
        p.mark('gate', 'south', (0, 1, 27), district='arcade')
        p.mark('road', 'winter', (0, level(variant, 55)+1, 55), 'cart', district='logging')
        # Explicit legs also let the test reject a reversed stair along a route
        # that the generic flood check could still climb by jumping.
        approach = [(0, level(variant, z)+1, z) for z in range(55, 30, -1)]
        ascent = [(-11, 1+n, 7-n) for n in range(1, 11)]
        descent = [(11, 1+n, 7-n) for n in range(10, -1, -1)]
        p.route('cut', *approach, (0, 1, 23), (-4, 1, 23), (0, 1, 23), (0, 1, 8),
                (-11, 1, 8), (-11, 1, 7), *ascent, (-11, 11, -5), (-12, 11, -5), (14, 11, -5),
                (11, 11, -5), *descent, (11, 1, 8), (18, 1, 8), (18, 1, 12), (7, 1, 12),
                (7, 1, 31), *reversed(approach))
    return p


def passage(p, pos, height=2):
    x, y, z = pos
    assert floor(p.get(x, y-1, z)), ('missing tread', pos)
    for h in range(y, y+height):
        assert clear(p.get(x, h, z)), ('obstruction', (x, h, z), p.get(x, h, z))


def trial_walk(p):
    route = p.routes['cut']
    assert route[0] == route[-1] == p.markers['winter'].stand
    seen = {route[0]}
    steps = rise = 0
    for (x, y, z), (a, h, b) in zip(route, route[1:]):
        d = abs(a-x)+abs(b-z)
        assert (x == a or z == b) and d > 0, ('non-axis leg', x, z, a, b)
        if h != y:
            assert d == abs(h-y) == 1
            high, low = ((a, h, b), (x, y, z)) if h > y else ((x, y, z), (a, h, b))
            u, k, v = high
            tread = p.get(u, k-1, v)
            assert v < low[2] and '_stairs facing=north' in tread and 'half=top' not in tread, (
                'need north stairs', high, tread)
            passage(p, low, height=3)
            rise += int(h > y)
        for j in range(1, d+1):
            q = (x+j*(a-x)//d, h, z+j*(b-z)//d)
            passage(p, q)
            seen.add(q)
        steps += d
    for key in ('provisions', 'beam_box', 'east_slot', 'high_roof', 'south', 'hall_cut'):
        assert p.markers[key].stand in seen, key
    return steps, rise


def clearance(p):
    for z in range(11, 56):
        for x in range(-3, 4):
            passage(p, (x, level(p.variant, z)+1, z), 5)
    for s in (-1, 1):
        for x in range(10, 13):
            for n in range(11):
                passage(p, (s*x, n+1, 7-n), 3)
    for x in range(-12, 15):
        for z in range(-6, -3):
            passage(p, (x, 11, z), 3)
    for x in range(13, 22):
        for z in range(7, 10):
            passage(p, (x, 1, z), 3)
    for x in range(6, 9):
        for z in range(12, 33):
            passage(p, (x, 1, z), 3)
    for z in range(-6, -3):
        # Eye at floor + 1.62 over the rail, looking down into the yard.
        for x in range(15, 23):
            y = int(12.62-(x-14)*10/44)
            assert clear(p.get(x, y, z)), ('blocked observation slot', x, y, z)
    for key in ('market_home', 'provisions', 'beam_box'):
        x, y, z = p.markers[key].at
        assert any(p.get(x+dx, y, z+dz) == 'air' for dx, dz in ((1,0), (-1,0), (0,1), (0,-1)))
    assert {q for q, state in p.cells.items() if block(state) == 'chest'} == {p.markers['beam_box'].at}


def rooted(p):
    """Require a real ground under every eave and a six-face path to it."""
    ground = set()
    for (x, y, z), state in p.cells.items():
        g = level(p.variant, z)
        assert (x, g, z) in p.cells, ('no foundation', x, g, z)
        if y <= g:
            ground.add((x, y, z))
        name = block(state)
        assert name not in ('fire', 'campfire', 'soul_fire', 'lava', 'snow', 'snow_block', 'powder_snow')
        if name in ('lantern', 'flower_pot', 'chest') or name.endswith('_bed'):
            dy = 1 if 'hanging=true' in state else -1
            assert p.get(x, y+dy, z) != 'air', ('unattached furnishing', x, y, z, state)
    todo = list(ground)
    detached = p.cells.keys()-ground
    while todo:
        x, y, z = todo.pop()
        for q in ((x-1,y,z), (x+1,y,z), (x,y-1,z), (x,y+1,z), (x,y,z-1), (x,y,z+1)):
            if q in detached:
                detached.remove(q)
                todo.append(q)
    assert not detached, ('floating members', len(detached), sorted(detached)[:8])


def rotations(p):
    """Rebuild through p.here, with the bed and stairs cut by a negative chunk seam."""
    def position(q):
        x, y, z = q
        a, b = step(x, z, turn)
        return a, y, b

    counts = []
    for turn in range(4):
        rotated = section(p.variant, turn)
        check(rotated, quota=False)
        for m in p.markers.values():
            assert rotated.markers[m.id] == replace(m, at=position(m.at), stand=position(m.stand))
        assert rotated.routes['cut'] == [position(q) for q in p.routes['cut']]
        head = position((-9, 1, 17))
        foot = position((-9, 1, 18))
        ox = -4112 - max(head[0], foot[0])
        oz = -8208 - max(head[2], foot[2])

        def tile(q):
            return (ox+q[0])//16, (oz+q[2])//16

        assert tile(head) != tile(foot)
        assert len({tile(position((11, n+1, 7-n))) for n in range(1, 11)}) > 1
        tiles = defaultdict(dict)
        for q, state in rotated.cells.items():
            x, y, z = q
            tiles[tile(q)][(ox+x)%16, y, (oz+z)%16] = state
        expected = {position(q): rotate(v, turn) for q, v in p.cells.items()}
        order = sorted(tiles)
        shuffled = order.copy()
        Random(431).shuffle(shuffled)
        for keys in (order, reversed(order), shuffled):
            restored = {}
            for cx, cz in keys:
                for (x, y, z), state in tiles[cx, cz].items():
                    q = cx*16+x-ox, y, cz*16+z-oz
                    assert q not in restored, ('duplicate cell', turn, q)
                    restored[q] = state
            assert restored == expected
        counts.append(len(tiles))
    return counts


def grade_check(variant):
    # A profile of the future street, without building another market or hall.
    route = [level(variant, z) for z in range(277, -275, -1)]
    assert all(b-a in (0, 1) for a, b in zip(route, route[1:]))
    assert (route[0], route[-1]) == ((0, 0) if variant == 'A' else (-9, 12))
    for z, depth in ((0, 34), (96, 34), (243, 8), (-199, 8)):
        assert len({level(variant, k) for k in range(z-depth, z+depth+1)}) == 1, (
            'slope inside hall, arcade or reserved base', z)


def inspect(variant):
    grade_check(variant)
    p = section(variant)
    check(p, quota=False)
    rooted(p)
    clearance(p)
    steps, gain = trial_walk(p)
    print(variant, len(p.cells), 'blocks,', len({(x, z) for x, y, z in p.cells}), 'columns,',
          steps, 'steps, rise', gain, 'tiles by rotation', rotations(p))
    # Negative control. A single reversed tread must fail the directed walk.
    p.set(-11, 4, 3, 'spruce_stairs facing=south')
    try:
        trial_walk(p)
    except AssertionError as error:
        assert error.args[0][0] == 'need north stairs'
    else:
        raise AssertionError('reversed tread accepted')


if __name__ == '__main__':
    for v in ('A', 'B'):
        inspect(v)
