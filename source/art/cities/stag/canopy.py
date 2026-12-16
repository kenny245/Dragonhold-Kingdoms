"""A public stair around the old oak and the landing on the round hall's east side."""
from marches import bark, front, lamp, seq, stair
from .roundhouse import ring
from .streets import trace


def crown(p, lower=0):
    # Follow the scaffold branches out to the lobes of the crown. Keep a
    # window above the bridge and the south belvedere clear below y=17.
    p.fill(-1, 1, -1, 1, 20-lower, 1, 'oak_wood')
    p.post(0, 0, 21-lower, 23-lower, bark('oak'))
    limbs = ((-9,-1,22,4), (-6,4,24,3), (-2,-5,26,4), (1,2,25,4),
             (7,-4,22,3), (10,1,21,3), (6,4,20,3), (-3,-1,23,3))
    for a, b, h, r in limbs:
        h -= lower
        # Join even steep forks by faces. The trunk and all limbs are explicit.
        x = z = 0
        for i in range(1, 7):
            nx, nz, y = round(a*i/6), round(b*i/6), h-3+i//2
            p.line(x, y, z, nx, z, 'oak_wood')
            p.line(nx, y, z, nx, nz, 'oak_wood')
            p.set(nx, y-1, nz, 'oak_wood')
            x, z = nx, nz
        for x in seq(a-r, a+r):
            for z in seq(b-r, b+r):
                d = (x-a)**2 + (z-b)**2
                for dy in range(-2, 4):
                    if d + dy*dy*2 > r*r + (x*5 + z*3 + dy) % 4 - 1:
                        continue
                    if p.get(x, h+dy, z) == 'air':
                        p.set(x, h+dy, z, p.leaves)
                    if p.get(x, 0, z) == 'air':
                        p.set(x, 0, z, 'grass_block')


def trellis(p):
    # In the nursery, four corner posts and a wattle screen wrap the stair
    # well. A woven octagonal rain shade leaves the prospect to the west open.
    p.fill(-1, 1, -1, 1, 17, 1, 'stripped_birch_wood')
    for x in (-1, 1):
        for z in (-1, 1):
            p.post(x, z, 1, 19, bark('oak'))
    for x in seq(-6, 6):
        for z in seq(-6, 6):
            r = ring(x, z)
            if r <= 6:
                y = 20 - r//2
                p.post(x, z, y-1, y, 'dark_oak_wood' if r in (2,6) else 'oak_planks')
                if not x or not z:
                    p.set(x, y, z, 'stripped_birch_wood')
    for x, z in ((7,-7), (9,-3), (9,1), (8,5)):
        p.set(x, 0, z, 'grass_block')
        p.set(x, 1, z, 'potted_oak_sapling')


def spiral(p, district='boughs'):
    # Four 3-rise flights: east, north, west, south. The outer railing steps
    # up with each tread. The last landing sits directly above the first.
    for turn in range(4):
        with p.here(0, 3*turn, 0, -turn):
            p.line(-6, 0, 2, -2, 6, p.plank)
            if turn:
                p.line(-6, -1, 2, -2, 2, bark(p.beam, 'x'))
                p.line(-6, -1, 6, -2, 6, bark(p.beam, 'x'))
                p.line(-6, 1, 6, -2, 6, p.fence)
                p.set(-5, 2, 6, lamp(False))
            p.line(-6, 1, 2, -6, 6, p.fence)
            p.set(-6, 1, 6, bark('oak'))
            p.set(-6, 2, 6, lamp(False))
            for x in (-1, 0, 1):
                y = x+2
                p.line(x, y, 2, x, 5, stair('oak', 'east'))
                p.line(x, y-1, 2, x, 5, bark(p.beam, 'z'))
                p.post(x, 6, y-1, y, bark(p.beam))
                p.set(x, y+1, 6, p.fence)
        with p.here(0, 0, 0, -turn):
            p.post(-2, 2, 1, max(1, 3*turn), bark('oak'))
            if turn:
                p.post(-6, 6, 1, 3*turn, bark('oak'))
    # Independent piers below the viewing deck. No roof, bridge, or stair
    # loads are placed on natural trees outside the authored section.
    for x in (-6, 6):
        for z in (2, 6):
            p.post(x, z, 1, 11, bark('oak'))
            p.set(x, 1, z, 'mossy_cobblestone')
    p.line(-6, 12, 2, 6, 6, 'oak_planks')
    for z in (2, 6):
        p.line(-6, 11, z, 6, z, bark(p.beam, 'x'))
        p.line(-6 if z == 6 else -2, 13, z, 6, z, p.fence)
    p.line(6, 13, 2, 6, 6, p.fence)
    p.set(-6, 13, 2, p.fence)
    p.set(6, 14, 4, lamp(False))
    # A fork cut into the railing and a matching branch trail at the landing.
    for x, z in ((2, 6), (-5, 6)):
        antler(p, x, 13, z)
    p.set(5, 13, 3, front('chest', 'west', 'type=single'))
    p.mark('loot', 'bough_store', (5, 13, 3), 'explore', (4, 13, 3), district)
    p.mark('sight', 'tree_deck', (-4, 13, 4), 'tree_deck', district=district)


