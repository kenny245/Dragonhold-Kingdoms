"""Domestic and work spaces of the cross streets, village, and outlying farms."""
from marches import bark, front, lamp, slab, stair
from .joinery import (BEAM, BOTH, BRASS, CLOTH, DARK, FENCE, GILT, GLASS, LIGHT, LIME,
                      OAK, PLASTER, POST, STONE, TIE, arch, counter, doorway, entry,
                      find, flight, flour, flue, frame, home, oven, pendant, pier, roof,
                      sheaf, stall, standard, table)

JOBS = ('shepherd', 'farmer', 'fletcher', 'cartographer', 'leatherworker', 'mason',
        'librarian', 'toolsmith')
TIMBER = ('oak', 'spruce', 'oak', 'dark_oak')
WALL = (PLASTER, LIME, 'terracotta', 'sandstone', PLASTER, 'smooth_sandstone')


def tree(p, x, z, n):
    """Trimmed fruit trees and taller poplars at the ends of row plots."""
    wood = 'birch' if n % 3 == 0 else 'oak'
    h = 5+n % 4
    p.post(x, z, 1, h, bark(wood))
    for j in range(-2, 4):
        r = (2, 3, 3, 3, 2, 1)[j+2]
        if n % 3 == 0:
            r = max(1, r-1)
        for i in range(-r, r+1):
            for k in range(-r, r+1):
                if i*i+k*k > r*r+1 or (i == k == 0 and j <= 0):
                    continue
                if abs(i)+abs(k) > r and (i*3+k+j+n) % 5 == 0:
                    continue
                p.set(x+i, h+j, z+k, wood+'_leaves persistent=true distance=1')
    if n % 3 == 0:
        p.post(x, z, h+4, h+5, 'birch_leaves persistent=true distance=1')


def trough(p, x, z, n):
    """Low, irrigated planters mark the pedestrian lane."""
    for i in range(n):
        p.set(x+i, 1, z, 'grass_block')
        p.set(x+i, 2, z, ('poppy', 'azure_bluet', 'pink_tulip', 'red_tulip')[(i+z) % 4])
    for i in (-1, n):
        p.set(x+i, 1, z, 'cut_sandstone')
        p.set(x+i, 2, z, lamp(False))


def work_corner(p, job, lane):
    """Inside the west wall, four blocks of frontage. Nothing here acquires a job site."""
    if job == 'shepherd':
        for x in (0, 3):
            p.post(x, 0, 1, 4, POST)
        p.line(0, 4, 0, 3, 0, BEAM)
        for i, color in enumerate(('white','yellow','red')):
            p.set(1, i+1, 0, color+'_wool')
            p.set(2, 3-i, 0, color+'_wool')
        p.line(1, 1, 2, 2, 2, slab('oak', True))
        p.set(2, 2, 2, 'white_carpet')
    elif job == 'farmer':
        p.line(0, 1, 0, 3, 0, stair('spruce','north'))
        for x in (0, 1, 2):
            p.set(x, 2, 0, 'melon' if x==1 else 'pumpkin')
        p.line(0, 1, 1, 0, 2, bark('spruce','z'))
        flour(p, 0, 2, 2)
        p.set(2, 1, 2, 'hay_block')
    elif job == 'fletcher':
        p.line(0, 1, 0, 0, 2, LIGHT)
        for z in (0, 2):
            p.post(0, z, 2, 3, FENCE)
        p.set(0, 2, 1, 'target')
        p.line(0, 4, 0, 0, 2, TIE)
        p.line(2, 1, 0, 3, 0, bark('birch','x'))
        p.line(2, 2, 0, 3, 0, slab('birch'))
    elif job == 'cartographer':
        # A relief map with the windmill and an inlaid mill stream.
        p.fill(0, 1, 0, 3, 1, 1, DARK)
        for x in range(4):
            p.set(x, 2, 0, 'light_blue_carpet' if x==2 else 'lime_carpet')
            p.set(x, 2, 1, 'light_blue_carpet' if x==1 else 'white_carpet')
        p.set(3, 2, 0, 'potted_oak_sapling')
        p.line(0, 1, 2, 0, 3, 'bookshelf')
        p.set(0, 2, 2, 'bookshelf')
    elif job == 'leatherworker':
        for x in (0, 3):
            p.post(x, 0, 1, 4, bark('spruce'))
        p.line(0, 4, 0, 3, 0, BEAM)
        p.fill(1, 2, 0, 2, 3, 0, 'brown_wool')
        p.set(1, 1, 0, 'orange_wool')
        p.line(0, 1, 1, 0, 2, stair('spruce','west'))
        p.line(2, 1, 2, 3, 2, slab('dark_oak',True))
        p.set(3, 2, 2, 'brown_carpet')
    elif job == 'mason':
        p.line(0, 1, 0, 2, 0, 'stone_bricks')
        p.line(0, 2, 0, 1, 0, 'chiseled_stone_bricks')
        p.set(0, 3, 0, 'stone_brick_wall')
        p.line(0, 1, 2, 3, 2, slab('polished_andesite',True))
        p.set(1, 2, 2, 'flower_pot')
        p.set(2, 2, 2, stair('sandstone','east'))
    elif job == 'librarian':
        p.fill(0, 1, 0, 0, 4, 2, 'bookshelf')
        p.fill(1, 1, 0, 2, 2, 0, 'bookshelf')
        p.line(1, 1, 2, 3, 2, DARK)
        p.set(1, 2, 2, lamp(False))
        p.set(2, 2, 2, 'white_carpet')
        p.set(3, 2, 2, 'flower_pot')
    elif job == 'toolsmith':
        p.fill(0, 1, 0, 2, 1, 1, STONE)
        p.post(0, 0, 2, 4, 'bricks')
        p.set(1, 2, 0, 'shroomlight')
        p.line(0, 3, 0, 2, 0, stair('brick','north',True))
        p.post(2, 0, 2, 4, 'bricks')
        p.line(0, 1, 3, 2, 3, bark('spruce','x'))
        p.set(1, 2, 3, 'polished_blackstone_slab')
    # The two streets have different household fittings. The route
    # from the entrance to the rear sleeping alcove stays on the east.
    if lane == 'roses':
        p.line(0, 5, 0, 3, 0, BEAM)
        if p.get(3,3,0)=='air':
            pendant(p, 3, 3, 0, 2)
    else:
        p.line(0, 5, 0, 0, 3, TIE)
        for z in (1,2):
            if p.get(0,4,z)=='air':p.set(0,4,z,'yellow_wool')
        p.set(0, 4, 3, 'white_wool')


