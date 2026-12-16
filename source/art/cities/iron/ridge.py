"""The streets and the cliff section. Only the visible shell and the worked rock are drawn.
CityPlan's per-column foundation joins the bottommost block to the natural substrate.
"""
from math import sin
from marches import bark, lamp, slab, stair
from .fittings import STONE, CAST, tally
from .stone import (BRICK, TILE, CUT, RIB, BOOT, BRASS, BLUE, ASH, LIGHT, grain,
                    beacon, arch, crest, drop, loot, room)

LEVELS = {'A': (18, 38), 'B': (14, 30), 'C': (10, 22)}
SCREE = ('stone', 'andesite', 'tuff', 'stone', 'cobblestone', 'coarse_dirt', 'grass_block')
COBBLE = ('stone_bricks', ASH, 'stone_bricks', 'andesite', 'stone', 'stone_bricks', 'stone_bricks')
VEINS = ('tuff', 'tuff', 'andesite', 'stone', 'andesite', 'deepslate', 'tuff')


def pad(p, x1, z1, x2, z2, paving=COBBLE):
    for x in range(x1, x2+1):
        for z in range(z1, z2+1):
            p.set(x, 0, z, paving[grain(x, z) % len(paving)])


def way(p, x, z, end, y=0, width=3, north=False):
    """A pale centre, bronze course and protected dark margins."""
    for b in range(-width, width+1):
        stone = CUT if abs(b) == width else ASH if b else 'stone_bricks'
        if north:
            p.line(x+b, y, z, x+b, end, stone)
        else:
            p.line(x, y, z+b, end, z+b, stone)
    for a in range(min(x if not north else z, end), max(x if not north else z, end)+1, 7):
        for s in (-width, width):
            p.set(x+s if north else a, y, a if north else z+s, LIGHT if (a//7)%2==(s>0) else BRASS)


def lowlands(p):
    # The approach narrows to one road in the south, leaving the surrounding land untouched.
    for z in range(-4, 161):
        if z <= 45:
            w = 266 - max(0, 20-z)//2
        elif z <= 87:
            w = 212 - (z-45)//4
        elif z <= 119:
            w = 130 - (z-87)
        elif z <= 141:
            w = 90 - 2*(z-119)
        else:
            w = max(9, 45-2*(z-141))
        west = max(w, 278 if 30 <= z <= 42 else 265 if 12 <= z <= 60 else 0)
        for x in range(-west, w+1):
            j = grain(x, z)
            palette = SCREE if abs(x)>140 or abs(x)>w-6 else COBBLE
            pat = grain(x//4,z//3) if palette==SCREE and j%5 else j
            p.set(x, 0, z, palette[pat % len(palette)])
    way(p, -278, 36, 266, width=4)
    way(p, 0, 160, -4, width=4, north=True)
    way(p, -116, 82, 116)
    way(p, -84, 119, 84)
    for s in (-1, 1):
        for a, b in ((116, 82), (47, 119), (85, 82)):
            way(p, a*s, 36, b, north=True)
        way(p, s*37, 36, 0, north=True)
        way(p, s*185, 36, 51, north=True)
    for i in range(-265, 256, 14):
        if abs(i)>10 and not 240<abs(i)<264:
            beacon(p, i, 42 if i%3 else 30, 3)
    for x in (-6, 6):
        for z in (12, 23, 50, 72, 91, 110, 143, 156):
            beacon(p, x, z)


def section(x, z, variant):
    """Height of solid rock before opening the transport gallery and cutting the stairs."""
    m, top = LEVELS[variant]
    front = max(0, min(1, (-z-4+1.7*sin(x/11)+1.3*sin(x/7))/11))
    back = max(0, min(1, (-z-57+2.1*sin(x/13)+sin(x/4))/18))
    if variant == 'A':
        # A continuous, sharply cut stratum, then the upper bench.
        a = round(m*front*.35) + (m-round(m*.35) if front>.45 else 0)
        b = round((top-m)*back)
    elif variant == 'B':
        a = round(m*front)
        b = round((top-m)*back)
    else:
        a = (0, 3, 6, 8, m)[int(front*4)]
        b = (0, 3, 6, 9, top-m)[int(back*4)]
    return a+b


def ridge(p, variant):
    m, top = LEVELS[variant]
    for z in range(-5, -167, -1):
        radius = (210 if z>=-56 else max(130,210+4*(z+56)) if z>=-80
                  else 130+min(0,z+100) if z>=-134 else max(18,96+3*(z+134)))
        radius += round(3*sin(z/4)+3*sin(z/9))
        for x in range(-radius, radius+1):
            h = section(x, z, variant)
            if abs(x)<=25 and z>=-66:
                p.set(x, 0, z, COBBLE[grain(x,z)%7])
                if variant == 'A':
                    # Keep a rock crown above the old haulway. No implicit fill can close the passage.
                    p.set(x, m, z, 'tuff')
                    p.set(x, 10, z, VEINS[grain(x,z)%7])
                continue
            j = grain(x,z)
            face = section(x,z+1,variant) if z<-5 else 0
            if abs(x)==26 and z>=-66 or z==-67 and abs(x)<=25:
                face = 0
            # The shoulders and rear of the high bench fray into irregular slopes.
            # Keep the inhabited ledges at full height even in the compact terrace plan.
            margin = (24 if z>=-56 else 30 if z>=-115 else 16)
            edge = min(1, (radius-abs(x))/margin, (167+z)/30)
            if edge<1:
                h = max(0,round(h*edge + sin(x/5)*sin(z/7)*2))
                face = min(face,max(0,h-2))
            if h > face:
                for b in range(face+1, h):
                    stone = VEINS[(b//3 + j%3)%len(VEINS)] if variant != 'C' else BRICK
                    p.set(x, b, z, RIB if x%9==0 and variant=='C' else stone)
            level = h in (m, top) and edge==1
            palette = COBBLE if level else SCREE
            pat = grain(x//3,z//3) if not level and j%5 else j
            p.set(x, h, z, palette[pat % len(palette)])
    way(p, -171, -23, 171, m, width=4)
    way(p, -90, -86, 90, top, width=4)
    way(p, 0, -86, -104, top, width=4, north=True)
    for x in (-37, 37):
        way(p, x, -20, -39, m, north=True)
        way(p, x, -77, -86, top, north=True)
    for i in range(-153, 160, 14):
        if abs(i) > 30 and abs(abs(i)-37)>5:
            with p.here(i, m, -17):
                if p.get(0,0,0)=='air':
                    p.post(0,0,-2,0,RIB)
                beacon(p, 0, 0, 3)
    for i in (-81, -63, -47, -23, -7, 7, 23, 47, 63, 81):
        with p.here(i, top, -80):
            beacon(p, 0, 0, 3)


def flight(p, x, z, bottom, to, length, bridge=False, covered=False):
    """Northbound seven-wide public stair. Landing lengths depend on the grade.
    The south cell is the lower landing. The cell at z-length is the upper landing.
    """
    gain = to-bottom
    assert 0 < gain < length
    prev = 0
    for j in range(length+1):
        h = (j*gain+gain//2)//length
        a = z-j
        # Remove the stepped rock profile in this passage, never an adjoining house.
        p.fill(x-4, bottom, a, x+4, to, a, None)
        if bridge and 5 <= j <= length-6:
            p.line(x-4, bottom, a, x+4, a, CUT)
            for s in (-4, 4):
                if j%6==0 and h:
                    p.post(x+s, a, bottom+1, bottom+h, RIB)
            if h:
                p.line(x-4, bottom+h-1, a, x+4, a, bark('dark_oak', 'x'))
        stone = (stair('deepslate_brick', 'north') if h>prev
                 else 'spruce_planks' if bridge else ASH)
        p.line(x-3, bottom+h, a, x+3, a, stone)
        for s in (-4, 4):
            p.set(x+s, bottom+h, a, RIB)
            p.set(x+s, bottom+h+1, a, CUT if bridge else BRICK)
            if j%6==0:
                p.set(x+s, bottom+h+2, a, lamp(False))
        prev = h
    if covered:
        # The inner stair is pierced into the rock. Two tall openings frame the climb.
        for j in range(0, length//2+1):
            a = z-j
            h = (j*gain+gain//2)//length
            for s in (-4,4):
                p.post(x+s, a, bottom+h+1, bottom+h+7, RIB if j%5==0 else 'tuff')
            p.line(x-4, bottom+h+7, a, x+4, a, BRICK)
            if not j%5:
                p.line(x-4, bottom+h+6, a, x+4, a, bark('dark_oak','x'))
                drop(p, x, bottom+h+6, a, bottom+h+5)
    if bridge:
        # Transverse lintels around the lane below the longest span.
        for j in (length-12,length-6):
            h = (j*gain+gain//2)//length
            if h >= 8:
                arch(p, x, z-j, bottom, 3, h-2)


def bend(p, side, m):
    """The valley's lateral dogleg with a broad turning landing."""
    # Seven rises on each run. The outgoing and returning flights use different ledges.
    x, a = 186*side, 171*side
    way(p, x, 26, 0, north=True)
    flight(p, x, 0, 0, m//2, 9)
    for z in range(-13, -8):
        x1, x2 = sorted((x, a))
        p.fill(x1-4, 0, z, x2+4, m, z, None)
        p.line(x1-4, m//2, z, x2+4, z, ASH)
        if z == -13:
            p.line(x1-4, m//2+1, z, x2+4, z, CUT)
    flight(p, a, -12, m//2, m, 8)
    p.line(a-4, m, -26, a+4, -20, ASH)
    p.fill(a-4, m+1, -26, a+4, m+2, -20, None)


def stairs(p, variant):
    m, top = LEVELS[variant]
    for x in (-37, 37):
        flight(p, x, 0, 0, m, 19, covered=x>0)
        flight(p, x, -39, m, top, 38, bridge=x>0)
        p.mark('road', 'inner' if x>0 else 'west_stair', (x, m+1, -21), 'stair', district='gallery')
        p.mark('sight', 'trestle' if x>0 else 'return', (x, top+1, -77), 'outlook', district='crown')
    if variant=='B':
        for s in (-1,1):
            bend(p,s,m)


def bridge(p, h, covered):
    for x in range(-26, 27):
        a = abs(x)
        for z in (-27,-19):
            p.set(x, h+1, z, CUT)
            if x%6 == 0:
                p.set(x, h+2, z, lamp(False))
            y = max(5, h-1-max(0, 5-abs(a-14))-(a//20))
            p.post(x, z, y, h-1, BRICK)
            if a in (12, 13, 14, 25, 26):
                p.post(x, z, 1, h-1, RIB if a in (13,25) else BRICK)
                p.set(x, 2, z, BRASS)
        if not x%6:
            p.line(x, h-1, -27, x, -19, bark('dark_oak','z'))
    if covered:
        for x in range(-24,25,6):
            with p.here(x,h,-23,1):
                arch(p,0,0,span=3,rise=5)
                drop(p,0,6,0,4)
        for z in range(-5,6):
            y = h+7+(5-abs(z))//2
            p.line(-26,y,-23+z,26,-23+z,TILE if z else BRASS)
            if z:
                p.line(-26,y-1,-23+z,26,-23+z,BRICK)


def chamber(p):
    """Sealed sample collection with two public exits. Old freight marks point the way."""
    with p.here(0, 0, -55):
        room(p, 'sample_room', 'haulway', 'samples', 13, 8, 'backed')
        p.fill(13, 1, -2, 14, 4, 2, None)
        for z in (-5, 0, 5):
            for x in range(-10, -1, 2):
                p.set(x, 1, z, BOOT)
                p.set(x, 2, z, ['tuff', 'iron_ore', 'calcite', 'copper_ore', 'amethyst_block'][x//2+5])
                p.set(x, 3, z, 'glass')
        p.line(-1, 0, -4, 1, 8, BRASS)
        p.line(1, 0, 0, 13, 0, BRASS)
        p.line(2, 1, -6, 10, -6, RIB)
        for x in (2, 6, 10):
            p.set(x, 2, -6, lamp(False))
        tally(p, 4, 1, -6, STONE)
        tally(p, 8, 1, -6, CAST)
        p.set(3, 2, -6, 'chiseled_stone_bricks')
        p.set(5, 2, -6, slab('andesite'))
        p.set(7, 2, -6, 'chiseled_deepslate')
        p.set(9, 2, -6, 'polished_blackstone_wall')
        crest(p, 6, 5, -7)
        loot(p, 'sealed_assay', 'rare', 'haulway', 6, 1, -4)
        p.mark('sight','side_exit', (13,1,0),'tunnel',district='haulway')


def haulway(p, variant):
    m, top = LEVELS[variant]
    way(p, 0, 26, -46, north=True)
    way(p, 22, 30, -55, north=True)
    way(p, 13, -55, 22)
    for x in (0, 22):
        for z in range(-44, 30, 6):
            p.set(x, 0, z, BLUE)
            p.set(x+1, 0, z+1, BRASS)
            p.set(x-1, 0, z+1, BRASS)
    if variant=='A':
        p.fill(-25, 10, -5, 25, m, -5, 'tuff')
        p.fill(-25, 10, -66, 25, m, -66, 'andesite')
        for x in (-17, -8, 8, 17):
            p.fill(x-1, 1, -44, x+1, 9, -6, 'tuff')
            for z in (-38,-29,-20,-11):
                p.fill(x-1, 1, z-2, x+1, 5, z+2, None)
        for z in (-42, -30, -18, -6):
            for x, span in ((0, 6), (22, 3), (-22, 3)):
                arch(p, x, z, span=span, rise=8)
                drop(p, x, 9, z, 5)
        # A slit line in the intact crown, visible from the lower approach.
        for x in range(-24,25,4):
            p.set(x, 13, -5, RIB)
            p.set(x+1, 13, -5, LIGHT)
            p.set(x+1, 13, -4, 'orange_stained_glass')
        p.mark('landmark','cave', (0,1,-9),'rock_gallery',district='haulway')
    else:
        bridge(p, m, variant=='B')
        for s in (-1,1):
            for z in (-11,-36):
                for a in range(5):
                    h = (5-a) if variant == 'C' else 2
                    p.fill((12+a)*s,1,z-4,(12+a)*s,h,z+3,'andesite' if a%2 else 'stone_bricks')
            for z in (-8,-32,-42):
                beacon(p,s*6,z,3)
        p.mark('landmark','cut', (0,1,-9), 'valley' if variant=='B' else 'quarry',district='haulway')
    chamber(p)
