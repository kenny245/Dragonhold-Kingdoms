"""Twin caravan courts, a low book bazaar and the staffed shop interiors."""
from marches import bark, front, lamp, slab, stair
from .houses import dwelling, kitchen, specimen
from .masonry import (BOOKS, PAPER, COPPER, GLASS, GOLD, GRILLE, INDIGO, INLAY, LAMP, LANE,
                      LIME, MAGENTA, PINE, POST, QUARTZ, SIDES, STONE, TURQUOISE, VIOLET,
                      WHITE, WOOD, arch, bed, cache, counter, desk, door, flight, pendant,
                      pier, resident, screen, shell, star)
from .portal import DARK, LEVELS, rosette
from .streets import garden, grade, grove, terrace


def waypoint(p, key, district, west=False):
    """A hollow, double-faced posting gate. Public volume entirely on the road level."""
    p.line(-17, 0, -5, 17, 5, STONE)
    p.line(-4, 0, -5, 4, 5, QUARTZ)
    p.line(0, 0, -5, 0, 5, COPPER)
    for z in (-4, 0, 4):
        arch(p, 0, z, 6, 13 if west else 15, trim=VIOLET)
    for s in SIDES:
        for z in (-4, 4):
            arch(p, s*11, z, 4, 9, trim=TURQUOISE)
            p.fill(6*s, 1, z, 7*s, 11, z, LIME)
            p.fill(15*s, 1, z, 16*s, 10, z, QUARTZ)
            for y in (3, 5, 7):
                p.set(16*s, y, z, GOLD if y != 5 else LAMP)
            p.set(s*7, 6, z, LAMP)
            p.set(s*7, 7, z, GOLD)
        for x in (6, 15):
            p.fill(s*x, 1, -3, s*x, 9, 3, 'bricks')
            for z in (-2, 2):
                p.post(s*x, z, 2, 6, GLASS)
                p.set(s*x, 4, z, MAGENTA)
        p.line(s*6, 10, -4, s*16, 4, DARK)
        for z in range(-3, 4, 3):
            p.line(s*6, 9, z, 15*s, z, bark('dark_oak', 'x'))
            pendant(p, 11*s, 9, z, 4)
        for z in (-3, 0, 3):
            p.line(s*7, 1, z, s*7, z+1, stair('spruce', 'east' if s > 0 else 'west'))
        p.line(s*15, 1, -3, s*15, 3, STONE)
        p.line(s*14, 1, -3, s*14, 3, WOOD)
        p.set(s*14, 2, -2, lamp(False))
        p.set(s*14, 2, 2, WHITE)
    h = 13 if west else 15
    for z in (-4, 4):
        p.fill(-7, h+1, z, 7, h+4, z, INDIGO)
        for s in SIDES:
            p.post(s*6, z, 10, h+4, QUARTZ)
            p.post(s*5, z, h-2, h+3, TURQUOISE)
        rosette(p, 0, h+2, z)
        p.line(-7, h+5, z, 7, z, slab('dark_prismarine'))
    p.fill(-6, h+1, -3, 6, h+2, 3, 'bricks')
    for s in SIDES:
        p.fill(s*6, 10, -3, s*6, h, 3, QUARTZ)
    p.line(-6, h, 0, 6, 0, bark('dark_oak', 'x'))
    p.set(0, h-1, 0, front('bell', 'south', 'attachment=ceiling'))
    p.mark('gate', key, (0, 1, 0), 'cart', district=district)


def reading_stalls(p):
    # The middle nine lanes are open sky. Bookshelves break for every front door.
    for s in SIDES:
        for z in (67, 93):
            with p.here(8*s, 0, z):
                p.line(-3, 5, 0, 3, 22, WOOD)
                for x in (-2, 2):
                    p.line(x, 5, 0, x, 22, VIOLET)
                for z0 in (0, 6, 16, 22):
                    p.line(-3, 5, z0, 3, z0, bark('spruce', 'x'))
                    for x in (-3, 3):
                        p.post(x, z0, 1, 4, bark('dark_oak'))
                        p.set(x, 1, z0, STONE)
                        p.set(x, 4, z0, GOLD)
                for z0 in (3, 11, 19):
                    pendant(p, 0, 5, z0, 2)
                for z0 in (1, 17):
                    p.fill(3*s, 1, z0, 3*s, 3, z0+3, 'bookshelf')
                    p.line(-3*s, 1, z0, -3*s, z0+3, WOOD)
                    p.set(-3*s, 2, z0+1, 'potted_fern' if s > 0 else lamp(False))
                p.set(0, 0, 11, LAMP)
                p.line(-2, 0, 11, 2, 11, QUARTZ)
    p.mark('sight', 'book_sellers', (8, 1, 89), district=BOOKS)


