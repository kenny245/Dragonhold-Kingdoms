"""Two linked workshops on the western canal, in local coordinates.

The canal runs north to south. Its eastern bank is the freight lane. Keep the
two end dams until the adjoining basins and their beds have been authored.
"""
from marches import bark, front, jobs, lamp, slab, stair


EARTH = 'terracotta'
RUST = 'orange_terracotta'
SEAL = 'red_terracotta'
LIME = 'white_terracotta'
CUT = 'cut_sandstone'
PAVE = 'smooth_sandstone'
TILE = 'smooth_red_sandstone'
TIMBER = 'dark_oak'
DYE = 'dyers'
POTS = 'potters'


def rim(p, x, z, X, Z, y, state):
    p.line(x, y, z, X, z, state)
    p.line(x, y, Z, X, Z, state)
    p.line(x, y, z, x, Z, state)
    p.line(X, y, z, X, Z, state)


def jamb(p, x, z, facing, half=1):
    """Open a walk-through entrance in an existing wall."""
    with p.here(x, 0, z, facing):
        p.fill(-half, 1, 0, half, 4, 0, None)
        p.line(-half-1, 5, 0, half+1, 0, bark(TIMBER, 'x'))
        for side, face in ((-1, 'west'), (1, 'east')):
            p.post((half+1)*side, 0, 1, 4, CUT)
            p.set(half*side, 4, 0, stair('smooth_sandstone', face, True))
        p.set(0, 6, 0, front('red_glazed_terracotta', 'south'))


def private_room(p, x, z, r, district, job, key):
    """Local front faces south. The working side of the room opens to the shop."""
    with p.here(x, 0, z, r):
        p.fill(-3, 1, 0, 3, 6, 0, RUST)
        for a in (-3, 3):
            p.fill(a, 1, -5, a, 6, -1, EARTH)
            p.fill(a, 3, -3, a, 4, -2, 'orange_stained_glass')
        for y, half in ((1, 'lower'), (2, 'upper')):
            p.set(0, y, 0, front('acacia_door', 'north', 'half='+half))
        p.line(-1, 3, 0, 1, 0, bark(TIMBER, 'x'))
        p.set(-1, 1, -4, front('red_bed', 'north', 'part=head'))
        p.set(-1, 1, -3, front('red_bed', 'north', 'part=foot'))
        p.set(-2, 1, -4, 'acacia_planks')
        p.set(-2, 2, -4, lamp(False))
        p.set(2, 1, -4, 'bookshelf')
        p.set(2, 2, -4, 'flower_pot')
        p.line(0, 1, -3, 1, -2, 'orange_carpet')
        p.set(2, 1, 1, front(jobs[job], 'south'))
        p.home(key, job, (1, 1, 1), (-1, 1, -4), (2, 1, 1), district)


def canal(p, stone, waterline):
    # The lowest explicit block of every channel column is solid, even under
    # a bridge. Wet columns stop short of both ends and both building fronts.
    p.line(-6, 0, -17, 8, 17, PAVE)
    p.fill(-2, waterline-1, -17, 2, -1, 17, stone)
    p.line(-1, waterline-1, -16, 1, 16, 'cyan_terracotta')
    p.line(-1, waterline, -16, 1, 16, 'water')
    p.fill(-1, waterline+1, -16, 1, 0, 16, None)
    for x in (-2, 2):
        p.line(x, 0, -17, x, 17, TILE)
        for z in range(-16, 17):
            if not (-12 <= z <= -10 or 9 <= z <= 11 or z == 0):
                p.set(x, 1, z, 'red_sandstone_wall')
        for z in (-15, -8, 2, 7, 14):
            p.set(x, 1, z, PAVE)
            p.set(x, 2, z, lamp(False))
    # Surface-level exits for all three uncovered reaches. The extra tread
    # in B projects above water; do not replace the source below it.
    for dx, dz, face in ((-1,0,'west'), (1,0,'east'), (0,-1,'north'), (0,1,'south')):
        p.set(2*dx, 0, 17*dz, stair('smooth_sandstone', face))
        if waterline == -2:
            p.set(dx, -1, 16*dz, stair('smooth_sandstone', face))
    for z in (-11, 10):
        p.line(-1, 0, z-2, 1, z+2, CUT)
        for edge in (-2, 2):
            p.line(-2, 0, z+edge, 2, z+edge, bark(TIMBER, 'x'))
            p.line(-1, 1, z+edge, 1, z+edge, 'red_sandstone_wall')
    # High crossing with paired beams above the two roads. No street pier.
    p.line(-7, 7, -6, 9, -2, 'acacia_planks')
    for z in (-6, -2):
        p.line(-6, 6, z, 8, z, bark(TIMBER, 'x'))
        p.line(-7, 8, z, 9, z, TILE)
        for x, face in ((-6, 'west'), (8, 'east')):
            p.set(x, 6, z, stair('dark_oak', face, True))
        for x in (-5, 0, 6):
            p.set(x, 9, z, lamp(False))
        for x in (-1, 1):
            p.set(x, 5, z, lamp())
    p.mark('road', 'canal_walk', (5, 1, -15), 'cart', district=POTS)
    p.mark('sight', 'vat_bridge', (0, 8, -4), 'canal', district=DYE)


