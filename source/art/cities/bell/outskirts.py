"""The paper works and the pack station. All expansion work begins above an existing yard."""
from marches import bark, front, lamp, slab, stair
from .houses import dwelling, specimen
from .masonry import (CARAVAN, COPPER, GLASS, GOLD, GRILLE, INDIGO, LAMP, LIME, PAPER, PINE,
                      QUARTZ, SIDES, STONE, TURQUOISE, VIOLET, WHITE, WOOD, arch, cache,
                      desk, door, flight, lightwell, pendant, pier, resident, screen, shell, star)
from .portal import DARK, LEVELS
from .streets import avenue, court, garden, grove


def airer(p, x, z, width=5):
    """Two posts, a drying screen and loose sheets in intermediate stages."""
    for a in (x, x+width):
        p.post(a, z, 1, 5, bark('spruce'))
    p.line(x, 5, z, x+width, z, bark('dark_oak', 'x'))
    for a in range(x+1, x+width):
        if (a-x)%4:
            p.post(a, z, 2 if a%2 else 3, 4, 'white_wool' if a%3 else 'birch_planks')


def beating_room(p):
    shell(p, 12, 8, 1, 'twins')
    door(p, 'beating_house', 'papermill', PAPER, 0, 8, half=2)
    resident(p, 'papermaker', PAPER, 'fisherman', (-11, -7), (-8, -2), (-7, -2), 'light_blue')
    screen(p, -11, -4, 4)
    for x in (-6, 5):
        for z in (0, 5):
            p.line(x-2, 1, z, x+3, z, WOOD)
            p.line(x-1, 1, z, x+2, z, 'stripped_birch_log axis=x')
            p.set(x-2, 2, z, lamp(False))
            p.post(x+3, z, 2, 5, bark('spruce'))
            p.line(x-1, 5, z, x+3, z, bark('spruce', 'x'))
            p.post(x, z, 3, 4, bark('dark_oak'))
            p.set(x, 2, z, COPPER)
    # A closed vat. Blue glazing above clay implies steeped pulp without a fluid tick.
    p.line(-3, 1, -6, 7, -3, 'bricks')
    p.line(-2, 1, -5, 6, -4, 'light_blue_terracotta')
    for x in range(-3, 8):
        p.set(x, 2, -3, slab('spruce'))
        p.set(x, 2, -6, slab('spruce'))
    for x in (-3, 7):
        p.line(x, 2, -5, x, -4, slab('spruce'))
    p.mark('sight', 'pulp_vat', (0, 1, -2), district=PAPER)


def bundle(p, x, z, material='white_wool'):
    p.line(x-1, 1, z-1, x+1, z+1, WOOD)
    p.line(x-1, 2, z-1, x+1, z+1, material)
    p.line(x, 2, z-1, x, z+1, 'brown_wool')
    p.line(x-1, 3, z, x+1, z, slab('spruce'))


def pallet(p, parcel, x, z):
    """15x15 paved before either project, including the ground below eaves."""
    with p.here(x, 0, z):
        p.line(-7, 0, -7, 7, 7, STONE)
        p.band(7, 7, 0, QUARTZ)
        p.band(6, 6, 0, TURQUOISE)
        for i in (-5, 5):
            for j in (-5, 5):
                p.set(i, 0, j, LAMP)
        star(p, 0, 0, size=2)
        with p.extension(parcel):
            paper = parcel == 1
            p.mark('extension', 'drying_frames' if paper else 'pack_shelter', (0, 1, -7),
                   'industry' if paper else 'service', district=PAPER if paper else CARAVAN)
            if paper:
                for x0 in (-6, 2):
                    for z0 in (-4, 0, 4):
                        airer(p, x0, z0, 4)
                for x0 in (-6, 6):
                    p.line(x0, 6, -5, x0, 5, bark('spruce', 'z'))
                for z0 in (-4, 0, 4):
                    p.line(-6, 6, z0, 6, z0, bark('dark_oak', 'x'))
                p.line(-7, 7, -6, 7, 6, INDIGO)
                for x0 in range(-5, 6, 2):
                    p.line(x0, 7, -6, x0, 6, GLASS)
                for x0 in (-3, 3):
                    p.set(x0, 6, 0, LAMP)
            else:
                for i in (-5, 5):
                    arch(p, 0, i, 5, 10)
                    p.line(i, 8, -6, i, 6, bark('dark_oak', 'z'))
                    for j in (-2, 2):
                        pier(p, 6 if i > 0 else -6, j, 9)
                        p.line(min(i, 0), 8, j, max(0, i), j, bark('spruce', 'x'))
                    bundle(p, 4 if i > 0 else -4, 2, 'hay_block' if i > 0 else 'brown_wool')
                p.line(-7, 10, -6, 7, 6, DARK)
                lightwell(p, 0, 0, 10, 3)
                for j in (-2, 2):
                    pendant(p, 0, 8, j, 2)


