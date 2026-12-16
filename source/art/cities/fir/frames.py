"""Local timber work. X spans a gable, Z follows the ridge, y=0 is the sill.
Buildings are rotated only by Plan.here. Leave service points in these coordinates.
"""
from marches import bark, front, jobs, lamp, slab, stair
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE, level, roof

STONE = 'stone_bricks'
ASHLAR = 'polished_andesite'
KNOT = 'chiseled_stone_bricks'
OAK = 'dark_oak_planks'
CHALK = 'stripped_birch_log axis=x'
SUN = 'shroomlight'
WHITE = 'light_gray_terracotta'


def site(p, x, z, r=0):
    return p.here(x, level(p.variant, z), z, r)


def door(p, x, z, facing='north', y=1):
    for h, half in enumerate(('lower', 'upper')):
        p.set(x, y+h, z, front('spruce_door', facing, 'half='+half))


def bed(p, x, z, colour='blue', y=1):
    for k, part in enumerate(('head', 'foot')):
        p.set(x, y, z+k, front(colour+'_bed', 'north', 'part='+part))


def chest(p, key, district, grade, x, z, facing='south', y=1):
    dx, dz = {'north': (0,-1), 'south': (0,1), 'east': (1,0), 'west': (-1,0)}[facing]
    p.set(x, y, z, front('chest', facing, 'type=single'))
    p.mark('loot', key, (x,y,z), grade, (x+dx,y,z+dz), district)


def pier(p, x, z, height, *, y=1, timber=STAVE):
    p.post(x, z, y, y+1, ASHLAR)
    p.set(x, y+1, z, KNOT)
    p.post(x, z, y+2, height, timber)


def pendulum(p, x, z, fixture=5, drop=1):
    if drop > 1:
        p.post(x, z, fixture-drop+1, fixture-1, 'chain')
    p.set(x, fixture-drop, z, lamp())


def timber_marks(p, x, z, n, y=1):
    """A numbered row of exposed birch ends. Read it from either long side."""
    p.line(x-1, y-1, z, x+n, z, ASHLAR)
    p.post(x-1, z, y, y+1, STAVE)
    p.post(x+n, z, y, y+1, STAVE)
    p.line(x, y, z, x+n-1, z, bark('birch', 'z'))
    p.line(x, y+1, z, x+n-1, z, BLUE)
    p.set(x-1, y+2, z, lamp(False))


def logstack(p, x, z, length, *, courses=3, axis='x', y=1, peeled=False):
    """A triangular rick with two chocks. The author supplies the yard floor."""
    with p.here(x, y-1, z, int(axis=='z')):
        for k in range(courses):
            wood = 'stripped_spruce' if peeled or k == courses-1 else 'spruce'
            p.line(0, k+1, 1+k-courses, length-1, courses-1-k, bark(wood, 'x'))
        for a in (1, length-2):
            for s in SIDES:
                p.set(a, 1, s*courses, stair('dark_oak', 'south' if s < 0 else 'north'))


