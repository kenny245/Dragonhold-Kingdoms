"""Long cut galleries, cross streets, the lamp court and the workings beyond the gates."""
from marches import bark, lamp, slab, stair
from .stone import (BRICK, TILE, CUT, RIB, BOOT, CAP, BRASS, BLUE, ASH, TIMBER,
                    LIGHT, WARM, arch, drop, beacon, crest)
from .rooms import dining, hearth, stock
from .ridge import LEVELS


def arcade(p, start, end, m, variant):
    """Cut a sheltered ground-level route inside the bench. A second walk above the
    arches looks across the furnace street, level with the residential terrace.
    """
    assert (end-start)%8==0
    floor = 'tuff' if variant=='A' else BRICK
    p.fill(start,1,-15,end,m,-4,None)
    p.line(start,0,-15,end,-4,CUT)
    p.line(start,0,-9,end,-7,ASH)
    p.fill(start,1,-15,end,7,-15,'andesite')
    p.line(start,7,-15,end,-3,floor)
    p.line(start,m,-16,end,-6,floor)
    p.line(start,m,-13,end,-9,ASH)
    p.line(start,m+1,-6,end,-6,CUT)
    for x in range(start,end+1):
        for y in range(8,m+1):
            # An oblique band of a different rock records the bedding of the exposure.
            v = 'andesite' if 0 < (y+x//12)%7 < 3 else 'tuff'
            if variant=='C':
                v = CUT if y%3==0 else BRICK
            p.set(x,y,-6,v)
            p.set(x,y,-15,floor)
        if x%4 == 0:
            p.set(x,m+1,-6,BRASS)
        if not x%12:
            p.set(x,m+2,-6,lamp(False))
        if x in (start,end):
            p.fill(x,1,-15,x,7,-4,floor)
            p.fill(x,8,-15,x,m,-6,floor)
    for i,x in enumerate(range(start+4,end,8)):
        arch(p,x,-4,0,3,5,floor)
        p.line(x-3,6,-3,x+3,-3,BOOT)
        p.line(x-4,6,-14,x-4,-4,bark('dark_oak','z'))
        p.line(x-3,1,-14,x+3,-14,CUT)
        drop(p,x,7,-8,4)
        use=(i+start//8)%4
        if use==0:
            stock(p,x-2,-14,5,'raw_iron_block',2)
            p.set(x,3,-14,BRASS)
        elif use==1:
            p.fill(x-3,2,-14,x+3,4,-14,'bookshelf')
            p.line(x-2,1,-12,x+2,-12,slab('spruce',True))
            p.set(x-2,2,-12,lamp(False))
        elif use==2:
            p.line(x-2,1,-12,x+2,-12,stair('dark_oak','north'))
            p.line(x-3,2,-14,x+3,-14,BLUE)
        else:
            hearth(p,x,-13)
        p.set(x,0,-4,BRASS)
        p.set(x,0,-8,BRASS)
        if not i%2:
            p.set(x,m,-9,LIGHT)
        if m>=14:
            # Small clerestory openings form a second rhythm above the work bays.
            for offset in ((-2,0,2) if i%3 else (-1,1)):
                p.post(x+offset,-6,9,11,WARM)
                p.set(x+offset,10,-7,LIGHT)
                p.set(x+offset,8,-5,slab('polished_andesite',True))
            p.line(x-3,12,-5,x+3,-5,slab(CAP))
    p.mark('road','arcade_'+str(start+200),((start+end)//2,1,-8),'covered',district='furnace')


def lantern_court(p,m):
    """The opening in the rock lets the old copper marks be read from above."""
    with p.here(0,m,-46):
        for x in (-24,-16,-8,8,16,24):
            for z in (-13,9):
                p.post(x,z,1,6,RIB)
                p.set(x,2,z,ASH)
                p.set(x,5,z,BRASS)
            p.line(x,7,-14,x,10,bark('dark_oak','z'))
        for s in (-1,1):
            p.line(8*s,7,-13,24*s,9,TILE)
            p.line(9*s,8,-12,23*s,8,slab('deepslate_tile'))
            for z in (-9,-1,7):
                arch(p,12*s,z,0,3,5)
                arch(p,20*s,z,0,3,5)
                for x in (12*s,20*s):
                    drop(p,x,6,z,4)
            for z in (-5,3):
                dining(p,10 if s>0 else -21,1,z,4)
            p.line(4*s,0,-13,4*s,11,BRASS)
        p.line(-5,0,-1,5,8,BOOT)
        for y in range(11-m,0):
            stone=BRASS if y in (-1,11-m) else CUT
            for side in (-1,1):
                p.line(side*4,y,-1,side*4,8,stone)
            for z in (-1,8):
                p.line(-4,y,z,4,z,stone)
        for x in range(-3,4):
            for z in range(0,8):
                glass='orange_stained_glass' if abs(x)==3 or z in (0,7) else 'glass'
                p.set(x,0,z,glass)
                p.set(x,10-m,z,glass)
        for x in (-5,5):
            for z in (-1,8):
                beacon(p,x,z,3)
        p.mark('sight','lightwell',(0,1,4),'glass',district='gallery')
        for j in range(4):
            p.fill(-7+j,1,-18+j,7-j,4-j,-18+j,BRICK)
            p.line(-7+j,5-j,-18+j,7-j,-18+j,stair(CAP,'north'))


def galleries(p,variant):
    m, top=LEVELS[variant]
    spans={'A':[(-148,-52),(56,152)],
           'B':[(-148,-116),(-96,-56),(56,112),(128,152)],
           'C':[(-148,-116),(-96,-64),(56,96),(112,152)]}
    for lo,hi in spans[variant]:
        arcade(p,lo,hi,m,variant)
    if variant=='A':
        lantern_court(p,m)
        p.line(-25,m+1,-5,25,-5,CUT)
        for x in (-20,-8,8,20):
            with p.here(x,m,-7):
                beacon(p,0,0,3)
                p.line(-2,1,-2,2,-2,stair('spruce','north'))
        for x in (-16,16):
            with p.here(x,m,-12):
                arch(p,0,0,0,3,5)
                drop(p,0,6,0,4)
    for s in (-1,1):
        # A short covered stretch of the upper residential promenade. The open
        # stretches and projecting balconies let the view alternate along the seam.
        for x in range(76,133,8):
            with p.here(s*x,m,-23,1):
                arch(p,0,0,0,5,6)
                drop(p,0,7,0,5)
        for z in range(-29,-16):
            y = m+8+(6-abs(z+23))//3
            p.line(s*76,y,z,s*132,z,BRICK if z%3 else BRASS)
            if y>m+8:
                p.line(s*76,y-1,z,s*132,z,BOOT)
        p.mark('sight','east_bays' if s>0 else 'west_bays',(s*95,m+1,-11),'vista',district='gallery')


def pine(p, x, z, h):
    """Persistent foliage with a full trunk, no dependence on random growth."""
    leaves='spruce_leaves persistent=true distance=1'
    p.set(x,0,z,'podzol')
    p.post(x,z,1,h,bark('spruce'))
    for j in range(h//2,h+1):
        r = 1 if j>=h-1 else min(3,1+(h-j)//3) - (j%3==0)
        for a in range(-r,r+1):
            for b in range(-r,r+1):
                if (a or b) and a*a+b*b<=r*r+1:
                    p.set(x+a,j,z+b,leaves)
    p.post(x,z,h+1,h+2,leaves)


def cart(p, load):
    p.line(-1,2,-3,1,2,'spruce_planks')
    for s in (-1,1):
        p.line(s*2,3,-3,s*2,2,slab('spruce'))
        p.line(s,2,3,s,5,bark('spruce','z'))
        for z in (-2,1):
            p.set(s*2,1,z,bark('dark_oak','x'))
            p.set(s*2,2,z,BRASS)
            p.line(-1,1,z,1,z,bark('dark_oak','x'))
    stock(p,-1,-2,3,load,3)
    p.line(-1,3,0,1,0,load)


def cargo_gate(p):
    """A high suspended hook in the western view corridor."""
    with p.here(-171,0,36,1):
        for z in (-3,3):
            arch(p,0,z,0,6,12,BOOT)
            p.line(-8,14,z,8,z,bark('dark_oak','x'))
            for x in (-7,7):
                p.line(x,13,-3,x,3,BRICK)
                p.post(x,z,14,18,TIMBER)
                p.set(x,16,z,BRASS)
                p.set(x,19,z,LIGHT)
                p.set(x,20,z,slab(CAP))
        for x in (-7,0,7):
            p.line(x,15,-4,x,4,bark('dark_oak','z'))
        p.line(-7,14,0,7,0,BRASS)
        drop(p,0,14,0,8)
        crest(p,0,16,4)
        p.mark('landmark','hoist',(0,1,0),'crane',district='pass')


def streets(p,variant):
    m, top=LEVELS[variant]
    cargo_gate(p)
    beacon(p,52,23,3)
    # The wheat sheaf and arrow are readable from the toll arch before the shop name is in range.
    with p.here(10,0,110):
        for x in (-3,3):
            p.post(x,0,1,10,RIB)
            p.set(x,1,0,BRASS)
            p.set(x,11,0,LIGHT)
            p.set(x,12,0,slab(CAP))
        for j,row in enumerate(('..x..','x.x.x','.xxx.','x.x.x','.xxx.','..x..')):
            for i,c in enumerate(row):
                p.set(i-2,10-j,0,'yellow_wool' if c=='x' else BOOT)
        p.line(-2,3,0,2,0,BRASS)
        for h in (2,4):
            p.set(1,h,0,BRASS)
    # Pairs of gardens break up the open ground between the lodgings and the bazaar.
    for s in (-1,1):
        for x,z,h in [(40,89,7),(41,72,9),(58,75,6),(78,116,8),(107,90,8),(123,72,9),
                      (154,81,8),(163,62,12),(199,55,9),(202,13,10),(237,51,9),
                      (50,128,8),(34,136,10),(19,144,7),(11,149,8)]:
            if 0<=z<=160 and p.get(s*x,0,z)!='air' and p.get(s*x,1,z)=='air':
                pine(p,s*x,z,h)
        for x,z in ((35,43),(60,87),(92,45),(123,44),(132,84),(32,129),(155,45)):
            if p.get(s*x,1,z)=='air':
                beacon(p,s*x,z,4)
        with p.here(0,top,0):
            for i in range(1,92):
                if abs(i-37)>5:
                    p.set(s*i,1,-79,BOOT if i%5 else BRASS)
                    if i%5==0:
                        p.set(s*i,2,-79,slab(CAP))
            for x in (16,61):
                with p.here(s*x,0,-94):
                    p.line(-2,1,-2,2,2,BOOT)
                    p.line(-1,2,-1,1,1,RIB)
                    p.line(-1,3,-1,1,1,BRASS)
                    p.set(0,4,0,LIGHT)
                    for a,b in ((0,1),(1,0),(0,-1),(-1,0)):
                        p.set(a,4,b,WARM)
        if variant!='A':
            for z in list(range(-60,-29))+list(range(-17,-15)):
                p.set(s*26,m+1,z,CUT)
                if not z%7:
                    p.set(s*26,m+2,z,lamp(False))
    p.set(0,top+1,-79,BRASS)
    for x,z,r,goods in [(-192,13,3,'stripped_spruce_wood'),(174,14,1,'raw_iron_block'),
                        (-212,52,3,'spruce_planks'),(192,47,0,'andesite'),
                        (-14,15,0,'raw_iron_block'),(14,17,2,'coal_block'),
                        (-55,107,2,'hay_block'),(54,103,0,'hay_block')]:
        with p.here(x,0,z,r):
            cart(p,goods)
    for x,z in ((-17,4),(14,7),(-189,23),(175,22),(-234,51)):
        with p.here(x,0,z):
            p.line(-4,1,-1,4,1,RIB)
            for i in (-4,4):
                p.post(i,0,2,4,TIMBER)
            p.line(-4,5,0,4,0,bark('dark_oak','x'))
            drop(p,0,5,0,3)
            stock(p,-3,0,2,'iron_ore',2)
            stock(p,2,0,2,'copper_ore',2)
    # A visible break in the upper course marks each turn toward an outlying yard.
    for x in (-185,185):
        for z in (45,51):
            p.set(x,0,z,LIGHT)
