"""Local variations of the march forts and village commons, in south-facing coordinates."""
from marches import bark,slab,stair,front,seq,full,lamp

def boom(p,x,z,wood):
    # A roofed block-and-tackle in front of the work yard.
    with p.here(x,0,z):
        p.post(0,0,1,7,bark(wood))
        p.line(0,7,-1,0,4,bark(wood,'z'))
        for a in range(1,4):p.set(0,3+a,a,bark(wood))
        p.post(0,4,3,6,'chain')
        p.set(0,2,4,'cut_copper')
        for a in (-1,1):p.set(a,1,0,stair('stone_brick','east' if a<0 else 'west'))

def pyre(p,x,z):
    with p.here(x,0,z):
        p.set(0,1,0,'chiseled_polished_blackstone')
        p.set(0,2,0,'polished_blackstone_wall')
        p.set(0,3,0,'shroomlight')
        for i in range(4):
            with p.here(0,0,0,i):p.set(0,3,1,front('iron_trapdoor','south','open=true'))
        p.set(0,4,0,'orange_stained_glass')

def forge(p,x,z):
    with p.here(x,0,z):
        p.fill(-5,1,-2,5,4,2,'deepslate_bricks')
        p.slabbox(-6,-3,6,3,5,'polished_blackstone_bricks')
        for a in (-3,0,3):
            for y in range(6,17 if a==0 else 12):
                r=1
                with p.here(a,0,0):
                    p.band(r,r,y,'red_nether_bricks' if y%3==0 else 'bricks')
                    if y==7:p.set(0,y,0,'shroomlight')
            p.post(a,2,2,3,'shroomlight')
            p.post(a,3,2,3,'orange_stained_glass')
            p.set(a,1,3,stair('deepslate_tile','north'))
            p.set(a,4,3,stair('deepslate_tile','north',True))
        for a in (-5,5):p.post(a,3,1,8,'polished_basalt')

def palisade(p,jungle=False):
    # Elevated timber galleries with a tall open arch and a separate square court.
    for side in range(4):
        with p.here(0,0,0,side):
            for i in seq(-16,16):
                if side==0 and abs(i)<4:continue
                p.post(i,16,1,2,p.masons)
                p.post(i,16,3,5,bark(p.beam) if i%4==0 else p.plank)
                p.set(i,6,16,slab(p.wood) if i%3 else bark(p.beam))
                p.set(i,4,15,p.plank)
                p.set(i,4,14,p.plank)
                p.set(i,4,13,slab(p.beam,True))
                if i%5==0:
                    p.post(i,17,1,6,bark(p.beam))
                    p.set(i,7,17,p.leaves if jungle else p.slab)
                    p.post(i,14,1,3,bark(p.wood))
                    if i%10==0:p.set(i,5,14,'lantern')
                elif i%5==2:
                    p.set(i,5,17,front(p.flag,'south'))
                    if jungle:p.post(i,17,2,3,'vine north=true')
            if side!=0:p.post(1,12,1,4,front('ladder','north'))
    for q in [-1,1]:
        for u in [-1,1]:
            with p.here(15*q,0,15*u,2 if u>0 else 0):
                for i in [-2,2]:
                    for j in [-2,2]:
                        p.post(i,j,1,11,bark(p.beam))
                for y in (4,8):
                    p.slabbox(-3,-3,3,3,y,p.plank)
                    p.band(3,3,y+1,p.fence)
                p.post(2,1,1,8,front('ladder','north'))
                p.set(-1,9,-1,'lantern')
                if jungle:
                    p.slabbox(-4,-4,4,4,12,p.leaves)
                    p.slabbox(-3,-3,3,3,13,p.leaves)
                    p.slabbox(-1,-1,1,1,14,p.leaves)
                    p.post(-2,-2,12,16,p.fence)
                    p.set(-2,16,-1,front(p.flag,'south'))
                else:p.gable(4,4,12,True)
        p.post(4*q,16,1,9,bark(p.beam))
        p.post(4*q,14,1,8,bark(p.beam))
        p.post(4*q,17,1,3,p.stone)
        p.set(4*q,4,17,stair(p.wood,'north'))
        p.set(4*q,6,17,front(p.flag,'south'))
    p.fill(-4,5,14,4,7,16,p.plank)
    for i in seq(-4,4):
        p.set(i,5,17,bark(p.beam,'x'))
        p.set(i,7,17,bark(p.beam,'x'))
        if i%2==0:p.set(i,6,17,p.col)
    for i in (-3,3):
        p.set(i,4,16,stair(p.wood,'west' if i<0 else 'east',True))
        p.set(i,4,17,lamp())
    with p.here(0,0,15):p.gable(6,3,8,not jungle)
    p.sign(-4,1,20)
    if jungle:
        for s in [-1,1]:
            p.smalltree(s*10,19,5)
            p.smalltree(s*18,-6,8)
        p.blockflag(0,20,15)
    else:
        p.post(0,15,15,18,p.fence)
        p.blockflag(0,23,15)
