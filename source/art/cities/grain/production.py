"""Wheat in, flour out. The freight route stays open through the working buildings."""
from math import hypot
from marches import bark, front, lamp, slab, stair
from .joinery import (BEAM, BOTH, BRASS, CLOTH, DARK, FENCE, GILT, GLASS, LIGHT, LIME, OAK,
                      PLASTER, POST, STONE, TIE, counter, doorway, entry, find, flight,
                      flour, frame, home, pendant, pier, roof, sheaf, standard, table)


def scale(p, x, z):
    """Two suspended pans at the intake. No redstone or container inventory."""
    p.post(x, z, 1, 6, POST)
    p.line(x-4, 6, z, x+4, z, BEAM)
    p.set(x, 5, z+1, front('yellow_wall_banner', 'south'))
    for s in BOTH:
        p.post(x+s*3, z, 3, 5, 'chain')
        p.line(x+s*2, 2, z, x+s*4, z, slab('dark_oak', True))
        p.set(x+s*4, 3, z, BRASS if s == 1 else 'hay_block')


def old_granary(p):
    frame(p, 15, 24, 15, levels=2, tone='cut_sandstone')
    roof(p, 15, 24, 15, variant=1,
         dormers=[(s, z) for s in BOTH for z in (-15, 0, 15)])
    # The gallery surrounds a wagon aisle open to the roof.
    p.fill(-5, 5, -22, 5, 6, 22, None)
    for s in BOTH:
        p.line(s*6, 7, -22, s*6, 22, FENCE)
        p.line(-6, 7, s*23, 6, s*23, FENCE)
        with p.here(0, 0, 0, 0 if s == 1 else 2):
            entry(p, 24, half=4, height=6)
            # Bridge the sides without closing the grain route.
            p.line(-6, 6, 14, 6, 18, OAK)
            p.line(-6, 7, 14, 6, 14, FENCE)
            p.line(-6, 7, 18, 6, 18, FENCE)
            p.line(-6, 7, 15, 6, 17, None)
            p.line(0, 0, -23, 0, 23, GILT)
            for z in (-21, -13, -5, 3, 11, 19):
                pier(p, 6, z, 6)
                p.set(6, 2, z, 'chiseled_sandstone')
                pendant(p, 5, 4, z, 2)
                p.line(6, 13, z, 15, z, BEAM)
                pendant(p, 10, 10, z, 3)
            for z in (-20, -11, 4, 12):
                p.fill(10, 7, z, 13, 8+(z % 3), z+4, 'hay_block')
                p.line(10, 7, z+5, 13, z+5, FENCE)
    for x0, x1, starts in ((-14, -9, (-20, -12, -4, 4)), (9, 14, (-20, -12, 13))):
        for i, z in enumerate(starts):
            p.fill(x0, 1, z, x1, 2+i % 2, z+4, 'hay_block axis=x' if i % 2 else 'hay_block')
            p.fill(x0, 1, z-1, x1, 3, z-1, OAK)
            p.fill(x0+1, 1, z+1, x1-1, 4, z+3, 'hay_block')
    # Open the east stair from the inside of the weigh house.
    p.fill(9, 7, -1, 14, 12, 10, None)
    flight(p, 11, 7, width=3)
    scale(p, -10, 16)
    for x, y, z in ((9, 1, 20), (9, 1, 13), (10, 1, 8), (12, 7, -1),
                    (9, 7, -4), (8, 7, -11), (7, 7, -14), (-7, 7, -14)):
        flour(p, x, y, z)
    p.fill(-14, 7, -22, -7, 10, -13, None)
    p.fill(-14, 7, -13, -7, 10, -13, PLASTER)
    p.fill(-9, 7, -13, -8, 9, -13, None)
    p.fill(-14, 7, -22, -12, 9, -22, 'bookshelf')
    table(p, -13, -16, 4, 7)
    find(p, 'old_flour', 'rare', 'mill', -10, 7, -21)
    doorway(p, 'old_granary', 'granary', 'mill', (0, 1, 23))
    p.mark('delivery', 'grain_intake', (0, 1, 20), 'grain', district='mill')
    p.mark('sight', 'scale', (-6, 1, 18), 'weigh', district='mill')
    p.mark('sight', 'old_office', (-9, 7, -19), 'ledger', district='mill')
    p.guard('weigh_patrol', 2, (3, 1, 17), (3, 1, -18), 'mill')


