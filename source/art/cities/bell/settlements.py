"""The open courts of Mistbell village and the cross-road belfry at Echo Pass."""
from marches import bark, front, lamp, slab, stair
from .houses import dwelling, kitchen, specimen
from .masonry import (COPPER, GLASS, GOLD, GRILLE, INDIGO, KEEP, LAMP, LIME, MAGENTA, PINE,
                      QUARTZ, SIDES, STONE, TURQUOISE, VILLAGE, VIOLET, WOOD, arch, cache,
                      counter, desk, door, flight, lightwell, pendant, pier, resident, screen,
                      shell, star)
from .outskirts import airer
from .portal import DARK, rosette
from .streets import grove


def step_level(variant, kind, z):
    limit = 26 if kind == 1 else 24
    return 0 if variant == 'A' else (-1 if z > 0 else 1)*min(2, max(0, abs(z)-limit))


def causeway(p, width):
    def y(z):
        return step_level(p.variant, p.kind, z)

    r = p.r
    for z in range(-r, r+1):
        # The little outlying fields return to grass in steps of two.
        side = min(r-2, r+4-2*max(0, abs(z)-r+14))
        for x in range(-side, side+1):
            b = abs(x)
            tile = 'grass_block' if b > side-3 else STONE
            if b < width:
                tile = QUARTZ if not b else LAMP if b == width-1 and z%9 == 0 else STONE
                if y(z) > y(z+1):
                    p.set(x, y(z)-1, z, STONE)
                    tile = stair('quartz', 'north')
            elif b == width:
                tile = INDIGO
            p.set(x, y(z), z, tile)
    return y


def chime(p, z):
    for offset in (-1, 1):
        arch(p, 0, z+offset, 4, 10)
        p.fill(-4, 11, z+offset, 4, 15, z+offset, VIOLET)
        rosette(p, 0, 13, z+offset)
        p.line(-4, 16, z+offset, 4, z+offset, slab('dark_prismarine'))
    p.fill(-4, 11, z, 4, 14, z, 'bricks')
    for s in SIDES:
        pier(p, s*4, z, 10)
        p.set(s*4, 3, z, LAMP)
    p.line(-4, 9, z, 4, z, bark('spruce', 'x'))
    p.set(0, 8, z, front('bell', 'south', 'attachment=ceiling'))


def local_shop(p, district, books):
    """One family staffs each small stop. Trade is handled by the common counter."""
    shell(p, 7, 8, 1, 'lantern' if books else 'vault')
    door(p, 'copy_hall' if books else 'pass_store', 'stationer' if books else 'rations',
         district, 0, 8)
    resident(p, 'host', district, 'librarian' if books else 'farmer',
             (-6, -7), (-3, -1), (-2, 0))
    screen(p, -6, -4, 4)
    counter(p, 'books' if books else 'market', district, -3, 2)
    p.set(-4, 2, 2, lamp(False))
    p.set(-2, 2, 2, 'bookshelf' if books else 'melon')
    if books:
        for z in (-6, -2, 2):
            p.fill(4, 1, z, 6, 4, z, 'bookshelf')
        desk(p, -1, -5, 1, 4)
    else:
        kitchen(p, -1, -7)
        specimen(p, 'farmer', 3, -3)
        desk(p, 2, 2, 1, 4)
    p.line(-6, 1, 7, -2, 7, stair('dark_oak', 'south'))


def kitchen_court(p):
    p.line(-3, 0, -5, 3, 5, PINE)
    for z in (-5, 5):
        arch(p, 0, z, 3, 7)
    p.line(-3, 8, -5, 3, 5, DARK)
    kitchen(p, -1, -4)
    desk(p, -2, 1, 1, 5)
    pendant(p, 0, 8, 0, 4)
    p.mark('sight', 'shared_kitchen', (0, 1, -1), district=VILLAGE)


