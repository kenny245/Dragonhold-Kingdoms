"""The royal drum, with a public bridge, a cellar, and a lantern gallery."""
from marches import bark, front, lamp, seq, stair
from .canopy import antler
from .roundhouse import pendant, reward, ring


def annulus(p, lo, hi):
    for x in seq(-hi,hi):
        for z in seq(-hi,hi):
            d = ring(x,z)
            if lo<=d<=hi:
                yield x,z,d


def vaulted_store(p):
    # The western walk descends directly into the stone root cellar.
    for x in seq(-13,-1):
        for z in seq(-13,-1):
            p.set(x,-6,z,'mossy_stone_bricks' if (x-z)%4 else 'polished_andesite')
            if x in (-13,-1) or z in (-13,-1) and not (-10<=x<=-8 and z==-1):
                p.post(x,z,-5,-1,'stone_bricks')
            p.set(x,-1,z,bark('dark_oak','x') if z%4==0 else 'stone_bricks')
            if p.get(x,0,z)=='air':
                p.set(x,0,z,'grass_block')
    for z in (-11,-6,-3):
        p.line(-6,-5,z,-3,z,'stripped_spruce_wood')
        for x in (-6,-3):
            p.post(x,z,-4,-2,bark('oak'))
        p.line(-6,-2,z,-3,z,bark('oak','x'))
        p.line(-5,-4,z,-4,z,'hay_block' if z==-3 else 'honeycomb_block')
    for x,z in ((-10,-11),(-7,-5),(-3,-8)):
        p.set(x,-2,z,lamp())
    for i in range(6):
        z = -2-i
        p.fill(-10,-i,z,-8,2,z,None)
        p.line(-10,-i,z,-8,z,stair('stone_brick','south'))
        if i<5:
            p.fill(-10,-5,z,-8,-i-1,z,'stone_bricks')
    for x in (-11,-7):
        p.line(x,1,-8,x,-2,'oak_fence')
        p.set(x,2,-2,lamp(False))
    p.line(-10,1,-8,-8,-8,'oak_fence')
    p.mark('sight','root_cellar',(-9,-5,-9),'honey_store',district='boughs')


def stair_bay(p, x, start, dz, y):
    """Six rises and landings on both sides. Keep cutouts in just the upper deck."""
    for n in range(6):
        h,z = y+n+1, start+n*dz
        p.fill(x-1,h,z,x+1,y+8,z,None)
        p.line(x-1,h,z,x+1,z,stair('oak','south' if dz>0 else 'north'))
        if n:
            p.line(x-1,h-1,z,x+1,z,bark('oak','x'))
        for a in (x-2,x+2):
            if p.get(a,y,z)=='air':
                p.set(a,y,z,'oak_planks')
            p.post(a,z,y+1,h,bark('oak'))
            p.set(a,h+1,z,'oak_fence')
            p.set(a,y+6,z,'oak_planks')
            p.set(a,y+7,z,'oak_fence')
            if n==5:
                p.set(a,h+2,z,lamp(False))
    p.line(x-1,y+6,start-dz,x+1,start-dz,'oak_planks')
    p.line(x-1,y+7,start-dz,x+1,start-dz,p.fence)