def cottage(p, name, district, job, i, *, w=8, d=8, shop=None, loot=None):
    """Left-hand sleeping alcove, occupied work room and a sunny street entrance."""
    upper = i % 4 != 0 and d >= 7 and w >= 6
    h = 13 if upper else 7
    frame(p, w, d, h, tone=WALL[i % len(WALL)], levels=1+upper, variant=i)
    with p.here(0, 0, 0, i % 2):
        run, length = (d, w) if i % 2 else (w, d)
        top = roof(p, run, length, h, variant=i//2, tile='spruce' if i % 5 == 2 else 'brick',
                   dormers=[(-1, 0)] if run >= 9 and i % 3 == 1 else [])
    x = (0, -1, 1, 0)[i % 4]
    entry(p, d, x=x, half=0, height=3, door=True)
    doorway(p, name, 'house', district, (x, 1, d-1))
    # Separate bed and trade from the hearth without blocking the desk.
    bx, bz = 1-w, 1-d
    home(p, name, job, district, bx, bz)
    p.fill(bx+3, 1, bz, bx+3, 3, bz+1, OAK)
    p.fill(bx, 1, bz+3, bx+1, 3, bz+3, PLASTER)
    p.line(bx, 4, bz+3, bx+3, bz+3, BEAM)
    p.set(bx+1, 2, bz+4, front('wall_torch', 'south'))
    p.line(1, 1, bz, 3, bz, DARK)
    p.set(1, 2, bz, lamp(False))
    p.set(3, 2, bz, 'potted_fern' if i % 2 else 'flower_pot')
    p.fill(-1, 1, bz, 0, 3, bz, 'bookshelf' if job in ('librarian', 'cartographer') else OAK)
    if upper:
        flight(p, w-2, 3)
        p.line(bx, 7, bz, -2, bz, 'bookshelf')
        p.line(bx, 7, -2, bx, 3, stair('oak', 'west'))
        p.line(bx+1, 7, 0, -1, 0, slab('oak', True))
        p.set(-1, 7, 0, DARK)
        p.set(-1, 8, 0, lamp(False))
        p.set(-1, 8, bz, 'potted_fern')
        p.set(-1, 7, bz, LIGHT)
        if i % 3 == 1 or w < 7:
            p.line(-2, 7, 3, 1, 3, stair('spruce', 'south'))
        else:
            p.line(2, 7, bz, 2, -2, 'bookshelf')
            p.line(2, 8, bz, 2, -2, 'bookshelf')
        p.line(0, 11, -d, 0, d, TIE)
        pendant(p, 0, 9, 1, 2)
        p.mark('sight', 'loft_'+name, (0, 7, -2), 'loft', district=district)
    else:
        p.line(w-1, 1, -2, w-1, d-3, STONE)
        p.line(w-1, 2, -2, w-1, 0, 'hay_block' if job == 'farmer' else OAK)
        p.line(0, 6, -d, 0, d, TIE)
    if district in ('roses','weavers'):
        with p.here(bx,0,-1):
            work_corner(p,job,district)
        # A window bench, a cold pantry or a glazed dresser.
        if i % 3 == 0:
            p.line(3,1,d-1,w-2,d-1,stair('dark_oak','south'))
            p.set(w-2,1,d-1,POST)
            p.set(w-2,2,d-1,'potted_poppy')
        elif i % 3 == 1:
            p.fill(3,1,d-1,w-2,2,d-1,'stripped_oak_wood')
            p.line(3,3,d-1,w-2,d-1,slab('dark_oak'))
            p.set(3,1,d-2,'cut_sandstone')
        else:
            p.line(3,1,d-1,w-2,d-1,LIGHT)
            p.line(3,2,d-1,w-2,d-1,'yellow_stained_glass')
            p.line(3,3,d-1,w-2,d-1,slab('dark_oak'))
            p.set(4,2,d-1,'potted_dandelion')
    if shop:
        counter(p, name, shop, district, -3, 1)
    else:
        table(p, bx, d-3, 3, runner='green' if i % 3 else 'red')
    pendant(p, 0, 4, 1, 2)
    if i % 3 == 0:
        flue(p, 2, bz, top)
        p.set(2, 2, bz+1, 'shroomlight')
        p.set(2, 1, bz+1, 'bricks')
        p.line(1, 3, bz+1, 3, bz+1, stair('brick', 'north'))
    if i % 3 == 2 and w >= 8:
        arch(p, -w, -2, d+3, 5)
        p.line(-w, 5, d+1, -2, d+3, STONE)
        p.line(-w, 6, d+3, -2, d+3, slab('brick'))
        trough(p, -w+2, d+3, 2)
    if loot:
        find(p, name, loot, district, 1, 7 if upper else 1, d-2, 'north')


