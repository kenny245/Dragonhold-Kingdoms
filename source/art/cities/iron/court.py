"""The weigh gate, western pass and the walkable Blackstone keep."""
from marches import bark, lamp, slab, stair
from .stone import (BRICK, TILE, CUT, RIB, BOOT, CAP, SMOKE, LINING, WARM, HONEY,
                    BRASS, BLUE, ASH, TIMBER, IRON, LIGHT, arch, drop, crest, loot,
                    bunk, room, stairs, facade, beacon)
from .rooms import dining, loft


def gatehouse(p, name):
    district = 'weighing' if name=='south' else 'pass'
    p.mark('gate', name, (0, 1, 0), 'cart', district=district)
    for s in (-1,1):
        with p.here(15*s,0,0,1 if s>0 else 3):
            id = name+('_right' if s>0 else '_left')
            room(p,id,district,'customs',7,7,'flat' if name=='south' else 'ridge',True)
            loft(p,7,7,'barracks')
            dining(p,-5,1,1,3)
            p.fill(-6,1,-6,-2,2,-6,'bookshelf')
            p.line(-5,1,4,-2,4,TIMBER)
            p.set(-5,2,4,lamp(False))
            p.line(1,1,-6,4,-6,BRICK)
            p.set(3,2,-6,BRASS)
            if s<0:
                loot(p,name+'_rations','supply',district,2,1,3)
            if name=='south':
                # Signal bastions bracket the view through the gate.
                for x in (-5,5):
                    p.post(x,0,13,18,RIB)
                    p.set(x,17,0,BRASS)
                    p.set(x,19,0,LIGHT)
                    p.set(x,20,0,slab(CAP))
                p.line(-5,17,0,5,0,BOOT)
                crest(p,0,17,0)
    for z in (-6,6):
        arch(p,0,z,0,5,9)
        for s in (-1,1):
            p.post(s*7,z,1,10,RIB)
            p.set(s*7,6,z,BRASS)
            p.line(s*6,9,-5,s*6,5,bark('dark_oak','z'))
    p.line(-8,10,-6,8,6,BOOT)
    p.line(-7,11,-6,7,6,CUT)
    for x in range(-7,8,2):
        p.set(x,12,-6,BRICK)
        p.set(x,12,6,BRICK)
    for x in (-4,4):
        drop(p,x,10,0,6)
    crest(p,0,13,7)
    p.line(-3,0,-7,3,7,ASH)
    p.line(0,0,-7,0,7,BRASS)
    for s in (-1,1):
        p.guard(name+('_out' if s>0 else '_in'),2,(s*3,1,10),(s*3,1,-10),district)


def scales(p):
    """Suspended pans flank a walkable lane west of the toll gate."""
    for x in (-6,0,6):
        p.post(x,0,1,7,RIB)
        p.set(x,1,0,ASH)
    p.line(-7,8,0,7,0,bark('dark_oak','x'))
    p.set(0,9,0,BRASS)
    for x in (-3,3):
        p.post(x,0,4,7,'chain')
        p.line(x-1,3,-1,x+1,1,slab('waxed_cut_copper',True))
        p.set(x,4,1,lamp(False))
    p.mark('landmark','scales',(0,1,-3),'weighing',district='weighing')


