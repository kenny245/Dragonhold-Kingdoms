"""Cloudbell masonry, furnishings and work bays. Coordinates here are relative to a floor."""
from marches import bark, front, jobs, lamp, slab, stair, DIR, step
from .portal import DARK, GOLD, INDIGO, LAMP, LIME, QUARTZ, SIDES, STONE, TURQUOISE, VIOLET

WOOD = 'dark_oak_planks'
PINE = 'spruce_planks'
COPPER = 'waxed_cut_copper'
GLASS = 'light_blue_stained_glass'
MAGENTA = 'magenta_stained_glass'
GRILLE = 'dark_oak_fence'
WHITE = 'chiseled_quartz_block'
DIAL = 'bell_dial'
BOOKS = 'bell_bazaar'
POST = 'bell_post'
COURT = 'bell_almanac'
SKY = 'bell_meridian'
INLAY = 'bell_inlay'
LANE = 'bell_west'
PAPER = 'bell_paper'
CARAVAN = 'bell_caravan'
VILLAGE = 'mistbell'
KEEP = 'far_chime'


def star(p, x, z, y=0, size=1):
    """A bright trail mark, echoed on the gate spandrels and the clock face."""
    for a in range(-size, size+1):
        for b in range(-size, size+1):
            if not a and not b:
                tile = LAMP
            elif not a or not b:
                tile = GOLD if (a+b)%2 else QUARTZ
            elif abs(a)+abs(b) <= size:
                tile = TURQUOISE
            elif abs(a) == abs(b) and abs(a) <= size*2//3:
                tile = WHITE
            else:
                continue
            p.set(x+a, y, z+b, tile)


def pendant(p, x, y, z, drop=2):
    """The supporting beam is at y."""
    if drop > 1:
        p.post(x, z, y-drop+1, y-1, 'chain')
    p.set(x, y-drop, z, lamp())


def beacon(p, x, z, y=0):
    p.set(x, y+1, z, STONE)
    p.post(x, z, y+2, y+3, 'dark_oak_fence')
    p.set(x, y+4, z, LAMP)
    p.set(x, y+5, z, slab('dark_prismarine'))


def cache(p, key, district, profile, x, y, z, face='south'):
    dx, dz = step(0, 1, DIR.index(face))
    p.set(x, y, z, front('chest', face, 'type=single'))
    p.mark('loot', key, (x, y, z), profile, (x+dx, y, z+dz), district)


def bed(p, x, z, color='purple', face='north'):
    dx, dz = step(0, 1, DIR.index(face))
    for a, b, part in ((x, z, 'head'), (x-dx, z-dz, 'foot')):
        p.set(a, 1, b, front(color+'_bed', face, 'part='+part))


def resident(p, name, district, job, head, desk, stand, color='purple', facing='north'):
    bed(p, *head, color, facing)
    x, z = desk
    p.set(x, 1, z, jobs[job])
    p.home(name, job, (stand[0], 1, stand[1]), (head[0], 1, head[1]), (x, 1, z), district)


def counter(p, profile, district, x, z, material=WHITE):
    # A flush face on the aisle. Samples and papers stay on the two flanking tables.
    p.line(x-1, 1, z, x+1, z, WOOD)
    p.set(x, 1, z, material)
    p.mark('shop', 'counter_'+profile, (x, 1, z), profile, (x, 1, z+1), district)


def screen(p, x, z, width=3, height=4):
    """Bedroom partition with a pierced upper half."""
    p.line(x, 1, z, x+width-1, z, PINE)
    p.fill(x, 2, z, x+width-1, height, z, GRILLE)
    for a in (x, x+width-1):
        p.post(a, z, 2, height, bark('dark_oak'))
    p.line(x, height+1, z, x+width-1, z, bark('dark_oak', 'x'))


def desk(p, x, z, y=1, n=3):
    p.line(x, y, z, x+n-1, z, slab('dark_oak', True))
    p.set(x, y+1, z, lamp(False))
    p.set(x+n-1, y+1, z, 'potted_fern')
    for i in range(1, n-1, 2):
        p.set(x+i, y, z+1, stair('spruce', 'south'))


def pier(p, x, z, h, low=1):
    p.post(x, z, low, h, QUARTZ)
    for y in (low, low+1, h-1):
        p.set(x, y, z, STONE if y == low else TURQUOISE)


def arch(p, x, z, r, top, low=1, trim=INDIGO):
    """Pointed brick archivolt, piers at x ± r, open on the Z axis."""
    for s in SIDES:
        pier(p, x+s*r, z, top, low)
    for dx in range(1-r, r):
        base = top-abs(dx)
        p.post(x+dx, z, base, top, trim)
        p.set(x+dx, base, z, QUARTZ)
        if dx:
            p.set(x+dx, base-1, z, stair('quartz', 'east' if dx > 0 else 'west', True))
    p.set(x, top, z, GOLD)
    p.line(x-r, top+1, z, x+r, z, TURQUOISE)