def envelope(p):
    for x,z,d in annulus(p,0,18):
        ground = ('coarse_dirt' if d>16 else p.wall if d==16 else
                  'polished_andesite' if d in (4,8,12) else 'stone_bricks')
        if abs(x)<=3 or abs(z)<=3:
            ground = 'polished_andesite'
        p.set(x,0,z,ground)
        if d==16:
            p.post(x,z,1,3,p.wall)
            p.post(x,z,4,17,p.wattle)
            if min(abs(x),abs(z)) in (3,6,9,11):
                p.post(x,z,2,17,bark('dark_oak'))
            else:
                for bottom in (3,8,14):
                    p.post(x,z,bottom,bottom+2,'yellow_stained_glass')
            for h in (6,12,17):
                p.set(x,h,z,'dark_oak_wood')
        if 9<=d<16 or (d>=5 and 4<=x<=8 and abs(z)<=9):
            p.set(x,6,z,'oak_planks')
            if d==9 and not (4<=x<=9) or x==4 and abs(z)<=8:
                p.set(x,7,z,p.fence)
        if 5<=d<16:
            p.set(x,12,z,p.plank if d!=8 else 'stripped_birch_wood')
            if d==5:
                p.set(x,13,z,p.fence)
        if d<=12:
            p.set(x,18,z,'oak_planks' if d!=11 else 'stripped_spruce_wood')
        if d<=7:
            p.set(x,24,z,p.plank)
        # A broad skirt, amber clerestory and steeper inner cone share six ribs.
        h = 18+16-d
        if d<=9:
            h+=2
        if d<=5:
            h+=1
        rib = not x or not z or abs(x)==abs(z) or abs(x)==abs(z)*2 or abs(x)*2==abs(z)
        p.post(x,z,h-2,h,'dark_oak_wood' if rib else 'oak_planks')
        p.set(x,h,z,'stripped_dark_oak_wood' if d in (1,6,11,18) else
              'oak_wood' if rib else 'stripped_spruce_wood' if d<10 else 'stripped_oak_wood')
        if d==9:
            p.post(x,z,h-4,h-1,bark('oak') if rib else 'orange_stained_glass')
        if 4<=d<=7 and not rib and (abs(x)<=2 or abs(z)<=2):
            p.post(x,z,h-2,h,'yellow_stained_glass')
    # Outer buttresses stand on stone shoes below radial ties on each floor.
    for turn in range(4):
        with p.here(0,0,0,turn):
            for x in (-5,5):
                p.post(x,16,1,2,'mossy_cobblestone')
                p.post(x,16,3,15,bark('dark_oak'))
                p.line(x,15,13,x,17,bark('dark_oak','z'))
                p.set(x,14,17,lamp())
            for x in (-4,4):
                for z,h in ((9,18),(13,16)):
                    p.post(x,z,1,h,bark('oak'))
                    p.set(x,1,z,'chiseled_stone_bricks')
                for h in (5,11):
                    p.line(x,h,9,x,15,bark('dark_oak','z'))
            for h in (5,11):
                p.line(-4,h,9,4,9,bark('oak','x'))
                p.set(0,h-1,9,lamp())
            for x in (-4,4):
                p.post(x,4,13,25,bark('dark_oak'))
                for h in (17,23):
                    p.line(-4,h,4,4,4,bark('oak','x'))
            p.line(-4,17,9,4,9,bark('oak','x'))
            p.set(0,16,9,lamp())
            p.set(0,22,4,lamp())
    # Two ground entrances and a single upper door facing the bridge.
    for turn,y in ((0,0),(1,0),(3,12)):
        with p.here(0,y,0,turn):
            span = 2 if not y else 1
            p.fill(-span,1,15,span,4 if y else 5,18,None)
            for x in (-span-1,span+1):
                p.post(x,17,1,4 if y else 6,bark('oak'))
            p.line(-span-1,4 if y else 6,16,span+1,17,bark('oak','x'))
            if not y:
                antler(p,0,7,17)
                for x in (-3,3):
                    p.set(x,6,18,bark('oak','z'))
                    p.set(x,5,18,lamp())
    p.line(15,12,-2,20,2,'oak_planks')
    for z in (-2,2):
        p.line(15,11,z,20,z,bark('dark_oak','x'))
        p.line(17,13,z,19,z,p.fence)
        p.line(17,0,z,19,z,'mossy_cobblestone')
        p.post(18,z,1,11,bark('oak'))
    p.line(18,0,-1,19,1,'coarse_dirt')
    p.line(18,11,-2,18,2,bark('oak','z'))
    p.set(18,10,0,lamp())
    # Sight of the fork above the lantern chamber, repeated on the guest porch.
    p.post(0,0,37,39,bark('dark_oak'))
    for s in (-1,1):
        for i in range(4):
            p.line(s*i,39+i,0,s*(i+1),0,bark('stripped_birch','x'))
            p.post(s*(i+1),0,39+i,41+i,bark('stripped_birch'))
            if i==2:
                p.post(s*3,0,43,45,bark('stripped_birch'))


