"""A stair winds around the clock's plumb line. East opens onto the drawing bridge."""
from marches import bark, front, lamp, slab, stair
from .portal import DARK, GOLD, INDIGO, LAMP, LIME, QUARTZ, SIDES, STONE, TURQUOISE, VIOLET, rosette

TOWER_Z = -40
BRIDGE = 20
DECK = 40


def octagon(r, cut):
    for z in range(-r, r+1):
        a = min(r, 2*r-cut-abs(z))
        for x in range(-a, a+1):
            yield x, z, abs(x) == a or abs(z) == r


def walls(p):
    # Full masonry at the chamfers, open window groups along the four faces.
    for x, z, edge in octagon(12, 3):
        if not edge and abs(x)+abs(z) != 20:
            continue
        p.post(x, z, 1, DECK-1, LIME)
        if abs(x)+abs(z) >= 20:
            p.post(x, z, 1, DECK-1, QUARTZ if edge else 'bricks')
    for r in range(4):
        with p.here(0, 0, 0, r):
            for y in range(DECK):
                for x in (-8, -7, 7, 8):
                    material = STONE if y < 3 else INDIGO if (x+y)%4 else TURQUOISE
                    p.set(x, y, 12, material)
                if y%10 in (0, 8, 9):
                    p.line(-9, y, 12, 9, 12, DARK if y%10 == 9 else QUARTZ)
            for level in range(0, DECK, 10):
                entry = level == 0 or level == BRIDGE and r == 3
                for x in range(-5, 6):
                    d = abs(x)
                    h = 7-d if d <= 2 else 5-(d%2)
                    if d == 3:
                        p.post(x, 12, level+1, level+7, QUARTZ)
                        continue
                    if entry and d < 3:
                        p.post(x, 12, level+1, level+h, None)
                    else:
                        p.post(x, 12, level+2, level+h, 'light_blue_stained_glass')
                        if d % 2 == 0:
                            p.set(x, level+3, 12, 'magenta_stained_glass')
                    p.set(x, level+h+1, 12, INDIGO)
                for side in SIDES:
                    p.set(side*6, level+3, 12, LAMP)
                    p.set(side*6, level+4, 12, GOLD)
            facade(p, r)


def facade(p, face):
    """Buttresses, archive screens, a projecting map-room sill and the hour medallion."""
    for side in SIDES:
        x = 7*side
        p.post(x, 13, 1, 39, QUARTZ)
        p.line(x-side, 1, 13, x+side, 13, STONE)
        for y in (9, 19, 29, 39):
            p.line(x-side, y, 13, x+side, 13, TURQUOISE)
            p.set(x, y-1, 13, GOLD)
        for x in (side, 4*side):
            p.post(x, 12, 12, 15, INDIGO)
        p.set(side*2, 16, 12, GOLD)
    for x in range(-5, 6):
        depth = abs(x)
        if depth <= 3:
            p.set(x, 8-depth, 13, QUARTZ)
            p.set(x, 9-depth, 13, INDIGO)
        if depth == 3:
            p.post(x, 13, 1, 5, QUARTZ)
        if face != 3:
            p.set(x, 19, 13, stair('quartz', 'north', True))
            p.set(x, 20, 13, DARK)
        if face in (0, 2):
            # Twelve ticks surround the clock room's star, facing the court and the ridge.
            h = min(4, 6-depth)
            p.post(x, 13, 34-h, 34+h, TURQUOISE)
            if depth < 4:
                p.post(x, 13, 35-h, 33+h, INDIGO)
    if face in (0, 2):
        p.fill(-3, 31, 12, 3, 37, 12, INDIGO)
        rosette(p, 0, 34, 13)
        for x, y in ((0, 4), (2, 4), (4, 2), (4, 0), (4, -2), (2, -4)):
            for sign in SIDES:
                p.set(sign*x, 34+sign*y, 13, GOLD)