def works(p, name, district, craft, i, *, lodger=True, loot=None):
    """Two-sided workshop. An aisle connects the loading doors and the upper workbench."""
    w, d = 12+(i % 3), 12+(i % 2)
    frame(p, w, d, 13, levels=2, variant=i, tone=WALL[i % len(WALL)])
    with p.here(0, 0, 0, int(i % 3 == 0)):
        top = roof(p, d, w, 13, dormers=[(-1, -6), (-1, 6)]) if i % 3 == 0 else roof(
            p, w, d, 13, variant=i, dormers=[(1, -6), (1, 6)] if craft == 'cloth' else [])
    entry(p, d, half=2)
    with p.here(0, 0, 0, 2):
        entry(p, d, half=2)
    doorway(p, name, craft, district, (0, 1, d-1))
    flight(p, w-3, 4, width=2)
    if lodger:
        home(p, name, {'bake': 'farmer', 'cloth': 'shepherd', 'wood': 'fletcher',
                        'scribe': 'cartographer', 'stone': 'mason'}[craft], district, -10, -9)
        p.fill(-11, 1, -6, -9, 4, -6, OAK)
        p.fill(-6, 1, -10, -6, 4, -7, PLASTER)
        p.set(-9, 2, -5, front('wall_torch', 'south'))
    else:
        p.fill(-10, 1, -9, -7, 2, -6, 'hay_block')
    for x in (-6, 6):
        p.line(x, 12, -d, x, d, TIE)
        for z in (-8, 0, 8):
            pendant(p, x, 4, z, 2)
            pendant(p, x, 10, z, 2)
    if craft == 'bake':
        oven(p, 7, -8)
        flue(p, 7, -9, top)
        for z in (-2, 6):
            p.line(-10, 1, z, -4, z, OAK)
            flour(p, -8, 2, z)
            p.set(-5, 2, z, 'cake')
        p.fill(4, 7, -9, 7, 8, -3, 'hay_block')
    elif craft == 'cloth':
        for z in (-3, 2, 7):
            for x in (-10, -4):
                p.post(x, z, 1, 4, POST)
            p.line(-10, 4, z, -4, z, BEAM)
            for x in range(-9, -4):
                p.post(x, z, 2, 3, 'yellow_wool' if x % 2 else 'white_wool')
        for j, dye in enumerate(('yellow', 'orange', 'red', 'green')):
            p.fill(4+j, 1, -10, 4+j, 3, -6, dye+'_wool')
            p.fill(5, 7, 3*j-9, 6, 9, 3*j-8, dye+'_wool')
    elif craft == 'scribe':
        for z in (-3, 2, 7):
            p.fill(-10, 1, z, -4, 3, z, 'bookshelf')
            p.fill(4, 7, z, 7, 9, z, 'bookshelf')
        for z in (-8, -1, 6):
            table(p, 3, z, 5)
    else:
        for z in (-2, 4, 8):
            material = bark(TIMBER[(z+i) % 4], 'x') if craft == 'wood' else 'andesite'
            p.fill(-10, 1, z, -5, 2, z+1, material)
            p.line(-9, 3, z, -7, z, material)
        p.line(3, 1, -7, 9, -7, 'smooth_stone')
        p.line(4, 2, -7, 6, -7, stair('oak' if craft == 'wood' else 'stone_brick', 'north'))
        for x in range(3, 8, 2):
            p.line(x, 7, -7, x, 7, slab('oak' if craft == 'wood' else 'stone_brick', True))
    for z in (-7, 1, 7):
        table(p, -9, z, 6, 7, runner='green' if z == 1 else 'red')
    p.mark('sight', name+'_upper', (0, 7, 1), craft, district=district)
    if loot:
        find(p, name, loot, district, -7, 7, -10)