SERVICES = {
    'market': ('farmer', 'produce_hall', 'melon', 'hay_block', GOLD),
    'books': ('librarian', 'map_shop', 'bookshelf', 'bookshelf', WHITE),
    'guild': ('scribe', 'traders_hall', 'bookshelf', COPPER, TURQUOISE),
    'exchange': ('leatherworker', 'weigh_house', WHITE, COPPER, 'waxed_copper_block'),
    'gems': ('cleric', 'lapidary', 'amethyst_block', 'tinted_glass', VIOLET),
    'inn': ('butcher', 'inn', WOOD, 'pumpkin', WHITE),
    'stable': ('leatherworker', 'stables', 'hay_block', 'brown_wool', COPPER),
    'smith': ('toolsmith', 'metal_shop', COPPER, 'polished_andesite', 'polished_blackstone'),
    'royal': ('mason', 'inlay_shop', MAGENTA, GLASS, WHITE),
}


def material_room(p, role, w, d, job):
    """The loft has a distinct use visible through the street-facing upper windows."""
    with p.here(0, 6, 0):
        if role in ('guild', 'books', 'exchange'):
            for z in range(1-d, 0, 4):
                p.fill(1-w, 1, z, -3, 3, z, 'bookshelf')
                p.line(1-w, 4, z, -3, z, slab('spruce'))
                p.set(-2, 0, z, LAMP)
            desk(p, -2, -3, 1, 5)
            desk(p, 1-w, d-4, 1, 5)
            if role == 'guild':
                cache(p, 'old_settlement', BOOKS, 'explore', 1-w, 1, 1, 'east')
        elif role in ('smith', 'royal'):
            p.line(-3, 1, 1-d, 3, 1-d, WOOD)
            for x in range(-3, 4):
                p.set(x, 2, 1-d, COPPER if role == 'smith' else MAGENTA if x%2 else GLASS)
            for z in (-3, 2):
                specimen(p, job, 2-w, z)
                desk(p, -2, z, 1, 4)
            if role == 'royal':
                cache(p, 'enamel_series', INLAY, 'explore', 2-w, 1, 1-d)
        elif role == 'inn':
            # Common dining chamber. Only the ground room accepts paying guests.
            kitchen(p, -1, 1-d)
            for z in (-3, 2):
                desk(p, -5, z, 1, 8)
                p.line(-4, 1, z-1, 1, z-1, stair('spruce', 'north'))
            p.fill(1-w, 1, -4, 1-w, 3, 3, 'bookshelf')
        else:
            for x in range(1-w, 3, 4):
                for z in range(1-d, d-2, 5):
                    specimen(p, job, x, z)
        p.line(2-w, 1, d-1, w-2, d-1, stair('dark_oak', 'south'))
        p.mark('sight', role+'_loft', (0, 1, d-2), district=INLAY if role in ('smith', 'royal')
               else POST if role in ('inn', 'stable') else BOOKS)


def weigh_beam(p, x, z):
    p.line(x-2, 1, z, x+2, z, WOOD)
    p.post(x, z, 2, 4, 'dark_oak_fence')
    p.line(x-2, 5, z, x+2, z, bark('spruce', 'x'))
    for a in (-2, 2):
        p.post(x+a, z, 3, 4, 'chain')
        p.set(x+a, 2, z, slab('waxed_cut_copper'))


