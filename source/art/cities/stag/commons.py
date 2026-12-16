"""Open-air landmarks, stockades and the two additive forest commissions."""
from math import cos, sin, tau

from marches import bark, lamp, seq, stair
from .canopy import antler, crown
from .hall import annulus
from .layout import EXTENSIONS
from .roundhouse import ring, thatch


def guest_oak(p, sparse=False):
    """Two cart lanes divide at a raised root yard. B has a nursery's timber cradle."""
    for x,z,d in annulus(p,0,16):
        p.set(x,0,z,'moss_block' if d<7 else 'grass_block' if d in (9,13,14,15,16) else
              'stone_bricks' if d in (11,12) else 'coarse_dirt')
        if d==9 and min(abs(x),abs(z))>=3:
            p.set(x,1,z,'mossy_cobblestone' if (x+z)%3 else 'moss_block')
        if d==7 and min(abs(x),abs(z))>=2 and (x-z)%2:
            p.set(x,1,z,'azure_bluet')
    crown(p, 4 if sparse else 0)
    for turn in range(4):
        with p.here(0,0,0,turn):
            p.fill(-1,1,1,1,12 if sparse else 17,2,'oak_wood')
            for k in range(3,9):
                p.post(0,k,1,9-k,bark('oak','z'))
                p.set(0,1,k,'oak_wood')
            p.line(-1,1,3,1,5,'oak_wood')
            p.set(0,4,6,lamp(False))
            for x in (-4,4):
                p.post(x,7,1,3,bark('oak'))
                p.set(x,1,7,'mossy_cobblestone')
                if sparse:
                    p.post(x,7,4,12,bark('oak'))
                    p.line(x,12,1,x,7,bark('dark_oak','z'))
                    p.line(-4,12,1,4,1,bark('oak','x'))
                    p.set(x,13,7,lamp(False))
                else:
                    p.set(x,4,7,lamp(False))
            p.line(-4,3,7,4,7,bark('dark_oak','x'))
            p.line(-3,4,7,3,7,'oak_slab')
            p.set(-3,2,7,lamp())
            p.set(3,2,7,lamp())
            for x in (-3,3):
                p.line(x,1,12,x,13,'oak_planks')
                p.set(x,2,12,lamp(False))
            p.line(-1,0,9,1,17,'polished_andesite')
    p.line(-1,0,17,1,18,'stone_bricks')
    p.line(-1,0,-19,1,-16,'stone_bricks')
    p.line(-22,0,-1,-15,1,'stone_bricks')
    p.line(15,0,-1,20,1,'stone_bricks')
    p.mark('landmark','welcome_oak',(0,1,13),'welcome_oak',district='gates')


def gateway(p, name, district, scale=1):
    """Twin low roofed guard bays. Stockade shoulders fold back from the road."""
    for s in (-1,1):
        with p.here(s*9,0,0):
            for x,z,d in annulus(p,0,5):
                p.set(x,0,z,'mossy_cobblestone' if d==5 else 'stone_bricks')
                if d==3:
                    p.post(x,z,1,7,p.wall)
                    if not x or not z:
                        p.post(x,z,2,4,'yellow_stained_glass')
                    elif abs(x)==2:
                        p.post(x,z,1,7,bark('oak'))
            thatch(p,3,7,scale%3)
            p.fill(-1,1,-3,1,3,-3,None)
            p.set(0,4,-3,bark('dark_oak','x'))
            p.set(0,3,-2,lamp())
            p.set(0,4,-2,bark('dark_oak','z'))
            p.line(-1,1,1,1,1,'spruce_planks')
            p.set(0,2,1,lamp(False))
        p.line(s*3,0,-4,s*6,4,'stone_bricks')
        for z in (-3,3):
            p.post(s*4,z,1,8,bark('oak'))
            p.post(s*4,z,1,2,'mossy_stone_bricks')
            p.line(s*4,7,z,s*7,z,bark('oak','x'))
            p.set(s*5,6,z,lamp())
        p.line(s*4,8,-3,s*4,3,bark('dark_oak','z'))
        p.set(s*4,9,0,'stripped_birch_wood')
        p.set(s*4,10,0,lamp(False))
    for z in (-3,0,3):
        p.line(-5,7,z,5,z,bark('dark_oak','x'))
    for x in range(-4,5):
        p.line(x,8,-3,x,3,'oak_planks')
        if x%3==0:
            p.set(x,6,0,lamp())
        for z in (-3,3):
            p.set(x,9,z,'dark_oak_slab')
    antler(p,0,9,3)
    for i in (1,2):
        for s in (-1,1):
            p.post(s*(2+i),3,9,9+i,bark('oak'))
            p.set(s*(2+i),10+i,3,'birch_fence')
    p.mark('gate',name,(0,1,0),'stag_cart',district=district)