def plain_wall(p):
    for side in range(4):
        with p.here(0,0,0,side):
            for x in range(-16,17):
                if side==0 and abs(x)<4:continue
                p.fill(x,1,15,x,4,16,p.masons)
                p.set(x,5,16,p.stone)
                if x%2==0:p.set(x,6,16,slab(p.rock))
                if x%6==0:
                    p.post(x,17,1,3,p.stone)
                    p.set(x,4,17,stair(p.rock,'north'))
                    p.set(x,5,17,front(p.flag,'south'))
    for s in [-1,1]:
        p.turret(s*16,-16,3,9,flat=p.h!=3,entry=0)
        p.turret(s*16,16,3,7,flat=True,entry=2)
        p.fill(s*4,1,13,s*6,8,17,p.masons)
        p.set(s*5,5,18,front(p.flag,'south'))
        p.post(s*4,18,1,5,p.stone)
        p.set(s*4,6,18,'lantern')
        p.set(s*3,4,16,stair(p.rock,'east' if s>0 else 'west',True))
    p.fill(-4,5,14,4,8,17,p.masons)
    for i in range(-6,7):
        p.set(i,8,18,stair(p.rock,'north',True))
        p.set(i,9,17,p.stone)
        if i%2==0:p.set(i,10,17,p.wall)
    p.line(-3,5,18,3,18,p.stone)
    for i in (-2,0,2):p.set(i,7,18,front(p.flag,'south'))
    if p.h==3:
        with p.here(0,0,15):p.gable(7,4,9)
        p.blockflag(0,22,15)
    elif p.h==5:
        p.slabbox(-6,13,6,18,10,'prismarine_bricks')
        for x in (-5,5):
            p.post(x,16,11,14,p.fence)
            p.blockflag(x,16,16,1 if x>0 else -1)
    elif p.h==7:
        pyre(p,6,19);pyre(p,-6,19)
        p.fill(-2,7,16,2,10,17,'polished_blackstone_bricks')
        p.post(0,18,7,10,'shroomlight')
        p.post(0,19,7,10,'orange_stained_glass')
        p.blockflag(0,16,17)
    p.sign(3,1,20)

