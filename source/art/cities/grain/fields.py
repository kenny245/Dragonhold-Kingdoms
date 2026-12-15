"""Crop strips, the mill meadows, roadside yards and two additive capital works."""
from marches import bark, lamp, slab, stair
from .houses import cottage, tree, works
from .joinery import (BEAM, BOTH, BRASS, DARK, FENCE, LIGHT, LIME, OAK, POST, STONE, TIE,
                      arch, flour, pendant, pier, roof, stall, standard, table)
from .streets import grade, path


def strip(p, x, z, n, crop='wheat'):
    """A nine-block irrigated strip with solid banks, crossing boards and dry ends."""
    last = z+n-1
    for j in range(z, last+1):
        for i in range(-4, 5):
            if j == z or j == last:
                p.set(x+i, 0, j, bark('oak', 'x'))
            elif abs(i) == 4:
                p.set(x+i, 0, j, bark('oak', 'z'))
            elif i == 0:
                p.set(x, -1, j, 'clay')
                p.set(x, 0, j, 'water' if (j-z) % 7 else OAK)
            else:
                p.set(x+i, 0, j, 'farmland moisture=7')
                p.set(x+i, 1, j, crop+' age=7')
    for i in (-4, 4):
        for j in (z, last):
            p.set(x+i, 1, j, FENCE)
    p.set(x-4, 2, z, lamp(False))


def enclosure(p, side):
    """Short lengths of old rampart flank each gate, with arches over the field lanes."""
    with p.here(0, 0, 0, side):
        for s in BOTH:
            for x1, x2 in ((19, 43), (57, 67), (77, 106), (120, 143)):
                if not side and x1 == 57 and s < 0:
                    continue  # open water channel on the approach to the weigh house
                if side % 2 and x1 == 77:
                    x1 = 81
                z = 182 if side % 2 else 184
                y = grade(p.variant, p.at(s*x1, 0, z)[2])
                for x in range(x1, x2+1):
                    p.line(x*s, y, z-3, x*s, z+3, 'grass_block')
                    p.post(x*s, z, y+1, y+4, LIME)
                    p.set(x*s, y+5, z, 'bricks' if x % 2 == 0 else slab('brick'))
                    if x in (x1, x2) or x % 6 == 0:
                        for m in (-1, 1):
                            p.post(x*s, z+m, y+1, y+4, 'cut_sandstone')
                            p.set(x*s, y+5, z+m, stair('brick', 'north' if m > 0 else 'south'))
                        p.set(x*s, y+6, z, 'bricks')
                        if x in (x1, x2):
                            p.set(x*s, y+7, z, lamp(False))


