"""Oakleaf's common drying green and the angled stockade at Greenbough."""
from marches import bark, lamp, seq, stair
from .canopy import antler, crown, spiral, trellis
from .commons import gateway
from .roundhouse import ring
from .rooms import roundhouse
from .streets import trace


def trails(p, points, width=2):
    for x,z in trace(points):
        for i in range(x-width,x+width+1):
            for j in range(z-width,z+width+1):
                p.set(i,0,j,'stone_bricks' if (i-z)%5 else 'andesite')


def post_lamp(p,x,z):
    p.set(x,0,z,p.wall)
    p.post(x,z,1,2,bark('oak'))
    p.set(x,3,z,lamp(False))


def arch(p):
    for x in (-4,4):
        p.post(x,0,1,7,bark('oak'))
        p.set(x,1,0,p.wall)
        p.set(x,8,0,lamp(False))
    p.line(-4,6,0,4,0,bark('dark_oak','x'))
    p.line(-3,7,0,3,0,'stripped_birch_wood')
    for x in (-3,3):
        p.set(x,5,0,lamp())
    antler(p,0,8,0)


def small_yard(p,wares):
    """A two-ended drying rack beside a bed of late-flowering herbs."""
    p.line(-3,0,-3,3,3,'coarse_dirt')
    p.line(-2,0,-2,2,2,'moss_block')
    for x in (-2,2):
        p.post(x,-2,1,3,bark('oak'))
        p.line(x,1,0,x,2,stair('oak','east' if x>0 else 'west'))
    p.line(-2,4,-2,2,-2,bark('oak','x'))
    for x in (-1,0,1):
        p.set(x,3,-2,wares if x else lamp())
        for z in (1,2):
            p.set(x,1,z,('oxeye_daisy','dandelion','azure_bluet')[(x+2*z)%3])


def village(p):
    for x in seq(-36,36):
        for z in seq(-36,36):
            d=ring(x,z)
            if d<=16 or d<=36 and abs(z)>=29 or d<=37 and abs(x)>29:
                p.set(x,0,z,'grass_block' if (x+2*z)%7 else 'coarse_dirt')
            if d in (9,10,11,12,13):
                p.set(x,0,z,'stone_bricks' if d!=9 else p.wall)
    for s in (-1,1):
        trails(p,[(0,9*s),(0,36*s)],2)
        trails(p,[(10*s,0),(34*s,0)],2)
        for z in (-23,23):
            trails(p,[(0,z),(17*s,z)],1)
            trails(p,[(9*s,z),(9*s,0)],1)
        with p.here(0,0,33*s):
            arch(p)
        for z in (-15,15):
            with p.here(s*5,0,z,0 if z<0 else 2):
                small_yard(p,'green_wool' if s<0 else 'hay_block')
        for z in (-29,29,-6,6):
            post_lamp(p,s*(5 if abs(z)>10 else 12),z)
        for z in (-23,23):
            post_lamp(p,10*s,z-3 if z<0 else z+3)
            p.set(s*9,0,z,'shroomlight')
        p.set(11*s,0,0,'shroomlight')
        p.set(0,0,21*s,'shroomlight')
        p.set(0,0,31*s,'shroomlight')
        p.set(0,0,11*s,'shroomlight')
        for z in (-12,12):
            post_lamp(p,33*s,z)
    for x,z in ((-24,-12),(-19,15),(-25,31)):
        p.set(x,0,z,'shroomlight')
    crown(p,6 if p.variant=='A' else 8)
    for turn in range(4):
        with p.here(0,0,0,turn):
            p.line(-2,1,1,2,3,'oak_wood')
            p.line(0,1,4,0,6,bark('oak','z'))
            p.line(-1,2,2,1,4,'oak_wood')
            p.set(0,3,4,lamp(False))
            p.line(-2,1,7,2,7,stair('oak','north'))
    huts=(('graft',-22,-23,10),('basket',-25,0,12),('weaver',-21,23,9),
          ('potter',23,-23,11),('leaf_market',25,0,11),('waystore',23,23,10))
    for key,x,z,radius in huts:
        with p.here(x,0,z,3 if x<0 else 1):
            if key=='leaf_market':
                roundhouse(p,key,'leaf_green',radius,trade='market',
                           details=('farmer',0,False,'local','melon','pumpkin'))
            else:
                roundhouse(p,key,'leaf_green',radius)
    p.mark('gate','south',(0,1,33),'leaf_lane',district='leaf_green')
    p.mark('gate','north',(0,1,-33),'leaf_lane',district='leaf_green')
    p.mark('landmark','leaf_oak',(0,1,10),'leaf_oak',district='leaf_green')
    p.mark('delivery','herb_bundles',(0,1,19),'herb_bundles',district='leaf_green')
    for n,s in enumerate((-1,1)):
        p.guard('gate_watch_'+str(n),0,(s,1,31),(s,1,21),'leaf_green')
        p.guard('leaf_watch_'+str(n),1,(s,1,-30),(s,1,-15),'leaf_green')
    p.route('old_oak',(0,1,33),(0,1,19),(0,1,10),(-10,1,0),p.markers['door_basket'].stand,
            (-9,1,-23),(0,1,-23),(0,1,-33),(0,1,-11),(11,1,0),p.markers['desk_leaf_market'].stand,
            (9,1,23),(0,1,23),(0,1,33))


