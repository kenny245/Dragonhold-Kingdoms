"""Structural vocabulary shared by Ironspine, the village and the watch.
A room is drawn around its floor centre, with its entrance on +Z.
"""
from marches import bark, front, jobs, lamp, seq, slab, stair

BRICK = 'deepslate_bricks'
TILE = 'deepslate_tiles'
CUT = 'polished_deepslate'
RIB = 'polished_basalt'
BOOT = 'polished_blackstone_bricks'
CAP = 'polished_blackstone_brick'
SMOKE = 'gray_terracotta'
LINING = 'light_gray_terracotta'
WARM = 'orange_stained_glass'
HONEY = 'yellow_stained_glass'
BRASS = 'waxed_cut_copper'
BLUE = 'waxed_weathered_cut_copper'
ASH = 'polished_andesite'
TIMBER = bark('stripped_dark_oak')
FLOOR = 'spruce_planks'
IRON = 'iron_bars east=true west=true'
LIGHT = 'shroomlight'
MASONRY = (BRICK, BRICK, BRICK, BRICK, CUT, BRICK, 'cracked_deepslate_bricks', BRICK)


def grain(x, z):
    """Small deterministic veins. Unrelated construction never rerolls a street."""
    v = (x * 0x1f123bb5 + z * 0x5f356495) & 0xffffffff
    v ^= v >> 15
    return ((v * 0x6c8e9cf5) & 0xffffffff) >> 16


def sill(p, x, z, y=1, height=3, color=WARM):
    p.set(x, y, z, 'polished_andesite')
    p.post(x, z, y+1, y+height-1, color)
    p.set(x, y+height, z, stair(CAP, 'north', True))


def arch(p, x, z, y=0, span=3, rise=5, stone=BRICK):
    """Free-standing stepped arch. span is half the opening, y the floor."""
    for s in (-1, 1):
        a = x + s * (span+1)
        p.post(a, z, y+1, y+rise+1, RIB)
        p.set(a, y+1, z, CUT)
        p.set(a, y+rise-1, z, ASH)
        for i in range(min(span-1, 3)):
            b = x + s * (span-i)
            h = y + rise - max(0, min(span-1, 3)-1-i)
            p.post(b, z, h+1, y+rise+1, stone)
            p.set(b, h, z, stair(CAP, 'east' if s > 0 else 'west', True))
    p.line(x-span-1, y+rise+1, z, x+span+1, z, stone)
    p.set(x, y+rise+1, z, 'chiseled_polished_blackstone')


def drop(p, x, top, z, light):
    """A lamp suspended from an existing beam, top is the beam height."""
    if top > light+1:
        p.post(x, z, light+1, top-1, 'chain')
    p.set(x, light, z, lamp())


def beacon(p, x, z, h=4):
    p.post(x, z, 1, h-1, RIB)
    p.set(x, 1, z, BOOT)
    p.set(x, h-1, z, BRASS)
    p.set(x, h, z, LIGHT)
    p.set(x, h+1, z, slab(CAP))


def crest(p, x, y, z):
    """Amber anvil in relief, on a five-block dark field."""
    for j, row in enumerate(('11111', '01110', '00100', '01110')):
        for i, bit in enumerate(row):
            p.set(x+i-2, y-j, z, BRASS if bit == '1' else BOOT)
    p.set(x, y-1, z, LIGHT)


def loot(p, name, profile, district, x, y, z, facing='south'):
    dx, dz = {'south': (0, 1), 'west': (-1, 0), 'north': (0, -1), 'east': (1, 0)}[facing]
    p.set(x, y, z, front('chest', facing, 'type=single'))
    p.mark('loot', name, (x, y, z), profile, (x+dx, y, z+dz), district)


def bunk(p, x, z, y=1, color='gray'):
    for part, dz in [('head', 0), ('foot', 1)]:
        p.set(x, y, z+dz, front(color+'_bed', 'north', 'part='+part))


def tenant(p, name, job, district, x=-4, z=-3):
    """Bed, work surface and an uncluttered aisle, all on the same floor."""
    bunk(p, x, z)
    p.set(x+2, 1, z, jobs[job])
    p.home(name+'_home', job, (x+1, 1, z+1), (x, 1, z), (x+2, 1, z), district)


