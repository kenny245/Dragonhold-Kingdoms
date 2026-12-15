"""The herbarium, an inhabited map shop, in its own south-facing frame."""
from math import isqrt
from marches import bark, front, lamp, seq, stair


def ring(x, z):
    """Nearest whole radius, using integer arithmetic at a voxel centre."""
    return (isqrt(4 * (x*x + z*z)) + 1) // 2


def herbarium(p):
    # The two rings are structurally distinct. Outer daub rests on stone. The
    # narrower inner timber ring takes the rafters above the occupied perimeter.
    for x in seq(-10, 10):
        for z in seq(-10, 10):
            r = ring(x, z)
            if r > 10:
                continue
            if r >= 8:
                paving = 'gravel' if r == 9 else 'coarse_dirt'
                if abs(x) <= 1 and z > 0:
                    paving = bark('oak', 'x')
                if paving == 'gravel':
                    p.set(x, -1, z, 'cobblestone')
                p.set(x, 0, z, paving)
            elif r == 7:
                p.set(x, 0, z, 'cobblestone')
                p.set(x, 1, z, p.wall)
                p.post(x, z, 2, 4, p.wattle)
                if abs(x) in (2, 5) or abs(z) == 2:
                    p.post(x, z, 1, 4, bark('oak'))
                if max(abs(x), abs(z)) == 7 and min(abs(x), abs(z)) == 1:
                    p.set(x, 2, z, 'yellow_stained_glass')
            else:
                paving = 'oak_planks' if r in (2, 3) else p.plank
                p.set(x, 0, z, p.stone if r <= 1 else paving)
            if r > 9:
                continue
            # Lap each course over the one below, leave a raised eyebrow just
            # above the twin leaves of the door. A dark outer binding, pale
            # reed courses and an independently capped apex read from afar.
            top = 12 - r + int(z >= 7 and -2 <= x <= 1)
            rib = not x or not z or abs(x) == abs(z)
            p.set(x, top-1, z, 'dark_oak_wood' if rib or r == 8 else 'oak_planks')
            p.set(x, top, z, 'stripped_spruce_wood' if r in (1, 9) else 'stripped_oak_wood')
            if r in (4, 5):
                p.set(x, 7, z, 'dark_oak_wood')
    for x in (-1, 1):
        for z in (-1, 1):
            for a, b in ((x*2, z*4), (x*4, z*2)):
                p.set(a, 1, b, 'mossy_cobblestone')
                p.post(a, b, 2, 6, bark(p.beam))
    for x, side in ((-1, 'left'), (0, 'right')):
        for y, half in ((1, 'lower'), (2, 'upper')):
            p.set(x, y, 7, front('oak_door', 'north', 'half='+half+' hinge='+side))
    for x in (-2, 1):
        p.post(x, 7, 1, 4, bark(p.beam))
    p.line(-2, 3, 7, 1, 7, bark(p.beam, 'x'))
    p.set(0, 3, 8, lamp())
    p.set(0, 13, 0, 'dark_oak_slab')

    # No open fire or generic storage with a loot table. Visitors circulate
    # around the amber hearth. Reading to the east, sleep and work to the west.
    p.set(0, 0, 0, 'shroomlight')
    p.set(0, 1, 0, 'orange_stained_glass')
    for x in (-3, 3):
        p.post(x, 3, 4, 6, 'chain')
        p.set(x, 3, 3, lamp())
    p.fill(2, 1, -5, 3, 2, -5, 'bookshelf')
    p.line(3, 1, -1, 4, -1, 'oak_slab type=top')
    p.set(4, 2, -1, 'potted_fern')
    for x in (3, 4):
        p.set(x, 1, 1, stair('oak', 'south'))
    p.line(5, 1, 0, 5, 2, 'bookshelf')
    p.set(5, 2, 1, lamp(False))
    p.line(-2, 1, -3, 0, -3, 'oak_planks')
    p.line(-2, 2, -3, -1, -3, 'oak_fence')
    p.set(0, 2, -3, lamp(False))
    p.set(-1, 1, -5, front('green_bed', 'north', 'part=head'))
    p.set(-1, 1, -4, front('green_bed', 'north', 'part=foot'))
    p.set(-5, 1, -1, 'cartography_table')
    p.set(-5, 1, 1, 'bookshelf')
    p.set(-5, 2, 1, 'potted_azure_bluet')
    p.line(-3, 1, -1, -3, 1, 'stripped_oak_wood')
    p.set(-3, 2, -1, lamp(False))
    p.mark('door', 'herbarium', (0, 1, 7), 'map_room', district='herbs')
    p.home('leaf_mapper', 'cartographer', (-4, 1, -1), (-1, 1, -5), (-5, 1, -1), 'herbs')
    p.mark('shop', 'books', (-3, 1, 1), 'books', (-2, 1, 1), 'herbs')
