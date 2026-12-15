"""The north terrace. Petitioners, clerks and the ruler share the same paved court."""
from marches import front, lamp, slab, stair
from .houses import tree, trough
from .joinery import (BOTH, BEAM, BRASS, CLOTH, DARK, FENCE, GILT, GLASS, LIGHT, LIME, OAK,
                      PLASTER, POST, STONE, TIE, arch, doorway, entry, find, flight, flue,
                      frame, oven, pendant, pier, roof, sheaf, table)


def throne_hall(p):
    frame(p, 17, 18, 19, tone=LIME, levels=3)
    roof(p, 17, 18, 19, dormers=[(s, z) for s in BOTH for z in (-10, 0, 10)])
    # A full-height nave between the two raised public galleries.
    p.fill(-16, 5, -17, 16, 12, 17, None)
    p.line(-16, 0, -17, 16, 17, 'polished_andesite')
    p.line(-3, 0, -17, 3, 17, STONE)
    for x in (-7, -4, 4, 7):
        p.line(x, 0, -14, x, 18, GILT if abs(x) == 4 else LIME)
    for s in BOTH:
        with p.here(0, 0, 0, 0 if s == 1 else 2):
            p.line(10, 7, -17, 16, 17, OAK)
            p.line(10, 8, -17, 10, 17, FENCE)
            for z in range(-16, 17, 8):
                pier(p, 10, z, 18)
                p.line(10, 6, z, 17, z, BEAM)
                p.line(10, 16, z, 17, z, BEAM)
                p.line(0, 18, z, 17, z, BEAM)
                p.post(10, z, 1, 3, 'cut_sandstone')
                p.set(9, 9, z, front('yellow_wall_banner', 'west'))
                p.set(9, 16, z, stair('dark_oak', 'east', True))
                p.set(9, 17, z, DARK)
                p.line(10, 17, z, 10, 16, TIE)
                pendant(p, 12, 11, z, 5)
                if z != 8:
                    pendant(p, 11, 4, z, 2)
                if abs(z) <= 8:
                    p.line(2, 10, z, 6, z, BEAM)
                    p.post(4, z, 11, 17, 'chain')
                    for x in (2, 4, 6):
                        pendant(p, x, 9, z)
            for z in (-7, -4, -1, 2, 5):
                p.line(5, 1, z, 8, z, stair('oak', 'east'))
                p.set(9, 1, z, OAK)
                p.set(9, 2, z, lamp(False))
            p.fill(13, 8, -16, 15, 10, -16, 'bookshelf')
            table(p, 12, -9, 4, 8)
            flight(p, 13, 13, width=3, rise=7)
            if s < 0:
                p.fill(-4, 1, 18, 4, 10, 18, DARK)
                sheaf(p, 0, 4, 17, 'shroomlight')
                continue
            entry(p, 18, half=3, height=6)
            for x in (-13, 13):
                pier(p, x, 21, 9, False)
                p.line(x, 9, 18, x, 21, TIE)
            p.line(-13, 9, 21, 13, 21, BEAM)
            p.line(-13, 10, 18, 13, 21, 'bricks')
            for a in (-13, -5, 5):
                arch(p, a, a+8 if a != -5 else 5, 21, 8)
            p.fill(-3, 11, 19, 3, 17, 19, DARK)
            sheaf(p, 0, 11, 20)
    # Raised small dais, with an unobstructed 5 x 5 stone audience patch in front.
    p.line(-5, 1, -17, 5, -13, LIME)
    p.line(-4, 1, -12, 4, -12, stair('smooth_sandstone', 'north'))
    p.line(-1, 2, -15, 1, -15, stair('dark_oak', 'north'))
    p.fill(-1, 2, -16, 1, 6, -16, 'red_wool')
    for x in (-2, 2):
        p.post(x, -15, 2, 6, POST)
        p.set(x, 7, -15, BRASS)
        p.set(x, 2, -14, DARK)
        p.set(x, 3, -14, lamp(False))
    p.line(-2, 6, -15, 2, -15, BEAM)
    p.set(0, 6, -14, front('yellow_wall_banner', 'south'))
    doorway(p, 'audience', 'court', 'court', (0, 1, 17))
    p.mark('court', 'petition', (0, 1, -6), 'court', district='court')
    p.mark('relief', 'alms', (-6, 1, 12), 'alms', district='court')
    p.mark('sight', 'public_gallery', (13, 8, -4), 'audience', district='court')
    p.guard('court_guard', 0, (3, 1, 15), (3, 1, -8), 'court')


