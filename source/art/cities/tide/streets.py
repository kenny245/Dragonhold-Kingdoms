"""Survey grades and walking streets. Nothing outside the authored yards is levelled."""
from marches import bark, lamp, stair
from .joinery import (BEAM, BRONZE, COPPER, IVORY, SILL, TEAL, VERDIGRIS,
                      bollard, hip, lantern, vault)


def grade(x, z):
    # Three steps at the land gate, two in the well court. The raised northern
    # platform narrows at each terrace, leaving low side lanes to the houses.
    if z >= 165 and x <= -40:
        return min(3, z-164, -39-x)
    if z > -10:
        return 0
    well = max(0, min(2, -9-z, -66-x, x+150))
    lip = max(0, min(3, -46-z))
    court = max(0,min(3, -77-z, 57-abs(x))) + max(0,min(3,-91-z,52-abs(x)))
    return max(well, lip) + court


def paving(p, x, z, mat):
    h = grade(x,z)
    if h:
        for dx, dz, face in ((0,1,'north'),(0,-1,'south'),(1,0,'west'),(-1,0,'east')):
            if grade(x+dx,z+dz) < h and grade(x-dx,z-dz) == h+1:
                mat = stair(IVORY, face)
                break
            # Last step of a flight also needs a tread.
            if grade(x+dx,z+dz) < h and grade(x-dx,z-dz) == h:
                mat = stair(IVORY, face)
                break
    p.set(x, h, z, mat)


def patch(p, x, z, a, b, trim=0):
    for i in range(x,a+1):
        for j in range(z,b+1):
            if min(i-x,a-i) + min(j-z,b-j) < trim:
                continue
            tone = (i*17+j*3+i*j) % 29
            paving(p, i, j, SILL if tone in (1,2,9) else 'sandstone' if tone == 4 else IVORY)


def boulevard(p, x, z, end, *, vertical=False, r=4):
    for i in range(z if vertical else x, end+1):
        for n in range(-r,r+1):
            a,b = (x+n,i) if vertical else (i,z+n)
            if abs(n) == r:
                mat = TEAL if i%13 else 'sea_lantern'
            elif abs(n) == r-1:
                mat = SILL
            elif (i+32)%24 == 1 and not n:
                mat = BRONZE
            else:
                mat = IVORY if (i+n)%8 else 'sandstone'
            paving(p, a, b, mat)


def ground(p):
    # Distinct forecourts, leaving the northern bank and outer slopes untouched.
    for yard in (
            (-124, 133, -36, 203, 13), (-100,190,-77,218,7),
            (-136,75,-27,133,9), (-134,0,-35,75,7),
            (-148,-89,-66,-1,13), (-61,-144,61,-42,17),
            (48,-100,145,-1,16), (47,1,139,47,14), (44,42,139,128,12),
            (27,112,110,151,13), (22,139,89,196,17),
            (-269, 29,-214,72,5), (-275,-14,-218,34,6),
            (-217,10,-189,41,4), (178,16,227,68,12),
            (226,-36,279,63,12), (-177,57,-145,85,7)):
        patch(p, *yard)

    for x, first, last, r in (
            (-88,-3,218,4), (-80,-54,-3,3), (-141,-76,73,3), (-51,-115,132,3),
            (-46,13,128,2), (-169,24,72,2), (-214,22,72,3),
            (-105,93,135,2), (-136,90,111,2), (-32,16,47,3),
            (55,-112,43,3), (99,-88,139,4), (141,-87,30,3),
            (48,53,154,2), (87,118,181,3), (185,22,63,3), (225,22,63,3)):
        boulevard(p, x, first, last, vertical=True, r=r)
    for z, first, last, r in (
            (-113,-55,114,3), (-54,-141,141,4), (-3,-141,-30,3),
            (-3,40,141,3), (22,48,280,4), (40,-88,100,4),
            (72,-280,-47,4), (96,-129,-9,4), (132,-120,101,4),
            (79,45,99,2), (119,45,134,3), (154,38,86,3),
            (192,-92,-9,3), (192,9,78,3), (24,-215,-169,3),
            (63,135,225,3), (52,-143,-89,2), (86,-142,-107,2),
            (63,-52,-13,3), (38,-142,-88,2)):
        boulevard(p, first, z, last, r=r)