def stairs(p, x, z, height, width=2, y=0):
    """Straight indoor stair to the next storey. Keep two blocks above every tread."""
    for j in range(height):
        i = y+j+1
        p.fill(x, i+1, z-j, x+width-1, y+height+3, z-j, None)
        if j:
            p.line(x, i-1, z-j, x+width-1, z-j, BRICK)
        p.line(x, i, z-j, x+width-1, z-j, stair('deepslate_brick', 'north'))
    # Fence off only the high, open edge. Both landings stay clear.
    for j in range(2, height):
        p.set(x-1, y+height+1, z-j, CUT)
    p.set(x-1, y+height+2, z-height+1, lamp(False))


def facade(p, w, d, y, h, field, entry=False, hinged=False, blind=False):
    """Framed masonry, inset warm lights and splayed opening under a lintel."""
    p.fill(-w, y+1, d, w, y+h-1, d, field)
    p.line(-w, y+1, d, w, d, BRICK)
    p.line(-w, y+h-1, d, w, d, bark('dark_oak', 'x'))
    for s in (-1, 1):
        p.post(s*w, d, y+1, y+h, RIB)
        p.set(s*w, y+1, d, CUT)
        p.post(s*w, d+1, y+1, y+2, BRICK)
        p.set(s*w, y+3, d+1, stair(CAP, 'north'))
        if not blind:
            for a in range(w-2, 1 if not entry else 2, -4):
                x = s*a
                sill(p, x, d, y+1, h-3, WARM if a % 2 else HONEY)
                p.set(x, y+1, d+1, slab('polished_andesite', True))
                p.post(x-s, d, y+2, y+h-2, TIMBER)
                p.set(x, y+h-2, d+1, stair('dark_oak', 'north', True))
        if w >= 8:
            p.post(3*s, d+1, y+1, y+h-1, RIB)
            p.set(3*s, y+2, d+1, BRASS)
            p.set(3*s, y+h-1, d+1, ASH)
    p.line(-w, y+h, d, w, d, BOOT)
    if not entry:
        if not blind:
            sill(p, 0, d, y+1, h-3, HONEY)
        return
    if hinged:
        for dy, half in [(1, 'lower'), (2, 'upper')]:
            p.set(0, y+dy, d, front('spruce_door', 'north', 'half='+half))
        p.set(0, y+3, d, WARM)
    else:
        p.fill(-1, y+1, d, 1, y+h-2, d, None)
    for s in (-1, 1):
        p.post(s*2, d+1, y+1, y+h-1, RIB)
        p.set(s*2, y+1, d+1, ASH)
        p.set(s*2, y+4, d+1, BRASS)
    p.line(-2, y+h-1, d+1, 2, d+1, BOOT)
    p.line(-2, y+h, d+2, 2, d+2, slab(CAP))
    p.line(-2, y+h, d+1, 2, d+1, BRICK)
    for s in (-1, 1):
        p.set(2*s, y+h-1, d+2, lamp())