def door(p, key, usage, district, x, z, half=1, closed=False):
    p.fill(x-half, 1, z, x+half, 4, z, None)
    # Projecting window sills stop at both jambs, even in the narrower street bays.
    p.line(x-half, 1, z+1, x+half, z+1, None)
    if closed:
        assert half == 0
        for y, part in ((1, 'lower'), (2, 'upper')):
            p.set(x, y, z, front('dark_oak_door', 'south', 'half='+part))
        p.set(x, 3, z, WOOD)
        p.set(x, 4, z, MAGENTA)
    else:
        for s in SIDES:
            p.set(x+s*half, 4, z, stair('quartz', 'west' if s < 0 else 'east', True))
    p.set(x, 5, z, LAMP)
    p.set(x, 0, z, STONE)
    p.mark('door', key, (x, 1, z), usage, district=district)


def flight(p, x, y, z, rise=6, width=2, rail=True):
    """Northbound stairs. Low landing z+1, high landing z-rise, wall on the east."""
    for i in range(rise):
        b = y+i+1
        p.line(x, y+rise, z-i, x+width-1, z-i, None)
        if i:
            p.line(x, b-1, z-i, x+width-1, z-i, bark('dark_oak', 'x'))
        p.line(x, b, z-i, x+width-1, z-i, stair('quartz', 'north'))
        if rail:
            p.post(x-1, z-i, y+1, y+rise, LIME if i in (0, rise-1) else 'bricks')
            p.set(x-1, b, z-i, LAMP if i%4 == 1 else TURQUOISE)
            p.set(x-1, y+rise+1, z-i, GRILLE)
    if rail:
        p.line(x-1, y+rise+1, z+1, x+width-1, z+1, GRILLE)


def lightwell(p, x, z, y, r=3):
    """Faceted rooflight over a square opening. The rim stays on the supporting roof."""
    with p.here(x, y, z):
        for i in range(r+1):
            k = r-i
            if k:
                p.band(k, k, i+1, TURQUOISE if i == 0 else INDIGO)
                p.band(k-1, k-1, i+1, GLASS)
                for s in SIDES:
                    p.set(s*k, i+1, 0, MAGENTA)
                    p.set(0, i+1, s*k, MAGENTA)
            else:
                p.set(0, i+1, 0, LAMP)
        p.line(1-r, 0, 1-r, r-1, r-1, GLASS)


def roof(p, w, d, y, form):
    """Pitched vault, lantern, split timber shade or broad flat terrace."""
    p.line(-w-1, y, -d-1, w+1, d+1, DARK)
    p.line(-w+1, y, -d+1, w-1, d-1, PINE)
    for x in range(-w+2, w, 4):
        p.line(x, y, -d, x, d, bark('dark_oak', 'z'))
    p.band(w, d, y+1, slab('dark_prismarine'))
    for side in SIDES:
        p.line(-w, y-1, side*d, w, side*d, INDIGO)
    if form == 'vault':
        r = min(w-1, 5)
        for x in range(-r, r+1):
            h = y+1+(r-abs(x))//2
            p.line(x, h, 1-d, x, d-1, VIOLET if x%3 else INDIGO)
            if h > y+1:
                p.line(x, h-1, 1-d, x, d-1, DARK)
            for s in SIDES:
                p.post(x, s*(d-1), y+1, h, QUARTZ if x else TURQUOISE)
                p.set(x, h, s*(d-1), DARK)
        p.line(0, y+2+r//2, 1-d, 0, d-1, slab('dark_prismarine'))
    elif form == 'lantern':
        lightwell(p, 0, 0, y, min(w-1, d-1, 4))
    elif form == 'twins':
        for s in SIDES:
            lightwell(p, s*(w//2), 0, y, min(3, w//2-1))
    else:
        # Saw-toothed ventilation strips with a sun shade on the west side.
        for x in range(2-w, w-1, 3):
            p.line(x, y, 1-d, x, d-1, GLASS)
            p.line(x-1, y+1, 1-d, x-1, d-1, slab('dark_oak'))


def shell(p, w, d, levels=1, form='flat', finish=LIME):
    """Low lime and brick bays around a timber ceiling. Door and stairs fitted separately."""
    p.line(-w-1, 0, -d-1, w+1, d+1, STONE)
    p.line(1-w, 0, 1-d, w-1, d-1, PINE)
    for level in range(levels):
        y = 6*level
        if y:
            p.line(-w, y, -d, w, d, WOOD)
            p.line(1-w, y, 1-d, w-1, d-1, PINE)
        for turn in range(4):
            a, b = (w, d) if turn%2 == 0 else (d, w)
            with p.here(0, y, 0, turn):
                p.fill(-a, 1, b, a, 5, b, finish)
                p.line(-a, 1, b, a, b, 'bricks' if y else STONE)
                p.line(-a, 5, b, a, b, bark('dark_oak', 'x'))
                for s in SIDES:
                    for x in range(a-3, 1, -5):
                        x *= s
                        p.fill(x-1, 2, b, x+1, 3, b, GLASS)
                        p.set(x, 3, b, MAGENTA)
                        p.set(x, 4, b, GLASS)
                        p.set(x, 1, b, WHITE)
                        p.line(x-1, 1, b+1, x+1, b+1, slab('quartz', True))
                        for dx in SIDES:
                            p.set(x+dx, 4, b, TURQUOISE)
                    pier(p, a*s, b, 5)
        for x in range(3-w, w-1, 6):
            for z in range(3-d, d-1, 6):
                p.set(x, y, z, LAMP)
    roof(p, w, d, 6*levels, form)