def floors(p):
    for level in range(0, DECK+1, 10):
        radius = 13 if level in (0, DECK) else 12
        for x, z, edge in octagon(radius, 3):
            d = max(abs(x), abs(z))
            if level and d < 2:
                continue
            material = (DARK if edge else QUARTZ if d == 2 else STONE if level in (0, DECK)
                        else 'spruce_planks' if d > 6 else 'dark_oak_planks')
            if not edge and (d in (4, 8) and min(abs(x), abs(z)) == 0):
                material = LAMP
            p.set(x, level, z, material)
            if level and d == 2:
                p.set(x, level+1, z, 'dark_oak_fence')
            if level == DECK and edge:
                p.set(x, level+1, z, 'light_blue_stained_glass')
                if x in (-8, 8) or z in (-8, 8):
                    p.set(x, level+1, z, QUARTZ)
                    p.set(x, level+2, z, lamp(False))
        if level != DECK:
            for side in SIDES:
                for x in (-6, 6):
                    p.post(x, side*6, level+1, level+9, bark('dark_oak'))
                    p.set(x, level+2, side*6, LAMP)
                p.line(-6, level+9, side*6, 6, side*6, bark('dark_oak', 'x'))
                p.line(side*6, level+9, -6, side*6, 6, bark('dark_oak', 'z'))
    # A weighted line in a guarded light well links all four working floors.
    p.set(0, 1, 0, 'chiseled_quartz_block')
    p.set(0, 2, 0, 'waxed_cut_copper')
    p.post(0, 0, 3, 44, 'chain')


def stairwell(p):
    """Three-wide north flight on the local west wall. Rotate a quarter turn per floor."""
    for i in range(10):
        z, y = 5-i, i+1
        p.line(-11, 10, z, -9, z, None)
        if y > 1:
            p.line(-11, y-1, z, -9, z, 'bricks')
        p.line(-11, y, z, -9, z, stair('quartz', 'north'))
        p.post(-8, z, 1, 9, QUARTZ if i in (0, 9) else 'bricks')
        if 0 < i < 8:
            p.post(-8, z, y+1, min(y+3, 9), 'light_blue_stained_glass')
        if i in (0, 4, 8):
            p.set(-8, y+1, z, LAMP)
        p.set(-8, 11, z, 'dark_oak_fence')
    p.line(-11, 11, 6, -8, 6, 'dark_oak_fence')


def workrooms(p):
    # Street level. A brass rule on the paving leads to a plumb-weight comparator.
    for d in range(2, 9):
        p.set(-d, 0, 0, 'waxed_cut_copper' if d%2 else QUARTZ)
    p.line(-7, 1, -3, -7, 3, 'dark_oak_planks')
    p.set(-7, 1, 0, 'chiseled_quartz_block')
    p.set(-7, 2, 0, 'lightning_rod')
    p.set(-7, 2, 3, lamp(False))
    for x in (-4, 4):
        p.line(x, 1, -8, x, -5, stair('spruce', 'west' if x < 0 else 'east'))
    p.mark('sight', 'plummet', (-6, 1, 0), district='bell_dial')

    # A second skin of bookscreens hides the recessed archive from the landing.
    p.fill(-7, 11, -7, 3, 14, -7, 'bookshelf')
    p.fill(-7, 11, -6, -7, 14, 3, 'bookshelf')
    p.fill(-4, 11, -5, -4, 13, -1, 'bookshelf')
    p.line(3, 11, 4, 6, 4, slab('dark_oak', True))
    p.set(4, 11, 3, stair('spruce', 'north'))
    p.set(5, 12, 4, lamp(False))
    for z in (6, 1, -2):
        p.set(-6, 10, z, LAMP)
        for x in (-7, -5):
            p.set(x, 10, z, GOLD)
        for dz in SIDES:
            p.set(-6, 10, z+dz, TURQUOISE)
    p.set(-6, 11, -5, front('chest', 'south', 'type=single'))
    p.mark('loot', 'ephemeris', (-6, 11, -5), 'explore', (-6, 11, -4), 'bell_dial')
    p.mark('sight', 'indices', (3, 11, 5), district='bell_dial')

    # East-facing map room. The cabinet and drafting bench leave a five-wide exit.
    p.fill(-6, 21, -4, -6, 23, 4, 'bookshelf')
    p.line(-5, 21, -6, 1, -6, 'spruce_planks')
    for x in (-4, -1):
        p.set(x, 22, -6, 'chiseled_quartz_block')
    p.line(3, 21, 4, 7, 4, 'dark_oak_planks')
    p.set(4, 21, 4, 'cartography_table')
    p.set(6, 22, 4, lamp(False))
    p.line(4, 21, 6, 5, 6, stair('spruce', 'south'))
    p.mark('sight', 'drafting', (4, 21, 3), district='bell_dial')

    # Calibration room. Twelve pale marks count toward the gold star in the south wall.
    for x, z in ((0, 6), (3, 5), (5, 3), (6, 0), (5, -3), (3, -5)):
        for sign in SIDES:
            p.set(x*sign, 30, z*sign, GOLD)
    for side in SIDES:
        p.line(7*side, 31, -4, 7*side, 4, 'chiseled_quartz_block')
        for z in (-3, 0, 3):
            p.set(7*side, 32, z, lamp(False) if not z else 'waxed_cut_copper')
    p.mark('sight', 'clock', (5, 31, 0), district='bell_dial')