def village(p):
    y = causeway(p, 4)
    with p.here(0, y(33), 0):
        chime(p, 33)
    p.line(-31, 0, -2, 31, 2, QUARTZ)
    for z in (-24, -8, 8, 24):
        p.line(-32, 0, z, 32, z, TURQUOISE)
    for x in (-12, 12):
        p.line(x, 0, -24, x, 24, QUARTZ)
    for x, z, r, key, job, w, d, form, upper, find in (
            (-23, -17, 3, 'veil', 'shepherd', 7, 7, 'twins', False, None),
            (-23, 17, 3, 'mulberry', 'farmer', 6, 8, 'flat', False, 'local'),
            (23, -17, 1, 'copyist', 'scribe', 7, 7, 'lantern', True, 'explore'),
            (23, 0, 1, 'reed_frame', 'fletcher', 6, 7, 'flat', False, None),
            (23, 17, 1, 'paper_broker', 'cartographer', 7, 8, 'vault', True, None)):
        with p.here(x, 0, z, r):
            dwelling(p, key, VILLAGE, job, w, d, form, upper, find=find, porch=2)
    with p.here(-23, 0, 0, 3):
        local_shop(p, VILLAGE, True)
    with p.here(-8, 0, -15):
        kitchen_court(p)
    for z in (-20, -12, 14, 20):
        airer(p, 5, z, 5)
    for x, z in ((-8, 13), (-8, 21), (8, -5), (-8, 5)):
        grove(p, x, z, 4, reach=2)
    for x in (-10, 10):
        p.line(x, 1, 23, x, 25, WOOD)
        p.set(x, 2, 24, lamp(False))
        for z in (9, -9):
            star(p, x, z)
    star(p, 0, 0, size=3)
    cache(p, 'travellers_roll', VILLAGE, 'supply', -6, 1, 24)
    p.mark('gate', 'south', (0, y(33)+1, 33), 'cart', district=VILLAGE)
    p.mark('gate', 'north', (0, y(-33)+1, -33), 'cart', district=VILLAGE)
    p.mark('landmark', 'mist_court', (0, 1, 0), 'mist_court', district=VILLAGE)
    p.mark('delivery', 'mist_reams', (7, 1, 17), 'mist_reams', district=VILLAGE)
    for i, x in enumerate((-2, 2)):
        p.guard('arch_'+str(i), i, (x, 1, 24), (x, 1, 11), VILLAGE)
        p.guard('ink_'+str(i), 2, (x, 1, -20), (x, 1, -5), VILLAGE)
    p.route('ink_yards', (0, y(36)+1, 36), (0, 1, 20), (-11, 1, 8), (-20, 1, 3),
            (0, 1, 0), (-8, 1, -16), (0, 1, -20), (10, 1, -17), (12, 1, -8),
            (12, 1, 8), (7, 1, 17), (0, 1, 24), (0, y(36)+1, 36))


