"""Millbrook, Valleywatch and the additive six-stage charter."""
from marches import bark, front, lamp, slab, stair
from .fields import strip
from .houses import cottage, tree, trough
from .joinery import (BEAM, BOTH, BRASS, CLOTH, DARK, FENCE, GLASS, LIGHT, LIME, OAK, POST,
                      STONE, TIE, arch, doorway, find, flight, flour, pendant, pier, roof,
                      sheaf, stall, standard)


def _approach(p, edge, landing, half):
    """Step the outlying strips, leaving the central market and its doors level."""
    def level(z):
        if p.variant == 'A' or abs(z) < landing:
            return 0
        return (-1 if z > 0 else 1)*min(2, abs(z)-landing+1)

    for z in range(-edge, edge+1):
        y = level(z)
        width = min(edge, edge*2-abs(z)-4)
        p.line(-width, y, z, width, z, 'grass_block')
        p.line(-half, y, z, half, z, STONE)
        if y != level(z+1):
            p.line(-half, y-1, z, half, z, STONE)
            p.line(-half, y, z, half, z, stair('stone_brick', 'north'))
    return level


def village(p):
    y = _approach(p, 37, 14, 3)
    p.line(-35, 0, -2, 35, 2, STONE)
    p.line(-12, 0, -11, 12, 11, 'smooth_stone')
    for k in range(-10, 11, 4):
        p.line(k, 0, -10, k, 10, LIME)
    for s in BOTH:
        with p.here(0, y(24*s), 24*s):
            for x in (-9, 9):
                strip(p, x, -8, 17, 'carrots' if (x, s) == (9, -1) else 'wheat')
            for x in (-15, 15):
                p.line(x-1, 0, -8, x+1, 8, 'coarse_dirt')
                standard(p, x, 7)
                standard(p, x, -7)
        for j, z in enumerate((-24, 0, 24)):
            n = j+(3 if s > 0 else 0)
            name = 'millhouse_'+str(n)
            with p.here(s*24, y(z), z, 3 if s < 0 else 1):
                cottage(p, name, 'brook', ('farmer', 'mason', 'shepherd', 'leatherworker',
                        'farmer', 'fletcher')[n], n, w=7 if j == 1 else 6, d=7,
                        shop='market' if n == 4 else None,
                        loot={0:'local', 3:'explore', 5:'supply'}.get(n))
                if j != 1:
                    p.line(-2, 0, 8, 2, 10, LIME)
                p.line(-7, 1, -9, 7, -9, FENCE)
        with p.here(s*7, 0, -6):
            stall(p, 0, 0, 0, 'yellow' if s < 0 else 'orange', 'hay_block')
        p.line(s*4, 1, 5, s*10, 8, slab('oak', True))
        for x in (5, 8, 9):
            p.set(x*s, 2, 6, 'hay_block axis=x')
            p.set(x*s, 2, 7, 'yellow_carpet')
        standard(p, 4*s, 10)
        standard(p, 4*s, -10)
        with p.here(0, y(34*s), 0):
            standard(p, 4, 34*s)
            standard(p, -4, 34*s)
    # A short leat feeds the wheel along the drying court, crossed by a plank bridge.
    p.line(-15, -1, -11, -13, 11, 'clay')
    p.line(-15, 0, -11, -13, 11, 'water')
    p.line(-15, 0, -2, -13, 2, BEAM)
    p.line(-17, 4, 7, -12, 7, BEAM)
    p.post(-12, 7, 1, 4, POST)
    for z in range(-3, 4):
        for j in range(-3, 4):
            if 7 <= z*z+j*j <= 13 or z == 0 or j == 0:
                p.set(-14, j+4, z+7, OAK if z*j else DARK)
    find(p, 'drying', 'local', 'brook', 10, 1, 4, 'west')
    p.mark('gate', 'south', (0, y(35)+1, 35), 'cart', district='brook')
    p.mark('gate', 'north', (0, y(-35)+1, -35), 'cart', district='brook')
    p.mark('delivery', 'drying', (0, 1, 6), 'wheat', district='brook')
    p.mark('sight', 'wheel', (-10, 1, 9), 'wheel', district='brook')
    for k, x in enumerate((-2, 2)):
        p.guard('street_'+str(k), 1, (x, 1, 9), (x, 1, -8), 'brook')
        p.guard('field_'+str(k), 2, (x, y(-29)+1, -29), (x, y(-18)+1, -18), 'brook')
    p.route('drying', (0, y(35)+1, 35), (0, 1, 6), (-10, 1, 9), (-10, 1, 1),
            (0, 1, 0), p.markers['shop_millhouse_4'].stand, (0, y(-35)+1, -35))