def crown(p, w, d, h, roof):
    """One of four roof structures. All houses have a usable space below it."""
    # A ceiling carries the external vent, roof, or crenellated parapet.
    p.line(-w-1, h, -d-1, w+1, d+1, BOOT)
    p.line(1-w, h, 1-d, w-1, d-1, FLOOR)
    if roof == 'flat':
        for i in range(4):
            a, b = (d, w) if i % 2 else (w, d)
            with p.here(0, h, 0, i):
                p.line(-a, 1, b, a, b, CUT)
                for x in range(-a, a+1, 3):
                    p.set(x, 2, b, RIB)
                    p.set(x, 3, b, slab(CAP))
        p.line(-2, h, -2, 2, 2, WARM)
        p.line(-2, h+1, -2, 2, 2, slab('deepslate_tile'))
        return
    if roof == 'backed':
        # Rock-cut rooms have a cap of intact rock, relieved by a stone hood.
        p.line(-w, h+1, -d, w, d, 'tuff')
        p.line(-w+1, h+2, -d, w-1, d-2, 'andesite')
        for x in range(-w, w+1):
            p.set(x, h+1, d+1, slab('deepslate_brick') if x%4 else CUT)
        return
    if roof == 'lantern':
        # A stepped hipped roof with a glazed raised lantern and copper ribs.
        k = min(w, d)-2
        for i in range(k):
            a, b = w-i, d-i
            y = h+1+i//2
            if i and not i%2:
                # Underlap each rising course, including the concealed corners.
                for s in (-1, 1):
                    p.line(-a, y-1, s*b, a, s*b, TILE)
                    p.line(s*a, y-1, -b, s*a, b, TILE)
            for x in range(-a, a+1):
                for z in (-b, b):
                    p.set(x, y, z, BRASS if abs(x)==a else TILE if i%2 else slab('deepslate_tile'))
            for z in range(1-b, b):
                for x in (-a, a):
                    p.set(x, y, z, TILE if i%2 else slab('deepslate_tile'))
        a, b = w-k, d-k
        y = h+1+k//2
        p.line(-a, y-1, -b, a, b, RIB)
        p.line(-a, y, -b, a, b, BOOT)
        p.fill(-a, y+1, -b, a, y+2, b, WARM)
        p.line(1-a, y+1, 1-b, a-1, b-1, LIGHT)
        for x in (-a, 0, a):
            for z in (-b, b):
                p.post(x, z, y+1, y+2, RIB)
        p.line(-a-1, y+3, -b-1, a+1, b+1, BLUE)
        p.line(-a, y+4, -b, a, b, slab('waxed_weathered_cut_copper'))
        return
    # A barrel vault or a two-pitch ridge. Transverse ribs remain visible in silhouette.
    for x in range(-w-1, w+2):
        rise = w+1-abs(x)
        k = min(5, rise) if roof == 'vault' else rise//2
        y = h+1+k
        for z in range(-d-1, d+2):
            edge = abs(z) == d+1
            rib = edge or z%6 == 0
            block = BRASS if rib and roof == 'vault' else CUT if rib else TILE
            if x and (k == rise or (roof != 'vault' and not rise % 2)):
                block = stair('waxed_cut_copper' if rib and roof == 'vault' else
                              'polished_blackstone_brick' if rib else 'deepslate_tile',
                              'east' if x < 0 else 'west')
            p.set(x, y, z, block)
            if k and abs(z) == d:
                p.post(x, z, h+1, y-1, BRICK if x%4 else RIB)
                if k >= 3 and abs(x) <= 2:
                    p.set(x, h+2, z, WARM if x else BRASS)
            if k and abs(z) < d:
                p.set(x, y-1, z, CUT if rib else TILE)
    p.line(0, h+2+(min(5, w+1) if roof=='vault' else (w+1)//2), -d-1,
           0, d+1, slab(CAP))


def room(p, name, district, use, w, d, roof, upper=False, hinged=False, field=SMOKE):
    """Independent rooms have a true threshold, floor, wall thickness and usable light."""
    p.line(-w, 0, -d, w, d, BRICK)
    p.line(1-w, 0, 1-d, w-1, d-1, FLOOR)
    for y in ([0, 6] if upper else [0]):
        if y:
            p.line(-w, y, -d, w, d, FLOOR)
        for i in range(4):
            with p.here(0, 0, 0, i):
                a, b = (d, w) if i%2 else (w, d)
                facade(p, a, b, y, 6, field if not y else LINING, not i and not y,
                       hinged, blind=roof=='backed' and i==2)
    crown(p, w, d, 12 if upper else 6, roof)
    for y in ([0, 6] if upper else [0]):
        for x in (-w//2, w//2):
            p.line(x, y+5, 1-d, x, d-1, bark('dark_oak', 'z'))
            for z in (1-d//2, d//2):
                drop(p, x, y+5, z, y+4)
    if upper:
        stairs(p, w-2, 3, 6)
        p.mark('sight', name+'_loft', (0, 7, -3), 'loft', district=district)
    p.mark('door', name, (0, 1, d), use, district=district)


def crane(p, x, z, height=9):
    """A lifting frame and a single suspended stone block."""
    for a in (-1, 1):
        p.post(x+a, z, 1, height, TIMBER)
        p.set(x+a, 1, z, BRICK)
        p.set(x+a, height-1, z, RIB)
    p.line(x-3, height, z, x+6, z, bark('dark_oak', 'x'))
    for j in range(1, 4):
        p.set(x+j+1, height+j-4, z, stair('dark_oak', 'east', True))
        p.set(x+j+1, height+j-3, z, bark('dark_oak', 'x'))
    p.post(x+5, z, 4, height-1, 'chain')
    p.set(x+5, 3, z, BLUE)
    p.set(x-2, height-1, z, BOOT)
    p.set(x, height+1, z, lamp(False))
