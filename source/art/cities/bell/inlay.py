"""House courts and the east production street, from dry materials to cut-glass samples."""
from marches import bark, front, lamp, slab, stair
from .bazaar import service
from .houses import dwelling, kitchen, specimen
from .masonry import (COPPER, GLASS, GOLD, GRILLE, INDIGO, INLAY, LAMP, LANE, LIME, MAGENTA,
                      PINE, QUARTZ, SIDES, STONE, TURQUOISE, VIOLET, WHITE, WOOD, arch, cache,
                      desk, door, flight, lightwell, pendant, pier, resident, screen, shell, star)
from .portal import DARK, LEVELS
from .streets import avenue, court, garden


def communal(p):
    """Roofed neighbourhood bake tables and a central stack, open on all sides."""
    p.line(-7, 0, -6, 7, 6, STONE)
    for z in (-5, 5):
        for x in (-3, 3):
            arch(p, x, z, 3, 7)
        p.line(-6, 7, z, 6, z, bark('spruce', 'x'))
    p.line(-7, 8, -6, 7, 6, DARK)
    for x in (-6, 0, 6):
        p.line(x, 7, -5, x, 5, bark('dark_oak', 'z'))
    pendant(p, 0, 7, 0, 3)
    p.fill(-6, 1, -2, -5, 7, 2, 'bricks')
    p.fill(-6, 9, -1, -5, 10, 1, 'bricks')
    p.line(-6, 11, -1, -5, 1, slab('deepslate_tile'))
    for z in (-1, 1):
        p.set(-5, 1, z, front('furnace', 'east'))
    for z in (-3, 2):
        desk(p, -2, z, 1, 6)
    p.mark('sight', 'west_bakery', (0, 1, 0), district=LANE)
    cache(p, 'baker_note', LANE, 'local', 5, 1, -4)


def western(p):
    high = LEVELS[p.variant][1]
    # The west lane, a drying square, a pair of linked courts and the kitchen lane
    # give each family a route to its own street without crossing a neighbour's door.
    with p.here(0, high, 0):
        for x, z, r, key, job, w, d, form, upper, partner, porch in (
                (-161, 7, 3, 'purple_rag', 'shepherd', 9, 6, 'vault', True, 'scribe', 2),
                (-142, -33, 0, 'sumac_leaf', 'leatherworker', 7, 6, 'flat', False, None, 2),
                (-122, -33, 0, 'wood_forms', 'fletcher', 9, 7, 'twins', True, None, 0),
                (-142, 19, 2, 'loom_house', 'shepherd', 6, 8, 'lantern', False, None, 3),
                (-121, 19, 1, 'old_letters', 'librarian', 8, 7, 'flat', True, 'cartographer', 2),
                (-99, 15, 1, 'reed_pen', 'fletcher', 10, 7, 'vault', False, None, 0),
                (-99, -9, 1, 'rose_ink', 'cleric', 8, 6, 'lantern', True, None, 2),
                (-122, -9, 0, 'saffron', 'butcher', 7, 7, 'flat', False, None, 2)):
            with p.here(x, 0, z, r):
                dwelling(p, key, LANE, job, w, d, form, upper, partner, porch=porch)
        with p.here(-161, 0, -15):
            communal(p)
        # Two low porches serve the neighbours across the little court.
        for x in (-133, -110):
            for z in (-22, 3, 30):
                p.line(x-3, 0, z-1, x+3, z+1, STONE)
                star(p, x, z)
                arch(p, x, z, 3, 7, trim=VIOLET if x == -133 else TURQUOISE)
        for x in range(-149, -115, 8):
            p.line(x, 1, 30, x+4, 30, slab('quartz'))
            p.set(x, 1, 30, LAMP)
        p.mark('sight', 'court_lane', (-133, 1, 15), district=LANE)
    for x, z, w, d in ((-143, 1, 4, 4), (-159, 26, 4, 4), (-99, -32, 4, 5)):
        garden(p, x, z, w, d)