def oath_circle(p):
    """Rising choir steps and the split lintel of a roofless assembly circle."""
    for x,z,d in annulus(p,0,22):
        base = 'moss_block' if d>19 else ('stone_bricks' if d in (10,13,16,19)
                                       else 'polished_andesite' if d<8 else 'oak_planks')
        if min(abs(x),abs(z))<=2:
            base = 'polished_andesite'
        p.set(x,0,z,base)
        if 10<=d<=14 and min(abs(x),abs(z))>=4:
            y = (d-10)//2+1
            p.post(x,z,1,y,'stripped_spruce_wood')
            if d%2==0:
                side = ('east' if x>0 else 'west') if abs(x)>=abs(z) else ('south' if z>0 else 'north')
                p.set(x,y,z,stair('oak',side))
        if d in (4,5) and min(abs(x),abs(z))<=1:
            p.set(x,0,z,'shroomlight' if not x or not z else 'stripped_oak_wood')
        if d in (16,17,18) and min(abs(x),abs(z))>=3:
            p.post(x,z,11,12,bark('oak','x' if abs(x)<abs(z) else 'z'))
    for n in range(16):
        # Leave an axial opening in each direction.
        a = (n+.5)*tau/16
        x,z = round(17*sin(a)),round(17*cos(a))
        p.post(x,z,1,13,bark('oak'))
        p.post(x,z,1,2,'chiseled_stone_bricks')
        p.set(x,14,z,'stripped_birch_wood')
        p.set(x,15,z,lamp(False))
        if abs(x)>abs(z):
            p.line(x,5,z-1,x,z+1,bark('dark_oak','z'))
            p.set(x,4,z+1,lamp())
        else:
            p.line(x-1,5,z,x+1,z,bark('dark_oak','x'))
            p.set(x+1,4,z,lamp())
    for turn in range(4):
        with p.here(0,0,0,turn):
            for x in (-3,3):
                p.post(x,17,1,15,bark('oak'))
                p.post(x,17,1,2,p.wall)
                p.set(x,16,17,lamp(False))
            p.line(-3,13,17,3,17,bark('oak','x'))
            antler(p,0,14,17)
            p.line(-1,0,16,1,22,'stone_bricks')
            for x in (-4,4):
                p.set(x,1,6,'note_block')
                p.set(x,2,6,lamp(False))
    p.mark('landmark','oath_ring',(0,1,0),'oath_ring',district='songs')
    p.mark('door','door_oath',(0,1,17),'choir_circle',district='songs')


def commissions(p):
    """Both sites are usable from the road before construction and after it."""
    for rank, (profile,(x,z)) in enumerate(EXTENSIONS.items(),1):
        yard = 'coppice' if rank==1 else 'nursery'
        with p.here(x,0,z,2 if rank==1 else 1):
            name = 'branch_drier' if rank==1 else 'relay_bower'
            p.line(-8,0,-8,7,7,'coarse_dirt')
            p.line(-7,0,-7,7,7,'oak_planks')
            p.line(-2,0,-7,2,7,'stone_bricks')
            for side in (-1,1):
                for end in (-6,6):
                    p.set(side*6,0,end,'polished_andesite')
                p.set(side*2,0,6,'shroomlight')
            p.mark('extension',name,(0,1,6),profile,district=yard)
            with p.extension(rank):
                # Joined fences are not computed for add-on tasks. Use solid posts.
                for s in (-1,1):
                    for b in (-5,0,5):
                        p.post(s*4,b,1,5,bark('oak'))
                        p.set(s*4,1,b,p.wall)
                    p.line(s*4,5,-5,s*4,5,bark('dark_oak','z'))
                for b in (-5,0,5):
                    p.line(-4,5,b,4,b,bark('oak','x'))
                    p.set(0,4,b,lamp())
                if rank==1:
                    for s in (-1,1):
                        for b in (-4,1):
                            p.line(s*4,1,b,s*3,b+3,bark('oak','z'))
                            p.line(s*4,2,b,s*4,b+3,bark('stripped_birch','z'))
                        for h in (3,4):
                            p.line(s*4,h,-5,s*4,5,bark('stripped_oak','z'))
                    for a in seq(-6,6):
                        h = 7-abs(a)//3
                        p.line(a,h,-6,a,6,'spruce_planks')
                        p.line(a,h+1,-6,a,6,'stripped_oak_wood')
                else:
                    thatch(p,5,6,3)
                    for a in (-4,4):
                        p.line(a,1,-4,a,-1,'hay_block' if a<0 else p.plank)
                        p.set(a,2,-4,'potted_fern')
                        p.line(a,1,2,a,4,stair('oak','west' if a<0 else 'east'))
                    p.line(-3,1,-5,3,-5,'oak_planks')
                    p.line(-3,2,-5,3,-5,'stripped_birch_wood')
                    p.set(0,2,-5,'shroomlight')