def parcel(p, stage, x, y, z):
    """A laid yard now. The future building has no changes at or below the ground."""
    with p.here(x, y, z):
        p.line(-10, 0, -9, 10, 9, STONE)
        for s in BOTH:
            standard(p, s*10, 9)
            p.line(s*10, 1, -9, s*10, 8, FENCE)
        with p.extension(stage):
            if stage == 1:
                p.mark('extension', 'grain_shed', (0, 1, 8), 'industry', district='farms')
                for i in (-7, 7):
                    for j in (-6, 0, 6):
                        pier(p, i, j, 7)
                        p.line(i, 7, -6, i, 6, TIE)
                        p.line(-7, 7, j, 7, j, BEAM)
                        pendant(p, i//2, 5, j, 2)
                roof(p, 7, 6, 8, open_ends=True)
                p.fill(-6, 1, -5, -3, 2, 5, 'hay_block')
                p.fill(-5, 3, -4, -4, 3, 2, 'hay_block')
                p.line(3, 1, 3, 6, 3, DARK)
                flour(p, 4, 2, 3)
                p.set(6, 2, 3, lamp(False))
                p.fill(3, 1, -5, 6, 2, -1, 'hay_block axis=z')
            else:
                p.mark('extension', 'post_house', (0, 1, 8), 'service', district='east_fields')
                for j in (-6, 0, 6):
                    arch(p, -8, 0, j)
                    arch(p, 0, 8, j)
                    for i in (-4, 4):
                        pendant(p, i, 4, j, 2)
                p.line(-8, 6, -6, 8, 6, OAK)
                roof(p, 8, 6, 7, tile='spruce')
                p.fill(-8, 1, -5, -8, 4, 5, 'bookshelf')
                table(p, -6, 2, 4)
                p.line(6, 1, -5, 6, 5, FENCE)
                p.set(7, 1, 4, 'water_cauldron level=3')
                p.set(7, 1, -3, 'hay_block')
                p.set(7, 1, -2, 'hay_block')


def outskirts(p, y):
    for side in range(4):
        enclosure(p, side)
    for s in BOTH:
        # Roadside yards stop short of the long strips beyond them.
        path(p, s*251-17, -41, s*251+17, 41)
        with p.here(s*251, 0, -24):
            works(p, 'east_post' if s > 0 else 'west_post', 'east_fields' if s > 0 else 'orchards',
                  'wood' if s > 0 else 'bake', 2 if s > 0 else 1, lodger=False)
        with p.here(s*251, 0, 24, 2):
            cottage(p, 'road_'+('east' if s > 0 else 'west'),
                    'east_fields' if s > 0 else 'orchards', 'farmer', 3 if s > 0 else 1,
                    w=10, d=10)
        for j in range(4):
            with p.here(s*(184+j*11), 0, -61):
                p.line(-5, 0, -8, 5, 16, 'grass_block')
                tree(p, 0, -5, j)
                tree(p, -1, 6, j+3)
                tree(p, 1, 13, j+4)
        for j in range(5):
            with p.here(s*(183+j*11), y(139), 139):
                p.line(-5, 0, -12, 5, 13, 'grass_block')
                tree(p, 0, -8, j)
                tree(p, -1, 5, j+1)
        for z in (-205, 205):
            for a in (84, 97, 126, 139):
                with p.here(s*a, y(z), z):
                    p.line(-6, 0, -4, 6, 4, 'grass_block')
                    tree(p, 0, -1 if z < 0 else 1, a)
        for x in (66, 90, 113, 136):
            with p.here(s*x, y(-232), -232):
                strip(p, 0, -12-(x % 7), 26+(x % 7), 'wheat' if x != 90 else 'carrots')
        # The western mill and the eastern one are on opposite terraces.
        for x in (191, 201, 211, 221, 231, 241, 251):
            if s < 0 or x != 211:
                with p.here(x*s, 0, 0):
                    strip(p, 0, 46, 25-x % 5)
        for x in (187, 197, 207, 217, 227, 237, 247):
            if s < 0 and x > 203:
                continue
            with p.here(s*x, y(-94), -107):
                strip(p, 0, -19, 40-x % 5)
    for s in BOTH:
        # The field spurs touch the existing roads. The strips either side stay dry.
        path(p, min(174*s, 258*s), 42, max(174*s, 258*s), 45)
        path(p, min(174*s, 258*s), 5, max(174*s, 258*s), 7)
        path(p, 172*s-2, 7, 172*s+2, 43)
        path(p, min(176*s, 250*s), -43, max(176*s, 250*s), -41)
        path(p, 172*s-2, -43, 172*s+2, -4)
        path(p, min(51*s, 145*s), -219, max(51*s, 145*s), -216)
        for a in (64, 89, 115, 136):
            path(p, a*s-2, -216, a*s+2, -210)
    path(p, -161, 214, -124, 216)
    path(p, -137, 208, -133, 215)
    path(p, 61, 214, 93, 216)
    path(p, 74, 209, 78, 215)
    path(p, -124, 211, -96, 237)
    path(p, -58, -271, 50, -216)
    path(p, -55, 216, 52, 274)
    path(p, 215, -32, 236, -5)
    for s in BOTH:
        with p.here(s*10, y(236), 236):
            strip(p, 0, 0, 35)
        with p.here(s*10, y(-232), -232):
            strip(p, 0, -34, 35)
    parcel(p, 1, -108, y(224), 224)
    parcel(p, 2, 226, 0, -20)
    for x, z, name, r in ((-26, -247, 'north_croft', 0), (30, 250, 'south_croft', 2)):
        with p.here(x, y(z), z, r):
            cottage(p, name, 'farms', 'farmer', int(z > 0), w=10, d=9)
    for x, z, name, r in ((25, -250, 'north_barn', 0), (-34, 255, 'south_barn', 2)):
        with p.here(x, y(z), z, r):
            works(p, name, 'farms', 'bake' if r else 'wood', 1, lodger=False,
                  loot='local' if r == 0 else None)
    for s in BOTH:
        for j in range(3):
            with p.here(s*(66+j*11) if s > 0 else -133-j*11, y(238), 235):
                strip(p, 0, -18, 35-j*3)
        for x in (16, 37):
            with p.here(s*x, y(-227), -227):
                stall(p, 0, 0, 0, 'orange' if x == 16 else 'green', 'hay_block')
            with p.here(s*x, y(225), 225):
                stall(p, 0, 0, 2, 'yellow', 'hay_block')
    p.mark('landmark', 'north_yard', (0, y(-227)+1, -227), 'fair', district='farms')
    p.mark('delivery', 'field_dock', (0, y(225)+1, 225), 'wheat', district='farms')
    p.guard('orchard_patrol', 2, (-252, 1, 1), (-215, 1, 1), 'orchards')