def crown(p):
    """Public registry, muniment store, treasury, solar, and the four-sided lookout."""
    p.line(-15, 0, -15, 15, 15, STONE)
    for j in range(5):
        y = 8*j
        p.line(-12, y, -12, 12, 12, OAK if j else 'polished_andesite')
        for i in range(4):
            with p.here(0, y, 0, i):
                p.fill(-12, 1, 12, 12, 7, 12, 'sandstone' if j < 2 else LIME)
                p.line(-13, 7, 13, 13, 13, 'cut_sandstone')
                p.line(-12, 8, 12, 12, 12, STONE)
                p.line(-12, 7, 5, 12, 5, BEAM)
                pendant(p, 0, 5, 5, 2)
                for x in (-12, -6, 0, 6, 12):
                    p.post(x, 13, 1, 7, 'cut_sandstone' if j % 2 == 0 else STONE)
                    p.set(x, 6, 14, stair('smooth_sandstone', 'north', True))
                    p.set(x, 7, 14, 'chiseled_sandstone')
                for x in (-9, -3, 3, 9):
                    p.fill(x-1, 2, 12, x+1, 5, 12, GLASS)
                    p.post(x, 12, 2, 5, POST)
                    p.line(x-1, 1, 13, x+1, 13, LIME)
                    p.set(x, 6, 12, 'chiseled_sandstone')
                if j == 3:
                    p.fill(-3, 1, 13, 3, 7, 13, DARK)
                    sheaf(p, 0, 1, 14, 'shroomlight')
                if not j:
                    entry(p, 12, half=2, height=5)
        with p.here(0, y, 0, -j):
            p.fill(-10, 1, -6, -9, 4, 6, 'bookshelf' if j < 3 else DARK)
            if j in (0, 2, 4):
                table(p, -4, -2, 9, 1, 'green' if j == 4 else 'red')
                table(p, -4, 2, 9)
            else:
                for x in (-4, 0, 4):
                    p.fill(x, 1, -4, x, 4, 4, 'bookshelf' if j == 1 else OAK)
                    p.set(x, 2, 5, front('yellow_wall_banner', 'south'))
            p.mark('sight', 'crown_floor_'+str(j), (-6, 1, 2),
                   ('registry', 'records', 'treasury', 'hall', 'solar')[j], district='court')
    with p.here(0, 40, 0):
        p.line(-15, 0, -15, 15, 15, LIME)
        for i in range(4):
            with p.here(0, 0, 0, i):
                p.line(-15, 1, 15, 15, 15, FENCE)
                for x in range(-15, 16, 5):
                    p.set(x, 1, 15, STONE)
                    p.set(x, 2, 15, lamp(False))
                for a in (-12, -6, 0, 6):
                    arch(p, a, a+6, 12, 7)
                p.line(-13, 7, 13, 13, 13, BEAM)
                p.line(-13, 6, 13, 13, 13, stair('smooth_sandstone', 'north', True))
                for x in (-12, 12):
                    p.post(x, 12, 7, 11, STONE)
                    p.line(x-1, 11, 11, x+1, 13, 'bricks')
                    p.set(x, 12, 12, BRASS)
                    p.set(x, 13, 12, 'lightning_rod')
        p.line(-12, 7, -12, 12, 12, 'bricks')
        for k in range(12):
            r = 13-k
            for i in range(4):
                with p.here(0, 0, 0, i):
                    p.line(-r, k+8, r, r, r, stair('brick', 'north'))
                    p.line(-r, k+7, r, r, r, 'bricks')
                    p.set(0, k+8, r, stair('dark_oak', 'north'))
                    p.set(-r, k+8, r, DARK)
        p.fill(-1, 19, -1, 1, 20, 1, BRASS)
        p.post(0, 0, 21, 27, FENCE)
        p.line(1, 27, 0, 7, 0, CLOTH)
        p.line(1, 26, 0, 6, 0, 'white_wool')
        p.line(1, 25, 0, 7, 0, CLOTH)
        p.set(0, 28, 0, 'lightning_rod')
        find(p, 'lookout', 'explore', 'court', -10, 1, -10)
        p.mark('landmark', 'royal_sheaf', (0, 1, 14), 'crown', district='court')
    for j in range(5):
        with p.here(0, 8*j, 0, -j):
            flight(p, 7, 4, width=3, rise=8)
    doorway(p, 'registry', 'lookout', 'court', (0, 1, 10))


