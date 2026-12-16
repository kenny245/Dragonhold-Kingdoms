"""Details shared by lagoon houses, workshops, the inland relay and outlying sites.

+Z is the public facade of a house. A storey has five clear blocks, its
floor is at y=0 and the next floor is at y=6. Stair runs rise towards -Z.
"""
from marches import bark, front, jobs, lamp, slab, stair

BRONZE = 'waxed_exposed_cut_copper'
COPPER = 'waxed_cut_copper'
VERDIGRIS = 'waxed_oxidized_cut_copper'
TEAL = 'dark_prismarine'
SILL = 'cut_sandstone'
IVORY = 'smooth_sandstone'
BEAM = 'dark_oak'


def panel(p, x, y, z, half=1, height=3):
    """Pair copper mullions with pale keystones above the coloured glass."""
    for a in range(-half, half+1):
        p.set(x+a, y-1, z, SILL)
        p.post(x+a, z, y, y+height-1, p.pane if a % 2 == 0 else 'light_blue_stained_glass')
        p.set(x+a, y+height, z, BRONZE if a == 0 else IVORY)


def cargo_number(p, x, y, z):
    """Old three-stroke tally. This fits in a 3x1 strip of floor."""
    for a, mat in enumerate((COPPER, TEAL, COPPER), -1):
        p.set(x+a, y, z, mat)


def lantern(p, x, z, ceiling=6, drop=1):
    if drop > 1:
        p.post(x, z, ceiling-drop+1, ceiling-1, 'chain')
    p.set(x, ceiling-drop, z, lamp())


def bollard(p, x, z, y=0):
    p.post(x, z, y+1, y+2, bark(BEAM))
    p.set(x, y+3, z, BRONZE)
    p.set(x, y+4, z, lamp(False))


def vault(p, x, z, radius, h, base=0, stone=IVORY):
    """Round arch with inverted springers, one block clear of the main opening."""
    for sign, face in ((-1, 'west'), (1, 'east')):
        p.post(x+sign*radius, z, base+1, base+h, stone)
        p.set(x+sign*radius, base+1, z, SILL)
        p.set(x+sign*(radius-1), base+h-1, z, stair(IVORY, face, True))
    p.line(x-radius, base+h, z, x+radius, z, stone)
    p.set(x, base+h, z, BRONZE)


def door(p, x, y, z, face='north', right=False):
    hinge = 'right' if right else 'left'
    for j, half in enumerate(('lower', 'upper')):
        p.set(x, y+j, z, front('jungle_door', face, f'half={half} hinge={hinge}'))


def hip(p, w, d, y, roof='bricks', edge=VERDIGRIS):
    """Low, tiled four-pitch roof with a copper gutter and a finite ridge.

    Successive courses overlap one block horizontally. Even the last course
    remains face-connected to the one below. No hidden solid pyramid.
    """
    p.band(w, d, y, edge)
    while min(w, d) > 1:
        p.band(w, d, y+1, roof)
        p.band(w-1, d-1, y+1, roof)
        if min(w, d) > 2:
            p.band(w-2, d-2, y+1, roof)
        for a in (-1, 1):
            for b in (-1, 1):
                p.set(a*w, y+1, b*d, edge)
        w, d, y = w-2, d-2, y+1
    p.slabbox(-w, -d, w, d, y, roof)
    if w >= d:
        p.line(-w, y+1, 0, w, 0, edge)
    else:
        p.line(0, y+1, -d, 0, d, edge)