def royal_rooms(p):
    # The carved seat faces an unobstructed court square. Two side tables,
    # ale benches and a second lane lead from the west door to the main door.
    p.fill(-3,1,-8,3,5,-8,'green_wool')
    for x in (-3,3):
        p.post(x,-8,1,6,bark('oak'))
        p.set(x,7,-8,lamp(False))
    p.line(-3,6,-8,3,-8,bark('dark_oak','x'))
    antler(p,0,2,-7)
    p.set(0,1,-7,stair('dark_oak','north'))
    for x in (-2,2):
        p.line(x,1,-7,x,-6,'dark_oak_wood')
        p.set(x,2,-6,lamp(False))
    for s in (-1,1):
        p.line(s*3,1,2,s*3,7,'oak_slab type=top')
        for z in (2,4,6):
            p.set(s*4,1,z,stair('spruce','west' if s<0 else 'east'))
            p.set(s*3,2,z,'potted_fern' if z==4 else lamp(False))
        p.line(s*4,1,-4,s*6,-4,'green_wool')
        for x in (6,10):
            p.line(s*x,1,8,s*x,10,'bookshelf')
            p.set(s*x,2,9,lamp(False))
        # The mezzanine has an archive, low chests of drawers and a reading bay.
        p.fill(s*2,7,-13,s*4,9,-13,'bookshelf')
        p.line(s*2,7,-11,s*4,-11,'oak_slab type=top')
        p.set(s*2,8,-11,lamp(False))
        p.set(s*3,7,-10,stair('oak','south'))
        p.line(s*2,7,11,s*6,11,'spruce_slab type=top')
        p.set(s*2,8,11,'potted_fern')
        p.set(s*5,8,11,lamp(False))
        p.line(s*2,13,-11,s*6,-11,'bookshelf')
        p.set(s*4,14,-11,lamp(False))
        p.line(s*6,13,6,s*6,8,'stripped_oak_wood')
        p.set(s*6,14,7,'potted_oak_sapling')
    # A pendant illuminates the two-storey opening without blocking the meeting.
    p.post(0,0,10,17,'chain')
    for x,z in ((0,1),(0,-1),(1,0),(-1,0)):
        p.set(x,10,z,'orange_stained_glass')
    p.set(0,10,0,'shroomlight')
    p.set(0,9,0,lamp())
    for h in (1,7,13):
        for x,z in ((0,-14),(0,14),(-13,-6),(-12,7),(10,-8),(10,8)):
            if p.get(x,h+3,z)=='air':
                pendant(p,x,h+3,z)
    # Exhibition of timber screens and the enclosed roof lantern above it.
    for x in (-3,3):
        p.line(x,19,-6,x,3,'birch_fence')
        p.line(x,20,-6,x,3,bark('oak','z'))
        for z in (-6,-3,0,3):
            p.set(x,21,z,'orange_stained_glass' if z else 'shroomlight')
        p.line(x,22,-6,x,3,bark('oak','z'))
        p.line(x,25,-3,x,3,'oak_planks')
        p.set(x,26,0,lamp(False))
    p.set(3,26,-2,None)
    p.line(-1,25,-4,1,-4,'bookshelf')
    p.set(0,26,-4,lamp(False))
    for z in (-2,2):
        p.set(-3,26,z,'potted_fern')
    # Amber studs light the far edges of the gallery and the stair soffit.
    p.set(-7,12,0,'shroomlight')
    for z in (-8,8):
        p.set(7,18,z,'shroomlight')
    p.mark('sight','screen_gallery',(0,19,6),'screen_gallery',district='boughs')
    reward(p,'crown_coffer','rare','boughs',3,25,-2,'east')


def round_hall(p):
    envelope(p)
    royal_rooms(p)
    vaulted_store(p)
    stair_bay(p,6,3,-1,0)
    stair_bay(p,11,-2,1,6)
    stair_bay(p,-7,3,-1,12)
    stair_bay(p,0,-2,1,18)
    p.mark('door','door_oak_hall',(0,1,16),'oak_hall',district='boughs')
    p.mark('court','antler_audience',(0,1,3),'antler_audience',district='boughs')
    p.mark('landmark','antler_hall',(0,1,12),'antler_hall',district='boughs')
    p.mark('sight','annals',(7,7,-7),'annals',district='boughs')
    p.mark('sight','lantern_crown',(0,25,4),'lantern_crown',district='boughs')
