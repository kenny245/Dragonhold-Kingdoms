"""Six additive stages. Keep the inherited cabin, crop, quarry and patrol coordinates."""
from marches import bark, front, lamp, slab
from .masonry import (GLASS, INDIGO, LAMP, MAGENTA, QUARTZ, TURQUOISE, VIOLET, WOOD, arch, cache,
                      lightwell, pier)
from .portal import DARK, SIDES, rosette


def field_desks(p):
    p.rank = 1
    cache(p, 'roll_case', 'bell_camp', 'supply', -8, 1, 0, 'east')
    # Two open aisles between the old tents and the new writing benches.
    for s in SIDES:
        p.line(8*s, 1, -4, 8*s, -2, WOOD)
        p.set(8*s, 2, -3, lamp(False))
        p.set(8*s, 2, -2, 'bookshelf')
        for z in (-4, -1):
            p.post(8*s, z, 1, 4, bark('spruce'))
            p.line(7*s, 4, z, 9*s, z, bark('spruce', 'x'))
        p.line(7*s, 5, -5, 9*s, -1, INDIGO)
        p.line(8*s, 5, -5, 8*s, -1, GLASS)
    p.rank = 2
    p.line(-18, 0, 6, -18, 17, QUARTZ)
    p.line(-18, 0, 17, -6, 17, QUARTZ)
    # Keep the crosswalk at z=5 clear. The farmhouse entrance faces the grain.
    cache(p, 'dried_leaf', 'bell_farm', 'local', -12, 1, 4, 'east')
    for x in (-17, -13):
        p.post(x, 4, 1, 4, bark('spruce'))
    p.line(-17, 5, 4, -13, 4, bark('spruce', 'x'))
    p.fill(-16, 3, 4, -14, 4, 4, 'white_wool')
    p.rank = 3
    # At phase 5 the gate buttress closes the short approach to the quarry
    # at x=8. The outside path remains on authored ground through phase 6.
    p.line(18, 0, 6, 18, 18, QUARTZ)
    # Keep all of z=18 free for quarry work, including the approach from the west.
    p.line(11, 0, 19, 16, 19, QUARTZ)
    for x in (11, 16):
        pier(p, x, 19, 6)
    p.line(11, 6, 19, 16, 19, bark('dark_oak', 'x'))
    p.line(12, 5, 19, 15, 19, 'white_wool')
    p.line(12, 4, 19, 15, 19, 'white_wool')
    p.set(12, 5, 19, LAMP)


def book_awnings(p):
    p.rank = 4
    for x, profile in ((-7, 'books'), (7, 'market')):
        # The original timber counter and its customer floor are already present.
        p.mark('shop', 'charter_'+profile, (x, 1, 3), profile, (x, 1, 4), 'bell_camp')
        s = -1 if x < 0 else 1
        for a in (3, 9):
            for z in (1, 3):
                p.post(s*a, z, 5, 7, QUARTZ)
                p.set(s*a, 6, z, TURQUOISE)
        p.line(s*3, 8, 1, s*9, 3, INDIGO)
        for a in range(4, 9):
            p.set(s*a, 8, 2, GLASS if a%2 else MAGENTA)
        p.set(x, 7, 3, LAMP)
        p.line(s*3, 9, 3, s*9, 3, slab('dark_prismarine'))


def crown_gate(p):
    p.rank = 5
    p.line(-5, 0, 28, 5, 28, QUARTZ)
    arch(p, 0, 28, 5, 16, trim=VIOLET)
    p.fill(-5, 17, 28, 5, 21, 28, INDIGO)
    rosette(p, 0, 19, 28)
    p.line(-5, 22, 28, 5, 28, slab('dark_prismarine'))
    for x in (-5, 5):
        p.post(x, 28, 17, 21, QUARTZ)
        p.set(x, 4, 28, LAMP)
    # Two beam ends sit on top of the existing arch shoulders, not inside them.
    p.line(-2, 18, 25, 2, 27, 'bricks')
    for x in (-2, 2):
        p.post(x, 26, 16, 17, QUARTZ)
    p.rank = 6
    p.line(-2, 18, 20, 2, 24, QUARTZ)
    for z in (20, 24):
        for x in (-2, 2):
            p.post(x, z, 19, 25, QUARTZ)
            p.set(x, 22, z, TURQUOISE)
        p.line(-2, 25, z, 2, z, bark('dark_oak', 'x'))
    for z in (20, 24):
        p.post(0, z, 16, 17, 'bricks')
    p.line(-2, 26, 20, 2, 24, DARK)
    p.line(0, 24, 20, 0, 24, bark('spruce', 'z'))
    p.set(0, 23, 22, 'chain')
    p.set(0, 21, 22, front('bell', 'south', 'attachment=ceiling'))
    p.set(0, 22, 22, WOOD)
    lightwell(p, 0, 22, 26, 2)
    cache(p, 'charter_almanac', 'bell_camp', 'explore', -6, 1, -18, 'east')


def border(p):
    field_desks(p)
    book_awnings(p)
    crown_gate(p)