def high_hall(p):
    """Double-height audience room with upper gallery and two genuine landings."""
    w, d = 20, 17
    p.line(-w,0,-d,w,d,BOOT)
    p.line(-w+1,0,-d+1,w-1,d-1,ASH)
    for rot in range(4):
        with p.here(0,0,0,rot):
            a,b = (d,w) if rot%2 else (w,d)
            facade(p,a,b,0,11,BRICK)
            facade(p,a,b,11,7,BOOT)
            for x in range(-a+4,a,6):
                p.post(x,b+1,1,18,RIB)
                for y in (1,10,17):
                    p.set(x,y,b+1,ASH if y!=10 else BRASS)
                p.line(x-1,18,b+1,x+1,b+2,BOOT)
            p.line(-a-1,18,b+1,a+1,b+1,CUT)
            p.line(-a,19,b,a,b,BRICK)
            for x in range(-a,a+1,3):
                p.set(x,20,b,CUT)
    p.fill(-4,1,d,4,10,d+1,None)
    arch(p,0,d,0,4,9)
    arch(p,0,d+2,0,4,9)
    p.line(-5,10,d,5,d+2,BRICK)
    crest(p,0,16,d+2)
    for s in (-1,1):
        p.line(s*5,1,d,s*5,d+2,ASH)
        p.line(s*6,1,d,s*6,d+2,RIB)
        p.line(s*5,0,-10,s*5,16,BRASS)
        for z in (-11,-4,4,11):
            for x in (s*11,s*12):
                p.post(x,z,1,17,RIB)
                for y in (1,10,12,16):
                    p.set(x,y,z,CUT if y%2 else BRASS)
            p.set(s*10,5,z,stair(CAP,'west' if s<0 else 'east',True))
            drop(p,s*10,5,z,4)
        for z in (-8,0,8):
            p.line(s*6,1,z,s*8,z,stair('spruce','south'))
        p.fill(s*15,1,-15,s*18,3,-15,'bookshelf')
        dining(p,14 if s>0 else -18,1,-10,4)
    p.line(-2,1,-10,2,16,'black_carpet')
    p.line(0,1,-10,0,16,'orange_carpet')
    p.line(-5,1,-16,5,-11,BOOT)
    p.line(-3,2,-15,3,-12,BRICK)
    p.line(-2,2,-11,2,-11,stair(CAP,'north'))
    p.line(-1,3,-13,1,-13,stair('dark_oak','north'))
    p.fill(-2,3,-15,2,9,-14,BOOT)
    crest(p,0,9,-13)
    for s in (-1,1):
        p.post(s*4,-14,2,6,RIB)
        p.set(s*4,7,-14,LIGHT)
        p.set(s*4,8,-14,slab(CAP))
    p.mark('door','blackstone',(0,1,d),'palace',district='crown')
    p.mark('court','audience',(0,1,-6),'court',district='crown')
    p.mark('landmark','citadel',(0,1,d+4),'palace',district='crown')
    # Balcony, transverse ribs, balcony rail and two different stairwells.
    p.line(-w+1,11,1-d,w-1,d-1,CUT)
    p.fill(-10,11,-10,10,11,10,None)
    for s in (-1,1):
        p.line(-11,12,11*s,11,11*s,BRICK)
        p.line(11*s,12,-11,11*s,11,BRICK)
        dining(p,-8,12,s*14,4)
    p.line(1-w,18,1-d,w-1,d-1,CUT)
    for z in (-10,-5,0,5,10):
        p.line(-11,17,z,11,z,bark('dark_oak','x'))
        for x in (-6,6):
            drop(p,x,17,z,10)
    p.line(-4,8,0,4,0,BRASS)
    p.line(0,8,-4,0,4,BRASS)
    p.post(0,0,9,16,'chain')
    for x,z in [(-4,0),(4,0),(0,-4),(0,4)]:
        p.set(x,7,z,lamp())
    stairs(p,14,8,11,3)
    stairs(p,-16,4,7,3,11)
    loot(p,'chancellery','explore','crown',5,12,15,'north')
    p.mark('sight','balcony',(0,12,12),'gallery',district='crown')


def tower(p):
    """A three-storey watch lantern above the roof terrace. The stairs alternate sides."""
    for stage, h in enumerate((18,26,34)):
        for i in range(4):
            with p.here(0,h,0,i):
                facade(p,9,9,0,8,BRICK if stage==1 else BOOT,entry=not stage)
                for x in (-7,7):
                    p.post(x,10,1,8,RIB)
                    p.set(x,6,10,BRASS)
                p.line(-10,8,10,10,10,CUT)
        p.line(-8,h+8,-8,8,8,'spruce_planks')
        p.line(-3,h+1,-1,3,1,'gray_carpet')
        if stage==0:
            dining(p,-2,h+1,-4,5)
            p.fill(-8,h+1,-6,-8,h+3,-3,'bookshelf')
        elif stage==1:
            bunk(p,3,-6,h+1,'black')
            p.line(-4,h+1,-7,2,-7,BRICK)
            p.set(0,h+2,-7,lamp(False))
            p.set(1,h+2,-7,'potted_fern')
        else:
            p.line(-4,h+1,-7,3,-7,TIMBER)
            p.set(0,h+2,-7,'cartography_table')
            dining(p,-2,h+1,4,4)
        for x in (-3,3):
            drop(p,x,h+8,0,h+4)
        p.mark('sight','watch_'+str(stage),(0,h+1,0),'watch',district='crown')
    for h,x in ((18,6),(26,-7),(34,6)):
        stairs(p,x,4,8,2,h)
    for i in range(4):
        with p.here(0,42,0,i):
            p.line(-9,1,9,9,9,BOOT)
            for x in range(-9,10,3):
                p.set(x,2,9,RIB)
                p.set(x,3,9,slab(CAP))
            for x in (-4,4):
                p.post(x,4,1,7,RIB)
                p.set(x,2,4,BRASS)
                p.set(x,6,4,ASH)
            p.line(-5,8,4,5,4,BOOT)
            p.line(-4,9,4,4,4,BLUE)
    p.line(-4,50,-4,4,4,BOOT)
    for i in range(4):
        a=5-i
        p.line(-a,51+i,-a,a,a,BOOT if i%2 else BLUE)
    p.post(0,0,43,49,RIB)
    p.fill(-1,45,-1,1,47,1,LIGHT)
    p.line(-1,48,-1,1,1,BRASS)
    p.post(0,0,54,58,TIMBER)
    p.blockflag(0,62,0)
    p.line(3,61,0,4,0,'black_wool')
    for x in (-17,17):
        for z in (-14,14):
            for y in range(19,29):
                a=2 if y<=24 else 1
                v=BRASS if y in (23,28) else WARM if y in (25,26) else BOOT
                p.line(x-a,y,z-a,x+a,z+a,v)
                if y in (25,26):
                    p.set(x,y,z,LIGHT)
            p.set(x,29,z,'lightning_rod')
    p.mark('sight','summit',(0,43,7),'beacon',district='crown')