def _keep_walk(p, east):
    """A covered gallery connects the two lofts over the through lane."""
    p.line(-25, 7, 13, 25, 21, OAK)
    for z in (13, 21):
        p.line(-25, 8, z, 25, z, FENCE)
        for x in (-24, -18, -12, -6, 6, 12, 18, 24):
            pier(p, x, z, 7, False)
            pier(p, x, z, 12, y=8)
            p.line(x, 12, 13, x, 21, TIE)
        arch(p, -6, 6, z, 7)
        p.line(-25, 12, z, 25, z, BEAM)
    for x in (-22, -12, 0, 12, 22):
        p.line(x, 7, 13, x, 21, TIE)
        p.line(x, 12, 13, x, 21, TIE)
        pendant(p, x, 10, 17, 2)
        if x:
            pendant(p, x, 5, 17, 2)
    with p.here(0, 0, 17, 1):
        roof(p, 4, 25, 13, open_ends=True)
    with p.here(10, 0, 14, 1):
        flight(p, 0, 0, width=2, rise=7)
    for x in (-24, 24):
        p.post(x, 17, 17, 21, FENCE)
        p.line(x, 21, 18, x, 21, CLOTH)
        p.line(x, 20, 18, x, 20, 'white_wool')
    p.mark('sight', 'watch_'+east, (0, 8, 17), 'gallery', district='keep')
    if east == 'south':
        find(p, 'travel', 'supply', 'keep', -9, 1, 18)


def keep(p):
    y = _approach(p, 29, 24, 4)
    p.line(-25, 0, -22, 25, 22, STONE)
    p.line(-4, 0, -22, 4, 22, LIME)
    for s in BOTH:
        with p.here(15*s, 0, 0, 3 if s < 0 else 1):
            name = 'west_store' if s < 0 else 'east_store'
            cottage(p, name, 'keep', 'toolsmith' if s < 0 else 'armorer',
                    1 if s < 0 else 3, w=9, d=8,
                    shop='market' if s < 0 else None, loot='explore' if s > 0 else None)
            p.fill(-5, 7, -6, -2, 9, -3, 'hay_block')
            p.fill(3, 1, 4, 5, 2, 6, 'hay_block axis=x')
            flour(p, -7, 1, -3)
        with p.here(0, 0, 0, 0 if s > 0 else 2):
            _keep_walk(p, 'south' if s > 0 else 'north')
        for z in range(-21, 22):
            p.post(s*25, z, 1, 5, LIME)
            p.set(s*25, 6, z, STONE)
            if abs(z) <= 12 and z % 3:
                p.set(s*25, 7, z, 'cut_sandstone')
        p.line(s*26, 7, -14, s*23, 14, OAK)
        for x in (23, 26):
            p.line(s*x, 8, -13, s*x, 13, FENCE)
        with p.here(0, y(26*s), 0):
            standard(p, 5, 26*s)
            standard(p, -5, 26*s)
        p.guard('walk_'+str(int(s > 0)), 2, (4, 8, s*17), (-16, 8, s*17), 'keep')
        p.guard('road_'+str(int(s > 0)), 1, (s*2, 1, 16), (s*2, 1, -16), 'keep')
    p.mark('gate', 'south', (0, 1, 21), 'cart', district='keep')
    p.mark('gate', 'north', (0, 1, -21), 'cart', district='keep')
    p.mark('road', 'directions', (0, 1, -10), 'cart', district='keep')
    p.route('stores', (0, y(26)+1, 26), (0, 1, 18), p.markers['shop_west_store'].stand,
            (0, 1, 0), (0, 1, -18), (0, y(-26)+1, -26))


def border(p):
    """The charter owns sites and jobs. The bastide adds dated, non-overwriting work."""
    p.rank = 1
    find(p, 'harvest', 'supply', 'camp', -8, 1, 0)
    p.set(7, 1, 0, 'hay_block')
    flour(p, 8, 1, 0)
    p.rank = 2
    find(p, 'brook', 'local', 'fields', -12, 1, 4)
    p.line(-17, 1, 4, -15, 4, 'hay_block axis=x')
    p.set(-15, 2, 4, 'hay_block')
    p.rank = 3
    for x in (9, 15):
        p.post(x, 19, 1, 5, POST)
        if p.get(x, 5, 17) == 'air':
            p.set(x, 5, 17, TIE)
    p.line(9, 5, 18, 15, 18, BEAM)
    p.line(9, 6, 17, 15, 18, 'bricks')
    p.line(9, 6, 19, 15, 19, stair('brick', 'north'))
    p.rank = 4
    with p.here(0, 0, 3, 1):
        roof(p, 2, 9, 7, open_ends=True)
    for x in (-9, 9):
        for z in (1, 3):
            p.post(x, z, 5, 7, POST)
    for x in (-8, 8):
        p.line(x, 6, 0, x, 4, TIE)
    p.line(-9, 6, 2, 9, 2, BEAM)
    p.mark('shop', 'harvest_market', (-7, 1, 3), 'market', (-7, 1, 4), 'corners')
    p.rank = 5
    for s in BOTH:
        for x in range(11, 17):
            p.set(s*x, 6, 23, stair('brick', 'north'))
    p.rank = 6
    find(p, 'hall', 'explore', 'keep', -6, 1, -18)
    p.fill(-2, 11, -7, 2, 17, -7, DARK)
    sheaf(p, 0, 11, -6)