def pantile(p, w, d, y, copper=False):
    """Short asymmetric dormers and two shallow slopes over a long workshop."""
    mat = VERDIGRIS if copper else 'bricks'
    cap = COPPER if copper else 'brick_slab'
    for side in (-1, 1):
        for g in range(d+1):
            z, h = side*(d-g), y+1+g//2
            p.line(-w, h, z, w, z, mat)
            if not g % 2 and g:
                p.line(-w, h-1, z, w, z, mat)
            for x in (1-w, w-1):
                if h > y+1:
                    p.post(x, z, y+1, h-1, p.wattle if abs(z) > 1 else p.pane)
                if abs(z) % 4 == 0:
                    p.set(x, h, z, BRONZE)
    p.line(-w, y+2+d//2, 0, w, 0, cap)


def stairwell(p, x, y=0, back=0):
    """Two-wide flight. Break the upper floor from step three onward."""
    for i in range(6):
        z = back+3-i
        if i:
            p.fill(x, y+1, z, x+1, y+i, z, p.plank)
        if i >= 2:
            p.line(x, y+6, z, x+1, z, None)
        p.line(x, y+i+1, z, x+1, z, stair(p.wood))
    for a in (x-1, x+2):
        p.line(a, y+7, back-2, a, back+1, 'dark_oak_fence')
        p.set(a, y+7, back+2, bark(BEAM))
    p.line(x, y+7, back+2, x+1, back+2, 'dark_oak_fence')


def chest(p, key, profile, district, x, y, z, face='south'):
    dx, dz = dict(north=(0,-1), south=(0,1), east=(1,0), west=(-1,0))[face]
    p.set(x, y, z, front('chest', face, 'type=single'))
    p.mark('loot', key, (x, y, z), profile, (x+dx, y, z+dz), district)


def resident(p, key, job, district, x=-6, y=1, z=-4):
    """Bed alcove, worktop and a dry stand at the desk, all at one height."""
    p.set(x, y, z, front('cyan_bed', 'north', 'part=head'))
    p.set(x, y, z+1, front('cyan_bed', 'north', 'part=foot'))
    p.set(x+1, y, z, p.plank)
    p.set(x+1, y+1, z, lamp(False))
    p.set(x+2, y, z, jobs[job])
    p.home(key, job, (x+2,y,z+1), (x,y,z), (x+2,y,z), district)


def counter(p, profile, district, x=-3, z=1):
    """Customer stands immediately south. Nobody has to click through a display."""
    p.line(x-3, 1, z, x, z, bark(BEAM, 'x'))
    p.set(x, 1, z, COPPER)
    p.set(x-3, 2, z, lamp(False))
    p.line(x, 0, z+1, x, z+3, IVORY)
    p.mark('shop', 'shop_'+profile, (x,1,z), profile, (x,1,z+1), district)


def salon(p, x, z, y=1, mat='jungle'):
    """A two-seat supper table, lit at the end for late departures."""
    for a, face in ((-1, 'west'), (1, 'east')):
        p.set(x+a, y, z, stair(mat, face))
    p.line(x, y, z, x, z+1, slab(mat, True))
    p.set(x, y+1, z+1, lamp(False))


def bureau(p, x, z, y=1):
    p.line(x-1, y, z, x+1, z, slab('dark_oak', True))
    p.set(x-1, y+1, z, lamp(False))
    p.set(x, y+1, z, 'heavy_weighted_pressure_plate')
    p.set(x, y, z+1, stair(p.wood, 'south'))


def sling(p, x, z, y=0):
    """Static freight hoist with a crate, a tied rope and a guide frame."""
    for i in (-2, 2):
        p.post(x+i, z, y+1, y+5, bark(BEAM))
        p.set(x+i, y+4, z, COPPER)
    p.line(x-2, y+5, z, x+2, z, bark(BEAM, 'x'))
    p.post(x, z, y+3, y+4, 'chain')
    p.set(x, y+2, z, BRONZE)
    p.set(x, y+1, z, 'hay_block')


def rack(p, x, z, nets=False, y=0):
    """Open-sided drying frame, distinguish bundled sailcloth from loose mesh."""
    for a in (-3, 3):
        p.post(x+a, z, y+1, y+4, bark(BEAM))
    p.line(x-3, y+4, z, x+3, z, bark(BEAM, 'x'))
    for a in range(-2, 3):
        p.post(x+a, z, y+2+(a%2), y+3, 'iron_bars' if nets else
               'white_wool' if a%2 else 'light_blue_wool')


def crates(p, x, z, high=False):
    for i, mat in enumerate(('stripped_jungle_wood', 'hay_block', 'stripped_oak_wood')):
        p.line(x+i, 1, z, x+i, z+1, mat)
        if i or high:
            p.line(x+i, 2, z, x+i, z+1, mat if i else BRONZE)
        if high and i == 1:
            p.set(x+i, 3, z, 'hay_block')


def arcade(p, w, d, high):
    """Three arches frame a shaded cargo threshold and, above it, a loggia."""
    for a in (-w, -3, 3, w):
        p.post(a, d+2, 1, high, IVORY)
        for y in range(5, high, 6):
            p.set(a, y, d+2, BRONZE)
            for s, face in ((-1, 'east'), (1, 'west')):
                if -w <= a+s <= w:
                    p.set(a+s, y, d+2, stair(IVORY, face, True))
    for y in range(6, high+1, 6):
        p.line(-w, y, d+2, w, d+2, SILL)
        for a in (-w, -3, 3, w):
            p.line(a, y, d, a, d+2, bark(BEAM, 'z'))
        if y < high:
            p.line(-w, y+1, d+2, w, d+2, 'dark_oak_fence')
            for s in (-w,w):
                p.line(s, y+1, d, s, d+2, 'dark_oak_fence')
            p.fill(-1, y+1, d, 1, y+4, d, None)
        for x in (3-w, w-3):
            lantern(p, x, d+1, y)


def shell(p, key, purpose, district, w, d, *, loft=True, style='hip', loggia=False,
          freight=False, double=False, copper=False):
    """Freestanding house with a raised lintel, sleeping wing and clerestories."""
    assert w >= 7 and d >= 6
    h = 12 if loft else 6
    front_z = d+2 if loggia else d
    p.slabbox(-w-1, -d-1, w+1, front_z+1, 0, IVORY)
    p.slabbox(1-w, 1-d, w-1, d-1, 0, p.plank if not freight else SILL)
    p.line(-1, 0, d, 1, front_z+1, TEAL)
    for y in range(0, h, 6):
        for i in range(4):
            a, b = (w,d) if i%2 == 0 else (d,w)
            with p.here(0, y, 0, i):
                p.fill(-a, 1, b, a, 5, b, p.wattle if y else p.wall)
                p.line(-a, 1, b, a, b, IVORY)
                p.line(-a, 5, b, a, b, SILL)
                p.line(-a, 6, b, a, b, bark(BEAM, 'x'))
                for sign in (-1,1):
                    p.post(sign*a, b, 1, 5, IVORY if i%2 else SILL)
                    panel(p, sign*(a-3), 2, b)
                    if a >= 11:
                        panel(p, sign*(a-7), 2, b, 0)
                    if y:
                        p.set(sign*(a-3), 1, b+1, slab(IVORY, True))
                if y or i:
                    panel(p, 0, 2, b, min(a-5, 2) if y else 1)
        p.slabbox(1-w, 1-d, w-1, d-1, y+6, p.plank)
        p.slabbox(-w, d, w, front_z, y+6, bark(BEAM,'x'))
        for a in (3-w, w-3):
            for b in (2-d,d-2):
                lantern(p, a, b, y+6)
        if y or not freight:
            lantern(p, 0, 0, y+6)
    if freight:
        p.fill(-2, 1, d, 2, 5, d, None)
        p.line(-2, 0, d, 2, front_z+1, SILL)
    elif double:
        p.fill(-1, 1, d, 1, 4, d, None)
        vault(p, 0, d, 2, 5)
    else:
        for x in (-1,1):
            p.post(x, d, 1, 3, SILL)
        door(p, 0, 1, d)
        p.set(0, 3, d, bark(BEAM,'x'))
        p.set(0, 4, d, 'sea_lantern')
        p.line(-2, 4, d+1, 2, d+1, stair(VERDIGRIS))
    if loggia:
        arcade(p, w, d, h)
    if loft:
        stairwell(p, w-3)
    # The roof covers the loggia as well as the closed room.
    p.slabbox(-w-1, -d-1, w+1, front_z+1, h, IVORY)
    with p.here(0, 0, int(loggia)):
        if style == 'hip':
            hip(p, w+1, d+1+int(loggia), h, VERDIGRIS if copper else 'bricks',
                COPPER if copper else BRONZE)
        elif style == 'ridge':
            pantile(p, w+1, d+1+int(loggia), h, copper)
        else:
            assert style == 'terrace'
            p.band(w, d+int(loggia), h+1, 'sandstone_wall')
            p.band(2, 2, h+1, VERDIGRIS)
            p.slabbox(-1, -1, 1, 1, h+1, 'light_blue_stained_glass')
            p.line(-2, h+2, 0, 2, 0, BRONZE)
    if freight or double:
        # Recess light in the lintel. A hanging fixture would reduce the cart headroom.
        p.set(2, 6, d-1, 'shroomlight')
    if freight:
        p.set(2, 6, 0, 'sea_lantern')
        p.set(0, 6, 2-d, 'sea_lantern')
    p.mark('door', key, (0,1,d-1), purpose, district=district)
