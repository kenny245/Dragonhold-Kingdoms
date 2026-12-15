"""Terrace lines, cart roads, gatehouses, and lighting of the bastide."""
from marches import lamp, slab, stair
from .joinery import (BOTH, BEAM, BRASS, DARK, FENCE, GLASS, LIGHT, LIME, OAK, POST, STONE,
                      TIE, arch, doorway, entry, find, flight, frame, pendant, roof, standard,
                      table)


def grade(variant, z):
    if variant == 'A':
        return 0
    n = abs(z)
    risers = sum(min(max(n-start, 0), k) for start, k in ((75, 3), (160, 2), (212, 3)))
    return -risers if z > 0 else risers


def path(p, x1, z1, x2, z2, *, earth=False):
    """Only a road or a district footprint replaces the natural surface."""
    for z in range(z1, z2+1):
        h = grade(p.variant, z)
        climbs = grade(p.variant, z+1) != h
        for x in range(x1, x2+1):
            grain = (x*53 + z*71 + (x ^ z)*113) % 23
            if earth:
                material = 'coarse_dirt' if grain == 0 else 'grass_block'
            else:
                material = (('andesite', 'polished_andesite', 'stone', 'cracked_stone_bricks')[grain]
                            if grain < 4 else STONE)
                if min(x2-x1, z2-z1) > 5 and grain == 8:
                    material = LIME
                if climbs:
                    material = stair('stone_brick', 'north')
                    p.set(x, h-1, z, STONE)
            p.set(x, h, z, material)


def ground(p):
    # Inner gardens. Outside the walls the fields, roads and copses are independent.
    path(p, -163, -163, 163, 163, earth=True)
    for side in BOTH:
        x = side*181
        z = side*183
        path(p, x-20, -35, x+20, 35)
        path(p, -43, z-21, 43, z+21)
        x = side*154
        z = side*156
        path(p, x-3, -165, x+3, 165)
        path(p, -165, z-3, 165, z+3)
        x = side*113
        z = side*116
        path(p, x-3, -158, x+3, 158)
        path(p, -159, z-3, -69, z+3)
        path(p, 69, z-3, 159, z+3)
        x = side*72
        z = side*72
        path(p, x-3, -212, x+3, 212)
        path(p, -163, z-3, 163, z+3)
        z = side*207
        path(p, -165, z-3, 165, z+3)
    path(p, -4, -281, 4, 282)
    path(p, -280, -4, 280, 4)
    path(p, -51, 78, -14, 150)
    path(p, -52, 150, -7, 205)
    path(p, -54, 82, -48, 210)
    path(p, -66, 81, -62, 245)
    path(p, -79, 202, -5, 210)
    path(p, -91, 215, -63, 246)
    path(p, -87, 211, -67, 214)
    path(p, -51, 67, -18, 80)
    path(p, 5, 78, 56, 149)
    path(p, 27, 65, 33, 80)
    path(p, 208, 0, 216, 121)
    path(p, 148, 113, 221, 119)
    path(p, 196, 85, 228, 118)
    path(p, -242, -119, -210, -87)
    path(p, -229, -86, -223, 0)
    path(p, 96, 217, 130, 250)
    path(p, 110, 207, 116, 216)
    # Room for the service lane around the south warehouse.
    path(p, -67, 113, -50, 119)
    path(p, -67, 150, -50, 156)


def gatehouse(p, name, tier):
    for side in BOTH:
        with p.here(12*side, 0, 0):
            frame(p, 5, 7, 13, levels=2, tone=LIME, variant=1)
            roof(p, 5, 7, 13, variant=2)
            entry(p, 7)
            with p.here(0, 0, 0, 2):
                entry(p, 7)
            with p.here(0, 0, 0, 0 if side > 0 else 2):
                flight(p, 2, 3)
                p.fill(-4, 1, -5, -3, 2, -4, 'hay_block')
                p.fill(-4, 7, -6, -1, 8, -6, 'bookshelf')
                table(p, -3, 4, 3, 7)
                if tier and side == -1:
                    find(p, name+'_gate', 'supply', 'gates', -3, 1, 4)
            pendant(p, 0, 4, 0, 2)
            p.line(-5, 12, 0, 5, 0, BEAM)
            pendant(p, 0, 10, 0, 2)
            p.fill(-6*side, 7, -1, -4*side, 10, 1, None)
            p.line(-6*side, 6, -1, -4*side, 1, OAK)
            p.set(0, 21, 0, FENCE)
            p.post(0, 0, 20, 23, FENCE)
            p.line(1, 23, 0, 4, 0, 'yellow_wool')
            p.line(1, 22, 0, 3, 0, 'white_wool')
        arch(p, -6, 6, side*4, 7)
        p.line(-6, 8, side*4, 6, side*4, FENCE)
        for x in (-5, 5):
            pendant(p, x, 5, 3*side, 1)
    p.line(-6, 6, -3, 6, 3, OAK)
    p.line(-6, 6, -4, 6, -4, BEAM)
    p.line(-6, 6, 4, 6, 4, BEAM)
    p.line(-6, 7, -4, 6, -4, STONE)
    p.line(-6, 7, 4, 6, 4, STONE)
    for x in (-6, -3, 3, 6):
        p.post(x, 4, 8, 10, POST)
        p.post(x, -4, 8, 10, POST)
        p.line(x, 10, -4, x, 4, TIE)
    with p.here(0, 0, 0, 1):
        roof(p, 4, 6, 11, open_ends=True)
    p.line(-6, 10, 0, 6, 0, BEAM)
    pendant(p, 0, 9, 0)
    p.mark('gate', name, (0, 1, 0), 'cart', district='gates')
    doorway(p, name+'_lodge', 'gatehouse', 'gates', (12, 1, 6))
    p.mark('sight', name+'_walk', (0, 7, 0), 'bridge', district='gates')
    p.guard(name+'_patrol', 1, (2, 1, 5), (2, 1, -5), 'gates')


def entrances(p):
    for name, x, z, r in (('south', 0, 184, 0), ('east', 182, 0, 3),
                          ('west', -182, 0, 1), ('north', 0, -184, 2)):
        with p.here(x, grade(p.variant, z), z, r):
            gatehouse(p, name, name in ('south', 'east'))
    for z in (-266, -247, -229, -205, -162, -64, 64, 86, 104, 124, 144, 163, 200, 223, 241, 259, 276):
        for x in (-4, 4):
            with p.here(x, grade(p.variant, z), z):
                standard(p, 0, 0)
    for side in BOTH:
        for x in (68, 86, 104, 124, 144, 163, 202, 221, 240, 260, 276):
            for z in (-4, 4):
                standard(p, x*side, z)
    # Light a dotted route through each secondary intersection.
    for x in (-156, -115, -74, 74, 115, 156):
        for z in (-156, -126, -104, -86, -56, -29, -11, 11, 31, 52, 86, 104, 128, 156):
            with p.here(x, grade(p.variant, z), z):
                standard(p, 0, 0)
    for z in (-205, -158, -72, 72, 158, 205):
        for x in (-143, -127, -94, -60, -39, -20, 20, 39, 60, 94, 127, 143):
            with p.here(x, grade(p.variant, z), z):
                standard(p, 0, 0)
