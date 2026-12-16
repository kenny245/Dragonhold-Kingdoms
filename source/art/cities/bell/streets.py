"""Street sections. East freight stays low, the paper road enters above the book market."""
from functools import lru_cache
from marches import bark, slab, stair
from .masonry import (BOOKS, CARAVAN, COURT, INLAY, LANE, PAPER, POST, SKY,
                      GOLD, INDIGO, LAMP, LIME, QUARTZ, SIDES, STONE, TURQUOISE, WOOD, beacon, star)
from .portal import LEVELS, approach, approach_height


@lru_cache(None)
def terrace(variant, z):
    low, high = LEVELS[variant]
    if z < -55:
        if variant == 'A':
            return high - sum(min(2, max(0, start-z)) for start in (-57, -63))
        return high + sum(min(4, max(0, start-z)) for start in (-56, -63))
    if z < 60:
        return approach_height(variant, z)
    return low if variant == 'A' else low - min(3, max(0, z-124))


def grade(variant, x, z):
    # The sides take different loads. A dry contour road runs from the west
    # orchards to the iwan. The east approach meets the lower unloading dock.
    low, high = LEVELS[variant]
    y = terrace(variant, z)
    if x <= -91:
        y += min(max(0, high-y), -91-x) if z > 10 else 0
    if x >= 91:
        y -= min(max(0, y-low), x-91)
    return y


def court(p, x0, z0, x1, z1, trim=QUARTZ, base=STONE, cut=2):
    """Small clipped courts with paved borders and open paving at every threshold."""
    for z in range(z0, z1+1):
        n = max(0, cut-min(z-z0, z1-z))
        for x in range(x0+n, x1-n+1):
            y = grade(p.variant, x, z)
            edge = min(x-x0-n, x1-n-x, z-z0, z1-z)
            material = trim if edge == 1 else base
            if edge >= 3 and x%11 == 3 and z%9 == 3:
                material = LAMP
            p.set(x, y, z, material)


def avenue(p, x, z, a, b, half=4):
    """Level cross streets and graded north-south sections with solid stair footings."""
    assert x == a or z == b
    north = x == a
    for i in range(min(z, b), max(z, b)+1) if north else range(min(x, a), max(x, a)+1):
        for off in range(-half-1, half+2):
            u, v = (x+off, i) if north else (i, z+off)
            y = grade(p.variant, u, v)
            edge = abs(off)
            material = (LIME if edge > half else INDIGO if edge == half else
                        QUARTZ if off == 0 else STONE)
            if edge == half-1 and i%10 == 0:
                material = LAMP
            if north:
                for dz, face in ((1, 'north'), (-1, 'south')):
                    if grade(p.variant, u, v+dz) < y:
                        p.set(u, y-1, v, STONE)
                        material = stair('quartz' if edge in (0, half) else STONE, face)
                        break
            p.set(u, y, v, material)


def terrace_edge(p, x, start, end):
    """Planted returns alongside flights. Their height follows the step, never a tall slab."""
    for s in SIDES:
        for z in range(start, end+1):
            for off in range(6, 10):
                u = x+s*off
                y = grade(p.variant, u, z)
                p.set(u, y, z, LIME if off == 6 else 'grass_block')
                if off == 6:
                    p.set(u, y+1, z, LAMP if z%7 == 0 else 'bricks')
                    p.set(u, y+2, z, slab('quartz'))
                elif (z+off)%4 == 0:
                    p.set(u, y+1, z, 'cornflower')


def grove(p, x, z, h=5, color='oak', reach=3):
    """Pruned mulberries. Draw soil under the full crown, including overhanging twigs."""
    leaves = color+'_leaves persistent=true distance=1'
    for a in range(-reach, reach+1):
        for b in range(-reach, reach+1):
            d = a*a+b*b
            if d > reach*reach+1:
                continue
            p.set(x+a, 0, z+b, 'grass_block' if d >= 2 else 'rooted_dirt')
            if d <= 2:
                p.set(x+a, 1, z+b, 'azure_bluet' if (a+b)%2 else 'grass')
            for y in range(h-1, h+3):
                if d+2*abs(y-h) <= reach*reach+1 and (y <= h or d <= (reach-1)**2+1):
                    p.set(x+a, y, z+b, leaves)
    p.post(x, z, 1, h, bark(color))
    for s in SIDES:
        p.set(x+s, h-1, z, bark(color, 'x'))
        p.set(x, h, z+s, bark(color, 'z'))