def frame(p, w, d, *, upper=False, steep=False, skin=FACING, stone=False, depth=2,
          ridge='deepslate_tile', side_entry=False, open_back=False):
    """Boarded winter room between two purlins. The floor extends below both eaves.
    w,d are the half extents of the walls. Allow w+2, d+depth for the roof.
    """
    top = 10 if upper else 5
    p.line(-w-2, 0, -d-depth, w+2, d+depth, STONE if stone else 'cobblestone')
    p.line(-w, 0, -d, w, d, ASHLAR if stone else BOARD)
    for s in SIDES:
        p.line(s*w, 0, -d, s*w, d, SILL)
        p.line(-w, 0, s*d, w, s*d, TIE)
        for h in range(0, top, 5):
            p.fill(s*w, h+1, -d, s*w, h+4, d, skin)
            p.fill(-w, h+1, s*d, w, h+4, s*d, skin)
            p.line(s*w, h+1, -d, s*w, d, STONE if h==0 else BOARD)
            p.line(-w, h+1, s*d, w, s*d, STONE if h==0 else BOARD)
            # Short pairs of windows between studs. Sills and shutters cast real shadows.
            for a in range(-d+3, d-1, 5):
                p.fill(s*w, h+2, a-1, s*w, h+3, a, p.pane)
                p.line(s*(w+1), h+1, a-1, s*(w+1), a, slab('spruce', True))
                p.post(s*w, a+1, h+1, h+4, STAVE)
                p.post(s*(w+1), a+1, h+2, h+3,
                       front('dark_oak_trapdoor', 'east' if s>0 else 'west', 'open=true'))
            for t in SIDES:
                x = t*(w-2)
                p.fill(x, h+2, s*d, x-t, h+3, s*d, p.pane)
                p.post(t*w, s*d, h+1, h+4, STAVE if not stone else ASHLAR)
            p.line(s*w, h+5, -d-depth, s*w, d+depth, SILL)
            p.line(-w-1, h+5, s*d, w+1, s*d, TIE)
            p.line(-w, h+5, s*(d-3), w, s*(d-3), TIE)
            pendulum(p, 0, s*(d-3), h+5)
        # Fully close the pitched gable, with a split blue triangular light.
        for x in range(-w, w+1):
            run = w+2-abs(x)
            rise = run + (run//2 if steep else 0)
            p.post(x, s*d, top+1, top+rise, FACING if x % 3 else STAVE)
            if abs(x) in (1, 2):
                p.post(x, s*d, top+2, top+rise-1, p.pane)
            if abs(x)<=3:
                p.set(x, top+1, s*d, BLUE)
                p.set(x, top+1, s*(d+1), stair('spruce', 'north' if s==1 else 'south', True))
        p.line(-w, top, s*(d+1), w, s*(d+1), TIE)
    roof(p, w+2, 0, top, d+depth, steep=steep, tile=ridge)
    apex = top+w+2+((w+2)//2 if steep else 0)
    for end in SIDES:
        # Forked ridge tips at the ends, not interchangeable flags.
        z = (d+depth)*end
        p.post(0, z, apex, apex+2, STAVE)
        p.set(0, apex+1, z, BLUE)
        for s in SIDES:
            p.set(s, apex+2, z, stair('spruce', 'west' if s<0 else 'east'))
    if upper:
        p.line(-w+1, 5, -d+1, w-1, d-1, BOARD)
    if side_entry:
        p.fill(w, 1, -1, w+1, 3, 1, None)
        p.line(w, 4, -1, w, 1, SILL)
        for z in (-2, 2):
            pier(p, w+1, z, 4)
        p.line(w+1, 4, -2, w+1, 2, SILL)
        pendulum(p, w+1, 0, 4)
    else:
        p.fill(-1, 1, d, 1, 3, d, None)
        p.line(-2, 4, d, 2, d, TIE)
        for s in SIDES:
            pier(p, 2*s, d+1, 4)
        p.line(-2, 4, d+1, 2, d+1, TIE)
        pendulum(p, 0, d+1, 4)
    if open_back:
        p.fill(-1, 1, -d, 1, 3, -d, None)
        p.line(-2, 4, -d, 2, -d, TIE)


def entry(p, key, district, profile, w, d, side=False):
    p.mark('door', key, (w,1,0) if side else (0,1,d), profile, district=district)


def bedroom(p, w, d, key, job, district, *, vendor=False, colour='blue'):
    """A sealed sleeping bay with a door to the bench. Leave the centre aisle free."""
    x = 2-w
    p.fill(-w+1, 1, -2, -1, 4, -2, BOARD)
    p.fill(-1, 1, -d+1, -1, 4, -3, FACING)
    p.line(-w+1, 5, -d+1, -1, -2, BOARD)
    p.post(-1, -2, 1, 4, STAVE)
    p.fill(-1, 2, -d+2, -1, 3, -d+3, p.pane)
    door(p, -2, -2)
    bed(p, x, -d+2, colour)
    p.line(-w+1, 1, -d+1, -3, -d+1, OAK)
    p.set(x, 2, -d+1, 'potted_fern')
    pendulum(p, x, -d+3)
    p.set(1-w, 1, 0, jobs[job])
    p.set(1-w, 1, -1, OAK)
    p.set(1-w, 2, -1, lamp(False))
    stand = (-3,1,1) if vendor else (x,1,0)
    p.home(key+'_home', job, stand, (x,1,-d+2), (1-w,1,0), district)


def loft(p, key, district, w, d, profile, *, loot=None):
    """East stair rises north. Its top landing faces the upper room and end windows."""
    a = w-3
    p.fill(a, 5, -1, a+1, 5, 3, None)
    for n in range(1, 6):
        z = 4-n
        p.line(a, n, z, a+1, z, stair('spruce', 'north'))
        if n>1:
            p.line(a, n-1, z, a+1, z, TIE)
        p.post(a+2, z, 1, n, SILL)
        p.set(a-1, n, z, SILL)
        if n>1:
            p.set(a-1, n-1, z, BOARD)
        p.set(a-1, n+1, z, RAIL)
    p.line(a-1, 6, -1, a-1, 3, RAIL)
    p.line(a-1, 6, 4, a+1, 4, RAIL)
    p.line(a+2, 6, -1, a+2, 4, RAIL)
    p.mark('sight', key+'_loft', (a,6,-2), profile, district=district)
    if loot:
        chest(p, key+'_box', district, loot, 2-w, d-2, 'north', 6)
    if profile in ('register','library','charts','writing'):
        p.fill(2-w, 6, -d+2, 2-w, 8, 0, 'bookshelf')
        p.fill(-1, 6, -d+1, 1, 7, -d+1, 'bookshelf')
        p.line(4-w, 6, -1, -2, 1, slab('spruce', True))
        p.set(-2, 6, 0, TIE)
        p.set(-2, 7, 0, lamp(False))
        p.set(-1, 6, 0, stair('dark_oak', 'east'))
    elif profile in ('woodpile','stores','trader'):
        logstack(p, 2-w, -d+2, d, courses=2, axis='z', y=6)
        p.line(0, 6, d-2, w-2, d-2, 'hay_block')
        p.set(0, 7, d-2, 'brown_wool')
    elif profile=='drying':
        for x in (-w+2, -w+4):
            p.line(x, 9, -d+2, x, 1, SILL)
            for z in range(-d+3, 2, 2):
                p.set(x, 8, z, 'chain')
                p.set(x, 7, z, 'brown_terracotta' if z % 4 else 'red_terracotta')
        p.line(2-w, 6, d-1, 0, d-1, BOARD)
    else:
        p.line(1-w, 6, -d+2, 1-w, 2, 'bookshelf')
        p.line(-3, 6, -1, -2, 2, 'light_blue_carpet')
        p.set(-3, 6, -3, stair('dark_oak','north'))
        p.set(-2, 6, -3, TIE)
        p.set(-2, 7, -3, lamp(False))
        p.line(0, 6, d-2, w-2, d-2, slab('spruce', True))


def sideboard(p, x, z, length, what='potted_fern', y=1):
    p.line(x, y, z, x, z+length-1, slab('spruce', True))
    p.set(x, y, z, OAK)
    p.set(x, y+1, z, what)
    if length>=3:
        p.set(x, y, z+length-1, TIE)
        p.set(x, y+1, z+length-1, lamp(False))


def furnace(p, x, z, top=4):
    """Amber light inside a masonry recess, including a physical hearth lintel."""
    p.fill(x, 1, z-1, x, 3, z+1, STONE)
    p.set(x, 1, z, SUN)
    p.set(x-1, 1, z, 'orange_stained_glass')
    p.set(x-1, 2, z, stair('stone_brick', 'east', True))
    p.post(x, z, 3, top, ASHLAR)