def workbench(p, role, w, d):
    # Raw materials arrive through a separate, full-height door at the back.
    p.fill(-2, 1, -d, 2, 5, -d, None)
    p.line(-2, 0, -d, 2, 1-d, QUARTZ)
    p.line(-2, 0, d-1, 2, d, QUARTZ)
    p.fill(-2, 1, d, 2, 5, d, None)
    p.mark('sight', role+'_intake', (0, 1, -d), district=INLAY)
    p.mark('sight', role+'_bench', (3, 1, -3), district=INLAY)
    # Heavy material stays beside the wall. The centre aisle reaches both doors.
    for x in (4, 7):
        p.line(x, 1, 2-d, x+1, 5-d, STONE)
        for z in (2-d, 3-d, 5-d):
            p.set(x, 2, z, COPPER if role == 'smith' else VIOLET if z%2 else GLASS)
    p.line(4, 1, -2, 7, -2, WOOD)
    p.line(4, 1, 1, 7, 1, WOOD)
    if role == 'smith':
        # Sealed orange glass and lanterns keep the hearth clear of ignition and flowing blocks.
        p.fill(5, 1, 3, 8, 5, 5, 'bricks')
        p.fill(6, 2, 3, 7, 3, 3, 'orange_stained_glass')
        p.fill(6, 2, 4, 7, 3, 4, LAMP)
        p.set(4, 2, -2, front('anvil', 'east'))
        p.set(7, 2, -2, COPPER)
        p.set(4, 2, 1, 'lightning_rod')
        p.set(7, 2, 1, lamp(False))
        p.fill(6, 6, 4, 7, 15, 5, 'bricks')
        p.line(6, 16, 4, 7, 5, slab('deepslate_tile'))
    else:
        p.line(3, 1, 4, 8, 4, QUARTZ)
        for x in range(3, 9):
            p.post(x, 4, 2, 4, MAGENTA if x%3 == 0 else GLASS)
            p.set(x, 3, 4, LAMP if x%2 == 0 else VIOLET)
        p.set(4, 2, -2, WHITE)
        p.set(5, 2, -2, MAGENTA)
        p.set(7, 2, -2, lamp(False))
        star(p, 5, 7, size=2)
    specimen(p, SERVICES[role][0], 2-w, 3)
    # Visitors can inspect a finished piece in the front bay before approaching
    # the counter. The delivery aisle down the middle remains five blocks wide.
    for x in (-10, -5):
        p.post(x, 6, 1, 5, bark('spruce'))
        p.set(x, 4, 6, LAMP)
    p.line(-10, 5, 6, -5, 6, bark('spruce', 'x'))
    p.line(-9, 1, 7, -6, 7, WOOD)
    if role == 'smith':
        p.line(-9, 2, 7, -8, 7, COPPER)
        p.set(-7, 2, 7, 'lightning_rod')
        p.set(-6, 2, 7, WHITE)
    else:
        for x in (-9, -6):
            p.post(x, 7, 2, 4, QUARTZ)
        p.fill(-8, 2, 7, -7, 4, 7, GLASS)
        p.set(-8, 3, 7, MAGENTA)
        p.set(-7, 3, 7, MAGENTA)
    p.mark('sight', role+'_display', (-7, 1, 8), district=INLAY)
    p.line(-5, 6, d+1, 5, d+3, INDIGO)
    p.line(-5, 0, d+1, 5, d+3, STONE)
    for x in (-5, 5):
        pier(p, x, d+3, 5)
        p.set(x, 4, d+3, LAMP)
    p.line(-4, 6, d+3, 4, d+3, TURQUOISE)
    p.set(0, 6, d+3, LAMP)
    p.line(-1, 0, 1-d, 1, d-1, STONE)
    for z in range(2-d, d-1, 4):
        p.set(0, 0, z, LAMP)