def garden(p, x, z, w=3, d=3, tree=True):
    """Raised seat edges with herbs and a lamp on each corner."""
    with p.here(x, grade(p.variant, x, z), z):
        p.line(-w, 0, -d, w, d, 'grass_block')
        if tree:
            grove(p, 0, 0, 5, 'birch', min(w-1, d-1, 3))
        p.band(w, d, 0, STONE)
        p.band(w, d, 1, slab('quartz'))
        for s in SIDES:
            for t in SIDES:
                p.set(s*w, 1, t*d, LAMP)
                p.set(s*(w-1), 1, t*(d-1), 'flowering_azalea')
        for i in range(2-w, w-1):
            for s in SIDES:
                p.set(i, 1, s*(d-1), 'cornflower' if i%2 else 'oxeye_daisy')


def roads(p):
    # The nine courts are islands connected by strips of street. Do not flatten
    # the spaces between neighbourhoods or force the far terrain onto one plane.
    for bounds in (
            (-52, 130, 52, 178), (-23, 176, 23, 191),            # caravanserai
            (-58, 67, 69, 118), (-91, 58, 90, 68),              # book bazaar
            (-46, -54, 45, 32), (-44, 30, 44, 44),              # dial
            (-81, -47, -42, 32), (41, -54, 89, 31),            # library and observatory
            (-102, -116, -9, -72), (-12, -93, 38, -72),        # calendar palace
            (-168, -43, -90, 32), (-194, 26, -164, 50),        # west homes
            (-250, 17, -197, 55), (-234, 52, -194, 78),       # mulberry mill
            (99, 15, 189, 55), (99, 67, 187, 99),             # inlay
            (198, 38, 260, 54), (194, 68, 264, 95)):           # pack yard
        court(p, *bounds)
    # Horizontal cart road. The western arm enters on the high contour, then
    # the grade at x=-85 steps down to the shared low bazaar crossing.
    for args in (
            (-278, 38, -15, 38), (-85, 62, 276, 62), (-50, 119, 112, 119, 3),
            (-50, 152, 52, 152, 3), (-246, -7, -134, -7, 3),
            (-152, -45, 86, -45, 3), (-153, -22, -41, -22, 2),
            (-103, -74, 57, -74, 3), (-51, -57, 56, -57, 2),
            (103, 103, 176, 103, 3), (166, 12, 246, 12, 3),
            (-247, 53, -197, 53, 2), (195, 92, 257, 92, 2)):
        avenue(p, *args)
    for args in (
            (0, -26, 0, 208), (-85, -39, -85, 62), (-52, -101, -52, 118, 3),
            (55, -21, 55, 119, 3), (113, 17, 113, 119, 3), (162, 12, 162, 103, 3),
            (-45, 119, -45, 152, 3), (46, 119, 46, 152, 3),
            (-239, -7, -239, 53, 2), (-133, -7, -133, 38, 2), (-152, -45, -152, 38, 2),
            (-110, -45, -110, 38, 2), (190, 12, 190, 92, 3), (245, 12, 245, 41, 2),
            (-6, -74, -6, -54, 2), (32, -74, 32, -6, 3), (78, -74, 78, -49, 2),
            (-86, -74, -86, -45, 2)):
        avenue(p, *args)
    for x in (-85, -52, 55):
        terrace_edge(p, x, 45, 56)
    for x in (-52, -6, 32):
        terrace_edge(p, x, -69, -58)
    for x in (-45, 0, 46):
        terrace_edge(p, x, 123, 129)
    approach(p, p.variant)
    for x, z in ((0, 152), (0, 119), (0, 92), (0, 62), (-85, 38), (-85, 62),
                 (55, 62), (113, 62), (162, 62), (-110, -22), (-152, -22), (-52, -45),
                 (-52, -74), (32, -74), (190, 62), (113, 103), (-239, 38)):
        star(p, x, z, grade(p.variant, x, z), 3)
    for x, z in ((-68, 62), (-32, 62), (-12, 62), (13, 62), (34, 62),
                 (74, 62), (93, 62), (134, 62), (151, 62), (176, 62),
                 (203, 62), (223, 62), (248, 62), (267, 62), (-266, 38),
                 (-245, 38), (-228, 38), (-207, 38), (-194, 38), (-156, 38),
                 (-139, 38), (-120, 38), (-100, 38), (-73, 38), (-40, 38)):
        y = grade(p.variant, x, z)
        for s in SIDES:
            p.set(x, y, z+s*5, STONE)
            beacon(p, x, z+s*5, y)
    for key, x, z, district in (
            ('mulberry_lane', -274, 38, PAPER), ('pack_road', 272, 62, CARAVAN),
            ('postal_road', 0, 204, POST), ('folio_cross', 0, 62, BOOKS),
            ('blue_cross', 162, 62, INLAY), ('almanac_way', -52, -74, COURT),
            ('western_court', -110, -22, LANE), ('arc_steps', 55, 38, SKY)):
        p.mark('road', key, (x, grade(p.variant, x, z)+1, z), 'cart', district=district)