def bridge_head(p):
    """Short corbelled bridge seat. The sample caps this walk at its east edge."""
    p.line(13, 0, -3, 16, 3, STONE)
    for x in range(13, 17):
        p.line(x, BRIDGE, -3, x, 3, QUARTZ)
        for z in (-3, 3):
            p.set(x, BRIDGE+1, z, 'dark_oak_fence')
            p.post(x, z, BRIDGE-(17-x), BRIDGE-1, 'bricks')
        p.line(x, BRIDGE-1, -3, x, 3, bark('dark_oak', 'z'))
    for z in SIDES:
        p.set(15, BRIDGE, z*2, LAMP)
    p.mark('sight', 'bridge_head', (15, BRIDGE+1, 0), district='bell_dial')


def belfry(p):
    # Four piers carry a raised drum. Paired pointed arches leave the viewing walk open.
    for r in range(4):
        with p.here(0, DECK, 0, r):
            p.fill(5, 1, 5, 6, 11, 6, QUARTZ)
            p.post(6, 6, 2, 9, VIOLET)
            p.set(6, 3, 6, LAMP)
            p.line(-5, 5, 5, 5, 5, bark('dark_oak', 'x'))
            for j in range(5):
                for s in SIDES:
                    p.line(s*(4-j), 7+j, 5, s*5, 6, INDIGO if j%2 else QUARTZ)
    p.set(0, 44, 5, front('bell', 'south', 'attachment=ceiling'))
    p.line(-5, 50, 0, 5, 0, bark('dark_oak', 'x'))
    p.set(0, 49, 0, 'chain')
    for y, r in ((48, 1), (47, 1), (46, 2), (45, 2)):
        for x, z, edge in octagon(r, 1):
            if edge or x == z == 0 or y in (46, 48):
                p.set(x, y, z, 'waxed_cut_copper' if y > 45 else GOLD)
    # Overlap adjacent octagonal courses at the shoulders. Ribs run up the crown.
    outline = (7, 7, 8, 8, 8, 7, 7, 6, 5, 4, 3, 2, 1)
    for i, radius in enumerate(outline):
        for x, z, edge in octagon(radius, radius//2):
            if (i < 2 or edge or max(abs(x), abs(z)) >= radius-1
                    or abs(x)+abs(z) >= 2*radius-radius//2-1):
                rib = x == 0 or z == 0 or abs(x) == abs(z)
                tile = DARK if rib else 'purple_concrete' if edge else VIOLET
                if i in (0, 3):
                    tile = TURQUOISE if edge else LIME
                p.set(x, 51+i, z, tile)
    p.set(0, 64, 0, QUARTZ)
    p.set(0, 65, 0, LAMP)
    p.set(0, 66, 0, 'lightning_rod')
    # The downhill sightline grazes the edge of the deck below the railing.
    p.line(-1, DECK, 13, 1, 13, 'light_blue_stained_glass')
    p.mark('landmark', 'star_belfry', (0, DECK+1, 12), 'star_belfry', district='bell_dial')


def tower(p):
    p.line(-13, 0, -13, 13, 13, STONE)
    walls(p)
    floors(p)
    for i in range(4):
        with p.here(0, i*10, 0, (2+i)%4):
            stairwell(p)
            if i == 3:
                p.line(-12, 11, -4, -12, 6, 'dark_oak_fence')
    workrooms(p)
    bridge_head(p)
    belfry(p)
    p.mark('door', 'tower_door', (0, 1, 12), 'clocktower', district='bell_dial')