def dyers(p, stone):
    """Shallow outside slots, bright inner court, drying rails and the west stair."""
    p.line(-26, 0, -13, -7, 10, PAVE)
    for y, block in enumerate((stone, EARTH, EARTH, EARTH, RUST, EARTH), 1):
        rim(p, -26, -13, -7, 10, y, block)
    p.line(-26, 7, -13, -7, 10, TILE)
    rim(p, -26, -13, -7, 10, 8, EARTH)
    p.line(-7, 8, -5, -7, -3, None)
    for z in (-9, -4, 1, 6):
        p.post(-26, z, 3, 4, 'orange_stained_glass')
    for x in (-23, -18, -12):
        p.post(x, 10, 3, 4, 'orange_stained_glass')
        p.post(x, -13, 3, 4, 'orange_stained_glass')
    for x in range(-25, -7):
        p.set(x, 5+int(x%4==0), 10, LIME if x%2 else SEAL)
    for x in (-22, -17, -9):
        p.line(x, 6, -12, x, 9, bark(TIMBER, 'z'))
    p.line(-25, 6, 7, -8, 7, bark(TIMBER, 'x'))
    for z in (-8, 6):
        jamb(p, -7, z, 3)
        p.set(-8, 6, z, bark(TIMBER))
        p.set(-8, 5, z, lamp())
    p.mark('door', 'dye_door', (-7, 1, 6), 'dyeworks', district=DYE)
    private_room(p, -20, -9, 3, DYE, 'shepherd', 'weaver')
    # A long raised ledge holds rolled goods. No barrel or chest as scenery.
    p.line(-25, 1, -4, -24, 8, CUT)
    for index, colour in enumerate(('red', 'orange', 'yellow', 'pink')):
        z = -3+3*index
        p.line(-25, 2, z, -24, z+1, colour+'_wool')
        p.set(-25, 3, z, colour+'_wool')
    p.set(-24, 2, 8, lamp(False))
    p.set(-24, 2, -4, lamp(False))
    p.line(-17, 1, -12, -9, -12, 'acacia_planks')
    p.line(-17, 2, -12, -15, -12, 'bookshelf')
    for x in (-14, -9):
        p.set(x, 2, -12, lamp(False))
    # The open sky sits immediately above the dye baths. Different water
    # levels and sample cloth identify them without introducing job sites.
    p.line(-15, 7, -1, -10, 3, None)
    rim(p, -16, -2, -9, 4, 8, CUT)
    for x in (-16, -9):
        for z in (-2, 4):
            p.post(x, z, 1, 6, bark(TIMBER))
            p.set(x, 9, z, lamp(False))
        p.line(x, 6, -2, x, 4, bark(TIMBER, 'z'))
    for z, colour, level in ((-1, 'blue', 2), (1, 'magenta', 1), (3, 'red', 3)):
        for x in (-14, -11):
            p.set(x, 0, z, colour+'_terracotta')
            p.set(x, 1, z, 'water_cauldron level='+str(level))
            p.set(x+1, 1, z, colour+'_carpet')
        p.line(-16, 6, z, -9, z, bark('acacia', 'x'))
        p.line(-13, 5, z, -11, z, colour+'_wool')
        p.set(-11, 4, z, colour+'_wool')
    p.mark('sight', 'dye_vats', (-13, 1, 1), 'sample', district=DYE)
    # Clear the entire three-wide stairwell. The first flight ends in a
    # separate upper room that opens east onto the bridge.
    p.line(-20, 7, -2, -18, 4, None)
    for n in range(1, 8):
        if n > 1:
            p.fill(-20, 1, 5-n, -18, n-1, 5-n, EARTH)
        p.line(-20, n, 5-n, -18, 5-n, stair('smooth_sandstone', 'north'))
        for x in (-21, -17):
            p.post(x, 5-n, 1, n, RUST)
            p.set(x, n+1, 5-n, slab('smooth_sandstone'))
    for x in (-21, -17):
        p.line(x, 8, -2, x, 4, CUT)
    p.line(-21, 8, 5, -17, 5, CUT)
    for x, z in ((-21, 6), (-17, 6), (-19, -4), (-12, -6), (-13, 8)):
        p.set(x, 6, z, bark(TIMBER))
        p.set(x, 5, z, lamp())