def service(p, role, district, w, d, form, upper=False):
    job, usage, raw, sample, tile = SERVICES[role]
    shell(p, w, d, 2 if upper else 1, form)
    door(p, role+'_door', usage, district, 0, d, half=2 if role in ('smith', 'royal', 'stable') else 1)
    resident(p, role+'_keeper', district, job, (1-w, 1-d), (-3, -1), (-2, 0))
    screen(p, 1-w, 3-d, 4)
    p.line(1-w, 1, -2, 1-w, 2, WOOD)
    p.set(1-w, 2, -2, lamp(False))
    counter(p, role, district, -3, 2, tile)
    p.set(-4, 2, 2, lamp(False))
    if role in ('smith', 'royal'):
        # Keep the material sample behind the counter's left end. A five-wide
        # cart must pass directly through both shops and across the street.
        p.set(-2, 1, 2, None)
        p.set(-5, 1, 2, WOOD)
        p.set(-5, 2, 2, raw)
    else:
        p.set(-2, 2, 2, raw)
    p.line(1-w, 1, d-1, -4, d-1, PINE)
    p.line(1-w, 2, d-1, -4, d-1, sample)
    # A lintel sample is visible from the book aisle. Counters face the entrance.
    for s in SIDES:
        p.set(s*3, 4, d, tile)
        p.set(s*3, 5, d, GOLD)
    if upper:
        flight(p, w-2, 0, 3)
        material_room(p, role, w, d, job)
    if role == 'market':
        for z in (-3, 1, 5):
            p.line(2, 1, z, 6, z, bark('spruce', 'x'))
            for x, v in enumerate(('melon', 'pumpkin', 'hay_block', 'melon', 'hay_block')):
                p.set(x+2, 2, z, v)
        kitchen(p, 1, 1-d)
        cache(p, 'fruit_basket', district, 'local', -1, 1, 1-d)
    elif role == 'books':
        for z in range(1-d, d-2, 4):
            p.fill(3, 1, z, 5, 4, z, 'bookshelf')
        desk(p, -2, -5, 1, 4)
        p.line(1, 1, d-2, 5, d-2, WOOD)
        p.set(4, 2, d-2, lamp(False))
        p.set(1, 1, d-2, 'purple_carpet')
    elif role == 'guild':
        desk(p, -1, -6, 1, 7)
        for z in (-2, 2):
            desk(p, 2, z, 1, 4)
        p.fill(1-w, 1, 4, 1-w, 4, d-2, 'bookshelf')
        p.mark('delivery', 'folio_dispatch', (-3, 1, 5), 'folio_dispatch', district=district)
    elif role in ('exchange', 'gems'):
        weigh_beam(p, 3, -4)
        p.line(3, 1, 0, 3, 4, PINE)
        for z in range(5):
            p.set(3, 2, z, raw if z%2 else sample)
            p.set(3, 3, z, GLASS)
        p.fill(w-1, 1, -1, w-1, 3, 4, 'bookshelf')
    elif role == 'inn':
        # Private sleeping alcove on the reception floor, within eight of the desk.
        screen(p, 2, -2, 5)
        p.line(6, 1, -1, 6, 3, WOOD)
        p.set(6, 2, 1, lamp(False))
        bed(p, 4, -1, 'light_blue')
        p.mark('guest', 'visitor_bed', (4, 1, -1), stand=(3, 1, -1), district=district)
        kitchen(p, -1, 1-d)
        desk(p, 1, 5, 1, 5)
    elif role == 'stable':
        for z in (-7, -3):
            p.line(3, 1, z, w-1, z, GRILLE)
            p.line(w-2, 1, z+1, w-1, z+2, 'hay_block')
        p.line(1, 0, 1, 6, 8, STONE)
        p.line(1, 0, 1, 1, 8, TURQUOISE)
        p.line(7, 1, 1, 7, 8, GRILLE)
        p.line(1, 1, -2, 1, 0, WOOD)
        p.set(1, 2, -1, 'brown_wool')
        p.mark('paddock', 'relay_horse', (4, 1, 4), district=district)
    else:
        workbench(p, role, w, d)


def bindery(p):
    """The southwest return of the bazaar. Incoming rags, a binding screw and finished books."""
    p.line(-7, 0, 10, 7, 12, QUARTZ)
    for x in (-4, 4):
        arch(p, x, 12, 3, 7, trim=VIOLET)
        p.line(x-3, 7, 10, x+3, 11, bark('dark_oak', 'x'))
        pendant(p, x, 7, 11, 3)
    p.line(-7, 7, 12, 7, 12, bark('dark_oak', 'x'))
    p.line(-6, 1, 11, -3, 11, WOOD)
    for x in (-6, -5, -4):
        p.set(x, 2, 11, 'white_wool' if x%2 else 'brown_wool')
    p.line(3, 1, 11, 6, 11, 'bookshelf')
    p.set(4, 2, 11, lamp(False))
    for x in (2, 6):
        p.post(x, -2, 1, 5, bark('dark_oak'))
    p.line(2, 5, -2, 6, -2, bark('dark_oak', 'x'))
    p.line(3, 1, -2, 5, -2, 'white_wool')
    p.line(3, 2, -2, 5, -2, PINE)
    p.post(4, -2, 3, 4, 'chain')
    p.line(1, 1, 6, 5, 6, WOOD)
    p.set(2, 2, 6, 'bookshelf')
    p.set(5, 2, 6, lamp(False))
    p.mark('sight', 'binding_screw', (3, 1, -1), district=BOOKS)
    p.mark('sight', 'bindings', (0, 1, 11), district=BOOKS)