def garden(p, i):
    """Civic courts along the smaller streets, each enclosing its own footpath."""
    p.line(-13, 0, -13, 13, 13, 'grass_block')
    p.line(-2, 0, -14, 2, 14, LIME)
    p.line(-14, 0, -2, 14, 2, LIME)
    for x in (-10, 10):
        for z in (-10, 10):
            tree(p, x, z, i+z+x)
        for z in (-5, 5):
            trough(p, x-2, z, 5)
    for z in (-12, 12):
        for x in (-5, 5):
            standard(p, x, z)
    if i % 2:
        stall(p, 6, -1, 1, 'green' if i == 3 else 'orange')
    else:
        p.line(-3, 0, -3, 3, 3, 'polished_andesite')
        p.line(-3, 1, -3, 3, 3, 'cut_sandstone')
        p.line(-2, 1, -2, 2, 2, 'water')
        p.post(0, 0, 1, 4, 'chiseled_sandstone')
        p.set(0, 5, 0, lamp(False))
        for x in (-6, 6):
            p.line(x, 1, -2, x, 2, stair('oak', 'east' if x > 0 else 'west'))


def neighborhoods(p, y):
    """Four residential streets flanked by work courts at the north and south ends."""
    for s in BOTH:
        district = 'roses' if s < 0 else 'weavers'
        for row, a in enumerate((93, 133)):
            face = s*(1-2*row)
            for j, z in enumerate((-50, -20, 20, 50)):
                i = j+row*4+(8 if s > 0 else 0)
                w = (9, 8, 11, 7, 10, 9, 7, 10)[i % 8]
                d = (9, 11, 8, 10, 8, 10, 11, 9)[i % 8]
                with p.here(s*a, 0, z, 3 if face == 1 else 1):
                    p.line(-2, 0, d, 2, 18, LIME)
                    p.line(-w-2, 0, -d-2, w+2, d+2, 'coarse_dirt')
                    cottage(p, 'house_'+str(i), district, JOBS[(i+row) % 8], i, w=w, d=d,
                            loot='local' if i in (2, 15) else None)
                    if not i % 2:
                        tree(p, w-1, d+5, i)
                    else:
                        trough(p, w-5, d+3, 4)
                    p.line(-w, 1, -d-4, w, -d-4, FENCE)
                    p.line(-w+1, 1, -d-3, w-1, -d-3, 'oak_leaves persistent=true distance=1')
            for k, z in enumerate((-136, -95, 95, 136)):
                n = 8*int(s > 0)+row*4+k
                ward = ('scribes' if s < 0 else 'craft') if z < 0 else ('mill' if s < 0 else 'yard')
                with p.here(s*a, y(z), z, 0 if k in (0, 2) else 2):
                    if n in (0, 5, 7, 10, 12, 15):
                        garden(p, n)
                        continue
                    p.line(-3, 0, -16, 3, 16, LIME)
                    craft = ('stone', 'scribe', 'bake', 'wood', 'scribe', 'cloth', 'bake', 'cloth',
                             'cloth', 'stone', 'wood', 'bake', 'stone', 'wood', 'cloth', 'bake')[n]
                    works(p, 'works_'+str(n), ward, craft, n,
                          lodger=n not in (4, 11), loot='explore' if n == 9 else None)
    p.mark('road', 'rose_lane', (-113, 1, -43), 'lane', district='roses')
    p.mark('road', 'cloth_lane', (113, 1, -43), 'lane', district='weavers')