def gate_gallery(p):
    p.line(-23, 0, 4, 23, 23, STONE)
    p.line(-4, 0, 4, 4, 23, QUARTZ)
    star(p, 0, 10, size=2)
    # Long through spans with massive lateral abutments. Two open stairs reach the bridge.
    for z in (13, 17, 21):
        arch(p, 0, z, 5, 10)
        for x in (-11, 11):
            arch(p, x, z, 5, 10, trim=TURQUOISE)
    p.line(-23, 11, 12, 23, 22, INDIGO)
    p.line(-22, 11, 13, 22, 21, PINE)
    for z in (12, 22):
        p.line(-23, 12, z, 23, z, GRILLE)
        for x in (-21, -11, -4, 4, 11, 21):
            p.set(x, 12, z, QUARTZ)
            p.set(x, 13, z, lamp(False))
    for x in (-23, 23):
        p.line(x, 12, 12, x, 22, GRILLE)
    for s in SIDES:
        for x in (5, 16, 22):
            p.fill(s*x, 1, 13, s*x, 10, 21, 'bricks')
            for z in (14, 17, 20):
                p.post(s*x, z, 3, 6, GLASS)
                p.set(s*x, 4, z, MAGENTA)
                p.set(s*x, 7, z, LAMP)
        x = s*19
        with p.here(x, 0, 0, 2):
            flight(p, -1, 0, -5, 11, 3)
            # Open the deck edge for the approach and protect both cheeks.
            p.line(-1, 12, -12, 1, -12, None)
            for z in range(-11, -3):
                p.line(-1, 11, z, 1, z, None)
                p.line(-1, 12, z, 1, z, None)
            p.fill(2, 1, -15, 2, 11, -5, LIME)
            p.line(2, 12, -15, 2, -5, GRILLE)
            for z in (-14, -10, -6):
                p.set(2, -z-3, z, LAMP)
        p.line(s*7, 11, 17, s*21, 17, QUARTZ)
        p.set(s*14, 11, 17, LAMP)
    for z in (14, 20):
        arch(p, 0, z, 5, 21, 12)
    p.line(-6, 22, 13, 6, 21, DARK)
    lightwell(p, 0, 17, 22, 4)
    p.line(-5, 19, 17, 5, 17, bark('dark_oak', 'x'))
    for x in (-5, 5):
        p.post(x, 17, 12, 19, QUARTZ)
        p.set(x, 15, 17, LAMP)
    p.set(0, 18, 17, front('bell', 'south', 'attachment=ceiling'))
    p.line(-1, 17, 16, 1, 18, COPPER)
    p.set(0, 16, 17, GOLD)
    p.mark('landmark', 'far_chime_arch', (0, 12, 19), 'far_chime_arch', district=KEEP)
    cache(p, 'pass_log', KEEP, 'explore', 13, 12, 20, 'north')


def keep(p):
    y = causeway(p, 5)
    with p.here(-18, 0, -8, 3):
        local_shop(p, KEEP, False)
    with p.here(18, 0, -8, 1):
        dwelling(p, 'relay_chart', KEEP, 'cartographer', 8, 7, 'twins', True, porch=2)
    for x in (-28, 28):
        p.line(x, 0, -21, x*23//28, 22, STONE)
        p.line(x, 1, -21, x, 22, LIME)
        for z in (-21, 1, 10, 22):
            pier(p, x, z, 4)
            p.set(x, 5, z, lamp(False))
    for x in (-14, 14):
        arch(p, x, -21, 5, 9)
        p.line(x-5, 0, -22, x+5, -20, STONE)
    gate_gallery(p)
    for x in (-11, 11):
        p.line(x-2, 1, 19, x+2, 19, stair('dark_oak', 'south'))
        p.line(x-2, 1, 15, x+2, 15, WOOD)
        p.set(x+2, 2, 15, lamp(False))
        p.set(x-2, 2, 15, 'hay_block')
    cache(p, 'pass_rations', KEEP, 'supply', -8, 1, 15)
    p.mark('gate', 'south', (0, 1, 17), 'cart', district=KEEP)
    p.mark('gate', 'north', (0, 1, -21), 'cart', district=KEEP)
    p.mark('road', 'far_road', (0, 1, -8), 'cart', district=KEEP)
    for i, x in enumerate((-2, 2)):
        p.guard('watch_'+str(i), i, (x, 1, 21), (x, 1, 4), KEEP)
        p.guard('gallery_'+str(i), 2, (x*6, 12, 16), (x*6, 12, 19), KEEP)
    p.route('toll_arch', (0, y(28)+1, 28), (0, 1, 17), (0, 1, -8), (-15, 1, -5),
            (-8, 1, 3), (-19, 1, 4), (-19, 12, 17), (0, 12, 19), (13, 12, 19),
            (19, 12, 17), (19, 1, 4), (0, 1, 4), (0, y(28)+1, 28))