def palisade(p,points):
    for n,(x,z) in enumerate(trace(points)):
        height = 4+int(n%4==0)
        p.set(x,0,z,p.wall)
        p.post(x,z,1,height,bark('dark_oak' if n%4==0 else 'oak'))
        p.set(x,height+1,z,'stripped_birch_wood' if n%4==0 else 'spruce_slab')
        if n%12==0:
            p.set(x,height+2,z,lamp(False))


def keep(p):
    for x in seq(-27,27):
        for z in seq(-26,26):
            if ring(x,z)<=29 or abs(x)<24 and abs(z)<23:
                p.set(x,0,z,'coarse_dirt' if (x-z)%5 else 'rooted_dirt')
    trails(p,[(0,27),(0,-26)],2)
    trails(p,[(-16,5),(5,5),(16,8)],2)
    trails(p,[(-14,-13),(0,-13)],1)
    trails(p,[(0,-3),(5,-3),(5,-9)],1)
    for name,x,z,radius in (('wayhouse',-14,-13,11),('waystore',-16,7,10),
                             ('reed',16,8,10)):
        with p.here(x,0,z,3 if x<0 else 1):
            roundhouse(p,name,'thorn_gate',radius,trade='market' if name=='waystore' else None)
    for s in (-1,1):
        palisade(p,[(13*s,21),(19*s,21),(26*s,16),(26*s,0),(27*s,-6),
                    (26*s,-20),(19*s,-25),(4*s,-25)])
        post_lamp(p,s*3,12)
        post_lamp(p,s*3,-20)
        p.set(s*8,0,7,'shroomlight')
        post_lamp(p,17*s,22)
    for z in (-15,-6,5,16,25):
        p.set(0,0,z,'shroomlight')
    with p.here(0,0,21):
        gateway(p,'south','thorn_gate')
    with p.here(0,0,-25):
        arch(p)
    with p.here(9,0,-13):
        p.line(-7,0,-7,7,7,'coarse_dirt')
        if p.variant=='A':
            crown(p)
        else:
            trellis(p)
        spiral(p,'thorn_gate')
        p.line(-6,13,3,-6,5,p.fence)
        p.set(3,0,-1,'shroomlight')
        p.set(10,0,-2,'shroomlight')
    p.mark('gate','north',(0,1,-25),'rider_pass',district='thorn_gate')
    p.mark('road','rider_post',(0,1,5),'rider_post',district='thorn_gate')
    p.mark('landmark','thorn_deck',(5,1,-5),'thorn_deck',district='thorn_gate')
    for n,s in enumerate((-1,1)):
        p.guard('thorn_watch_'+str(n),1,(s,1,25),(s,1,8),'thorn_gate')
        p.guard('leaf_scout_'+str(n),2,(s,1,-20),(s,1,-7),'thorn_gate')
    p.route('watch_oak',(0,1,25),p.markers['desk_waystore'].stand,(0,1,5),(5,1,-3),(5,1,-9),
            (13,4,-9),(13,7,-17),(5,10,-17),(5,13,-9),(13,13,-10),(5,13,-9),
            (5,10,-17),(13,7,-17),(13,4,-9),(5,1,-9),(0,1,-25),(0,1,-13),(0,1,25))
