"""An isolated block study. Deliberately no city build() or registration."""
from marches import lamp, stair
from .arches import bridge, gate, merchant_house


def channel(p, first, last, *, inlet=False):
    """Thirteen water columns with a solid bed and two masonry banks."""
    p.slabbox(-6, first, 6, last, -3, 'prismarine_bricks')
    p.fill(-6, -2, first, 6, -1, last, 'water')
    p.slabbox(-6, first, 6, last, 0, None)
    for x in (-7, 7):
        p.fill(x, -3, first, x, 0, last, p.stone)
    p.fill(-6, -3, first-1, 6, 0, first-1, p.stone)
    if inlet:
        if last != p.r or p.variant != 'A':
            raise ValueError('A sea outlet must touch the south authoring limit')
        p.mark('dock', 'south_inlet', (0,-1,last), 'inlet', (7,1,last), 'sound')
    else:
        p.fill(-6, -3, last+1, 6, 0, last+1, p.stone)


def landing(p, z):
    """Dry sill flush with the water top. Walk up one stair away from the canal."""
    for side, face in ((-1,'west'), (1,'east')):
        p.line(7*side, 0, z-1, 7*side, z+1, None)
        p.line(8*side, 0, z-1, 8*side, z+1, stair('smooth_sandstone', face))
        # The three marks are the water gauge, clear of the low step.
        for y, stone in enumerate((p.stone, 'dark_prismarine', p.stone, 'dark_prismarine')):
            p.set(7*side, y, z-2, stone)
        p.set(7*side, 4, z-2, lamp(False))


def study(p):
    """Compress the distances between the test pieces, keeping the real outlet."""
    if p.h != 5 or p.kind != 0 or p.variant not in ('A', 'B'):
        raise ValueError('Use a fresh capital CityPlan for house 5, variant A or B')
    seaward = p.variant == 'A'
    p.slabbox(-13, 215, 13, p.r, 0, p.stone)
    p.slabbox(-23, 235, 23, 245, 0, p.stone)
    p.slabbox(-43, 240, -13, 274, 0, p.stone)
    p.slabbox(-16, 272, 16, 278, 0, p.stone)
    channel(p, 220, p.r if seaward else 249, inlet=seaward)
    for z in ((226, 257, 284) if seaward else (226, 246)):
        landing(p, z)
    with p.here(0, 0, 240):
        bridge(p)
    with p.here(0, 0, 275):
        gate(p)
    with p.here(-26, 0, 257):
        merchant_house(p, 'fish', 'weigh_fish')
    if seaward:
        p.mark('dock', 'fish_steps', (-6,-1,257), 'berth', (-7,0,257), 'fish')
    else:
        p.line(0, 0, 252, 0, p.r, 'cut_sandstone')
        p.mark('delivery', 'pack_train', (0,1,257), 'cart', district='fish')
    p.route('study', (-11,1,275), (-11,1,257), (-21,1,255), (-19,7,262),
            (-15,7,257), (-35,1,257), (-40,1,257), (-40,1,240), (-21,1,240),
            (0,7,240), (21,1,240), (11,1,257), (11,1,218), (-11,1,218), (-11,1,275))
    return p