def sun_room(p):
    """A 13 x 11 lower storey narrows to 11 x 9 above the lintels."""
    for y in range(8, 12):
        rim(p, -26, -13, -14, -3, y, EARTH if y < 11 else RUST)
    for y in (12, 13):
        rim(p, -25, -12, -15, -4, y, RUST if y == 12 else EARTH)
    p.line(-25, 14, -12, -15, -4, TILE)
    rim(p, -25, -12, -15, -4, 15, EARTH)
    for x in (-25, -15):
        for z in (-12, -4):
            p.post(x, z, 16, 17, CUT)
            p.set(x, 18, z, lamp(False))
    # The upper wall bears on a ring of timber, pulled inward at each corner.
    rim(p, -25, -12, -15, -4, 11, bark(TIMBER, 'x'))
    for z in (-11, -8, -5):
        p.post(-26, z, 9, 10, 'orange_stained_glass')
    for x in (-23, -19, -16):
        p.post(x, -13, 9, 10, 'orange_stained_glass')
    for x in range(-24, -15):
        p.set(x, 12+(x%2), -12, LIME)
        p.set(x, 13-(x%2), -4, SEAL)
    p.fill(-20, 8, -3, -18, 10, -3, None)
    p.fill(-14, 8, -5, -14, 10, -3, None)
    p.line(-17, 8, -6, -16, -6, 'bookshelf')
    p.set(-16, 9, -6, lamp(False))
    p.set(-23, 8, -5, 'acacia_planks')
    p.set(-23, 9, -5, lamp(False))
    p.line(-22, 8, -5, -20, -5, 'red_carpet')
    p.line(-23, 14, -10, -17, -8, None)
    for n in range(1, 8):
        if n > 1:
            p.fill(-16-n, 8, -10, -16-n, 6+n, -8, EARTH)
        p.line(-16-n, 7+n, -10, -16-n, -8, stair('smooth_sandstone', 'west'))
    for z in (-11, -7):
        p.line(-23, 15, z, -17, z, CUT)
    p.line(-16, 15, -10, -16, -8, CUT)
    p.set(-16, 15, -6, front('chest', 'west', 'type=single'))
    p.mark('loot', 'sun_swatch', (-16, 15, -6), 'explore', (-17, 15, -6), DYE)
    p.mark('sight', 'drying_roof', (-21, 15, -6), 'kilns', district=DYE)


