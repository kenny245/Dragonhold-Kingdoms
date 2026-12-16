"""Two research courts. The open library void and palace gallery share no roof or stair."""
from marches import bark, front, lamp, slab, stair
from .houses import dwelling, kitchen, specimen
from .masonry import (COPPER, COURT, DIAL, GLASS, GOLD, GRILLE, INDIGO, LAMP, LIME, MAGENTA,
                      PINE, QUARTZ, SIDES, SKY, STONE, TURQUOISE, VIOLET, WHITE, WOOD,
                      arch, cache, desk, door, flight, lightwell, pendant, pier, resident, screen,
                      shell, star)
from .portal import LEVELS, rosette
from .streets import garden, terrace


def vault(p):
    """The lower stacks are bounded masonry. A full floor is drawn below the entire room."""
    p.line(-16, -6, -10, -1, 9, 'stone_bricks')
    for y in range(-5, 0):
        p.line(-16, y, -10, -1, -10, 'bricks')
        p.line(-16, y, 9, -1, 9, 'bricks')
        p.line(-16, y, -9, -16, 8, 'bricks')
        p.line(-1, y, -9, -1, 8, 'bricks')
    for x in (-12, -5):
        for z in (-7, 6):
            p.post(x, z, -5, -1, QUARTZ)
            p.set(x, -3, z, LAMP)
    for z in (-4, 0, 4):
        p.fill(-10, -5, z, -5, -3, z, 'bookshelf')
        p.line(-10, -2, z, -5, z, bark('dark_oak', 'x'))
    for z in (-8, -2, 2, 7):
        p.set(-7, -6, z, LAMP)
    desk(p, -10, -8, -5, 4)
    p.line(-3, -5, -7, -3, 6, WOOD)
    for z in range(-7, 7, 3):
        p.set(-3, -4, z, WHITE if z%2 else lamp(False))
    flight(p, -15, -6, 3, width=2)
    p.line(-16, 1, -2, -16, 4, QUARTZ)
    p.mark('sight', 'sealed_indices', (-8, -5, -2), district=DIAL)


def library(p):
    shell(p, 16, 10, 2, 'flat')
    door(p, 'codex_hall', 'library', DIAL, 0, 10, half=2)
    # U-shaped balcony. Lamps are set into the beam at each side of the double-height hall.
    p.line(-8, 6, -5, 8, 5, None)
    for y in (5, 6):
        p.band(9, 6, y, WOOD if y == 5 else QUARTZ)
    p.band(9, 6, 7, GRILLE)
    for s in SIDES:
        for x in (-9, -4, 4, 9):
            p.post(x, s*6, 1, 5, bark('dark_oak'))
            p.set(x, 5, s*6, LAMP)
        for z in (-6, 0, 6):
            p.set(s*9, 5, z, LAMP)
    for x in (-6, 6):
        for z in (-4, 4):
            p.post(x, z, 1, 11, 'bookshelf')
            p.line(x, 10, -4, x, 4, bark('dark_oak', 'z'))
        pendant(p, x, 10, 0, 5)
    for x in (-5, 1):
        for z in (-3, 3):
            desk(p, x, z, 1, 4)
    lightwell(p, 0, 0, 12, 5)
    for x in (-11, 11):
        lightwell(p, x, 0, 12, 3)
    # Travel marks bend away from the vault stair and climb on the east wall.
    for z in (9, 6, 3, 0):
        star(p, 0, z)
    for x in (4, 8, 11):
        star(p, x, 0)
    for z in (4, 7):
        star(p, 11, z)
    flight(p, 13, 0, 3)
    for x in (14, 11, 6, 1, -4, -9):
        star(p, x, -7, 6)
    for x in range(-7, 9, 4):
        p.fill(x, 7, 9, x+2, 10, 9, 'bookshelf')
        p.fill(x, 7, -9, x+2, 9, -9, 'bookshelf')
    for z in (-3, 1, 5):
        p.fill(-15, 7, z, -12, 10, z, 'bookshelf')
        p.set(-14, 6, z+2, LAMP)
    p.fill(-11, 7, -7, -11, 10, -3, 'bookshelf')
    p.set(-13, 6, -6, LAMP)
    cache(p, 'zodiac_leaves', DIAL, 'explore', -13, 7, -9)
    desk(p, 11, 7, 7, 4)
    resident(p, 'custodian', DIAL, 'librarian', (14, -8), (10, -5), (10, -4), 'purple')
    screen(p, 12, -5, 4)
    p.fill(-8, 1, -9, 7, 4, -9, 'bookshelf')
    p.fill(-15, 1, 8, -9, 3, 9, 'bookshelf')
    p.fill(8, 1, 9, 15, 3, 9, 'bookshelf')
    vault(p)
    p.mark('landmark', 'codex_gallery', (0, 7, -7), 'codex_gallery', district=DIAL)
    p.mark('sight', 'library_tables', (0, 1, 0), district=DIAL)
    p.mark('sight', 'lower_stacks', (-14, 1, -4), district=DIAL)
    p.mark('sight', 'book_stair', (14, 1, 5), district=DIAL)