def wing(p, archive):
    frame(p, 11, 21, 14, levels=2, tone=LIME if archive else PLASTER, variant=int(archive))
    top = roof(p, 11, 21, 14, tile='spruce' if archive else 'brick',
               dormers=[(-1 if archive else 1, z) for z in (-12, -2, 9)])
    entry(p, 21, half=2)
    with p.here(0, 0, 0, 2):
        entry(p, 21)
    flight(p, 8, 8)
    for z in (-16, -9, -2, 5, 12, 18):
        p.line(-11, 12, z, 11, z, BEAM)
        for x in (-5, 4):
            pendant(p, x, 4, z, 2)
            pendant(p, x, 10, z, 2)
    for z in (-17, -11, -5, 1, 7, 13):
        if archive:
            p.fill(-10, 1, z, -5, 4, z, 'bookshelf')
            p.fill(-10, 7, z, -5, 9, z, 'bookshelf')
            p.set(-4, 3, z, front('wall_torch', 'east'))
        elif z < -10:
            oven(p, -7, z)
            flue(p, -7, z-1, top)
        else:
            table(p, -9, z, 6)
        table(p, 2, z, 5, 7)
        if z < 0 or z == 13:
            table(p, 2, z, 5)
    if not archive:
        p.fill(-10, 7, -5, -6, 8, 13, 'hay_block')
    name = 'archive' if archive else 'kitchen'
    doorway(p, name, name, 'court', (0, 1, 19))
    p.mark('sight', name+'_up', (1, 7, -9), name, district='court')
    if archive:
        find(p, 'archive', 'explore', 'court', -9, 7, -19)


def royal_quarter(p, y):
    with p.here(0, y, -104):
        throne_hall(p)
    with p.here(0, y, -139):
        crown(p)
    with p.here(0, y, -104):
        # A processional path flanked by herb beds and narrow reflecting tanks.
        p.line(-4, 0, 19, 4, 25, 'polished_andesite')
        for s in BOTH:
            p.line(23*s, 0, -46, 23*s, 22, LIME)
            for z in (-42, -29, -16, -3, 10):
                p.line(23*s, 0, z, 23*s, z+4, 'polished_andesite')
                for k in range(3):
                    p.set(23*s, 0, z+k, BRASS)
                p.line(22*s, 0, z+1, 24*s, z+1, BRASS)
            for x in (15, 27, 48, 64):
                tree(p, x*s, 22, x+3)
            for x in (10, 53):
                trough(p, x*s-2, 23, 5)
            with p.here(38*s, 0, -40):
                p.line(-9, 0, -6, 9, 6, 'cut_sandstone')
                p.line(-8, 0, -5, 8, 5, 'water')
                p.line(-1, 0, -5, 1, 5, 'polished_andesite')
                p.line(-8, -1, -5, 8, 5, 'clay')
                for x in (-9, 9):
                    for z in (-6, 6):
                        p.post(x, z, 1, 3, LIME)
                        p.set(x, 4, z, lamp(False))
    for s in BOTH:
        with p.here(s*38, y, -111):
            wing(p, s < 0)
        with p.here(s*57, y, -116):
            for i in range(-4, 4):
                with p.here(0, 0, 8*i, 1):
                    arch(p, 0, 8, 0)
                    p.line(0, 6, -3, 8, 3, LIME)
                    pendant(p, 4, 4, 0, 2)
            p.line(-3, 7, -32, -3, 32, stair('brick', 'east'))
            p.line(3, 7, -32, 3, 32, stair('brick', 'west'))
            p.line(-2, 7, -32, 2, 32, 'bricks')
            p.line(0, 8, -32, 0, 32, slab('brick'))