def annealing(p):
    """A pair of enclosed kiln mouths, cool cutting aisle and bright sample wall."""
    shell(p, 10, 9, 1, 'twins')
    door(p, 'annealing_hall', 'glass_kiln', INLAY, 0, 9, 2)
    for x in (-6, 6):
        p.fill(x-2, 1, 0, x+2, 5, 4, 'bricks')
        p.fill(x-1, 2, 3, x+1, 3, 3, LAMP)
        p.fill(x-1, 2, 4, x+1, 3, 4, 'orange_stained_glass')
        p.line(x-2, 1, 5, x+2, 5, slab('brick'))
        p.fill(x-1, 6, 1, x+1, 8, 3, 'bricks')
        p.post(x, 2, 9, 13, 'bricks')
        p.set(x, 14, 2, slab('deepslate_tile'))
    for z in (-6, -3):
        p.line(-2, 1, z, 6, z, WOOD)
        for x in range(-2, 7):
            p.set(x, 2, z, (MAGENTA, GLASS, 'purple_stained_glass')[(x+z)%3])
    resident(p, 'blown_glass', INLAY, 'mason', (-9, -8), (-6, -4), (-5, -4))
    screen(p, -9, -5, 3)
    p.mark('sight', 'glass_cooling', (0, 1, -1), district=INLAY)


def turning_table(p):
    """A covered loading aisle under an eccentric teal lantern, with the cart lane kept free."""
    p.line(-8, 0, -12, 8, 12, STONE)
    p.line(-3, 0, -12, 3, 12, QUARTZ)
    for z in (-10, 0, 10):
        arch(p, 0, z, 5, 11, trim=VIOLET)
        p.line(-7, 11, z, 7, z, bark('spruce', 'x'))
    p.line(-7, 12, -11, 7, 11, INDIGO)
    lightwell(p, 0, -4, 12, 4)
    for s in SIDES:
        for z in (-10, -4, 4, 10):
            pier(p, s*7, z, 11)
        p.line(s*7, 11, -10, s*7, 10, bark('spruce', 'z'))
        p.line(s*5, 10, -10, s*5, 10, bark('dark_oak', 'z'))
        for z in (-7, 7):
            pendant(p, s*5, 10, z, 5)
        for z in (-8, -5, 1):
            p.line(s*5, 1, z, s*6, z+1, COPPER if s > 0 else 'white_wool')
            p.set(s*6, 2, z, STONE)
    p.mark('delivery', 'inlay_freight', (0, 1, 0), 'inlay_freight', district=INLAY)


def inlay(p):
    low = LEVELS[p.variant][0]
    court(p, 77, 69, 111, 106, trim=TURQUOISE, cut=5)
    avenue(p, 78, 62, 78, 119, 3)
    avenue(p, 79, 104, 113, 104, 2)
    with p.here(0, low, 0):
        with p.here(137, 0, 41):
            service(p, 'smith', INLAY, 12, 11, 'flat', True)
        with p.here(137, 0, 82, 2):
            service(p, 'royal', INLAY, 12, 11, 'twins', True)
        with p.here(105, 0, 39, 3):
            dwelling(p, 'gauges', INLAY, 'toolsmith', 9, 6, 'flat', False, public=True)
        with p.here(176, 0, 31, 1):
            annealing(p)
        with p.here(176, 0, 84, 1):
            dwelling(p, 'glass_cutter', INLAY, 'mason', 10, 8, 'vault', True,
                     porch=2, public=True)
        with p.here(162, 0, 62, 1):
            turning_table(p)
        # Paper models and projected rosettes before the actual royal shop.
        with p.here(95, 0, 86):
            sample_hall(p)
        for z in (20, 25):
            for x in (121, 128, 145, 152):
                p.line(x, 0, z-1, x+4, z+1, STONE)
                p.line(x, 1, z, x+4, z+1, 'polished_andesite' if z == 20 else COPPER)
                p.line(x+1, 2, z, x+3, z, COPPER if z == 20 else WHITE)
        for z in (17, 28, 53, 71, 100):
            star(p, 113, z)
    for x, z, w, d in ((119, 85, 3, 4), (155, 82, 3, 4), (177, 49, 5, 3),
                       (106, 22, 4, 4), (83, 100, 3, 3)):
        garden(p, x, z, w, d)


def sample_hall(p):
    shell(p, 10, 11, 1, 'lantern')
    door(p, 'tesserae', 'tile_showroom', INLAY, 0, 11, half=2)
    for x in (-6, 6):
        for z in (-7, 0, 7):
            star(p, x, z, size=3)
        for z in (-4, 4):
            p.fill(x-2, 1, z, x+2, 4, z, GLASS)
            for dx in (-2, 0, 2):
                p.post(x+dx, z, 1, 4, INDIGO)
                p.set(x+dx, 3, z, MAGENTA if dx else LAMP)
    p.line(-4, 1, -10, 4, -10, WOOD)
    for x in range(-4, 5):
        p.set(x, 2, -10, WHITE if x%2 else TURQUOISE)
    star(p, 0, 0, size=3)
    p.mark('sight', 'cutting_samples', (0, 1, 1), district=INLAY)
