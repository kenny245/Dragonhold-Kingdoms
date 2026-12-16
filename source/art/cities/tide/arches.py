"""Bridge, twin gate and through-house shared with the isolated study."""
from marches import bark, front, lamp, stair


def bridge(p, key='bridge_crown'):
    """Open through the middle for boats, through both flanks for carts."""
    p.slabbox(-13, -3, 13, 3, 6, p.stone)
    p.line(-13, 6, 0, 13, 0, 'cut_sandstone')
    for side in (-1, 1):
        for z in (-3, 3):
            p.post(7*side, z, 1, 5, p.stone)
            for x, underside in ((6,3), (5,4), (4,5)):
                p.post(x*side, z, underside, 5, 'cut_sandstone')
            p.line(0, 5, z, 3*side, z, 'waxed_oxidized_cut_copper')
            p.line(0, 7, z, 13*side, z, 'sandstone_wall')
            p.set(7*side, 7, z, p.stone)
            p.set(7*side, 8, z, lamp(False))
        for x in range(14, 20):
            y = 20-x
            if y > 1:
                p.fill(side*x, 1, -3, side*x, y-1, 3, p.wall)
            p.line(side*x, y, -2, side*x, 2,
                   stair('smooth_sandstone', 'east' if side < 0 else 'west'))
            for z in (-3, 3):
                p.post(side*x, z, y, y+1, 'cut_sandstone')
    p.mark('sight', key, (0,7,0), 'crossing', district='scales')


def gate(p, west='south', east='east_bank'):
    """Twin bank portals flank the central water or cart arch."""
    for z in (-2, 2):
        for side in (-1,1):
            p.fill(7*side, 1, z, 8*side, 10, z, p.stone)
            p.fill(14*side, 1, z, 15*side, 10, z, p.stone)
            p.line(9*side, 6, z, 13*side, z, bark(p.beam, 'x'))
            p.line(8*side, 7, z, 14*side, z, 'cut_sandstone')
            p.line(8*side, 10, z, 14*side, z, 'waxed_oxidized_cut_copper')
            for x, y in ((6,5), (5,6), (4,7), (3,8)):
                p.post(x*side, z, y, 10, p.stone)
        p.fill(-2, 8, z, 2, 10, z, p.stone)
        p.set(0, 9, z, 'sea_lantern')
    for x in (-15, -7, 7, 15):
        p.line(x, 6, -2, x, 2, bark(p.beam, 'z'))
        p.line(x, 10, -2, x, 2, 'waxed_cut_copper')
        p.set(x, 5, 0, lamp())
    for z in range(-3, 4):
        h = 14-abs(z)
        p.line(-16, h, z, 16, z, 'waxed_oxidized_cut_copper')
        if z:
            p.line(-15, h, z+(1 if z < 0 else -1), 15, z+(1 if z < 0 else -1),
                   bark(p.beam, 'x'))
    p.mark('gate', west, (-11,1,0), 'road', district='sound')
    p.mark('gate', east, (11,1,0), 'road', district='sound')