def audience(p):
    """Audiences below a slotted skylight. A gallery follows the chamber perimeter."""
    shell(p, 16, 13, 2, 'twins')
    door(p, 'almanac_door', 'audience_hall', COURT, 0, 13, half=2)
    p.line(-10, 6, -8, 10, 9, None)
    for z in (-9, 10):
        p.line(-11, 6, z, 11, z, QUARTZ)
        p.line(-11, 7, z, 11, z, GRILLE)
    for x in (-11, 11):
        p.line(x, 6, -8, x, 9, QUARTZ)
        p.line(x, 7, -8, x, 9, GRILLE)
    for s in SIDES:
        with p.here(s*9, 0, 0, 1 if s > 0 else 3):
            for x in (-6, 0, 6):
                arch(p, x, 0, 3, 10, trim=TURQUOISE)
            p.line(-9, 11, 0, 9, 0, bark('dark_oak', 'x'))
        for z in (-8, 8):
            for x in (4, 8):
                pendant(p, s*x, 12, z, 7)
        p.line(s*6, 1, -4, s*6, 6, stair('dark_oak', 'west' if s < 0 else 'east'))
        p.line(s*4, 1, -4, s*4, 6, slab('spruce', True))
        for z in (-4, 1, 6):
            p.set(s*4, 2, z, lamp(False) if z != 1 else 'flower_pot')
        p.line(s*3, 0, -8, s*3, 12, INDIGO)
        for x in (6, 11):
            p.line(s*x, 0, 13, s*x, 16, QUARTZ)
    # Audience point intentionally has no carpets, furniture or step within the 5x5 square.
    p.line(-2, 0, -9, 2, 12, QUARTZ)
    p.line(0, 0, -8, 0, 12, STONE)
    star(p, 0, -2, size=2)
    star(p, 0, 7, size=2)
    p.line(-4, 1, -11, 4, -8, STONE)
    p.line(-3, 1, -7, 3, -7, stair('quartz', 'north'))
    p.fill(-4, 2, -11, 4, 10, -11, INDIGO)
    p.fill(-2, 2, -10, 2, 5, -10, VIOLET)
    rosette(p, 0, 8, -10)
    p.set(0, 2, -9, stair('dark_oak', 'north'))
    for x in SIDES:
        p.post(x, -9, 2, 3, WOOD)
        p.set(x, 4, -9, lamp(False))
    for z in (-9, -6, 0, 7):
        p.set(-13, 6, z, LAMP)
    # Upper wall of dated folios, window benches and the keeper's working desk.
    p.fill(-15, 7, -5, -15, 10, 5, 'bookshelf')
    p.line(-8, 7, 12, 8, 12, stair('spruce', 'south'))
    p.fill(-9, 7, -12, -6, 9, -12, 'bookshelf')
    p.fill(6, 7, -12, 9, 9, -12, 'bookshelf')
    desk(p, -14, -9, 7, 3)
    desk(p, 12, 8, 7, 4)
    flight(p, 14, 0, 3)
    resident(p, 'regnal_clerk', COURT, 'scribe', (-15, -10), (-13, -5), (-13, -4), 'yellow')
    screen(p, -15, -7, 4)
    p.fill(-15, 1, 1, -15, 4, 9, 'bookshelf')
    p.line(-4, 0, 14, 4, 16, STONE)
    arch(p, 0, 16, 4, 12)
    p.fill(-4, 11, 14, 4, 12, 15, QUARTZ)
    for s in SIDES:
        p.fill(4*s, 1, 14, 4*s, 11, 15, QUARTZ)
        rosette(p, 8*s, 8, 14)
    lightwell(p, 0, 0, 12, 4)
    p.mark('court', 'calendar_seat', (0, 1, 0), district=COURT)
    p.mark('sight', 'canopy_dais', (0, 2, -8), district=COURT)
    p.mark('sight', 'court_window', (0, 7, 11), district=COURT)


