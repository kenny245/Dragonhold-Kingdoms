"""The arched nave, central hearth, lower arcade and their shared winter profile."""
from marches import bark, front, full, jobs, lamp, slab, stair

SIDES = (-1, 1)
STAVE = bark('dark_oak')
TIE = bark('spruce', 'x')
SILL = bark('dark_oak', 'z')
BOARD = 'spruce_planks'
FACING = 'stripped_spruce_log axis=y'
BLUE = 'blue_terracotta'
RAIL = 'dark_oak_fence'


def level(variant, z):
    """Road surface, not feet. North is uphill in the sloping variant."""
    if variant == 'A':
        return 0
    if variant != 'B':
        raise ValueError(variant)
    if z >= 0:
        return -sum(min(3, max(0, z-start)) for start in (47, 146, 212))
    return sum(min(4, max(0, -z-start)) for start in (75, 168, 220))


def winter_road(p, south, north):
    """Seven clear lanes, stone runners and a shoulder on either side."""
    for z in range(north, south+1):
        y = level(p.variant, z)
        rise = y > level(p.variant, z+1)
        for x in range(-5, 6):
            material = {2: 'polished_andesite', 4: SILL, 5: 'coarse_dirt'}.get(abs(x), 'stone_bricks')
            if rise:
                p.set(x, y-1, z, 'stone_bricks')
                material = stair('spruce' if abs(x) == 4 else 'stone_brick', 'north')
            p.set(x, y, z, material)