def gatehouse(p):
    """An eight-arch toll arcade, with an unobstructed seven-block central gate."""
    for z in (-3,3):
        vault(p, 0, z, 5, 7)
        for x in (-8,8):
            vault(p, x, z, 3, 6)
        p.line(-11, 7, z, 11, z, SILL)
        for x in range(-10,11,2):
            p.set(x, 7, z, VERDIGRIS)
    for x in (-11,-5,5,11):
        p.line(x, 6, -3, x, 3, bark(BEAM,'z'))
        lantern(p,x,0)
    p.slabbox(-11, -4, 11, 4, 8, IVORY)
    hip(p, 12, 4, 8, 'bricks', BRONZE)
    for x in (-8,8):
        with p.here(x,0,0):
            for a in (-2,2):
                for b in (-2,2):
                    p.post(a,b,9,15,IVORY)
                p.line(-2, 14, a, 2, a, COPPER)
                p.line(a, 14, -2, a, 2, COPPER)
            p.slabbox(-2, -2, 2, 2, 15, SILL)
            hip(p, 3, 3, 15, VERDIGRIS, COPPER)
            p.post(0,0,12,14,'sea_lantern')


def trellis(p, x, z, y, size):
    """A small walled garden with a spreading olive and a wooden bench."""
    with p.here(x,y,z):
        p.slabbox(-3, -3, 3, 3, 0, IVORY)
        p.band(3, 3, 1, SILL)
        p.slabbox(-2, -2, 2, 2, 1, 'grass_block')
        p.post(0,0,2,size+3,bark('acacia'))
        for a in range(-3,4):
            for b in range(-3,4):
                r = a*a+b*b
                if r in (2,5,8) and (a+b)%3:
                    p.set(a,2,b,'azure_bluet' if a > b else 'cornflower')
                if r <= 11:
                    p.set(a, size+4-(r>5), b, p.leaves)
                    if r < 6:
                        p.set(a, size+3, b, p.leaves)
        p.line(-1,1,3,1,3, stair(p.wood))
        for s in (-3,3):
            p.set(s, 2, 3, lamp(False))


def streetscape(p):
    with p.here(-88,3,174):
        gatehouse(p)
        p.mark('gate','south',(0,1,0),'land',district='gate')
    with p.here(-164,0,72,1):
        gatehouse(p)
        p.mark('gate','west',(0,1,0),'salt_road',district='garden')
    for x,z in ((-152,84),(-153,54),(-134,20),(-134,-25),(-105,-67),(-73,-38),
                (-135,117),(-113,196),(-55,189),(134,4),(110,-92),(139,55),(139,93),
                (75,139),(52,161),(207,56),(-180,35),(157,38)):
        trellis(p,x,z,grade(x,z), 3+abs(x*z)%3)
    for x,z in ((-94,207),(-82,207),(-93,161),(-83,161),(-94,135),(-82,121),
                (-93,80),(-83,66),(-94,47),(-83,35),(-93,4),(-83,-6),
                (-145,29),(-135,68),(-158,67),(-169,78),(-191,67),(-212,77),
                (-234,66),(-252,78),(-272,67),(-58,101),(-44,91),(-25 if p.variant == 'B' else -18,101),
                (-52,138),(-17,126),(-36,47),(30,47),(48,34),(85,35),
                (-65,-50),(-45,-59),(43,-59),(63,-49),(94,-40),
                (104,11),(94,36),(104,78),(94,108),(104,128),(61,127),
                (88,160),(28,175),(54,191),(131,17),(159,27),(184,17),
                (208,27),(232,17),(256,27),(276,17)):
        y = grade(x,z)
        if p.get(x,y,z) == 'air':
            patch(p,x-1,z-1,x+1,z+1)
        bollard(p,x,z,y)
