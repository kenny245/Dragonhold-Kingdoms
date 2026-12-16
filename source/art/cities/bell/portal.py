"""Cloudbell's nested iwan. Local (0, 0, 0) is the inner gate's paving."""
from marches import bark, front, lamp, slab, stair

# Levels on the two sides of the paired stairs, in site coordinates.
LEVELS = {'A': (0, 4), 'B': (-5, 1)}
GATE_Z = 38
STONE = 'polished_diorite'
LIME = 'calcite'
QUARTZ = 'quartz_bricks'
INDIGO = 'blue_terracotta'
VIOLET = 'purple_terracotta'
TURQUOISE = 'cyan_terracotta'
GOLD = 'yellow_terracotta'
LAMP = 'sea_lantern'
DARK = 'deepslate_tiles'
SIDES = (-1, 1)


def approach_height(variant, z):
    """Two short flights with a three-block landing. The low book market stays flat."""
    low, high = LEVELS[variant]
    rise = (high-low)//2
    return low + sum(min(rise, max(0, end+rise-z)) for end in (48, 51+rise))


def approach(p, variant):
    """Nine clear lanes. The splayed flanks retain the stair fill on the slope."""
    low, high = LEVELS[variant]
    for z in range(GATE_Z+7, 61):
        y = approach_height(variant, z)
        rising = y > approach_height(variant, z+1)
        half = 6 if variant == 'A' else 6 + min(3, (y-low)//2)
        run = z-(GATE_Z+7)
        if run <= high-low:
            half = max(half, 14-run//2)
        for x in range(-half, half+1):
            d = abs(x)
            if d < 5:
                if rising:
                    p.set(x, y-1, z, STONE)
                    tile = stair('quartz' if d in (0, 4) else STONE, 'north')
                else:
                    tile = INDIGO if d == 4 else QUARTZ if d == 0 else STONE
                p.set(x, y, z, tile)
            else:
                # The wall steps away from the lane. No exposed staircase side.
                cap = y + 1 - (d-5)*2
                cap = max(low, cap, high-run)
                p.post(x, z, low, cap, 'bricks')
                p.set(x, cap, z, QUARTZ if d == 5 else STONE if d == half else LIME)
                if d == 5 and z in (46, 52, 59):
                    p.set(x, cap, z, LAMP)
                    p.set(x, cap+1, z, slab('dark_prismarine'))


def rosette(p, x, y, z):
    """Tile star used on the spandrels and the clock face."""
    for j, row in enumerate(('  +  ', ' +o+ ', '+o*o+', ' +o+ ', '  +  ')):
        for i, mark in enumerate(row):
            if mark != ' ':
                p.set(x+i-2, y+2-j, z, {'+': TURQUOISE, 'o': GOLD, '*': LAMP}[mark])


def vault(p):
    # Each transverse arch is bonded to the next. The rear opening is lower
    # and narrower. The upper curtain stays thin over the two reading bays.
    for z in range(-5, 6):
        frame = abs(z) == 5
        span, peak = (7, 23) if z >= 3 else (6, 22) if z >= -1 else (5, 20)
        outside = 14 if frame else 8
        top = (27 if z > 0 else 24) if frame else peak + 2
        for y in range(1, top+1):
            opening = min(span, max(-1, (peak-y)*2//3))
            for x in range(-outside, outside+1):
                d = abs(x)-opening
                if d <= 0:
                    continue
                if frame:
                    material = (STONE if y < 3 else QUARTZ if d == 1 or abs(x) == 14
                                else TURQUOISE if d == 2 else INDIGO if d <= 4 else VIOLET)
                else:
                    material = (QUARTZ if z in (-4, 0, 4) else LIME if z%2 else 'bricks')
                p.set(x, y, z, material)
        # Intrados with three visible ribs and a mosaic strip at the apex.
        if z in (-4, 0, 4):
            p.set(0, peak+1, z, LAMP)
    for z, top in ((5, 27), (-5, 24)):
        face = 1 if z > 0 else -1
        for side in SIDES:
            x = 14*side
            p.fill(x, 1, z, x, top, z+face, QUARTZ)
            for y in (1, 2, 9, 17, top-1):
                p.set(x, y, z+face, TURQUOISE)
            for y in range(3, top-5):
                p.set(side*12, y, z, GOLD if y%4 == 0 else INDIGO)
            # Fold the brick backing into the lower roof, behind the face.
            p.post(x, z-face, 10, top-5, 'bricks')
            p.post(x, z-2*face, 10, top-10, 'bricks')
            rosette(p, side*9, top-4, z)
        p.line(-14, top, z, 14, z, QUARTZ)
        p.line(-14, top+1, z, 14, z+face, slab('dark_prismarine'))
        for x in range(-12, 13, 3):
            p.set(x, top-1, z, GOLD)


def reading_bay(p, archive):
    """Accessible recess through the east or west side of the covered passage."""
    p.fill(14, 1, -4, 14, 9, 4, LIME)
    for z in (-3, 0, 3):
        p.post(14, z, 2, 5, 'light_blue_stained_glass')
        p.set(14, 4, z, 'magenta_stained_glass')
        p.set(14, 6, z, QUARTZ)
    p.line(8, 9, -4, 14, 4, bark('dark_oak', 'x'))
    p.line(8, 10, -4, 14, 4, DARK)
    p.line(9, 11, -4, 14, 4, slab('deepslate_tile'))
    for z in range(-2, 3):
        arch = 6-abs(z)
        p.fill(6, 1, z, 8, arch, z, None)
        p.line(6 if z <= -2 else 7, arch+1, z, 8, z, QUARTZ)
        p.line(9, 0, z, 13, z, 'dark_oak_planks')
    for z in (-3, 3):
        p.line(9, 7, z, 13, z, bark('dark_oak', 'x'))
        p.post(11, z, 5, 6, 'chain')
        p.set(11, 4, z, lamp())
        if archive:
            p.fill(9, 1, z, 12, 3, z, 'bookshelf')
        else:
            p.line(9, 1, z, 12, z, stair('spruce', 'south' if z > 0 else 'north'))
            p.line(10, 3, z, 11, z, 'chiseled_quartz_block')
    p.set(13, 1, 0, front('lectern', 'west') if archive else 'cartography_table')
    p.set(13, 1, 2, 'dark_oak_planks')
    p.set(13, 2, 2, lamp(False))
    p.mark('sight', 'iwan_books' if archive else 'iwan_map', (12, 1, 0), district='bell_dial')


def portal(p):
    p.line(-14, 0, -6, 14, 6, STONE)
    for x in (-4, 0, 4):
        p.line(x, 0, -6, x, 6, QUARTZ if not x else INDIGO)
    vault(p)
    for r in (0, 2):
        with p.here(0, 0, 0, r):
            reading_bay(p, r == 2)
    p.mark('landmark', 'star_iwan', (0, 1, 5), 'star_iwan', district='bell_dial')
