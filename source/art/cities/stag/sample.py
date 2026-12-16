"""Partial V1 section with two terrain choices. No live city registration."""
from cityplan import CityPlan
from marches import bark, lamp, seq
from .canopy import boughs
from .layout import OAK, SHOP
from .roundhouse import herbarium


# East of the planned round hall. All sample geometry uses this local frame.
RING = ((0, 13), (-6, 13), (-13, 6), (-13, -6), (-6, -13),
        (6, -13), (13, -6), (13, 6), (6, 13), (0, 13))
SPURS = (((0, 24), (0, 13), (25, 13), (25, 10)),
         ((-4, 4), (-4, 24), (0, 24)), ((-20, 19), (-20, 21), (-4, 21)))


def trace(points):
    """Four-connected centre line, including the interleaved diagonal runs."""
    for (x, z), (a, b) in zip(points, points[1:]):
        while (x, z) != (a, b):
            yield x, z
            if abs(a-x) >= abs(b-z):
                x += 1 if a > x else -1
            else:
                z += 1 if b > z else -1
    yield points[-1]


def approach(p):
    for points, width in ((RING, 5), *((s, 3) for s in SPURS)):
        d = width//2
        for x, z in trace(points):
            for a in seq(x-d, x+d):
                for b in seq(z-d, z+d):
                    if p.get(a, 0, b) in ('air', 'grass_block', 'coarse_dirt'):
                        p.set(a, 0, b, 'andesite' if (a*3+b) % 9 == 0 else 'stone_bricks')
    for x, z in ((-8, 18), (-10, -14), (3, -10), (10, 1),
                 (16, 10), (28, 16), (3, 22), (-17, 23), (-16, 0), (-7, 7)):
        p.set(x, 0, z, 'mossy_cobblestone')
        p.post(x, z, 1, 2, bark('oak'))
        p.set(x, 3, z, lamp(False))


def section(variant, turn=0):
    p = CityPlan(4, 'capital', variant)
    with p.here(*OAK, turn):
        boughs(p, variant)
        with p.here(*SHOP):
            herbarium(p)
        approach(p)
        # A temporary rail caps the unbuilt hall at the edge of the section.
        # The public checker also needs a local entrance named "south".
        p.line(-22, 13, 3, -22, 5, p.fence)
        p.mark('gate', 'south', (0, 1, 24), district='herbs')
        p.mark('road', 'cart_underpass', (-13, 1, 4), 'cart', district='herbs')
        p.route('ground', (0, 1, 24), (0, 1, 13), (25, 1, 13), (25, 1, 2),
                (23, 1, 2), (23, 1, 1), (23, 1, 2), (25, 1, 2), (25, 1, 13),
                (6, 1, 13), *((x, 1, z) for x, z in reversed(RING[1:-2])),
                (0, 1, 13), (0, 1, 24))
        p.route('canopy', (0, 1, 24), (-4, 1, 24), (-4, 1, 4), (4, 4, 4),
                (4, 7, -4), (-4, 10, -4), (-4, 13, 4), (4, 13, 4), (4, 13, 3),
                (4, 13, 4), (-20, 13, 4), (-20, 1, 21), (-4, 1, 21),
                (-4, 1, 24), (0, 1, 24))
    return p