def gate_wings(p):
    """A low, double-sided shade court stops at the two gardens flanking the south gate."""
    for side in SIDES:
        for i in range(3):
            x = side*(21+8*i)
            p.line(x-4, 0, -3, x+4, 3, STONE)
            for z in (-3, 3):
                arch(p, x, z, 4, 8, trim=TURQUOISE if i == 1 else INDIGO)
            p.line(x-4, 9, -3, x+4, 3, DARK)
            p.line(x-1, 9, -2, x+1, 2, GLASS)
            p.line(x, 8, -3, x, 3, bark('dark_oak', 'z'))
            pendant(p, x, 8, 0, 4)
            if i != 1:
                p.line(x-2, 1, -3, x+2, -3, stair('dark_oak', 'north'))
        p.line(side*40, 0, -7, side*46, 4, 'grass_block')
        grove(p, side*45, 0, 6, 'birch')


def bazaar(p):
    low, high = LEVELS[p.variant]
    south = terrace(p.variant, 183)
    with p.here(0, south, 183):
        waypoint(p, 'south', POST)
        gate_wings(p)
        cache(p, 'gate_fare', POST, 'supply', -14, 1, 0, 'east')
    with p.here(-176, high, 38, 1):
        waypoint(p, 'west', LANE, True)
        cache(p, 'pilgrim_food', PAPER, 'supply', 14, 1, 0, 'west')
    with p.here(0, low, 0):
        reading_stalls(p)
    for x, z, r, role, w, d, form, upper in (
            (-23, 140, 3, 'inn', 9, 10, 'lantern', True),
            (24, 140, 1, 'stable', 9, 10, 'vault', False),
            (-23, 103, 3, 'market', 9, 9, 'twins', False),
            (24, 103, 1, 'books', 9, 10, 'flat', True),
            (-25, 79, 3, 'guild', 10, 11, 'lantern', True),
            (22, 79, 1, 'exchange', 8, 8, 'vault', False),
            (51, 79, 0, 'gems', 9, 8, 'lantern', False)):
        district = POST if z > 120 else BOOKS
        with p.here(x, grade(p.variant, x, z), z, r):
            service(p, role, district, w, d, form, upper)
    for x, z, r, key, job, w, d, form, upper, find in (
            (-24, 167, 3, 'parcel_depot', 'fletcher', 8, 11, 'flat', False, 'supply'),
            (25, 166, 1, 'wayfarer', 'cartographer', 9, 10, 'twins', True, None),
            (-47, 103, 0, 'rag_binder', 'leatherworker', 8, 9, 'vault', False, None),
            (51, 104, 2, 'atlases', 'cartographer', 9, 8, 'twins', False, None)):
        with p.here(x, grade(p.variant, x, z), z, r):
            dwelling(p, key, POST if z > 120 else BOOKS, job, w, d, form, upper,
                     find=find, porch=2, public=True)
            if key == 'rag_binder':
                bindery(p)
    with p.here(0, low, 0):
        p.mark('relief', 'traveller_relief', (-8, 1, 117), district=BOOKS)
        p.line(-12, 1, 117, -10, 117, slab('dark_oak', True))
        p.set(-12, 2, 117, lamp(False))
        p.set(-10, 2, 117, 'flower_pot')
    for x, z, w, d in ((-47, 80, 6, 7), (35, 82, 3, 6), (65, 103, 3, 6),
                       (-41, 164, 4, 5), (42, 165, 4, 5), (-8, 158, 3, 3), (8, 166, 3, 6)):
        garden(p, x, z, w, d)
    star(p, 64, 82, low)