def stables(p):
    """The inn opens onto this yard. Stall doors face a pair of roofed walks."""
    p.line(-18, 0, -21, 18, 21, 'coarse_dirt')
    p.line(-4, 0, -21, 4, 21, 'polished_andesite')
    for s in BOTH:
        with p.here(0, 0, 0, 0 if s == 1 else 2):
            p.fill(16, 1, -20, 16, 6, 20, PLASTER)
            p.line(16, 1, -20, 16, 20, LIME)
            for z in range(-20, 21, 5):
                for x in (6, 16):
                    pier(p, x, z, 7)
                p.line(6, 7, z, 16, z, BEAM)
                p.line(9, 1, z, 15, z, FENCE)
                p.line(9, 2, z, 15, z, FENCE)
                if z != 20:
                    p.line(9, 1, z+1, 9, z+2, FENCE)
                    p.set(15, 1, z+1, 'hay_block')
                    p.set(15, 1, z+2, 'water_cauldron level=3')
                    pendant(p, 7, 4, z, 3)
                    p.line(16, 3, z+1, 16, z+3, GLASS)
            p.line(6, 7, -20, 6, 20, TIE)
            p.line(16, 7, -20, 16, 20, TIE)
            with p.here(11, 0, 0):
                roof(p, 5, 20, 8, tile='spruce')
            p.line(-6, 7, 20, 6, 20, BEAM)
            p.line(-6, 8, 20, 6, 20, 'bricks')
            for x in (-4, 4):
                pendant(p, x, 6, 20)
    p.fill(-15, 1, -9, -5, 5, 5, None)
    p.line(-15, 0, -9, -6, 5, LIGHT)
    p.fill(-15, 1, -9, -6, 4, -9, OAK)
    p.fill(-15, 1, 5, -10, 4, 5, OAK)
    p.fill(-15, 1, -8, -15, 4, 4, PLASTER)
    p.line(-15, 5, -9, -6, 5, OAK)
    p.line(-15, 1, -5, -15, -1, 'bookshelf')
    home(p, 'ostler', 'leatherworker', 'yard', -10, -6)
    pendant(p, -11, 4, -4)
    counter(p, 'stable', 'stable', 'yard', -6, 2)
    doorway(p, 'stable', 'stable', 'yard', (0, 1, -19))
    p.mark('paddock', 'hand_over', (2, 1, 2), 'horse', district='yard')
    find(p, 'ostler', 'local', 'yard', 14, 1, 18, 'west')


def race(p, level):
    """Shallow millponds with stone end walls and timber bridges between each terrace."""
    for z in range(83, 251):
        y = level(z)
        p.line(-63, y, z, -55, z, STONE)
        p.line(-61, y-1, z, -57, z, 'clay')
        if z in (83, 250) or any(level(t) != y for t in (z-1, z+1)):
            continue
        bridge = any(abs(z-i) <= 3 for i in (116, 153, 184, 207, 243))
        p.line(-61, y, z, -57, z, bark('oak', 'x') if bridge else 'water')
        if bridge:
            continue
        if z % 12 == 0:
            with p.here(0, y, 0):
                standard(p, -55, z)
        if z % 9 == 0:
            p.set(-62, y+1, z, 'grass_block')
            p.set(-62, y+2, z, 'fern')


def watermill(p):
    frame(p, 11, 12, 13, levels=2)
    roof(p, 11, 12, 13, dormers=[(-1, -5), (-1, 4), (1, 0)])
    entry(p, 12, half=2, height=5)
    with p.here(0, 0, 0, 2):
        entry(p, 12, half=2, height=5)
    p.fill(-2, 5, -11, 2, 5, 11, None)
    doorway(p, 'millrace', 'mill', 'farms', (0, 1, 11))
    flight(p, 8, 7)
    for x in (-6, 4):
        p.line(x, 12, -12, x, 12, TIE)
        for z in (-7, 7):
            pendant(p, x, 4, z, 2)
            pendant(p, x, 10, z, 2)
    p.fill(-9, 1, -10, -6, 3, 3, 'hay_block')
    p.fill(-9, 7, -9, -6, 8, 1, 'hay_block axis=z')
    for x in (-9, -7, -5):
        flour(p, x, 7, 6)
        flour(p, x, 1, 6)
    p.line(5, 6, 0, 21, 0, BEAM)
    p.post(21, 0, 1, 7, POST)
    p.set(21, 8, 0, lamp(False))
    p.post(5, 0, 1, 11, POST)
    p.fill(3, 1, -2, 7, 1, 2, STONE)
    p.fill(4, 2, -1, 6, 2, 1, 'polished_andesite')
    for z in range(-6, 7):
        for j in range(-6, 7):
            distance = hypot(z, j)
            if 5.2 <= distance <= 6.4:
                p.line(16, j+6, z, 18, z, BEAM if (j*z) % 3 else OAK)
            elif distance < 5.2 and (not j or not z or abs(abs(j)-abs(z)) <= 1):
                p.set(17, j+6, z, DARK)
    for z in range(-3, 4):
        for x in range(-3, 4):
            if 2 <= hypot(x, z) < 3.5 or not x or not z:
                p.set(x+5, 8, z, BRASS if (x+z) % 2 else DARK)
    find(p, 'millrace', 'local', 'farms', -4, 7, -10)
    p.mark('sight', 'waterwheel', (13, 1, -8), 'wheel', district='farms')