def scriptorium(p):
    """West light, backlit copying benches, binding racks and an open south porch."""
    shell(p, 11, 10, 2, 'twins')
    door(p, 'scriptorium', 'copy_house', SKY, 0, 10, half=2)
    p.line(-11, 0, 11, 11, 14, STONE)
    for x in (-8, 0, 8):
        arch(p, x, 13, 4, 8)
        p.line(x-3, 7, 11, x+3, 12, bark('dark_oak', 'x'))
    p.line(-12, 0, 10, 12, 14, STONE)
    p.line(-12, 8, 11, 12, 13, INDIGO)
    for x in (-7, -2, 3):
        for z in (-3, 2):
            desk(p, x, z, 1, 4)
    p.fill(-10, 1, -4, -10, 3, 8, 'bookshelf')
    for x in (-4, 0, 4):
        p.post(x, -9, 1, 4, bark('spruce'))
        p.line(x, 4, -9, x+3, -9, bark('spruce', 'x'))
        p.line(x+1, 2, -9, x+2, -9, 'white_wool')
    resident(p, 'illuminator', SKY, 'scribe', (-10, -9), (-6, -7), (-5, -7), 'purple')
    screen(p, -10, -6, 4)
    flight(p, 9, 0, 3)
    for x in (-8, -4, 2, 6):
        p.fill(x, 7, -8, x+1, 9, -5, 'bookshelf')
        p.set(x, 6, -4, LAMP)
    for i in (-8, -2, 4):
        desk(p, i, 4, 7, 5)
    cache(p, 'ink_recipe', SKY, 'local', -10, 7, 0, 'east')
    p.mark('sight', 'binding_press', (0, 7, 1), district=SKY)
    p.mark('sight', 'ink_tables', (0, 1, 0), district=SKY)


def scholars(p):
    high = LEVELS[p.variant][1]
    top = terrace(p.variant, -96)
    with p.here(-68, high, 0, 3):
        library(p)
    with p.here(-67, top, -96):
        audience(p)
    for x, z, r, key, job, w, d, form, floor, find in (
            (-94, -95, 0, 'intercalary', 'librarian', 7, 9, 'vault', False, None),
            (-29, -95, 0, 'epoch', 'cartographer', 10, 9, 'lantern', True, 'local'),
            (11, -83, 0, 'seal_room', 'scribe', 9, 6, 'flat', False, None)):
        with p.here(x, top, z, r):
            dwelling(p, key, COURT, job, w, d, form, floor, find=find, porch=2, public=True)
    with p.here(75, high, -1):
        scriptorium(p)
    with p.here(80, high, -33):
        dwelling(p, 'lunar_records', SKY, 'librarian', 8, 9, 'vault', True, porch=2, public=True)
    with p.here(75, high, 24, 1):
        dwelling(p, 'ink_mixer', SKY, 'cleric', 6, 8, 'lantern', False, porch=2)
    for x, z, w, d in ((-100, -80, 3, 3), (-44, -97, 4, 9), (28, -84, 5, 4),
                       (-68, -32, 6, 5), (-70, 26, 6, 4), (41, 13, 5, 6),
                       (41, -14, 4, 5), (-41, 15, 4, 5)):
        garden(p, x, z, w, d)