def kiln(p):
    """A kiln with a recessed furnace, raised chamber and open flue."""
    for layer, r, material in ((1, 3, 'bricks'), (2, 3, 'bricks'), (3, 3, RUST),
                                (4, 2, 'bricks'), (5, 2, RUST), (6, 1, 'bricks')):
        rim(p, 26-r, -7-r, 26+r, -7+r, layer, material)
        if layer in (3, 5):
            rim(p, 27-r, -6-r, 25+r, -8+r, layer, 'bricks')
    p.line(24, 1, -9, 28, -5, 'bricks')
    p.line(25, 1, -8, 27, -6, 'blackstone')
    p.set(26, 1, -5, front('furnace', 'south'))
    p.fill(25, 1, -4, 27, 2, -4, None)
    p.set(26, 2, -5, 'iron_bars')
    for x, face in ((25, 'west'), (27, 'east')):
        p.set(x, 2, -4, stair('brick', face, True))
        p.set(x, 1, -3, CUT)
        p.set(x, 2, -3, lamp(False))
    p.set(26, 7, -7, None)
    for y in range(7, 13):
        rim(p, 25, -8, 27, -6, y, TILE if y in (8, 11) else 'bricks')
    p.mark('sight', 'firing_mouth', (26, 1, -4), 'kiln', district=POTS)