def _rotor(p, y, z):
    # The four cloth sails lean into the same wind. Their tips clear the gallery.
    def blade(x, h, k, state):
        for _ in range(4):
            p.set(x, y+h, z+k, state)
            x, h = -h, x
    for a in range(1, 19):
        h = (a*2)//3
        blade(a, h, 0, BEAM)
        blade(a, h+1, 0, BEAM)
        if a > 4:
            for b in range(1, 5):
                blade(a, h-b, 0, CLOTH if a in (5, 17, 18) else 'white_wool')
            blade(a, h-4, 1, DARK)
            if a % 4 == 1:
                for b in range(1, 5):
                    blade(a, h-b, 1, FENCE)
    p.fill(-1, y-1, z-1, 1, y+1, z+1, DARK)
    p.set(0, y, z+2, BRASS)


def windmill(p, name, district, landmark=False):
    """Slightly tapered drum. Three seven-step flights turn around the central shaft."""
    def inside(x, z, r):
        return max(abs(x), abs(z)) <= r and abs(x)+abs(z) <= 2*r-4

    p.line(-13, 0, -13, 13, 13, STONE)
    for j, r in enumerate((10, 10, 9, 9)):
        y = j*7
        for x in range(-r, r+1):
            for z in range(-r, r+1):
                if not inside(x, z, r):
                    continue
                p.set(x, y, z, OAK if j else LIME)
                if inside(x, z, r-1):
                    continue
                stone = not j or x % 5 == 0 and z % 5 == 0
                p.post(x, z, y+1, y+6, LIME if stone else PLASTER)
                p.set(x, y, z, STONE if j == 0 else DARK)
                if j != 3 and (abs(x) in (2, 3) or abs(z) in (2, 3)):
                    p.post(x, z, y+2, y+4, GLASS)
        for rot in range(4):
            with p.here(0, y, 0, rot):
                p.line(-4, 6, 4, 4, 4, BEAM)
                pendant(p, 0, 4, 4, 2)
    for x in range(-12, 13):
        for z in range(-12, 13):
            if inside(x, z, 12) and not inside(x, z, 9):
                p.set(x, 21, z, OAK)
                if not inside(x, z, 11):
                    p.set(x, 22, z, FENCE)
    for rot in range(4):
        with p.here(0, 21, 0, rot):
            entry(p, 9, half=1, canopy=False)
            for x in (-5, 5):
                for j in range(3):
                    p.post(x, 12-j, -j-1, -1, DARK)
                    p.set(x, -j-1, 12-j, stair('dark_oak', 'north', True))
                p.set(x, 2, 12, lamp(False))
    p.post(0, 0, 1, 31, POST)
    for y in (1, 8, 15, 22):
        for i in range(-2, 3):
            for j in range(-2, 3):
                if 0 < i*i+j*j <= 5:
                    p.set(i, y, j, 'polished_andesite' if y in (1, 22) else DARK)
                    if (i+j) % 2:
                        p.set(i, y+1, j, slab('stone_brick'))
    for i in range(3):
        with p.here(0, 7*i, 0, -i):
            flight(p, 5, 3, width=2, rise=7)
            p.fill(-6, 1, -2, -5, 2, 2, 'hay_block')
            flour(p, -4, 1, 3)
    entry(p, 10, half=1)
    for j in range(14):
        r = max(0, 11-round(j*.86))
        for x in range(-r, r+1):
            for z in range(-r, r+1):
                d = hypot(x, z)
                if r-1.1 <= d <= r+.7 or not j and d < r:
                    p.set(x, 28+j, z, DARK if not x or not z else 'bricks')
    p.post(0, 0, 41, 43, FENCE)
    p.set(0, 44, 0, 'lightning_rod')
    p.line(0, 28, 0, 0, 14, TIE)
    # A sail projects beyond the pad. Keep its ground at field level under all turns.
    for x in range(-18, 19):
        for z in (14, 15, 16):
            if p.get(x, 0, z) == 'air':
                p.set(x, 0, z, 'grass_block')
    _rotor(p, 28, 14)
    doorway(p, name, 'windmill', district, (0, 1, 9))
    p.mark('landmark' if landmark else 'sight', name+'_gallery', (-11, 22, 0), 'windmill', district=district)
    if landmark:
        find(p, name, 'explore', district, -3, 22, -6, 'east')