def paper(p):
    high = LEVELS[p.variant][1]
    court(p, -276, 0, -242, 31, trim='grass_block', base='grass_block', cut=6)
    court(p, -271, 45, -237, 71, trim=PINE, base='coarse_dirt', cut=5)
    court(p, -238, -5, -180, 16, trim='grass_block', base='grass_block', cut=5)
    avenue(p, -260, 6, -260, 61, 2)
    avenue(p, -260, 62, -238, 62, 2)
    avenue(p, -225, 38, -225, 74, 2)
    with p.here(0, high, 0):
        for x in (-270, -265, -254, -246):
            for z in (6, 14, 22, 29):
                grove(p, x, z, 4+(x+z)%3, 'oak', 2 if x < -260 else 3)
        for x in range(-232, -183, 8):
            for z in (1, 10):
                grove(p, x, z, 4+abs(x)%3, 'oak')
        with p.here(-221, 0, 24):
            beating_room(p)
        for x in (-266, -255, -247):
            for z in (48, 54):
                airer(p, x, z)
        for z in (66, 71):
            p.line(-235, 0, z, -228, z, PINE)
            airer(p, -235, z, 7)
        for x in (-210, -216, -233):
            bundle(p, x, 48)
        # Paper is counted against the back wall and dried in sunlit open frames.
        p.line(-267, 0, 58, -263, 60, QUARTZ)
        cache(p, 'first_quire', PAPER, 'local', -266, 1, 59, 'east')
        p.mark('delivery', 'paper_bales', (-225, 1, 51), 'paper_bales', district=PAPER)
        p.mark('sight', 'drying_line', (-260, 1, 54), district=PAPER)
        pallet(p, 1, -205, 66)


def caravan_loft(p):
    """Lift and high loading platform with a broad stair, independent of the yard house."""
    p.line(-10, 0, -10, 10, 10, STONE)
    p.line(-9, 6, -9, 9, 9, WOOD)
    for x in (-9, 0, 9):
        for z in (-9, -2, 5, 9):
            p.post(x, z, 1, 5, bark('spruce'))
            p.set(x, 1, z, STONE)
            p.set(x, 5, z, LAMP)
        p.line(x, 5, -9, x, 9, bark('spruce', 'z'))
    for z in (-9, 0, 9):
        p.line(-9, 6, z, 9, z, bark('dark_oak', 'x'))
    p.band(9, 9, 7, GRILLE)
    flight(p, 6, 0, 3, width=3)
    p.line(9, 1, -2, 9, 4, QUARTZ)
    p.line(9, 7, -2, 9, 4, GLASS)
    for x in (-6, -2, 3):
        bundle(p, x, 4, 'brown_wool')
    for z in (-7, 0):
        p.line(-7, 7, z, -3, z+2, PINE)
        p.line(-7, 8, z, -5, z+2, 'white_wool')
    p.post(-7, 6, 7, 14, bark('dark_oak'))
    p.line(-8, 14, 6, 3, 6, bark('spruce', 'x'))
    p.post(2, 6, 11, 13, 'chain')
    p.set(2, 10, 6, LAMP)
    p.set(-7, 15, 6, 'lightning_rod')
    for x in (-6, 2):
        p.set(x, 6, -4, LAMP)
    cache(p, 'lift_ledger', CARAVAN, 'explore', -6, 7, 6, 'east')
    p.mark('sight', 'sling_deck', (3, 7, 4), district=CARAVAN)


def caravan(p):
    low = LEVELS[p.variant][0]
    court(p, 213, 15, 261, 42, trim='coarse_dirt', cut=5)
    court(p, 241, 72, 269, 96, trim=PINE, cut=5)
    avenue(p, 226, 12, 226, 42, 2)
    with p.here(0, low, 0):
        with p.here(232, 0, 81, 2):
            dwelling(p, 'dispatch', CARAVAN, 'leatherworker', 10, 9, 'vault', True,
                     porch=2, public=True)
        with p.here(257, 0, 83):
            caravan_loft(p)
        with p.here(234, 0, 46):
            dwelling(p, 'ink_manifest', CARAVAN, 'scribe', 9, 6, 'flat', False,
                     porch=2, public=True)
        for x in (201, 208, 218, 250, 256):
            for z in (43, 49):
                bundle(p, x, z, 'brown_wool' if x%2 else 'white_wool')
        for x in (219, 234, 252):
            for z in (20, 29):
                bundle(p, x, z, 'hay_block' if x == 219 else 'brown_wool')
        for x in (214, 238):
            for z in (19, 28):
                pier(p, x, z, 6)
                p.line(x, 6, z, x+5, z, bark('spruce', 'x'))
                p.post(x+4, z, 4, 5, 'chain')
                p.set(x+4, 3, z, LAMP)
        p.mark('delivery', 'pack_exchange', (231, 1, 57), 'pack_exchange', district=CARAVAN)
        pallet(p, 2, 211, 76)