def frontier(p):
    h=p.h
    if h in (1,4):palisade(p,jungle=h==4)
    elif h in (3,5,7):plain_wall(p)
    else:p.curtain(16,5)
    p.ground(-12,-12,12,12)
    p.house(-8,-7,0,'weaponsmith')
    p.house(8,-7,0,'armorer',1)
    p.ground(-3,9,3,21)
    if h==1:
        with p.here(0,0,-16):p.gable(5,3,8,True)
        p.fill(-4,5,-17,4,8,-15,bark(p.beam,'z'))
        for x in [-2,0,2]:p.set(x,6,-14,front(p.flag,'south'))
        for a in [-1,1]:
            for z in (4,7):
                p.line(7*a,1,z,12*a,z,slab('spruce',True))
                p.set(9*a,2,z,lamp(False))
                p.line(7*a,1,z-1,12*a,z-1,stair('dark_oak','north'))
            p.fill(8*a,1,10,12*a,2,12,'hay_block')
    elif h==2:
        p.belfry(0,-17,15)
        for s in (-1,1):
            p.stall(9*s,8,1 if s>0 else 3,0)
            p.plants(6*s,1,11*s,3)
    elif h==3:
        p.windmill(0,-17)
        for s in (-1,1):
            x=-12 if s<0 else 6
            p.plot(x,3,7,8)
            p.line(6*s,1,12,11*s,12,'hay_block')
            p.line(8*s,2,12,10*s,12,'hay_block')
    elif h==4:
        for s in (-1,1):
            p.smalltree(s*9,7,8)
            p.plants(s*6,1,s*10,3)
            p.line(6*s,1,11,12*s,11,slab('mossy_stone_brick'))
    elif h==5:
        p.belfry(0,-17,18,True)
        for s in (-1,1):
            p.slabbox(6*s,3,12*s,11,0,'prismarine_bricks')
            p.slabbox(7*s,4,11*s,10,0,'water')
            p.line(s*6,1,8,s*12,8,slab('spruce'))
            for z in (3,11):p.ironlamp(6*s,z)
    elif h==6:
        for s in (-1,1):
            p.stall(9*s,8,1 if s>0 else 3,0)
            p.smalltree(8*s,2,4)
    else:
        p.fill(-5,1,-20,5,4,-13,'polished_blackstone_bricks')
        forge(p,0,-17)
        boom(p,-10,4,p.beam)
        p.fill(7,1,5,10,2,10,'cobbled_deepslate')
        p.post(7,6,2,3,'tuff')
        for x in [-6,6]:pyre(p,x,3)
    p.posts=[(0,0,0,9,0,-10),(1,3,0,9,3,0),(1,-3,0,9,-3,0),(2,0,0,19,0,21)]

def commons(p):
    h=p.h
    if h==1:
        for x in (-11,11):
            p.smalltree(x,-13,6)
            p.smalltree(x,-19,5)
        for x in (-6,6):p.ironlamp(x,23)
    elif h==2:
        for s in (-1,1):
            for k in (6,13,20):p.arch(s*k,1,-14)
            p.line(4*s,5,-14,22*s,-14,bark(p.beam,'x'))
            for i in (7,13,19):p.set(s*i,4,-13,front(p.flag,'south'))
        p.plants(-8,6,-4,11);p.plants(4,6,8,11)
    elif h==3:
        for x in (-13,7):p.plot(x,-21,7,12)
        for q in (-1,1):
            p.line(6*q,1,11,11*q,11,'hay_block')
            p.line(7*q,2,11,9*q,11,'hay_block')
    elif h==4:
        p.fill(-3,1,-3,3,6,3,None)
        p.slabbox(-3,-3,3,3,0,'moss_block')
        p.smalltree(0,0,9)
        for t in range(4):
            with p.here(0,0,0,t):
                p.post(0,1,1,3,bark('oak'))
                p.set(0,1,2,stair('oak'))
                p.set(0,2,2,lamp(False))
        for x in (-20,20):p.smalltree(x,-18,6)
    elif h==5:
        for x in [-10,10]:
            p.slabbox(x-3,4,x+3,12,0,'prismarine')
            p.slabbox(x-2,5,x+2,11,0,'water')
            p.line(x,1,4,x,12,slab('jungle'))
            p.post(x-3,12,1,5,'jungle_fence')
            p.line(x-3,5,12,x+3,12,'jungle_fence')
            p.post(x+3,12,1,5,'jungle_fence')
            for a in (-2,0,2):
                p.set(x+a,4,12,'cobweb')
    elif h==6:
        for x in (-7,7):
            p.smalltree(x,-13,7);p.smalltree(x,-24,5)
            p.plants(x-1,7,x+1,13)
            p.slabbox(x-1,-20,x+1,-16,0,'water')
    elif h==7:
        for q in [-1,1]:
            for a in (6,13):pyre(p,a*q,5)
        boom(p,-9,6,p.beam)
        p.fill(6,1,7,10,2,11,'polished_deepslate')
        p.fill(6,3,7,8,3,10,'dark_oak_planks')