def roof(p, outer, inner, eave, depth, *, steep=False, tile='deepslate_tile'):
    """Overlapping courses. Only the nave and the low market have a ridge."""
    for side in SIDES:
        facing = 'east' if side < 0 else 'west'
        previous = eave
        for distance in range(outer, inner-1, -1):
            i = outer-distance
            y = eave+i+(i//2 if steep else 0)
            x = side*distance
            # A horizontal overlap at each rise ties the rafters face to face.
            if previous < y:
                p.fill(x, previous, -depth, x, y-1, depth, full(tile))
            p.line(x, y, -depth, x, depth, stair(tile, facing) if x else SILL)
            for end in (-depth, depth):
                p.post(x, end, previous, y, SILL)
                if i and i % 4 == 1:
                    p.set(x, previous, end, BLUE)
                p.set(x, y, end, stair('spruce', facing) if x else SILL)
            previous = y
            if not x:
                p.line(0, y+1, -depth, 0, depth, slab('dark_prismarine'))
    for side in SIDES:
        x = side*outer
        p.line(x, eave-1, -depth, x, depth, SILL)
        for end in (-depth, depth):
            p.set(x, eave-1, end, 'stripped_spruce_log axis=z')


def bent(p, z, inset, top):
    """Paired footings with a crossing tie and two stepped knees."""
    p.line(-inset, top, z, inset, z, TIE)
    for s in SIDES:
        p.post(s*inset, z, 1, 2, 'polished_andesite')
        p.post(s*inset, z, 3, top, STAVE)
        p.set(s*inset, 2, z, 'chiseled_stone_bricks')
        f = 'west' if s < 0 else 'east'
        for n in (1, 2):
            p.set(s*(inset-n), top-1, z, TIE if n == 1 else stair('spruce', f, True))
        p.set(s*(inset-1), top-2, z, stair('dark_oak', f, True))


def hall_frame(p):
    """Two ten-block bays. Keep both cuts open to show the load path."""
    p.line(-22, 0, -10, 22, 10, 'stone_bricks')
    p.line(-14, 0, -10, 14, 10, BOARD)
    for s in SIDES:
        for w in (3, 8, 15, 20):
            p.line(s*w, 0, -10, s*w, 10, SILL)
        x = s*15
        p.fill(x, 1, -10, x, 10, 10, FACING)
        for y in (1, 2):
            p.line(x, y, -10, x, 10, 'stone_bricks')
        for z in (-5, 5):
            p.fill(x, 3, z-2, x, 5, z+2, p.pane)
            p.post(x, z, 3, 5, STAVE)
        for y in (6, 10, 14):
            p.line(x, y, -10, x, 10, SILL)
        p.line(x, 11, -10, x, 10, RAIL)
        p.fill(x, 11, -10, x, 13, -8, FACING)
        p.fill(x, 11, -2, x, 13, 10, FACING)
        for y in (4, 5):
            p.line(s*20, y, -10, s*20, 10, SILL)
        # The nave rises past the aisle's roof. A band of high glass remains.
        p.fill(s*8, 17, -10, s*8, 28, 10, p.pane)
        for y in (17, 21, 25, 28):
            p.line(s*8, y, -10, s*8, 10, SILL)
        for z in (-7, -3, 3, 7):
            p.post(s*8, z, 18, 28, FACING)
    p.fill(15, 1, 7, 15, 4, 9, None)
    p.line(15, 5, 7, 15, 9, SILL)
    for z in (-10, 0, 10):
        for s in SIDES:
            p.line(s*15, 5, z, s*21, z, TIE)
            p.post(s*20, z, 1, 2, 'polished_andesite')
            p.post(s*20, z, 3, 5, STAVE)
            p.line(s*8, 14, z, s*18, z, TIE)
            p.post(s*15, z, 3, 14, STAVE)
            p.set(s*16, 4, z, stair('spruce', 'east' if s<0 else 'west', True))
            p.set(s*18, 4, z, lamp())
            p.post(s*6, z, 12, 16, 'chain')
            p.set(s*6, 11, z, lamp())
        bent(p, z, 8, 17)
        p.post(-8, z, 18, 28, STAVE)
        p.post(8, z, 18, 28, STAVE)
        p.line(-11, 28, z, 11, z, TIE)
        p.post(0, z, 28, 44, STAVE)
        for s in SIDES:
            # Diagonal truss over the raised centre, with lapped joints.
            for n in range(8):
                p.post(s*(7-n), z, 28+n, 29+n, TIE)
            p.set(s*8, 27, z, BLUE)
    roof(p, 22, 16, 5, 10)
    roof(p, 18, 8, 15, 10)
    roof(p, 11, 0, 29, 10, steep=True)


def gallery(p):
    """Ten risers from either side. The upper crosswalk is three blocks wide."""
    p.line(-14, 10, -6, 14, -4, BOARD)
    for z in (-7, -3):
        p.line(-14, 10, z, 14, z, TIE)
        p.line(-14, 11, z, 14, z, RAIL)
    for s in SIDES:
        # Where the crosswalk passes through the inner arcade the frame
        # rests on the two adjacent posts. No upright crosses the walkway.
        p.line(s*8, 10, -10, s*8, 0, SILL)
        p.line(s*9, 10, -7, s*14, -4, BOARD)
        p.line(s*9, 11, -7, s*14, -7, RAIL)
        p.line(s*10, 11, -3, s*12, -3, None)
        for n in range(1, 11):
            z = 7-n
            p.fill(s*9, 1, z, s*13, n, z, BOARD)
            p.line(s*10, n, z, s*12, z, stair('spruce', 'north'))
            for d in (9, 13):
                p.set(s*d, n, z, bark('stripped_spruce', 'x'))
                p.set(s*d, n+1, z, RAIL)
            if n in (2, 5, 8):
                # One, two, three exposed ends lead up to the traveller's box.
                for k in range(1+(n-2)//3):
                    p.set(s*9, n-k, z, bark('birch', 'x'))
    p.set(-13, 11, -5, front('chest', 'east', 'type=single'))
    p.mark('loot', 'beam_box', (-13, 11, -5), 'explore', (-12, 11, -5), 'winter_hall')
    p.mark('sight', 'east_slot', (14, 11, -5), 'timber', district='winter_hall')


def hearth(p, *, sample=True):
    """Contained glow under amber glass. No flame, active stove or hopper."""
    p.line(-1, 0, -3, 1, 3, 'polished_andesite')
    p.line(0, 0, -2, 0, 2, 'shroomlight')
    p.line(0, 1, -2, 0, 2, 'orange_stained_glass')
    for s in SIDES:
        p.line(s, 1, -2, s, 2, slab('stone_brick'))
        p.set(0, 1, s*3, slab('stone_brick'))
        p.line(s*4, 1, -5, s*4, 5, slab('spruce', True))
        for z in (-5, 0, 5):
            p.set(s*4, 1, z, TIE)
            p.set(s*4, 2, z, lamp(False) if not z else 'flower_pot')
        for z in (-4, -3, -1, 1, 3, 4):
            p.set(s*5, 1, z, stair('dark_oak', 'west' if s < 0 else 'east'))
    p.post(0, 0, 10, 16, 'chain')
    p.line(-3, 9, 0, 3, 0, TIE)
    for x in (-3, 0, 3):
        p.set(x, 8, 0, lamp())
    if sample:
        p.mark('door', 'hall_cut', (0, 1, 10), 'assembly', district='winter_hall')
    p.mark('landmark', 'high_roof', (0, 1, 8), 'winter_hall', district='winter_hall')


def trading_bays(p, *, sample=True):
    """A low market section with one habitable recess behind its counter."""
    p.line(-12, 0, -7, 12, 7, 'stone_bricks')
    p.line(-10, 0, -6, -5, 6, BOARD)
    for s in SIDES:
        p.line(s*2, 0, -7, s*2, 7, 'polished_andesite')
        p.line(s*4, 0, -7, s*4, 7, SILL)
        p.line(s*10, 5, -7, s*10, 7, SILL)
        p.line(s*5, 8, -7, s*5, 7, SILL)
    for z in (-6, 0, 6):
        bent(p, z, 5, 8)
        p.post(0, z, 9, 16, STAVE)
        for s in SIDES:
            p.line(s*5, 5, z, s*11, z, TIE)
            p.set(s*10, 1, z, 'polished_andesite')
            p.post(s*10, z, 2, 5, STAVE)
            p.set(s*8, 4, z, lamp())
        p.set(0, 7, z, 'chain')
        p.set(0, 6, z, lamp())
    roof(p, 12, 0, 5, 7)
    # An enclosed sleeping alcove, with the work station off the sales floor.
    for z in (-6, -1):
        p.fill(-9, 1, z, -6, 4, z, BOARD)
        p.line(-9, 5, z, -6, z, TIE)
    for x in (-10, -5):
        p.fill(x, 1, -5, x, 4, -1, FACING)
        p.fill(x, 2, -4, x, 3, -3, p.pane)
    p.line(-9, 5, -5, -6, -2, BOARD)
    p.set(-7, 4, -4, lamp())
    for y, half in ((1, 'lower'), (2, 'upper')):
        p.set(-7, y, -1, front('spruce_door', 'north', 'half='+half))
    for z, end in ((-4, 'head'), (-3, 'foot')):
        p.set(-9, 1, z, front('blue_bed', 'north', 'part='+end))
    p.set(-9, 1, 3, jobs['farmer'])
    p.line(-5, 1, 1, -5, 4, TIE)
    p.set(-5, 1, 2, 'polished_andesite')
    p.set(-5, 2, 4, lamp(False))
    p.home('market_home', 'farmer', (-7, 1, 2), (-9, 1, -4), (-9, 1, 3), 'winter_arcade')
    p.mark('shop', 'provisions', (-5, 1, 2), 'market', (-4, 1, 2), 'winter_arcade')
    if sample:
        p.mark('door', 'merchant_room', (-7, 1, -1), 'quarters', district='winter_arcade')
    for z in (-4, -3, -2, 2, 3, 4):
        p.line(9, 1, z, 10, z, bark('spruce', 'x'))
        if abs(z) == 3:
            p.line(9, 2, z, 10, z, bark('stripped_spruce', 'x'))