def merchant_house(p, district='scales', shop=None):
    """East portico, west land door, a workroom over the weighing counter."""
    timber = bark(p.beam)
    p.slabbox(-10, -9, 12, 9, 0, 'cut_sandstone')
    for y in range(1, 12):
        p.band(10, 9, y, p.wall if y < 6 else p.wattle)
    p.slabbox(-10, -9, 12, 9, 6, p.plank)
    p.slabbox(-10, -9, 12, 9, 12, p.plank)
    for x in (-10, 10, 12):
        for z in (-9, -3, 3, 9):
            p.post(x, z, 1, 11, p.stone if x == 12 else timber)
            p.set(x, 6, z, 'waxed_cut_copper')
        p.line(x, 6, -9, x, 9, bark(p.beam, 'z'))
        p.line(x, 12, -9, x, 9, bark(p.beam, 'z'))
    for x in (-10, 10):
        p.fill(x, 1, -2, x, 5, 2, None)
        for z in (-6, 6):
            p.fill(x, 2, z-1, x, 4, z+1, p.pane)
        for z in (-7, -5, -1, 1, 5, 7):
            p.post(x, z, 8, 10, p.pane)
            p.set(x, 11, z, 'waxed_cut_copper')
    for z in (-9, 9):
        p.line(-10, 6, z, 12, z, bark(p.beam, 'x'))
        for x in (-6, 0, 6):
            p.fill(x-1, 2, z, x+1, 4, z, p.pane)
            p.fill(x-1, 8, z, x+1, 10, z, p.pane)
    # Upper loggia above the three unloading arches. No ledges in the main lane.
    p.fill(10, 7, -1, 10, 10, 1, None)
    p.line(12, 7, -9, 12, 9, 'dark_oak_fence')
    for z in (-9, 9):
        p.line(10, 7, z, 12, z, 'dark_oak_fence')
        p.set(12, 7, z, p.stone)
    for z in (-6, 0, 6):
        for offset, side in ((-2,'north'), (2,'south')):
            if z:
                p.set(12, 5, z+offset, stair('smooth_sandstone', side, True))
            p.set(12, 11, z+offset, stair('smooth_sandstone', side, True))
        p.set(11, 5, z or 3, lamp())
    for y in range(13, 19):
        half = 10-2*(y-13)
        if half:
            with p.here(1, 0, 0):
                p.band(half+2, half, y, 'waxed_oxidized_cut_copper' if y == 13 else 'bricks')
                p.band(half+1, half-1, y, 'bricks')
                p.band(half, half-2, y, 'bricks')
        else:
            p.line(-1, y, 0, 3, 0, 'waxed_cut_copper')

    # Leave the central five-block freight aisle clear from threshold to threshold.
    for z in (-3, 3):
        for x in (-8, -1, 8):
            p.post(x, z, 1, 5, timber)
        p.line(-9, 5, z, 9, z, bark(p.beam, 'x'))
    for x in (-5, 4):
        for z in (-5, 5):
            p.set(x, 5, z, lamp())
            p.set(x, 11, z, lamp())
    for x in (-8, -6, -4):
        p.fill(x, 1, -8, x+1, 2 if x != -6 else 3, -6, 'hay_block')
    p.line(3, 1, -3, 6, -3, p.plank)
    p.set(5, 1, -3, 'waxed_cut_copper')
    p.set(3, 2, -3, 'light_weighted_pressure_plate')
    if shop:
        p.mark('shop', shop, (5,1,-3), 'market', (5,1,-2), district)
    p.mark('delivery', 'unload', (9,1,0), 'fish', district=district)
    p.mark('door', 'warehouse', (-9,1,0), 'warehouse', district=district)
    # The freight hoist is scenery beside the public stair.
    p.line(-8, 5, 6, -5, 6, bark(p.beam, 'x'))
    p.post(-6, 6, 3, 4, 'chain')
    p.set(-6, 2, 6, 'waxed_exposed_cut_copper')
    p.set(-6, 1, 6, 'hay_block')
    for i in range(6):
        x, y = i-3, i+1
        if y > 1:
            p.fill(x, 1, 6, x, y-1, 7, p.plank)
        if y >= 3:
            p.line(x, 6, 6, x, 7, None)
        p.line(x, y, 6, x, 7, stair(p.wood, 'east'))
    p.line(-1, 7, 5, 2, 5, 'dark_oak_fence')
    p.fill(1, 7, -8, 1, 10, -4, p.plank)
    p.line(2, 7, -4, 4, -4, 'bookshelf')
    p.set(4, 7, -7, front('cyan_bed', 'north', 'part=head'))
    p.set(4, 7, -6, front('cyan_bed', 'north', 'part=foot'))
    p.set(7, 7, -6, front('loom', 'west'))
    p.home('net_mender', 'shepherd', (6,7,-5), (4,7,-7), (7,7,-6), district)
    p.mark('sight', 'lookout', (11,7,0), 'loggia', district=district)
    for x, y, z in ((8,0,0), (-4,0,6), (5,6,5)):
        p.line(x, y, z-1, x, z+1, 'waxed_exposed_cut_copper')
    p.set(8, 7, 5, front('chest', 'west', 'type=single'))
    p.mark('loot', 'old_manifest', (8,7,5), 'rare', (7,7,5), district)