def potters(p, stone):
    """East courtyard, producing stock on the north and selling on the west."""
    p.line(9, 0, -11, 30, 12, CUT)
    for y, material in enumerate((stone, RUST, RUST, RUST, EARTH, RUST), 1):
        rim(p, 9, -11, 30, 12, y, material)
    p.line(9, 7, -11, 30, 12, PAVE)
    rim(p, 9, -11, 30, 12, 8, TILE)
    p.line(9, 8, -5, 9, -3, None)
    for x in (12, 17, 22):
        p.post(x, -11, 3, 4, 'yellow_stained_glass')
        p.post(x, 12, 3, 4, 'orange_stained_glass')
    for z in (-6, -3, 0):
        p.post(9, z, 3, 4, 'orange_stained_glass')
    for z in (-9, -1, 8):
        p.line(10, 6, z, 22 if z == -9 else 29, z, bark(TIMBER, 'x'))
    for x in (14, 23):
        p.line(x, 6, -3, x, 1, bark(TIMBER, 'z'))
    for z in (-8, -4, 0, 10):
        p.post(30, z, 3, 4, 'yellow_stained_glass')
        p.set(30, 5, z, LIME)
        for s in (-1, 1):
            p.set(30, 4, z+s, LIME)
    jamb(p, 9, 5, 1, 2)
    jamb(p, 30, 5, 3)
    p.mark('door', 'pot_door', (9, 1, 5), 'pottery', district=POTS)
    p.mark('delivery', 'clay_yard', (29, 1, 5), 'clay', district=POTS)
    private_room(p, 17, 6, 2, POTS, 'mason', 'potter')
    # Counter, a rack facing the market, and the clay settling benches.
    p.line(14, 1, 3, 14, 6, TILE)
    p.set(14, 1, 5, front('red_glazed_terracotta', 'west'))
    p.set(14, 2, 3, 'flower_pot')
    p.set(14, 2, 6, lamp(False))
    p.mark('shop', 'ceramic_stall', (14, 1, 5), 'market', (13, 1, 5), POTS)
    p.line(10, 1, 11, 13, 11, 'acacia_planks')
    for x in range(10, 14):
        p.set(x, 2, 11, 'flower_pot' if x%2 else front('orange_glazed_terracotta', 'north'))
        p.set(x, 3, 11, slab('acacia', True))
        p.set(x, 4, 11, 'flower_pot')
    p.line(11, 1, -10, 14, -9, 'clay')
    p.line(11, 2, -10, 12, -9, 'clay')
    for z in (-6, -3):
        p.set(13, 1, z, 'polished_andesite')
        p.set(13, 2, z, 'flower_pot')
        p.seat(12, 1, z, 'west')
    p.mark('sight', 'clay_bench', (14, 1, -3), 'wheel', district=POTS)
    # Two low drying tables under a long slot. Clear way south to the counter.
    p.line(16, 7, -7, 21, -3, None)
    rim(p, 15, -8, 22, -2, 8, EARTH)
    for z in (-8, -2):
        p.line(15, 6, z, 22, z, bark(TIMBER, 'x'))
        for x in (15, 22):
            p.post(x, z, 1, 5, bark(TIMBER))
            p.set(x, 9, z, lamp(False))
    for z in (-7, -4):
        p.line(17, 1, z, 20, z, 'acacia_planks')
        for x in (17, 18, 20):
            p.set(x, 2, z, 'flower_pot')
    p.mark('sight', 'drying_table', (19, 1, -5), 'drying', district=POTS)
    kiln(p)
    # The upper crossing reaches a second stair, perpendicular to the first.
    p.line(18, 7, 3, 24, 5, None)
    for n in range(1, 8):
        if n > 1:
            p.fill(25-n, 1, 3, 25-n, n-1, 5, RUST)
        p.line(25-n, n, 3, 25-n, 5, stair('smooth_red_sandstone', 'west'))
    for z in (2, 6):
        p.line(18, 8, z, 24, z, CUT)
    p.line(25, 8, 2, 25, 6, CUT)
    for x, z in ((10, 5), (12, -7), (12, 9), (18, -9), (18, 0), (26, 4), (27, 9)):
        p.set(x, 6, z, bark(TIMBER))
        p.set(x, 5, z, lamp())
    for x, z in ((10, 0), (17, 7), (25, 6), (28, -1)):
        p.set(x, 8, z, CUT)
        p.set(x, 9, z, lamp(False))
    # Open south-east corner for packing; separate the clerk's doorway from
    # the delivery route so a queue never blocks the foot of the stair.
    p.line(25, 1, 10, 29, 11, 'acacia_planks')
    p.line(28, 2, 10, 29, 11, 'hay_block')
    p.line(25, 2, 11, 26, 11, 'terracotta')
    p.set(25, 2, 10, lamp(False))
    # Offset shade house. The blind back faces south, the open work ledge
    # and pierced screen look across the yard toward the tower.
    for x in (21, 25, 29):
        for z in (7, 11):
            p.post(x, z, 8, 10, bark(TIMBER))
        p.line(x, 11, 7, x, 11, bark(TIMBER, 'z'))
    for x in (22, 23, 24, 26, 27, 28):
        p.post(x, 11, 8, 10, RUST)
        p.set(x, 9, 11, 'orange_stained_glass' if x%2 else LIME)
        p.line(x, 11, 7, x, 11, 'red_wool' if x%2 else 'white_wool')
    p.line(29, 8, 8, 29, 10, CUT)
    p.line(29, 10, 8, 29, 10, RUST)
    p.set(29, 9, 9, RUST)
    for x in (23, 27):
        p.set(x, 10, 9, lamp())
        p.line(x-1, 8, 10, x+1, 10, 'acacia_planks')
        p.set(x, 9, 10, 'flower_pot')
    # Southern outloading porch: the high solid end screens the packing
    # tables. Its projecting ribs diminish in height towards the yard.
    p.line(17, 0, 13, 30, 15, stone)
    jamb(p, 22, 12, 0)
    for z, top in ((13, 8), (14, 6), (15, 4)):
        p.fill(28, 1, z, 30, top, z, EARTH)
        p.line(28, top+1, z, 30, z, CUT)
    p.line(18, 5, 13, 27, 15, 'acacia_planks')
    for x in (18, 20, 24, 27):
        p.post(x, 15, 1, 4, CUT)
        p.line(x, 5, 12, x, 15, bark(TIMBER, 'z'))
        p.set(x, 6, 15, TILE)
    p.line(18, 5, 15, 27, 15, bark(TIMBER, 'x'))
    for x in (19, 26):
        p.set(x, 4, 14, lamp())
    for x in (25, 26):
        p.set(x, 1, 13, 'acacia_planks')
        p.set(x, 2, 13, 'flower_pot')
    p.mark('sight', 'pottery_dispatch', (22, 1, 14), 'packing', district=POTS)


def workshops(p, variant):
    """A 57 x 35 sample, with north and south street ports at (5,1,±17)."""
    stone, water = {'A': (CUT, -1), 'B': ('stone_bricks', -2)}[variant]
    canal(p, stone, water)
    dyers(p, stone)
    sun_room(p)
    potters(p, stone)