def antler(p, x, y, z):
    p.post(x, z, y, y+1, bark('stripped_birch'))
    for s in (-1, 1):
        p.set(x+s, y+1, z, bark('stripped_birch', 'x'))
        p.set(x+s, y+2, z, bark('stripped_birch'))
        p.set(x+s*2, y+2, z, bark('stripped_birch', 'x'))
        p.set(x+s*2, y+3, z, 'birch_fence')


def bridge(p):
    # At its narrowest the bridge is three clear blocks between rails. Leave
    # the middle bay open below, for the five-wide cart road around the oak.
    p.line(-22, 12, 2, -7, 6, p.plank)
    for z in (2, 6):
        p.line(-22, 11, z, -7, z, bark(p.beam, 'x'))
        p.line(-22 if z == 2 else -18, 13, z, -7, z, p.fence)
        for x in (-22, -18, -8):
            p.post(x, z, 1, 11, bark('oak'))
            p.set(x, 1, z, p.wall)
            p.set(x, 13, z, bark('oak'))
            p.set(x, 14, z, lamp(False))
            p.line(x-1, 10, z, x+1, z, bark(p.beam, 'x'))
    for x in (-20, -14, -9):
        p.line(x, 11, 2, x, 6, bark('oak', 'z'))
        p.set(x, 10, 4, lamp())
    antler(p, -15, 13, 6)

    # The hall has its own exit. A blocked span cannot strand walkers on
    # either bank, and the residents never have to climb this flight.
    for z in range(7, 19):
        y = 19-z
        p.line(-21, y, z, -19, z, stair('oak', 'north'))
        p.line(-21, y-1, z, -19, z, bark(p.beam, 'x'))
        for x in (-22, -18):
            p.post(x, z, y-1, y, 'dark_oak_wood')
            p.set(x, y+1, z, p.fence)
            if z in (10, 14):
                p.post(x, z, 1, y, bark('oak'))
                p.set(x, y+2, z, lamp(False))
    p.mark('sight', 'hall_landing', (-20, 13, 4), 'hall_landing', district='boughs')


def boughs(p, variant):
    if variant not in ('A', 'B'):
        raise ValueError(('unknown grove variant', variant))
    p.line(-7, 0, -7, 7, 7, 'coarse_dirt')
    p.line(-23, 0, 2, -8, 6, 'grass_block')
    p.line(-22, 0, 7, -18, 18, 'grass_block')
    (crown if variant == 'A' else trellis)(p)
    spiral(p)
    bridge(p)


RING = ((0, 13), (-6, 13), (-13, 6), (-13, -6), (-6, -13),
        (6, -13), (13, -6), (13, 6), (6, 13), (0, 13))
SPURS = (((0, 24), (0, 13), (25, 13), (25, 10)),
         ((-4, 4), (-4, 24), (0, 24)), ((-20, 19), (-20, 21), (-4, 21)))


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
